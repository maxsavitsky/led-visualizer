package com.lazydash.audio.visualizer.spectrum.core.strip;

/** Immutable sRGB stops in increasing order. Outside the stops, hold the nearest color. */
public final class ColorGradient {
    private final double[] positions;
    private final int[] stops;

    public ColorGradient(double[] positions, int[] stops) {
        if (positions.length != stops.length || stops.length < 1 || stops.length > 16)
            throw new IllegalArgumentException("Expected 1 to 16 matching colors and positions");
        this.positions = positions.clone();
        this.stops = stops.clone();
        double last = -1;
        for (double x : this.positions) {
            if (!(x >= 0 && x <= 1 && x > last)) throw new IllegalArgumentException("Invalid stop position");
            last = x;
        }
    }

    public int size() { return stops.length; }
    public int rgb(int i) { return stops[i]; }
    public double position(int i) { return positions[i]; }

    public int color(double position, double brightness) {
        int i = 0;
        while (i + 1 < stops.length && positions[i + 1] <= position) i++;
        int next = Math.min(i + 1, stops.length - 1);
        double t = next == i ? 0 : Math.max(0, (position - positions[i]) / (positions[next] - positions[i]));
        brightness = Math.max(0, Math.min(1, brightness));
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (stops[i] >> shift) & 255;
            int b = (stops[next] >> shift) & 255;
            rgb |= (int) Math.round((a + (b - a) * t) * brightness) << shift;
        }
        return rgb;
    }
}
