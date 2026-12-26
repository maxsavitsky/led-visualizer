package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/** Each onset keeps its own trajectory, even when the tempo or the origin changes. */
final class MultipleWaves {
    private static final int[] STRIDES = {1, 2, 3, 4, 8};
    private static final double[] BEATS = {.5, 1, 2, 4, 8};
    private final ArrayList<Front> fronts = new ArrayList<>();
    private final double[] levels = new double[CoreConfig.MAX_LED_COUNT];
    private BeatDetector.Beat seen;
    private int stride, next, count;
    private double mix;

    private static final class Front {
        final long start;
        final double[] distances;
        final double duration, life, power;

        Front(BeatDetector.Beat beat, int n) {
            start = beat.time;
            power = beat.strength;
            life = Math.max(100, Math.min(10000, CoreConfig.waveLifeMs));
            duration = CoreConfig.waveSpeed == 1
                    ? beat.period * BEATS[Math.max(0, Math.min(4, CoreConfig.waveSync))]
                    : Math.max(200, Math.min(10000, CoreConfig.waveTravelMs));
            distances = new double[n];
            BeatWave.calculateDistances(distances, n, CoreConfig.multiDirection,
                    CoreConfig.multiX, CoreConfig.multiY, ThreadLocalRandom.current().nextDouble());
        }
    }

    void reset(BeatDetector.Beat current) {
        fronts.clear();
        next = 0;
        seen = current;
    }

    void update(BeatDetector.Beat beat, long now, int n, int radius) {
        if (count != n) {
            fronts.clear();
            count = n;
        }
        int every = STRIDES[Math.max(0, Math.min(4, CoreConfig.waveStride))];
        if (stride != every || beat == null || seen != null && now-seen.time > 2400) next = 0;
        stride = every;
        if (beat != null && beat != seen && now-beat.time <= 150) {
            if (next == 0) fronts.add(new Front(beat,n));
            next = (next+1)%stride;
        }
        seen = beat;
        Arrays.fill(levels, 0);
        mix = 0;
        double width = Math.max(1, Math.min(100, CoreConfig.waveWidth))/100.0;
        // Full width at half maximum of a Gaussian. Decay extends only its trailing side.
        double leading = Math.hypot(width / (2*Math.sqrt(Math.log(2))), radius/(double)Math.max(1,n));
        double trailing = leading * (1 + CoreConfig.multiDecay/50.0);
        for (int j=fronts.size()-1;j>=0;j--) {
            Front front = fronts.get(j);
            double age = Math.max(0, now-front.start);
            double progress = age/front.duration;
            if (age >= front.life || progress > 1+3*trailing) {
                fronts.remove(j);
                continue;
            }
            double fade = Math.min(1, (1-age/front.life)*4);
            double outside = Math.max(0,progress-1)/trailing;
            mix = Math.max(mix,fade*Math.exp(-outside*outside));
            double amplitude = front.power * CoreConfig.multiStrength/100.0 * fade;
            for (int i=0;i<n;i++) {
                double delta = progress-front.distances[i];
                double z = delta/(delta < 0 ? leading : trailing);
                if (Math.abs(z) <= 3) {
                    double level = amplitude*Math.exp(-z*z);
                    levels[i] += (1-levels[i])*level;
                }
            }
        }
    }

    double light(int i) { return levels[i]; }
    double mix() { return mix; }
    int size() { return fronts.size(); }
}
