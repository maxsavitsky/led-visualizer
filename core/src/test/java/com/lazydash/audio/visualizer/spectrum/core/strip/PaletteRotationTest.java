package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PaletteRotationTest {
    private final String oldSettings = CoreConfig.paletteRotation, oldBook = CoreConfig.customPalettes;
    private final int oldBase = CoreConfig.harmonicPalette, oldMode = CoreConfig.barsColorMode;
    private final PaletteRotation rotation = new PaletteRotation();
    private RotationSettings settings;

    @BeforeEach void setup() {
        CoreConfig.customPalettes = "Red|0,ff0000\nBlue|0,ff\nGreen|0,ff00\n";
        CoreConfig.harmonicPalette = PaletteBook.BUILT_INS;
        CoreConfig.paletteRotation = "";
        settings = RotationSettings.current();
    }

    @AfterEach void cleanup() {
        PaletteBook.preview(null);
        CoreConfig.customPalettes = oldBook;
        CoreConfig.paletteRotation = oldSettings;
        CoreConfig.harmonicPalette = oldBase;
        CoreConfig.barsColorMode = oldMode;
    }

    private void configure(boolean random) {
        settings.enabled = true;
        settings.random = random;
        settings.interval = 10;
        settings.fade = 2;
        Arrays.fill(settings.selected, 0, PaletteBook.BUILT_INS, false);
        settings.save();
    }

    private int sample(long now) {
        rotation.update(now);
        return rotation.color(.5, 1);
    }

    @Test void pickerTracksDestinationAndManualSelectionRestartsTimer() {
        configure(false);
        int red = PaletteBook.BUILT_INS;
        CoreConfig.barsColorMode = StripRenderer.FREQUENCY;
        var renderer = new StripRenderer();
        var bars = List.of(new FrequencyBar(440, CoreConfig.maxBarHeight));
        assertEquals(red, renderer.render(bars, 0).paletteIndex());
        var fading = renderer.render(new java.util.ArrayList<>(bars), 10000);
        assertEquals(red + 1, fading.paletteIndex());
        assertEquals(0xff0000, fading.color(0));
        assertEquals(red, CoreConfig.harmonicPalette);
        PaletteBook.select(red);
        assertEquals(-1, fading.paletteIndex());
        assertEquals(red, renderer.render(bars, 11000).paletteIndex());
        assertEquals(red, renderer.render(bars, 20999).paletteIndex());
        assertEquals(red + 1, renderer.render(bars, 21000).paletteIndex());
        PaletteBook.select(0);
        assertEquals(0, renderer.render(bars, 22000).paletteIndex());
        assertEquals(0, renderer.render(bars, 31999).paletteIndex());
        assertEquals(red, renderer.render(bars, 32000).paletteIndex());
        assertFalse(RotationSettings.current().selected[0]);
    }

    @Test void defaultsAndValidation() {
        assertFalse(settings.enabled);
        assertTrue(settings.random);
        assertEquals(60, settings.interval);
        assertEquals(5, settings.fade);
        assertEquals(0xff0000, sample(0));
        assertEquals(0xff0000, sample(90000));
        settings.fade = 61;
        assertThrows(IllegalArgumentException.class, settings::save);
        settings.fade = 0;
        settings.enabled = true;
        Arrays.fill(settings.selected, false);
        assertThrows(IllegalArgumentException.class, settings::save);
        assertFalse(RotationSettings.decode("1,1,0,0,*", 17).enabled);
    }

    @Test void sequenceAndFadeUseElapsedTime() {
        configure(false);
        assertEquals(0xff0000, sample(500));
        assertEquals(0xff0000, sample(10500));
        assertEquals(0x800080, sample(11500));
        assertEquals(0xff, sample(12500));
        assertEquals(0xff00, sample(22500));
        assertEquals(0xff0000, sample(32500));
    }

    @Test void shuffleNeverRepeatsOrEscapesSelection() {
        configure(true);
        settings.fade = 0;
        settings.save();
        int last = sample(0);
        for (int i = 1; i <= 500; i++) {
            int next = sample(i * 10000L);
            assertNotEquals(last, next);
            assertTrue(next == 0xff || next == 0xff00 || next == 0xff0000);
            last = next;
        }
    }

    @Test void editingOverridesRotationAndDeleteShiftsSelection() {
        configure(false);
        sample(0);
        PaletteBook.preview(Palette.Arctic.gradient());
        assertEquals(Palette.Arctic.color(.5, 1), sample(13000));
        PaletteBook.preview(null);
        assertEquals(0xff0000, sample(15000));
        settings.selected[PaletteBook.BUILT_INS] = false;
        settings.save();
        PaletteBook.current().delete(PaletteBook.BUILT_INS);
        assertEquals(2, RotationSettings.current().count());
        assertEquals(0xff, sample(18000));
        PaletteBook.current().delete(PaletteBook.BUILT_INS);
        assertFalse(RotationSettings.current().enabled);
    }

    @Test void bothModesBlendCurrentAudioAndLegacyPacketsStayUnchanged() {
        configure(false);
        for (int mode : new int[]{StripRenderer.FREQUENCY, StripRenderer.HARMONIC}) {
            CoreConfig.barsColorMode = mode;
            var renderer = new StripRenderer();
            renderer.render(List.of(new FrequencyBar(440, CoreConfig.maxBarHeight)), 0);
            var frame = renderer.render(List.of(new FrequencyBar(440, CoreConfig.maxBarHeight*.25)), 11000);
            assertEquals(0x400040, frame.color(100));
            CoreConfig.barsColorMode = 0;
            assertFalse(renderer.render(List.of(new FrequencyBar(440, 0)), 12000).isRgb());
        }
    }
}
