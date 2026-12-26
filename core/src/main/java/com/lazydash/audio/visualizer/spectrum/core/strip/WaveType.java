package com.lazydash.audio.visualizer.spectrum.core.strip;

/** Stable picker indices shared by desktop and Android. */
public final class WaveType {
    private WaveType() {}
    public static final int CLASSIC = 0, MULTIPLE = 1, SHOCKWAVE = 2, PULSE = 3, RIPPLE = 4;
    public static int direction(int type) { return type == SHOCKWAVE || type == RIPPLE ? 2 : 0; }
    public static int travel(int type) { return type == SHOCKWAVE ? 800 : type == RIPPLE ? 1200 : 2000; }
    public static int lifetime(int type) { return type == PULSE ? 400 : travel(type); }
    public static int width(int type) { return type == RIPPLE ? 5 : 10; }
}
