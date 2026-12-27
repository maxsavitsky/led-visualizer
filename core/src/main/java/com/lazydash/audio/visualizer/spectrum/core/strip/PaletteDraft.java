package com.lazydash.audio.visualizer.spectrum.core.strip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A single editor session. No persistent settings change until save. */
public final class PaletteDraft {
    private final List<Double> points = new ArrayList<>();
    private final List<Integer> colors = new ArrayList<>();
    private int selected;

    public PaletteDraft(ColorGradient gradient) {
        for (int i = 0; i < gradient.size(); i++) {
            points.add(gradient.position(i));
            colors.add(gradient.rgb(i));
        }
    }

    public int size() { return points.size(); }
    public int selected() { return selected; }
    public double position(int i) { return points.get(i); }
    public int rgb(int i) { return colors.get(i); }
    public void color(int rgb) { colors.set(selected, rgb & 0xffffff); }

    public ColorGradient snapshot() {
        double[] x = new double[size()];
        int[] rgb = new int[size()];
        for (int i = 0; i < size(); i++) {
            x[i] = position(i);
            rgb[i] = rgb(i);
        }
        return new ColorGradient(x, rgb);
    }

    public void select(double x) {
        for (int i = 0; i < size(); i++)
            if (Math.abs(position(i)-x) < Math.abs(position(selected)-x)) selected = i;
    }

    public void move(double x) {
        double left = selected == 0 ? 0 : position(selected-1) + .001;
        double right = selected == size()-1 ? 1 : position(selected+1) - .001;
        if (left <= right) points.set(selected, Math.max(left, Math.min(right, x)));
    }

    /** Insert a sampled stop in the widest gap, including empty ends. */
    public void add() {
        if (size() >= 16) return;
        double gap = -1, x = 0;
        int target = 0;
        for (int i = 0; i <= size(); i++) {
            double left = i == 0 ? 0 : position(i-1);
            double right = i == size() ? 1 : position(i);
            if (right-left > gap) {
                gap = right-left;
                target = i;
                x = i == 0 ? 0 : i == size() ? 1 : (left+right)/2;
            }
        }
        int rgb = snapshot().color(x, 1);
        points.add(target, x);
        colors.add(target, rgb);
        selected = target;
    }

    public void remove() {
        if (size() == 1) return;
        points.remove(selected);
        colors.remove(selected);
        selected = Math.min(selected, size()-1);
    }

    public void distribute() {
        for (int i = 0; i < size(); i++) points.set(i, i / (double) Math.max(1, size()-1));
    }

    public void reverse() {
        Collections.reverse(colors);
        Collections.reverse(points);
        for (int i = 0; i < size(); i++) points.set(i, 1-position(i));
        selected = size()-1-selected;
    }
}
