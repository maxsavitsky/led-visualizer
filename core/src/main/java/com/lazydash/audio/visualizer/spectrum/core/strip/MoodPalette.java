package com.lazydash.audio.visualizer.spectrum.core.strip;

import java.util.concurrent.TimeUnit;

/** Only the desktop recognizer publishes samples. Raw colors never enter saved settings. */
public final class MoodPalette {
    public static final int FALLBACK_ONLY = -1, OFF = 0, MONO = 1, ANALOGOUS = 2, COMPLEMENTARY = 3, TRIAD = 4;
    private static final long TIMEOUT_MS = 15_000, FADE_MS = 2_000;
    private static volatile Sample latest;

    private static final class Sample {
        final long time;
        final ColorGradient[] palettes;
        Sample(int rgb, long time) {
            this.time = time;
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            int hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
            double range = hi - lo;
            // HSV hue in sextants. Keep neutral input neutral.
            double hue = range == 0 ? 0 : hi == r ? (g-b)/range
                    : hi == g ? 2+(b-r)/range : 4+(r-g)/range;
            palettes = new ColorGradient[]{
                    null,
                    three(scale(rgb, .32), rgb, tint(rgb)),
                    three(rotate(hue-.5, lo, hi), rgb, rotate(hue+.5, lo, hi)),
                    new ColorGradient(new double[]{0, 1}, new int[]{rgb, rotate(hue+3, lo, hi)}),
                    three(rgb, rotate(hue+2, lo, hi), rotate(hue+4, lo, hi))
            };
        }
    }

    private static ColorGradient three(int a, int b, int c) {
        return new ColorGradient(new double[]{0, .5, 1}, new int[]{a, b, c});
    }

    private static int scale(int rgb, double factor) {
        int result = 0;
        for (int s = 0; s <= 16; s += 8)
            result |= (int) Math.round((rgb >> s & 255) * factor) << s;
        return result;
    }

    private static int tint(int rgb) { return 0xffffff - scale(0xffffff - rgb, .5); }

    private static int rotate(double hue, int lo, int hi) {
        int result = 0;
        for (int offset : new int[]{5, 3, 1}) {
            double k = (hue + offset + 12) % 6;
            double v = hi - (hi-lo) * Math.max(0, Math.min(1, Math.min(k, 4-k)));
            result = result << 8 | (int) Math.round(v);
        }
        return result;
    }

    public static boolean enabled(int scheme) { return scheme == FALLBACK_ONLY || (scheme >= MONO && scheme <= TRIAD); }
    public static void publish(int rgb) { publish(rgb, TimeUnit.NANOSECONDS.toMillis(System.nanoTime())); }
    static void publish(int rgb, long time) { latest = new Sample(rgb & 0xffffff, time); }
    public static void clear() { latest = null; }

    public static ColorGradient detected(int scheme, long now) {
        Sample sample = latest;
        return scheme >= MONO && scheme <= TRIAD && sample != null && now - sample.time < TIMEOUT_MS ? sample.palettes[scheme] : null;
    }

    private ColorGradient from, to;
    private long started;
    private double fraction;

    void update(int scheme, ColorGradient fallback, long now) {
        ColorGradient next = detected(scheme, now);
        if (next == null) next = fallback;
        if (to == null) from = to = next;
        fraction = Math.min(1, Math.max(0, (now-started)/(double) FADE_MS));
        if (fraction == 1) from = to;
        if (next == to) return;
        // A new sample can arrive mid-fade. Start from the visible colors without chaining fades.
        if (from != to) {
            double[] x = new double[16];
            int[] rgb = new int[16];
            for (int i = 0; i < x.length; i++) {
                x[i] = i / 15.0;
                rgb[i] = color(x[i], 1);
            }
            from = new ColorGradient(x, rgb);
        }
        to = next;
        fraction = 0;
        started = now;
    }

    int color(double position, double brightness) {
        return PaletteRotation.blend(from, to, fraction, position, brightness);
    }
}
