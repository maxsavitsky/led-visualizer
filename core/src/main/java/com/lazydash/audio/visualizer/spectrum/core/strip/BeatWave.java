package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import static com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key.*;
import java.util.concurrent.ThreadLocalRandom;

/** A measured onset launches a single front. Never synthesize missing beats. */
final class BeatWave {
    LayerOptions options;
    private static final StripLayout ROOM = new StripLayout(133,83,true);
    private final double[] distances = new double[CoreConfig.MAX_LED_COUNT];
    private int direction = -1, x, y, count;
    private BeatDetector.Beat last;
    private WaveStyle.Hit hit;
    private int ordinal;
    private WaveStyle style = WaveStyle.DEFAULT;

    void style(WaveStyle value) { style = value; }
    private double randomOrigin, phase, amplitude, width, frontWidth;

    void update(BeatDetector.Beat beat, long now, int n) {
        int d = (options == null ? CoreConfig.beatDirection : options.get(DIRECTION));
        if (beat != last) {
            randomOrigin = ThreadLocalRandom.current().nextDouble();
            if (d == 4) direction = -1;
            if (beat != null) hit = new WaveStyle.Hit(beat.strength,ordinal++);
            last = beat;
        }
        if (direction != d || x != (options == null ? CoreConfig.beatX : options.get(X)) || y != (options == null ? CoreConfig.beatY : options.get(Y)) || count != n) {
            direction = d;
            x = (options == null ? CoreConfig.beatX : options.get(X));
            y = (options == null ? CoreConfig.beatY : options.get(Y));
            count = n;
            calculateDistances(distances, count, direction, x, y, randomOrigin);
        }
        phase = beat == null ? 2 : Math.max(0,now-beat.time)/beat.period;
        double smoothing = Math.max(0, Math.min(12, (options == null ? CoreConfig.harmonicRadius : options.get(RADIUS))))/(double)Math.max(1,n);
        frontWidth = .032 + smoothing;
        width = .035 + .002*(options == null ? CoreConfig.beatDecay : options.get(DECAY)) + smoothing;
        amplitude = phase >= 1 ? 0 : style.intensity(beat.strength) * (options == null ? CoreConfig.beatStrength : options.get(POWER))/100.0;
    }

    static void calculateDistances(double[] distances, int count, int direction, int x, int y, double randomOrigin) {
        double min = Double.POSITIVE_INFINITY, max = 0;
        for (int i=0;i<count;i++) {
            double u = i/(double)Math.max(1,count-1);
            double distance = switch (direction) {
                case 1 -> 1-u;
                case 2 -> Math.abs(2*u-1);
                case 3 -> 1-Math.abs(2*u-1);
                case 4 -> Math.abs(u-randomOrigin);
                case 5,6 -> Math.hypot(ROOM.x(i)-1.33*(direction==5 ? 50 : x),
                                       ROOM.y(i)-.83*(direction==5 ? 50 : y));
                default -> u;
            };
            distances[i] = distance;
            min = Math.min(min,distance);
            max = Math.max(max,distance);
        }
        // Start on the nearest LED even when the origin is in the middle of the room.
        for (int i=0;i<count;i++) distances[i] = (distances[i]-min)/Math.max(1e-9,max-min);
    }

    double position(int i) { return hit == null ? distances[i] : hit.position(style,distances[i]); }
    boolean active() { return amplitude > 0; }
    double mix() { return active() ? Math.min(1, (1-phase)*6) : 0; }

    double light(int i) {
        double delta = phase*1.16-distances[i];
        double z = delta/(delta < 0 ? frontWidth : width);
        return amplitude*Math.exp(-z*z);
    }
}
