package com.lazydash.audio.visualizer.spectrum.core.strip;

import java.util.Arrays;
import static com.lazydash.audio.visualizer.spectrum.core.CoreConfig.MAX_LED_COUNT;

/** Transport three concentrations along the open strip, mixing them before palette lookup. */
final class FluidField {
    private double[][] current = new double[3][MAX_LED_COUNT], next = new double[3][MAX_LED_COUNT];
    private final double[] sources = new double[3], levels = new double[3];
    private int size;

    void reset() { size = 0; }

    void step(int n, double dt, double phase, double bass, double mids, double highs,
              double[] hue, double[] intensity) {
        if (size != n) {
            for (double[] channel : current) Arrays.fill(channel, 0);
            size = n;
        }
        sources[0] = .25 + .21*Math.sin(.63*phase);
        sources[1] = .50 + .29*Math.cos(.51*phase);
        sources[2] = .75 + .21*Math.sin(.84*phase);
        levels[0] = bass;
        levels[1] = mids;
        levels[2] = highs;
        double decay = Math.exp(-dt/.83), inject = -Math.expm1(-dt/.20);
        for (int i = 0; i < n; i++) {
            double x = i / (double)Math.max(1, n-1);
            double velocity = (.09 + .16*bass)*Math.sin(7*x + .75*phase) + .09*Math.cos(phase);
            double from = Math.clamp(i - velocity*dt*(n-1), 0, n-1);
            int left = (int)from, right = Math.min(left+1, n-1);
            double fraction = from - left;
            for (int c = 0; c < 3; c++) {
                double old = current[c][left]*(1-fraction)
                        + current[c][right]*fraction;
                double distance = (x-sources[c]) / .105;
                double amount = inject*Math.exp(-distance*distance);
                next[c][i] = decay*old*(1-amount) + levels[c]*amount;
            }
            double sum = next[0][i]+next[1][i]+next[2][i];
            hue[i] = (.04*next[0][i]+.52*next[1][i]+.97*next[2][i]) / Math.max(sum, 1e-9);
            intensity[i] = Math.sqrt(sum);
        }
        double[][] swap = current;
        current = next;
        next = swap;
    }
}
