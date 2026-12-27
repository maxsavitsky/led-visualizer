package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import java.util.Objects;
import static com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings.*;

/** Each effect owns its animation history. Reordering layers never resets that history. */
final class FusionRenderer {
    private final StripRenderer[] renderers = new StripRenderer[LIMIT];
    private final int[] modes = new int[LIMIT];
    private final PaletteRotation fixed = new PaletteRotation();
    private final StripFrame[] frames = new StripFrame[LIMIT];
    private final double[][] masks = new double[LIMIT][CoreConfig.MAX_LED_COUNT];
    private final double[] prefix = new double[CoreConfig.MAX_LED_COUNT+1];
    private FusionSettings settings;
    private String previous;
    private PaletteBook book;

    static int blend(int base, int top, int amount, int mode) {
        int result = switch (mode) {
            case ADD -> Math.min(255,base+top);
            case SCREEN -> 255-((255-base)*(255-top)+127)/255;
            case MULTIPLY -> (base*top+127)/255;
            case LIGHTEN -> Math.max(base,top);
            default -> top;
        };
        return (base*(100-amount)+result*amount+50)/100;
    }

    // A value of 1 passes the underlying light unchanged. Never mix in the mask hue.
    static void mask(Layer layer, StripFrame frame, int n, double[] prefix, double[] out) {
        for (int i=0;i<n;i++) prefix[i+1]=prefix[i]+frame.brightness(i);
        for (int i=0;i<n;i++) {
            int left=Math.max(0,i-layer.smoothing), right=Math.min(n,i+layer.smoothing+1);
            double value=(prefix[right]-prefix[left])/(right-left);
            value=Math.max(0,Math.min(1,.5+(value-.5)*layer.contrast/100.0));
            if (layer.blend==INVERSE_MASK) value=1-value;
            out[i]=1-(1-value)*(100-layer.minimum)*layer.intensity/10000.0;
        }
    }

    StripFrame render(List<FrequencyBar> bars, BeatDetector.Beat beat, long now, PaletteRotation shared) {
        String encoded = CoreConfig.fusionLayers;
        PaletteBook current = PaletteBook.current();
        if (book != current || !Objects.equals(encoded,previous)) {
            settings = FusionSettings.decode(encoded,current.size());
            previous = encoded;
            book = current;
        }
        return compose(bars,beat,now,shared,null,1);
    }

    StripFrame automated(List<FrequencyBar> bars,BeatDetector.Beat beat,long now,PresetFile.Scene scene,double energy) {
        settings=scene.mix();
        return compose(bars,beat,now,null,scene,energy);
    }

    private StripFrame compose(List<FrequencyBar> bars,BeatDetector.Beat beat,long now,PaletteRotation shared,
                               PresetFile.Scene scene,double energy) {
        byte[] rgb = new byte[CoreConfig.MAX_LED_COUNT*3];
        boolean first = true, silent = true;
        int bpm = beat == null ? 0 : beat.bpm(now);
        int soloId = scene==null ? solo : -1;
        int n=Math.max(0,Math.min(CoreConfig.ledCount,CoreConfig.MAX_LED_COUNT));
        int present = 0, targeted = 0;
        java.util.Arrays.fill(frames,null);
        // Resolve sources first so a target can move past its mask without changing the link.
        for (Layer layer : settings.layers) {
            present |= 1<<layer.id;
            int slot = layer.id;
            int id = layer.mode;
            if (!layer.enabled && soloId!=slot) {
                if (scene==null) meters.set(slot,0);
                renderers[slot] = null;
                continue;
            }
            if (renderers[slot] == null || modes[slot]!=id) {
                renderers[slot] = new StripRenderer();
                modes[slot] = id;
            }
            PaletteRotation palette=shared;
            if (scene!=null || layer.palette!=SHARED) {
                fixed.fixed(scene==null ? book.get(layer.palette) : scene.colors()[Math.max(0,layer.palette)]);
                palette=fixed;
            }
            StripFrame frame = renderers[slot].renderLayer(bars,beat,now,id,palette,layer.options,
                    scene==null ? CoreConfig.harmonicSilence : scene.silence());
            if (scene==null) meters.set(slot,frame == null ? 0 : frame.overLimitTenths(id));
            frames[slot]=frame;
            if (frame==null || !layer.isMask()) continue;
            mask(layer,frame,n,prefix,masks[slot]);
            if (slot==soloId) {
                for (int i=0;i<n;i++) {
                    byte gray=(byte)Math.round(255*masks[slot][i]);
                    rgb[3*i]=rgb[3*i+1]=rgb[3*i+2]=gray;
                }
                silent=frame.silent();
            } else if (layer.target!=STACK) {
                // Multiple masks on one layer multiply their transmission.
                double[] alpha=masks[layer.target];
                if ((targeted & (1<<layer.target))==0) java.util.Arrays.fill(alpha,1);
                targeted |= 1<<layer.target;
                for (int i=0;i<n;i++) alpha[i]*=masks[slot][i];
            }
        }
        for (Layer layer : settings.layers) {
            StripFrame frame=frames[layer.id];
            if (frame==null || layer.intensity==0 || soloId>=0 && soloId!=layer.id) continue;
            if (layer.isMask()) {
                if (soloId>=0 || first || layer.target!=STACK) continue;
                for (int j=0;j<n*3;j++)
                    rgb[j]=(byte)Math.round((rgb[j]&255)*masks[layer.id][j/3]);
                continue;
            }
            silent &= frame.silent();
            int blend = first ? NORMAL : layer.blend;
            first = false;
            int intensity=layer.intensity;
            if (scene!=null) {
                double response=layer.mode==StripRenderer.BEAT_WAVES ? 1 :
                        StripRenderer.ambient(layer.mode) ? .35 : .65;
                intensity=(int)Math.round(intensity*(1-response*(1-energy)));
            }
            boolean masked=(targeted & (1<<layer.id))!=0;
            for (int i=0;i<n;i++) {
                int pixel = frame.color(i);
                for (int c=0;c<3;c++) {
                    int j = i*3+c;
                    int base=rgb[j]&255;
                    int mixed=blend(base,(pixel>>(16-8*c))&255,intensity,blend);
                    rgb[j]=(byte)(masked ? Math.round(base+(mixed-base)*masks[layer.id][i]) : mixed);
                }
            }
        }
        for (int i=0;i<LIMIT;i++) if ((present & (1<<i))==0) renderers[i]=null;
        if (scene!=null) return new StripFrame(rgb,null,silent,-1,0,StripRenderer.AUTO,0,
                bpm,bpm==0 ? 0 : (int)Math.round(100*beat.confidence));
        return new StripFrame(rgb,null,silent,shared.target(),shared.revision(),StripRenderer.FUSION,0,
                bpm,bpm==0 ? 0 : (int)Math.round(100*beat.confidence));
    }
}
