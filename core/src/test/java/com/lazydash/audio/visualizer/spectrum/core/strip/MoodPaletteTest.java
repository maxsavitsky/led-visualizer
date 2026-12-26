package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MoodPaletteTest {
    private final int oldMode = CoreConfig.barsColorMode, scheme = CoreConfig.moodScheme;
    private final int fallback = CoreConfig.moodFallback;
    private final String rotation = CoreConfig.paletteRotation;

    @AfterEach void clean() {
        MoodPalette.clear();
        CoreConfig.moodScheme = scheme;
        CoreConfig.moodFallback = fallback;
        CoreConfig.barsColorMode = oldMode;
        CoreConfig.paletteRotation = rotation;
    }

    @Test void harmonyUsesHsvAndRetainsTheOriginalColor() {
        MoodPalette.publish(0xff0000, 0);
        var mono = MoodPalette.detected(MoodPalette.MONO, 0);
        assertEquals(0xff0000, mono.rgb(1));
        assertEquals(0x520000, mono.rgb(0));
        assertEquals(0xff7f7f, mono.rgb(2));
        var analog = MoodPalette.detected(MoodPalette.ANALOGOUS, 0);
        assertEquals(0xff0080, analog.rgb(0));
        assertEquals(0xff8000, analog.rgb(2));
        assertEquals(0x00ffff, MoodPalette.detected(MoodPalette.COMPLEMENTARY, 0).rgb(1));
        var triad = MoodPalette.detected(MoodPalette.TRIAD, 0);
        assertEquals(0x00ff00, triad.rgb(1));
        assertEquals(0x0000ff, triad.rgb(2));
        MoodPalette.publish(0x797979, 1);
        assertEquals(0x797979, MoodPalette.detected(MoodPalette.TRIAD, 1).rgb(2));
        assertNull(MoodPalette.detected(MoodPalette.OFF, 1));
    }

    @Test void timeoutRestoresFallbackAndRapidColorsDoNotJump() {
        var mood = new MoodPalette();
        var backup = new ColorGradient(new double[]{0}, new int[]{0x0000ff});
        mood.update(4, backup, 0);
        assertEquals(0xff, mood.color(0, 1));
        MoodPalette.publish(0xff0000, 100);
        mood.update(4, backup, 100);
        mood.update(4, backup, 1100);
        assertEquals(0x800080, mood.color(0, 1));
        MoodPalette.publish(0x00ff00, 1100);
        mood.update(4, backup, 1100);
        assertEquals(0x800080, mood.color(0, 1));
        mood.update(4, backup, 3100);
        assertEquals(0x00ff00, mood.color(0, 1));
        mood.update(4, backup, 16100);
        mood.update(4, backup, 17100);
        assertEquals(0x008080, mood.color(0, 1));
        mood.update(4, backup, 18100);
        assertEquals(0xff, mood.color(0, 1));
    }

    @Test void fallbackOverridesRotationOnlyForRgbModes() {
        CoreConfig.moodFallback = Palette.Sunset.ordinal();
        CoreConfig.moodScheme = MoodPalette.TRIAD;
        CoreConfig.paletteRotation = "1,0,2,1,*";
        var renderer = new StripRenderer();
        for (int mode : new int[]{StripRenderer.FREQUENCY, StripRenderer.HARMONIC}) {
            CoreConfig.barsColorMode = mode;
            var frame = renderer.render(List.of(new FrequencyBar(440, CoreConfig.maxBarHeight)), mode*5000L);
            assertEquals(Palette.Sunset.color(1,1), frame.color(283));
            assertEquals(-1, frame.paletteIndex());
        }
        MoodPalette.publish(0xff0000, 16000);
        for (int mode : new int[]{0, 1}) {
            CoreConfig.barsColorMode = mode;
            var packet = renderer.render(List.of(new FrequencyBar(440, 10)), 16000).spectrumPacket();
            assertEquals(mode, packet[2]);
        }
    }
}
