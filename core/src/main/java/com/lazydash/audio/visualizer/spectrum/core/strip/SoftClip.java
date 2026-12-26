package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;

/** Percent settings for the live layer of one ambient visualization. */
public final class SoftClip {
    private final int gain, threshold, strength;

    public int gain() { return gain; }
    public int threshold() { return threshold; }
    public int strength() { return strength; }

    public static final SoftClip DEFAULT = new SoftClip(100, 60, 100);

    public SoftClip(int gain, int threshold, int strength) {
        this.gain = Math.max(0, Math.min(200, gain));
        this.threshold = Math.max(10, Math.min(95, threshold));
        this.strength = Math.max(0, Math.min(100, strength));
    }

    public static String settings(int mode) {
        return switch (mode) {
            case StripRenderer.AURORA -> CoreConfig.auroraCompression;
            case StripRenderer.CINEMATIC -> CoreConfig.cinematicCompression;
            case StripRenderer.FLUID -> CoreConfig.fluidCompression;
            default -> "";
        };
    }

    public static SoftClip parse(String text) {
        if (text == null || text.isEmpty()) return DEFAULT;
        String[] parts = text.split(",");
        if (parts.length != 3) return DEFAULT;
        try {
            return new SoftClip(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException ignored) {
            return DEFAULT;
        }
    }

    public String save(int mode) {
        String encoded = gain + "," + threshold + "," + strength;
        switch (mode) {
            case StripRenderer.AURORA -> CoreConfig.auroraCompression = encoded;
            case StripRenderer.CINEMATIC -> CoreConfig.cinematicCompression = encoded;
            case StripRenderer.FLUID -> CoreConfig.fluidCompression = encoded;
        }
        return encoded;
    }

    double amplify(double light) { return light * (gain / 100.0); }

    double compress(double amplified) {
        double knee = threshold / 100.0;
        if (amplified <= knee) return amplified;
        double hard = Math.min(1, amplified);
        if (strength == 0) return hard;
        // The exponential joins the linear part with unit slope at the threshold.
        double soft = knee - (1-knee) * Math.expm1(-(amplified-knee)/(1-knee));
        return hard + (soft-hard) * (strength / 100.0);
    }
}
