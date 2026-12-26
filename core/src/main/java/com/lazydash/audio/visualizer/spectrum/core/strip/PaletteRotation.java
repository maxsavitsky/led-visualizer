package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.concurrent.ThreadLocalRandom;

/** Capture-local clock. Sample both gradients at the same frequency/level in the current frame. */
final class PaletteRotation {
    private PaletteBook book;
    private String config;
    private RotationSettings settings;
    private int[] pool;
    private int base, cursor;
    private long started;
    private ColorGradient from, to;
    private double fraction;

    void reset() { book = null; }

    void update(long now) {
        ColorGradient draft = PaletteBook.draft();
        if (draft != null) {
            reset();
            from = to = draft;
            return;
        }
        PaletteBook current = PaletteBook.current();
        String value = CoreConfig.paletteRotation;
        int selection = CoreConfig.harmonicPalette;
        if (book != current || !java.util.Objects.equals(config, value) || selection != base) {
            config = value;
            book = current;
            base = selection;
            settings = RotationSettings.decode(value, book.size());
            started = now;
            cursor = 0;
            if (settings.enabled) {
                pool = new int[settings.count()];
                for (int i = 0, j = 0; i < settings.selected.length; i++) {
                    if (!settings.selected[i]) continue;
                    if (i == base) cursor = j;
                    pool[j++] = i;
                }
            }
            from = to = book.get(settings.enabled ? pool[cursor] : base);
        }
        if (!settings.enabled) return;
        long period = settings.interval * 1000L;
        long steps = (now - started) / period;
        if (steps > 0) {
            started += steps * period;
            from = to;
            if (settings.random) {
                cursor = (cursor + ThreadLocalRandom.current().nextInt(1, pool.length)) % pool.length;
            } else {
                cursor = (int) ((cursor + steps) % pool.length);
            }
            to = book.get(pool[cursor]);
        }
        fraction = settings.fade == 0 ? 1 : Math.min(1, (now-started)/(settings.fade*1000.0));
        if (fraction >= 1) from = to;
    }

    int color(double position, double brightness) {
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
