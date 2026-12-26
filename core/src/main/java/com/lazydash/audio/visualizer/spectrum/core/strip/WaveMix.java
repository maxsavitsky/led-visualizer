package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.Arrays;

/** Keep full precision until all fronts have been composited and the gain applied. */
final class WaveMix {
    private final double[] r = new double[CoreConfig.MAX_LED_COUNT];
    private final double[] g = new double[CoreConfig.MAX_LED_COUNT];
    private final double[] b = new double[CoreConfig.MAX_LED_COUNT];

    void clear() {
        Arrays.fill(r,0);
        Arrays.fill(g,0);
        Arrays.fill(b,0);
    }

    static double blend(int mode, double current, double next) {
        return switch (mode) {
            case WaveStyle.ADD -> current + next;
            case WaveStyle.LIGHTEN -> Math.max(current,next);
            default -> current + (1-current)*next;
        };
    }

    void add(int i, int mode, int rgb, double level) {
        double red = (rgb >> 16 & 255)*level/255;
        double green = (rgb >> 8 & 255)*level/255;
        double blue = (rgb & 255)*level/255;
        if (mode == WaveStyle.LIGHTEN) {
            // Keep the entire brighter color, using the same HSV value as the Effect chart.
            if (Math.max(red,Math.max(green,blue)) > peak(i)) {
                r[i] = red;
                g[i] = green;
                b[i] = blue;
            }
        } else {
            r[i] = blend(mode,r[i],red);
            g[i] = blend(mode,g[i],green);
            b[i] = blend(mode,b[i],blue);
        }
    }

    double peak(int i) { return Math.max(r[i],Math.max(g[i],b[i])); }

    int color(int i, double brightness) {
        double peak = peak(i);
        if (peak == 0) return 0;
        double scale = 255*brightness/peak;
        return (int)Math.round(r[i]*scale)<<16 | (int)Math.round(g[i]*scale)<<8 | (int)Math.round(b[i]*scale);
    }
}
