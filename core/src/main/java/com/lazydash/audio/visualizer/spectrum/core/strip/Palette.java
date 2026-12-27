package com.lazydash.audio.visualizer.spectrum.core.strip;

/** Stable order in saved settings. Each stop is an sRGB triple. */
public enum Palette {
    Arctic(0x7200ff, 0x004cff, 0x00e5ff, 0x00ff99),
    Sunset(0x6514d8, 0xfb168e, 0xff4821, 0xffbf35),
    Ocean(0x1829b9, 0x007fff, 0x00ecd7),
    Cyberpunk(0x134dff, 0x8e00ff, 0xff0089),
    Fire(0xcd0012, 0xff4500, 0xffdc38),
    Lavender(0x5146e5, 0xab63fc, 0xff90cf),
    Ice(0x0052f5, 0x26deff, 0xecffff),
    Forest(0x00875c, 0x43e300, 0xd7ff38),
    Candy(0xff83c1, 0xb69bff, 0x83efda, 0xffeca3),
    NorthernLights(0x10fe80, 0x11eedc, 0x2068ff, 0x9021ff),
    Synthwave(0x7000ff, 0xff00ac, 0xff8133),
    DeepSpace(0x06177e, 0x46029e, 0xfb3fa3),
    Tropical(0x00ddff, 0x32ff76, 0xffef38, 0xff7300),
    Magma(0xc30000, 0xff4a00, 0xffd600, 0xffffff),
    Midnight(0x021654, 0x502287, 0x00349c),
    Rainbow(0xff0000, 0xff8000, 0xffff00, 0x00ff00, 0x0080ff, 0x8000ff),
    WarmWhite(0xff9238, 0xffcf78, 0xfff1de);

    private final ColorGradient gradient;

    Palette(int... stops) {
        double[] positions = new double[stops.length];
        for (int i = 0; i < stops.length; i++) positions[i] = i / (double) Math.max(1, stops.length - 1);
        gradient = new ColorGradient(positions, stops);
    }

    @Override public String toString() {
        return name().replaceAll("([a-z])([A-Z])", "$1 $2");
    }

    public ColorGradient gradient() { return gradient; }

    public int color(double position, double brightness) {
        return gradient.color(position, brightness);
    }
}
