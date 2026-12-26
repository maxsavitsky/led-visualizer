package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import com.lazydash.audio.visualizer.spectrum.core.model.BarColor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StripRendererTest {
    private final int oldMode = CoreConfig.barsColorMode;
    private final int oldRadius = CoreConfig.harmonicRadius;
    private final int oldSilence = CoreConfig.harmonicSilence;
    private final int oldPalette = CoreConfig.harmonicPalette;
    private final StripRenderer renderer = new StripRenderer();

    @AfterEach
    void restore() {
        CoreConfig.barsColorMode = oldMode;
        CoreConfig.harmonicRadius = oldRadius;
        CoreConfig.harmonicSilence = oldSilence;
        CoreConfig.harmonicPalette = oldPalette;
    }

    private List<FrequencyBar> peak(int index) {
        CoreConfig.barsColorMode = StripRenderer.HARMONIC;
        List<FrequencyBar> bars = new ArrayList<>();
        for (int i = 0; i < 284; i++)
            bars.add(new FrequencyBar(i, index == i ? CoreConfig.maxBarHeight : 0));
        return bars;
    }

    @Test void openEdgesAndSmoothing() {
        var signal = peak(0);
        CoreConfig.harmonicRadius = 0;
        var sharp = renderer.render(signal, 0);
        assertEquals(852, sharp.rgb().length);
        assertEquals(0x00ff99, sharp.color(0));
        assertEquals(0, sharp.color(1));
        CoreConfig.harmonicRadius = 4;
        var smooth = renderer.render(signal, 10);
        assertNotEquals(0, smooth.color(4));
        assertEquals(0, smooth.color(5));
        assertEquals(0, smooth.color(283));
        assertEquals(0, sharp.color(4));
        var input = smooth.rgb();
        Arrays.fill(input, (byte) 0);
        assertNotEquals(0, smooth.color(4));
    }

    @Test void silenceAndMissingInput() {
        assertNull(renderer.render(List.of(), 0));
        var signal = peak(128);
        var live = renderer.render(signal, 1000);
        assertFalse(live.silent());
        assertArrayEquals(live.rgb(), renderer.render(signal, 1130).rgb());
        var fading = renderer.render(signal, 1380);
        assertTrue(fading.silent());
        assertNotEquals(0, fading.color(128));
        assertNotEquals(live.color(128), fading.color(128));
        assertArrayEquals(new byte[852], renderer.render(signal, 1700).rgb());
        assertArrayEquals(live.rgb(), renderer.render(peak(128), 1800).rgb());
        assertTrue(renderer.render(peak(-1), 1830).silent());
        assertArrayEquals(new byte[852], renderer.render(peak(-1), 2310).rgb());
        CoreConfig.harmonicSilence = StripRenderer.DIM;
        var dim = renderer.render(peak(-1), 2400);
        assertNotEquals(0, dim.color(0));
        assertEquals(dim.color(0), dim.color(283));
        CoreConfig.harmonicSilence = StripRenderer.ANIMATED;
        assertFalse(Arrays.equals(renderer.render(peak(-1), 2500).rgb(),
                renderer.render(peak(-1), 3500).rgb()));
    }

    @Test void legacyPacketsAndPreview() {
        var bar = new FrequencyBar(440, CoreConfig.maxBarHeight);
        bar.setColor(new BarColor(120,1,1,1));
        var frame = StripFrame.spectrum(List.of(bar,bar), 0, null);
        assertArrayEquals(new byte[]{0,5,0,0,-1,85,85}, frame.spectrumPacket());
        assertEquals(0x00ff00, frame.color(0));
        bar.setColor(new BarColor(240,1,1,1));
        var mood = StripFrame.spectrum(List.of(bar), 1, frame);
        assertArrayEquals(new byte[]{0,4,1,-86,-1,-1}, mood.spectrumPacket());
        assertEquals(0x0000ff, mood.color(0));
        assertEquals(0x00ff00, mood.color(1));
    }

    @Test void geometryMatchesEmulator() {
        var path = new StripLayout(133,83,true);
        double[][] points = {{0,.5,0},{132,132.5,0},{133,133,.5},{196,133,63.5},
                {197,132.5,64},{250,79.5,64},{251,79,64.5},{269,79,82.5},
                {270,78.5,83},{283,65.5,83}};
        for (var point : points) {
            assertEquals(point[1],path.x((int)point[0]));
            assertEquals(point[2],path.y((int)point[0]));
        }
        var line = new StripLayout(568, 20, false);
        assertEquals(1,line.x(0));
        assertEquals(567,line.x(283));
        assertEquals(10,line.y(283));
    }

    @Test void everyPaletteIsDistinct() {
        var input = peak(150);
        var colors = new java.util.HashSet<Integer>();
        for (var palette : Palette.values()) {
            CoreConfig.harmonicPalette = palette.ordinal();
            colors.add(renderer.render(input, 0).color(150));
        }
        assertEquals(Palette.values().length, colors.size());
    }
}
