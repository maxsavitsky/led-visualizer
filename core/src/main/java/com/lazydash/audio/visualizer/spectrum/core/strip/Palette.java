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
    Candy(0xff83c1, 0xb69bff, 0x83efda, 0xffeca3);

    private final int[] stops;

    Palette(int... stops) { this.stops = stops; }

    public int color(double position, double brightness) {
        double p = Math.max(0, Math.min(1, position)) * (stops.length - 1);
        int i = Math.min((int) p, stops.length - 2);
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (stops[i] >> shift) & 255;
            int b = (stops[i + 1] >> shift) & 255;
            rgb |= (int) Math.round((a + (b - a) * (p - i)) * brightness) << shift;
        }
        return rgb;
    }
}
