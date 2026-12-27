package com.lazydash.audio.visualizer.spectrum.core.strip;

import static com.lazydash.audio.visualizer.spectrum.core.CoreConfig.MAX_LED_COUNT;

/** Pixel centers on the open R133 D64 L54 D19 L14 path, in LED pitches. */
public final class StripLayout {
    private final double scale, left, top;
    private final boolean room;

    public StripLayout(double width, double height, boolean room) {
        this.room = room;
        scale = room ? Math.min(width / 133, height / 83) : width / MAX_LED_COUNT;
        left = room ? (width - 133 * scale) / 2 : 0;
        top = room ? (height - 83 * scale) / 2 : height / 2;
    }

    public double pitch() { return scale; }

    public double x(int i) {
        double x = !room || i < 133 ? i + .5 : i < 197 ? 133 :
                i < 251 ? 133 - (i - 197 + .5) : i < 270 ? 79 : 79 - (i - 270 + .5);
        return left + x * scale;
    }

    public double y(int i) {
        double y = !room || i < 133 ? 0 : i < 197 ? i - 133 + .5 :
                i < 251 ? 64 : i < 270 ? 64 + (i - 251 + .5) : 83;
        return top + y * scale;
    }
}
