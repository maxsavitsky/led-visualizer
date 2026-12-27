package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.ArrayList;
import java.util.List;

/** Local settings. The UI publishes immutable gradients to the frame thread. */
public final class PaletteBook {
    public static final int BUILT_INS = Palette.values().length;
    private static volatile ColorGradient preview;
    private static volatile long manualRevision;

    /** Only explicit picker actions restart the clock, even when reselecting the saved base. */
    public static void select(int index) {
        CoreConfig.harmonicPalette = index;
        manualRevision++;
    }

    static long manualRevision() { return manualRevision; }
    private static volatile PaletteBook cached = new PaletteBook("");
    private final String settings;
    private final List<String> names = new ArrayList<>();
    private final List<ColorGradient> gradients = new ArrayList<>();

    private PaletteBook(String settings) {
        this.settings = settings;
        for (Palette p : Palette.values()) {
            names.add(p.toString());
            gradients.add(p.gradient());
        }
        for (String line : settings.split("\n")) {
            if (line.isEmpty()) continue;
            try {
                String[] parts = line.split("\\|");
                if (parts.length < 2 || parts.length > 17 || !available(parts[0], -1)) continue;
                double[] x = new double[parts.length - 1];
                int[] rgb = new int[x.length];
                for (int i = 0; i < x.length; i++) {
                    String[] stop = parts[i + 1].split(",");
                    if (stop.length != 2) throw new IllegalArgumentException();
                    x[i] = Double.parseDouble(stop[0]);
                    rgb[i] = Integer.parseInt(stop[1], 16);
                    if (rgb[i] < 0 || rgb[i] > 0xffffff) throw new IllegalArgumentException();
                }
                gradients.add(new ColorGradient(x, rgb));
                names.add(parts[0]);
            } catch (IllegalArgumentException ignored) {
                // Keep other valid palettes if a settings line was damaged.
            }
        }
    }

    public static PaletteBook current() {
        String settings = CoreConfig.customPalettes;
        if (settings == null) settings = "";
        PaletteBook book = cached;
        if (!book.settings.equals(settings)) cached = book = new PaletteBook(settings);
        return book;
    }

    public static ColorGradient active() {
        ColorGradient draft = preview;
        return draft != null ? draft : current().get(CoreConfig.harmonicPalette);
    }

    public static void preview(ColorGradient gradient) { preview = gradient; }
    static ColorGradient draft() { return preview; }
    public int size() { return names.size(); }
    public String[] names() { return names.toArray(new String[0]); }
    public ColorGradient get(int index) {
        return gradients.get(index >= 0 && index < gradients.size() ? index : 0);
    }

    static boolean validName(String name) {
        return name != null && name.length() <= 64 && !name.trim().isEmpty()
                && !name.matches("(?s).*[|\\p{Cntrl}].*") && java.nio.charset.StandardCharsets.UTF_8.newEncoder().canEncode(name);
    }

    public boolean available(String name, int editing) {
        if (!validName(name)) return false;
        for (int i = 0; i < names.size(); i++)
            if (i != editing && names.get(i).equalsIgnoreCase(name.trim())) return false;
        return true;
    }

    public String unique(String base) {
        if (!validName(base)) throw new IllegalArgumentException();
        base = base.trim();
        if (available(base, -1)) return base;
        for (int i = 2; ; i++) {
            String suffix = " " + i;
            int end = Math.min(64 - suffix.length(), base.length());
            if (Character.isHighSurrogate(base.charAt(end - 1))) end--;
            String candidate = base.substring(0, end).trim() + suffix;
            if (available(candidate, -1)) return candidate;
        }
    }

    public int save(int index, String name, ColorGradient gradient) {
        if (index != -1 && (index < BUILT_INS || index >= names.size())) throw new IllegalArgumentException();
        if (gradient == null || !available(name, index)) throw new IllegalArgumentException();
        return publish(index, name.trim(), gradient);
    }

    public int delete(int index) {
        if (index < BUILT_INS || index >= names.size()) throw new IllegalArgumentException();
        RotationSettings.current().remove(index);
        FusionSettings.removePalette(index);
        if (CoreConfig.moodFallback == index) CoreConfig.moodFallback = 0;
        else if (CoreConfig.moodFallback > index) CoreConfig.moodFallback--;
        return publish(index, null, null);
    }

    private int publish(int index, String name, ColorGradient replacement) {
        if (index == -1) index = names.size();
        StringBuilder out = new StringBuilder();
        for (int i = BUILT_INS; i < names.size() || i == index; i++) {
            ColorGradient gradient = i == index ? replacement : gradients.get(i);
            if (gradient == null) continue;
            out.append(i == index ? name : names.get(i));
            for (int j = 0; j < gradient.size(); j++)
                out.append('|').append(gradient.position(j)).append(',').append(Integer.toHexString(gradient.rgb(j)));
            out.append('\n');
        }
        CoreConfig.customPalettes = out.toString();
        if (replacement == null) {
            if (!MoodPalette.enabled(CoreConfig.moodScheme) || CoreConfig.harmonicPalette == index)
                CoreConfig.harmonicPalette = 0;
            else if (CoreConfig.harmonicPalette > index) CoreConfig.harmonicPalette--;
        } else if (MoodPalette.enabled(CoreConfig.moodScheme)) CoreConfig.moodFallback = index;
        else select(index);
        return MoodPalette.enabled(CoreConfig.moodScheme) ? CoreConfig.moodFallback : CoreConfig.harmonicPalette;
    }
}
