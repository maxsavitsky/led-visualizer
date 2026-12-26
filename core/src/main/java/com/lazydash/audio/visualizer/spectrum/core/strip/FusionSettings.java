package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;

/** Edit a private copy and publish one complete configuration to the render thread. */
public final class FusionSettings {
    public static final int NORMAL=0, ADD=1, SCREEN=2, MULTIPLY=3, LIGHTEN=4;
    public static final int SHARED = -1;

    public static final class Layer {
        public final int mode;
        public boolean enabled;
        public int intensity, blend, palette = SHARED;

        private Layer(int mode, boolean enabled, int intensity, int blend) {
            this.mode = mode;
            this.enabled = enabled;
            this.intensity = intensity;
            this.blend = blend;
        }
    }

    // First enabled layer is the base. The stored blend matters when the layer moves above it.
    public final Layer[] layers = {
        new Layer(AURORA,true,85,SCREEN),
        new Layer(HARMONIC,true,55,SCREEN),
        new Layer(BEAT_WAVES,true,90,SCREEN),
        new Layer(FREQUENCY,false,60,SCREEN),
        new Layer(CINEMATIC,false,60,SCREEN),
        new Layer(FLUID,false,60,SCREEN)
    };

    public void move(int index, int delta) {
        int to = index+delta;
        if (to<0 || to>=layers.length) return;
        Layer other = layers[to];
        layers[to] = layers[index];
        layers[index] = other;
    }

    public static FusionSettings current() {
        return decode(CoreConfig.fusionLayers,PaletteBook.current().size());
    }

    static FusionSettings decode(String value, int paletteCount) {
        FusionSettings result = new FusionSettings();
        if (value == null || value.isEmpty()) return result;
        String[] rows = value.split(";");
        if (rows.length != result.layers.length) return result;
        int seen = 0;
        try {
            for (int i=0;i<rows.length;i++) {
                String[] fields = rows[i].split(",");
                if (fields.length!=5) return new FusionSettings();
                int mode = Integer.parseInt(fields[0]);
                if (mode<HARMONIC || mode>BEAT_WAVES || (seen & (1<<mode))!=0)
                    return new FusionSettings();
                seen |= 1<<mode;
                int intensity = Integer.parseInt(fields[2]);
                int blend = Integer.parseInt(fields[3]);
                if (intensity<0 || intensity>100 || blend<NORMAL || blend>LIGHTEN ||
                        !(fields[1].equals("0") || fields[1].equals("1"))) return new FusionSettings();
                Layer layer = new Layer(mode,fields[1].equals("1"),intensity,blend);
                int palette = Integer.parseInt(fields[4]);
                layer.palette = palette>=0 && palette<paletteCount ? palette : SHARED;
                result.layers[i] = layer;
            }
        } catch (NumberFormatException ignored) {
            return new FusionSettings();
        }
        return result;
    }

    public String save() {
        StringBuilder text = new StringBuilder();
        for (Layer layer : layers) {
            if (text.length()>0) text.append(';');
            text.append(layer.mode).append(',').append(layer.enabled ? 1 : 0).append(',')
                    .append(layer.intensity).append(',').append(layer.blend).append(',').append(layer.palette);
        }
        String encoded = text.toString();
        CoreConfig.fusionLayers = encoded;
        return encoded;
    }

    static void removePalette(int index) {
        FusionSettings settings = current();
        for (Layer layer : settings.layers) {
            if (layer.palette == index) layer.palette = SHARED;
            else if (layer.palette > index) layer.palette--;
        }
        settings.save();
    }
}
