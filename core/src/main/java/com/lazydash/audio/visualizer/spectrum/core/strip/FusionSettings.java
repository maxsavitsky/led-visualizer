package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;

/** Edit a private copy and publish one complete configuration to the render thread. */
public final class FusionSettings {
    public static final int NORMAL=0, ADD=1, SCREEN=2, MULTIPLY=3, LIGHTEN=4;
    public static final int SHARED = -1;

    public static final int LIMIT = 12;
    // Preview only. Neither Solo nor meter readings belong to a saved mix.
    public static volatile int solo = -1;
    static final java.util.concurrent.atomic.AtomicIntegerArray meters =
            new java.util.concurrent.atomic.AtomicIntegerArray(LIMIT);

    public static final class Layer {
        public final int id;
        public LayerOptions options;
        public void reset() { options = new LayerOptions(mode); }
        public void copyFromMode() { options = LayerOptions.capture(mode); }
        public int overload() { return meters.get(id); }

        public final int mode;
        public boolean enabled;
        public int intensity, blend, palette = SHARED;

        private Layer(int id, int mode, boolean enabled, int intensity, int blend) {
            this.id = id;
            this.mode = mode;
            copyFromMode();
            this.enabled = enabled;
            this.intensity = intensity;
            this.blend = blend;
        }
    }

    // First enabled layer is the base. The stored blend matters when the layer moves above it.
    public Layer[] layers = {
        new Layer(0,AURORA,true,85,SCREEN),
        new Layer(1,HARMONIC,true,55,SCREEN),
        new Layer(2,BEAT_WAVES,true,90,SCREEN),
        new Layer(3,FREQUENCY,false,60,SCREEN),
        new Layer(4,CINEMATIC,false,60,SCREEN),
        new Layer(5,FLUID,false,60,SCREEN)
    };

    public void add(int mode) {
        if (layers.length>=LIMIT || mode<HARMONIC || mode>BEAT_WAVES) return;
        int id = freeId();
        layers = java.util.Arrays.copyOf(layers,layers.length+1);
        layers[layers.length-1] = new Layer(id,mode,true,60,SCREEN);
    }

    private int freeId() {
        int used = 0;
        for (Layer layer : layers) used |= 1<<layer.id;
        return Integer.numberOfTrailingZeros(~used);
    }

    public void duplicate(int index) {
        if (layers.length>=LIMIT) return;
        int id = freeId();
        Layer original = layers[index];
        Layer copy = new Layer(id,original.mode,true,original.intensity,original.blend);
        copy.palette = original.palette;
        copy.options = original.options.copy();
        layers = java.util.Arrays.copyOf(layers,layers.length+1);
        System.arraycopy(layers,index+1,layers,index+2,layers.length-index-2);
        layers[index+1] = copy;
    }

    public void remove(int index) {
        if (layers.length<=1) return;
        if (solo==layers[index].id) solo=-1;
        System.arraycopy(layers,index+1,layers,index,layers.length-index-1);
        layers = java.util.Arrays.copyOf(layers,layers.length-1);
    }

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
        boolean legacy = !value.startsWith("v2:");
        String[] rows = (legacy ? value : value.substring(3)).split(";",-1);
        if (legacy && rows.length!=6 || rows.length>LIMIT) return result;
        result.layers = new Layer[rows.length];
        int seen = 0;
        try {
            for (int i=0;i<rows.length;i++) {
                String[] fields = rows[i].split(",");
                if (legacy ? fields.length!=5 : fields.length<6) return new FusionSettings();
                int mode = Integer.parseInt(fields[0]);
                int id = legacy ? i : Integer.parseInt(fields[5]);
                int bit = 1 << (legacy ? mode : id);
                if (id<0 || id>=LIMIT || mode<HARMONIC || mode>BEAT_WAVES || (seen & bit)!=0)
                    return new FusionSettings();
                seen |= bit;
                int intensity = Integer.parseInt(fields[2]);
                int blend = Integer.parseInt(fields[3]);
                if (intensity<0 || intensity>100 || blend<NORMAL || blend>LIGHTEN ||
                        !(fields[1].equals("0") || fields[1].equals("1"))) return new FusionSettings();
                Layer layer = new Layer(id,mode,fields[1].equals("1"),intensity,blend);
                int palette = Integer.parseInt(fields[4]);
                layer.palette = palette>=0 && palette<paletteCount ? palette : SHARED;
                if (!legacy) layer.options.read(fields,6);
                result.layers[i] = layer;
            }
        } catch (IllegalArgumentException ignored) {
            return new FusionSettings();
        }
        return result;
    }

    public String save() {
        StringBuilder text = new StringBuilder();
        for (Layer layer : layers) {
            if (text.length()>0) text.append(';');
            text.append(layer.mode).append(',').append(layer.enabled ? 1 : 0).append(',')
                    .append(layer.intensity).append(',').append(layer.blend).append(',').append(layer.palette).append(',').append(layer.id);
            layer.options.appendTo(text);
        }
        String encoded = "v2:" + text;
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
