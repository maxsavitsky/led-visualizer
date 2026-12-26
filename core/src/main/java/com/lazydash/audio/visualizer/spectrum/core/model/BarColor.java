package com.lazydash.audio.visualizer.spectrum.core.model;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;

/** Hue in degrees, all other components in [0, 1]. */
public record BarColor(double hue, double saturation, double brightness, double opacity) {
    /** Default palette for clients without a mood color source. */
    public static BarColor forHeight(FrequencyBar bar) {
        double ratio = bar.getHeightRatio();
        return CoreConfig.barsColorMode != 1
                ? new BarColor(360 * (1 - ratio) % 360, 1, 1, 1)
                : new BarColor(189, 1, 1, ratio);
    }
}
