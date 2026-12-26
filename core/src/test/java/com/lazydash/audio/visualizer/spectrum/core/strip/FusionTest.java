package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class FusionTest {
    private final int mode = CoreConfig.barsColorMode;
    private final String previous = CoreConfig.fusionLayers;

    @AfterEach void restore() {
        CoreConfig.barsColorMode = mode;
        CoreConfig.fusionLayers = previous;
    }

    @Test void blendChannels() {
        int[] expected = {200,255,222,78,200};
        for (int i=0;i<5;i++) {
            assertEquals(expected[i], FusionRenderer.blend(100,200,100,i));
            assertEquals(100, FusionRenderer.blend(100,200,0,i));
            assertEquals((101+expected[i])/2, FusionRenderer.blend(100,200,50,i));
        }
    }

    @Test void settingsRoundTrip() {
        FusionSettings settings = new FusionSettings();
        settings.layers[0].palette = 1;
        settings.move(0,1);
        String saved = settings.save();
        assertEquals(1,FusionSettings.current().layers[1].palette);
        assertEquals(saved,FusionSettings.current().save());
        CoreConfig.fusionLayers = "broken";
        assertEquals(StripRenderer.AURORA,FusionSettings.current().layers[0].mode);
    }

    @Test void isolatedEffectsMatchStandalone() {
        var bars = List.of(new FrequencyBar(80,230));
        var settings = new FusionSettings();
        for (var layer : settings.layers) layer.enabled = false;
        CoreConfig.barsColorMode = StripRenderer.FUSION;
        settings.save();
        assertArrayEquals(new byte[852],new StripRenderer().render(bars,null,0).rgb());
        for (var layer : settings.layers) {
            layer.enabled = true;
            layer.intensity = 100;
            layer.blend = FusionSettings.MULTIPLY;
            settings.save();
            var single = new StripRenderer();
            var fusion = new StripRenderer();
            var beat = new BeatDetector.Beat(0,400,.9,1);
            for (int t=0;t<500;t+=33) {
                CoreConfig.barsColorMode = layer.mode;
                var expected = single.render(bars,beat,t);
                CoreConfig.barsColorMode = StripRenderer.FUSION;
                assertArrayEquals(expected.rgb(),fusion.render(bars,beat,t).rgb(),"mode "+layer.mode);
                assertEquals(StripRenderer.FUSION,CoreConfig.barsColorMode);
            }
            layer.enabled = false;
        }
    }

    @Test void pinnedPaletteOverridesShared() {
        int palette = CoreConfig.harmonicPalette;
        try {
            var bars = List.of(new FrequencyBar(80,230));
            var settings = new FusionSettings();
            for (var layer : settings.layers) {
                layer.enabled = layer.mode == StripRenderer.HARMONIC;
                layer.intensity = 100;
                layer.palette = 1;
            }
            settings.save();
            CoreConfig.harmonicPalette = 0;
            CoreConfig.barsColorMode = StripRenderer.FUSION;
            byte[] actual = new StripRenderer().render(bars,0).rgb();
            CoreConfig.barsColorMode = StripRenderer.HARMONIC;
            assertFalse(java.util.Arrays.equals(actual,new StripRenderer().render(bars,0).rgb()));
            CoreConfig.harmonicPalette = 1;
            assertArrayEquals(new StripRenderer().render(bars,0).rgb(),actual);
        } finally {
            CoreConfig.harmonicPalette = palette;
        }
    }

    @Test void migrateDuplicateAndReorder() {
        CoreConfig.fusionLayers="4,1,80,2,-1;2,1,50,2,1;7,1,90,2,-1;3,0,60,2,-1;5,0,60,2,-1;6,0,60,2,-1";
        var s=FusionSettings.current();
        assertEquals(80,s.layers[0].intensity);
        s.layers[0].options.set(LayerOptions.Key.GAIN,145);
        s.duplicate(0);
        s.layers[0].reset();
        s.move(1,2);
        for (int i=0;i<10;i++) s.add(StripRenderer.BEAT_WAVES);
        assertEquals(12,s.layers.length);
        s.save();
        s=FusionSettings.current();
        assertEquals(145,s.layers[3].options.get(LayerOptions.Key.GAIN));
        assertEquals(100,s.layers[0].options.get(LayerOptions.Key.GAIN));
        assertEquals(12,java.util.Arrays.stream(s.layers).map(l->l.id).distinct().count());
        s.remove(2);
        s.duplicate(0);
        assertEquals(12,java.util.Arrays.stream(s.layers).map(l->l.id).distinct().count());
    }

    @Test void soloIsTemporaryAndCopiesRenderIndependently() {
        var settings = new FusionSettings();
        for (var layer : settings.layers) layer.enabled=false;
        settings.duplicate(2);
        var a=settings.layers[2];
        var b=settings.layers[3];
        a.enabled=true;
        a.options.set(LayerOptions.Key.TYPE,WaveType.PULSE);
        b.options.set(LayerOptions.Key.TYPE,WaveType.PULSE);
        a.options.set(LayerOptions.Key.POWER,100);
        b.options.set(LayerOptions.Key.POWER,0);
        String saved=settings.save();
        CoreConfig.barsColorMode=StripRenderer.FUSION;
        var renderer=new StripRenderer();
        var bars=List.of(new FrequencyBar(80,230));
        var beat=new BeatDetector.Beat(0,400,.9,1);
        try {
            FusionSettings.solo=a.id;
            byte[] first=renderer.render(bars,beat,0).rgb();
            FusionSettings.solo=b.id;
            byte[] second=renderer.render(bars,beat,0).rgb();
            assertFalse(java.util.Arrays.equals(first,second));
            assertEquals(saved,CoreConfig.fusionLayers);
        } finally {
            FusionSettings.solo=-1;
        }
    }
}
