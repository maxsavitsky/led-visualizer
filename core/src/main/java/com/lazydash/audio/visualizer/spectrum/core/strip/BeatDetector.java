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
    private double intervalMean;
    private double previousBass, previousAttack, floor, fluxFloor;
    private double[] previous = new double[0];
    private final TempoHistory history = new TempoHistory();
    private long lastFrame;
    private volatile Beat latest;
    public Beat latest() { return latest; }

    public void frame(double[] hz, double[] db, long now, int sensitivity) {
        int size = Math.min(hz.length, db.length);
        if (now-lastFrame > 300 || now < lastFrame || previous.length != size) {
            latest = null;
            previousBass = previousAttack = floor = fluxFloor = 0;
            previous = new double[size];
            history.reset();
        }
        lastFrame = now;
        double bass = 0, attack = 0, flux = 0;
        int bins = 0;
        for (int i=0; i<size; i++) {
            if (hz[i] < 35 || hz[i] > 6000) continue;
            if (hz[i] <= 200) {
                // A sustained low note can mask an attack in a different FFT bin.
                double energy = Double.isFinite(db[i]) ? Math.max(0,db[i]+55) : 0;
                flux += Math.max(0,energy-previous[i]);
                previous[i] = energy;
                bins++;
            }
            if (!Double.isFinite(db[i])) continue;
            double level = Math.max(0, Math.min(1, (db[i]+50)/48));
            if (hz[i] <= 200) bass = Math.max(bass, level);
            else attack = Math.max(attack, level);
        }
        flux /= Math.max(1,bins);
        history.push(flux);
        double fluxLimit = Math.max(.65, 2.6-.024*sensitivity) + 1.05*fluxFloor;
        fluxFloor += .04*(Math.min(6,flux)-fluxFloor);
        double rise = Math.max(bass-previousBass, .65*(attack-previousAttack));
        previousBass = bass;
        previousAttack = attack;
        double limit = .30 - .0025*Math.max(0,Math.min(100,sensitivity)) + 1.6*floor;
        floor += .06*(Math.max(0,rise)-floor);
        Beat old = latest;
        if (rise < limit && flux < fluxLimit) return;
        if (old != null && now-old.time < 260) return;
        history.estimate();
        if (old != null && history.confidence >= .4 && now-old.time < Math.min(330,history.period*.73) && rise < limit) return;
        long interval = old == null ? 0 : now-old.time;
        if (interval < 300 || interval > 1200) count = index = 0;
        else {
            // Restart the rolling average on a tempo change. Quantisation jitter is about one FFT hop.
            if (count > 0 && Math.abs(interval-intervalMean) > Math.max(65, intervalMean*.16)) count = index = 0;
            intervals[index] = interval;
            index = (index+1)%intervals.length;
            count = Math.min(intervals.length,count+1);
        }
        double total = 0;
        for (int i=0;i<count;i++) total += intervals[i];
        intervalMean = count == 0 ? 500 : total/count;
        double period = intervalMean;
        double power = Math.min(1, .32 + Math.max((rise-limit)*2.5, (flux-fluxLimit)*.24));
        double jitter = 0;
        for (int i=0;i<count;i++) jitter += Math.abs(intervals[i]-period);
        double regularity = 1 - Math.min(1, jitter/Math.max(1,total)*4);
        double confidence = regularity*Math.min(1,count/4.0);
        // Preserve the interval estimate for clean clicks and confirmed changes of tempo.
        // On irregular attacks use the repeating pattern even if individual hits were missed.
        boolean uncertain = count < 3 || confidence < .4;
        boolean jittery = regularity < .92 && Math.abs(period-history.period) < 60;
        if (history.confidence >= .4 && (uncertain || jittery)) {
            period = history.period;
            confidence = Math.max(confidence,history.confidence);
        }
        latest = new Beat(now, period, power, confidence);
    }
}
