package com.lazydash.audio.visualizer.spectrum.core.model;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;

public class FrequencyBar {
    private double hz;
    private double height;
    private BarColor color;

    public FrequencyBar(double hz, double height) {
        this.hz = hz;
        this.height = height;
    }

    public double getHz() {
        return hz;
    }

    public void setHz(double hz) {
        this.hz = hz;
    }

    public double getHeight() {
        return height;
    }

    public void setHeight(double height) {
        this.height = height;
    }

    public double getColorHue() {
        return getColor().hue();
    }

    public double getColorBrightness() {
        return getColor().brightness();
    }

    public double getColorSaturation() {
        return getColor().saturation();
    }

    public void setColor(BarColor color) {
        this.color = color;
    }

    public BarColor getColor() {
        return color != null ? color : BarColor.forHeight(this);
    }

    public double getHeightRatio() {
        return Math.max(0, Math.min(height / CoreConfig.maxBarHeight, 1.0));
    }
}
