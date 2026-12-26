package com.lazydash.audio.visualizer.spectrum.core.strip;

/** Onsets from the unsmoothed FFT. All times use the same monotonic clock as the renderer. */
public final class BeatDetector {
    public static final class Beat {
        public final long time;
        public final double period, strength, confidence;

        Beat(long time, double period, double strength, double confidence) {
            this.time = time;
            this.period = period;
            this.strength = strength;
            this.confidence = confidence;
        }

        public int bpm(long now) {
            return confidence >= .4 && now-time <= period*2 ? (int)Math.round(60000/period) : 0;
        }
    }

    private final long[] intervals = new long[8];
    private int count, index;
    private double previousBass, previousAttack, floor;
    private long lastFrame;
    private volatile Beat latest;
    public Beat latest() { return latest; }

    public void frame(double[] hz, double[] db, long now, int sensitivity) {
        double bass = 0, attack = 0;
        for (int i=0; i<Math.min(hz.length, db.length); i++) {
            if (hz[i] < 35 || hz[i] > 6000 || !Double.isFinite(db[i])) continue;
            double level = Math.max(0, Math.min(1, (db[i]+50)/48));
            if (hz[i] <= 200) bass = Math.max(bass, level);
            else attack = Math.max(attack, level);
        }
        if (now-lastFrame > 300 || now < lastFrame) {
            latest = null;
            previousBass = previousAttack = floor = 0;
        }
        lastFrame = now;
        double rise = Math.max(bass-previousBass, .65*(attack-previousAttack));
        previousBass = bass;
        previousAttack = attack;
        double limit = .30 - .0025*Math.max(0,Math.min(100,sensitivity)) + 1.6*floor;
        floor += .06*(Math.max(0,rise)-floor);
        Beat old = latest;
        if (rise < limit || old != null && now-old.time < 260) return;
        long interval = old == null ? 0 : now-old.time;
        if (interval < 300 || interval > 1200) count = index = 0;
        else {
            // Restart the rolling average on a tempo change. Quantisation jitter is about one FFT hop.
            if (count > 0 && Math.abs(interval-old.period) > Math.max(65, old.period*.16)) count = index = 0;
            intervals[index] = interval;
            index = (index+1)%intervals.length;
            count = Math.min(intervals.length,count+1);
        }
        double total = 0;
        for (int i=0;i<count;i++) total += intervals[i];
        double period = count == 0 ? 500 : total/count;
        double power = Math.min(1, .32 + (rise-limit)*2.5);
        double jitter = 0;
        for (int i=0;i<count;i++) jitter += Math.abs(intervals[i]-period);
        double regularity = 1 - Math.min(1, jitter/Math.max(1,total)*4);
        latest = new Beat(now, period, power, regularity*Math.min(1,count/4.0));
    }
}
