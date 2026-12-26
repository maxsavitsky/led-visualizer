package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;

/** Local settings shared by the Windows and Android dialogs. Times are in seconds. */
public final class RotationSettings {
    public boolean enabled;
    public boolean random = true;
    public int interval = 60;
    public int fade = 5;
    public final boolean[] selected;

    private RotationSettings(int count, boolean all) {
        selected = new boolean[count];
        java.util.Arrays.fill(selected, all);
    }

    public static RotationSettings current() {
        return decode(CoreConfig.paletteRotation, PaletteBook.current().size());
    }

    static RotationSettings decode(String value, int count) {
        if (value != null && !value.isEmpty()) {
            String[] fields = value.split(",", -1);
            if (fields.length == 5 && fields[4].matches("[01]*|\\*")) {
                try {
                    var settings = new RotationSettings(count, fields[4].equals("*"));
                    settings.enabled = fields[0].equals("1");
                    settings.random = fields[1].equals("1");
                    settings.interval = Integer.parseInt(fields[2]);
                    settings.fade = Integer.parseInt(fields[3]);
                    if (!fields[4].equals("*"))
                        for (int i = 0; i < Math.min(count, fields[4].length()); i++)
                            settings.selected[i] = fields[4].charAt(i) == '1';
                    if (settings.validTimes()) {
                        if (settings.count() < 2) settings.enabled = false;
                        return settings;
                    }
                } catch (NumberFormatException ignored) {
                    // Older or damaged settings use the defaults.
                }
            }
        }
        return new RotationSettings(count, true);
    }

    public boolean validTimes() { return interval >= 1 && interval <= 86400 && fade >= 0 && fade <= interval; }

    public int count() {
        int n = 0;
        for (boolean include : selected) if (include) n++;
        return n;
    }

    public void save() {
        if (!validTimes() || enabled && count() < 2) throw new IllegalArgumentException();
        StringBuilder mask = new StringBuilder();
        for (boolean include : selected) mask.append(include ? '1' : '0');
        CoreConfig.paletteRotation = (enabled ? "1," : "0,") + (random ? "1," : "0,")
                + interval + "," + fade + "," + (count() == selected.length ? "*" : mask.toString());
    }

    void remove(int index) {
        var next = new RotationSettings(selected.length - 1, false);
        System.arraycopy(selected, 0, next.selected, 0, index);
        System.arraycopy(selected, index+1, next.selected, index, next.selected.length-index);
        next.enabled = enabled && next.count() >= 2;
        next.random = random;
        next.interval = interval;
        next.fade = fade;
        next.save();
    }
}
