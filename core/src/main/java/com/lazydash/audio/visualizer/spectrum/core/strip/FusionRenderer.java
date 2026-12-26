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

    StripFrame render(List<FrequencyBar> bars, BeatDetector.Beat beat, long now, PaletteRotation shared) {
        String encoded = CoreConfig.fusionLayers;
        PaletteBook current = PaletteBook.current();
        if (book != current || !Objects.equals(encoded,previous)) {
            settings = FusionSettings.decode(encoded,current.size());
            previous = encoded;
            book = current;
        }
        byte[] rgb = new byte[CoreConfig.MAX_LED_COUNT*3];
        boolean first = true, silent = true;
        int bpm = beat == null ? 0 : beat.bpm(now);
        int soloId = solo;
        int present = 0;
        for (Layer layer : settings.layers) {
            present |= 1<<layer.id;
            int slot = layer.id;
            int id = layer.mode;
            if (!layer.enabled && soloId!=slot) {
                meters.set(slot,0);
                renderers[slot] = null;
                continue;
            }
            if (renderers[slot] == null || modes[slot]!=id) {
                renderers[slot] = new StripRenderer();
                modes[slot] = id;
            }
            if (layer.palette != SHARED) fixed.fixed(book.get(layer.palette));
            StripFrame frame = renderers[slot].renderLayer(bars,beat,now,id,layer.palette == SHARED ? shared : fixed,layer.options);
            meters.set(slot,frame == null ? 0 : frame.overLimitTenths(id));
            if (frame == null || layer.intensity == 0 || soloId>=0 && soloId!=slot) continue;
            silent &= frame.silent();
            int blend = first ? NORMAL : layer.blend;
            first = false;
            for (int i=0;i<CoreConfig.MAX_LED_COUNT;i++) {
                int pixel = frame.color(i);
                for (int c=0;c<3;c++) {
                    int j = i*3+c;
                    rgb[j] = (byte)blend(rgb[j]&255,(pixel>>(16-8*c))&255,layer.intensity,blend);
                }
            }
        }
        for (int i=0;i<LIMIT;i++) if ((present & (1<<i))==0) renderers[i]=null;
        return new StripFrame(rgb,null,silent,shared.target(),shared.revision(),StripRenderer.FUSION,0,
                bpm,bpm==0 ? 0 : (int)Math.round(100*beat.confidence));
    }
}
