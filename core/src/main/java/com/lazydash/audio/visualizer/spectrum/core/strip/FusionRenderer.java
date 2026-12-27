package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import java.util.Objects;
import static com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings.*;

/** Each effect owns its animation history. Reordering layers never resets that history. */
final class FusionRenderer {
    private final StripRenderer[] renderers = new StripRenderer[StripRenderer.BEAT_WAVES+1];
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
        for (Layer layer : settings.layers) {
            int id = layer.mode;
            if (!layer.enabled) {
                renderers[id] = null;
                continue;
            }
            if (renderers[id] == null) renderers[id] = new StripRenderer();
            if (layer.palette != SHARED) fixed.fixed(book.get(layer.palette));
            StripFrame frame = renderers[id].renderLayer(bars,beat,now,id,layer.palette == SHARED ? shared : fixed);
            if (frame == null || layer.intensity == 0) continue;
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
        return new StripFrame(rgb,null,silent,shared.target(),shared.revision(),StripRenderer.FUSION,0,
                bpm,bpm==0 ? 0 : (int)Math.round(100*beat.confidence));
    }
}
