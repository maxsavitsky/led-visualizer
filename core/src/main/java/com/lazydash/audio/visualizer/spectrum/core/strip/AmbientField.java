package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;

import static com.lazydash.audio.visualizer.spectrum.core.CoreConfig.MAX_LED_COUNT;

/** Capture-local envelopes, animation clock and open-ended spatial smoothing. */
final class AmbientField {
    final double[] position = new double[MAX_LED_COUNT], light = new double[MAX_LED_COUNT];
    private final double[] hue = new double[MAX_LED_COUNT], intensity = new double[MAX_LED_COUNT];
    private final Band bass = new Band(), mids = new Band(), highs = new Band();
    private final FluidField fluid = new FluidField();
    private long last;
    private double phase, mix;
    private boolean initialized;

    private static final class Band {
        int count;
        double peak, squares, envelope;
        void add(double v) {
            count++;
            squares += v*v;
            peak = Math.max(peak, v);
        }
        void step(double dt, double attack, double release) {
            // Keep isolated notes visible even when the FFT has hundreds of bins.
            double target = count == 0 ? 0 : .55*peak + .45*Math.sqrt(squares/count);
            double tau = target > envelope ? attack : release;
            envelope += (target-envelope) * -Math.expm1(-dt/tau);
            count = 0;
            peak = squares = 0;
        }
    }

    void reset() {
        fluid.reset();
        initialized = false;
        phase = mix = bass.envelope = mids.envelope = highs.envelope = 0;
    }

    double mix() { return mix; }

    boolean update(int mode, List<FrequencyBar> bars, boolean fresh, int n, int radius, long now) {
        double elapsed = initialized ? Math.max(0, (now-last)/1000.0) : 1.0/30;
        initialized = true;
        last = now;
        double dt = Math.min(.1, elapsed);
        if (fresh) {
            for (int i = 0; i < bars.size(); i++) {
                FrequencyBar bar = bars.get(i);
                double hz = bar.getHz();
                Band band = hz < 250 ? bass : hz < 2000 ? mids : highs;
                band.add(bar.getHeight() <= CoreConfig.minBarHeight ? 0 : bar.getHeightRatio());
            }
        }
        boolean active = Math.max(bass.peak, Math.max(mids.peak, highs.peak)) > .02;
        mix = active ? Math.min(1, mix + dt/.18) : Math.max(0, mix - elapsed/.5);
        boolean slow = mode == StripRenderer.CINEMATIC;
        bass.step(dt, slow ? .25 : .065, slow ? .95 : .42);
        mids.step(dt, slow ? .35 : .12, slow ? 1.1 : .55);
        highs.step(dt, slow ? .18 : .045, slow ? .75 : .28);
        if (mix == 0) {
            if (mode == StripRenderer.FLUID) fluid.reset();
            return active;
        }

        double b = Math.sqrt(bass.envelope), m = Math.sqrt(mids.envelope), h = Math.sqrt(highs.envelope);
        phase += dt * (.55 + .85*b + .42*m + .18*h);
        if (mode == StripRenderer.FLUID) {
            fluid.step(n, dt, phase, b, m, h, hue, intensity);
        } else for (int i = 0; i < n; i++) {
            double x = i / (double) Math.max(1, n-1);
            if (slow) cinematic(i, x, b, m, h);
            else aurora(i, x, b, m, h);
        }
        for (int i = 0; i < n; i++) {
            double p = 0, l = 0;
            int weights = 0;
            for (int j = Math.max(0, i-radius); j <= Math.min(n-1, i+radius); j++) {
                int w = radius+1-Math.abs(j-i);
                p += hue[j]*w;
                l += intensity[j]*w;
                weights += w;
            }
            position[i] = p/weights;
            light[i] = l/weights;
        }
        return active;
    }

    private void cinematic(int i, double x, double b, double m, double h) {
        double key = (x - .42 - .26*Math.sin(.24*phase)) / (.16 + .14*b);
        double rim = (x - .68 - .19*Math.cos(.32*phase)) / (.09 + .08*m);
        double pool = Math.exp(-key*key), edge = Math.exp(-rim*rim);
        hue[i] = .08 + .52*pool + .22*m + .18*edge;
        intensity[i] = (.72*b + .48*m)*pool + (.56*h + .18*m)*edge + .035*(b+m+h);
    }

    private void aurora(int i, double x, double b, double m, double h) {
        // Broad curtains with slower lateral drift and fine folds in the upper register.
        double drift = Math.sin(6*x + phase*.51);
        double fold = Math.sin(15*x - phase + (1.2 + m)*drift);
        double veil = .5 + .5*Math.sin(29*x + phase*1.35 + 2.4*fold);
        double fringe = .5 + .5*Math.sin(68*x - phase*2 + 3*drift);
        hue[i] = .5 + .31*drift + .16*fold + .12*m*(veil-.5);
        intensity[i] = (.55*b + .48*m + .32*h) * (.22 + .48*veil + .30*veil*veil)
                + .19*h*fringe*fringe + .10*b*(1+fold);
    }
}
