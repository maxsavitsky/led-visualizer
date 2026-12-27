package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.concurrent.ThreadLocalRandom;

/** Capture-local clock. Sample both gradients at the same frequency/level in the current frame. */
final class PaletteRotation {
    private MoodPalette mood;
    private PaletteBook book;
    private String config;
    private RotationSettings settings;
    private int[] pool;
    private int base, cursor;
    private long started, revision = PaletteBook.manualRevision();
    private int target = -1;

    private ColorGradient from, to;
    private double fraction;

    int target() { return target; }
    long revision() { return revision; }

    void reset() { book = null; target = -1; mood = null; }

    void fixed(ColorGradient gradient) {
        mood = null;
        from = to = gradient;
        target = -1;
    }

    void update(long now) {
        ColorGradient draft = PaletteBook.draft();
        if (draft != null) {
            reset();
            from = to = draft;
            return;
        }
        PaletteBook current = PaletteBook.current();
        String value = CoreConfig.paletteRotation;
        long request = PaletteBook.manualRevision();
        int selection = CoreConfig.harmonicPalette;
        int scheme = CoreConfig.moodScheme;
        if (MoodPalette.enabled(scheme)) {
            book = null;
            revision = request;
            target = -1;
            if (mood == null) mood = new MoodPalette();
            mood.update(scheme, current.get(CoreConfig.moodFallback), now);
            return;
        }
        mood = null;
        boolean manual = request != revision || (book == current && selection != base);
        revision = request;
        if (book != current || !java.util.Objects.equals(config, value) || manual) {
            config = value;
            book = current;
            base = selection;
            settings = RotationSettings.decode(value, book.size());
            started = now;
            cursor = -1;
            if (settings.enabled) {
                pool = new int[settings.count()];
                for (int i = 0, j = 0; i < settings.selected.length; i++) {
                    if (!settings.selected[i]) continue;
                    if (i == base) cursor = j;
                    pool[j++] = i;
                }
            }
            if (settings.enabled && cursor < 0 && !manual) cursor = 0;
            target = settings.enabled && cursor >= 0 ? pool[cursor] : base;
            from = to = book.get(target);
        }
        if (!settings.enabled) return;
        long period = settings.interval * 1000L;
        long steps = (now - started) / period;
        if (steps > 0) {
            started += steps * period;
            from = to;
            if (settings.random) {
                cursor = cursor < 0 ? ThreadLocalRandom.current().nextInt(pool.length)
                        : (cursor + ThreadLocalRandom.current().nextInt(1, pool.length)) % pool.length;
            } else {
                cursor = (int) ((cursor + steps) % pool.length);
            }
            target = pool[cursor];
            to = book.get(target);
        }
        fraction = settings.fade == 0 ? 1 : Math.min(1, (now-started)/(settings.fade*1000.0));
        if (fraction >= 1) from = to;
    }

    int color(double position, double brightness) {
        if (mood != null) return mood.color(position, brightness);
        return blend(from, to, fraction, position, brightness);
    }

    static int blend(ColorGradient from, ColorGradient to, double fraction, double position, double brightness) {
        int b = to.color(position, brightness);
        if (from == to) return b;
        int a = from.color(position, brightness);
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            rgb |= (int) Math.round(x + fraction * (y-x)) << shift;
        }
        return rgb;
    }
}
