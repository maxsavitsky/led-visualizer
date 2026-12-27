package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import static org.junit.jupiter.api.Assertions.*;

class AmbientFieldTest {
    private final int oldMode = CoreConfig.barsColorMode, oldIdle = CoreConfig.harmonicSilence;
    private static IntStream modes() { return IntStream.of(StripRenderer.AURORA, StripRenderer.CINEMATIC, StripRenderer.FLUID); }

    @AfterEach void restore() {
        CoreConfig.barsColorMode = oldMode;
        CoreConfig.harmonicSilence = oldIdle;
    }

    private static List<FrequencyBar> tone(double hz) {
        return List.of(new FrequencyBar(hz, CoreConfig.maxBarHeight*.7));
    }

    private static int sum(byte[] frame) {
        int total = 0;
        for (byte b : frame) total += b & 255;
        return total;
    }

    @ParameterizedTest @MethodSource("modes")
    void bandsProduceDistinctMovingPatterns(int mode) {
        CoreConfig.barsColorMode = mode;
        byte[][] frames = new byte[3][];
        int i = 0;
        for (int hz : new int[]{80, 800, 6000}) {
            var renderer = new StripRenderer();
            byte[] previous = null;
            for (int k = 0; k < 90; k++) {
                byte[] frame = renderer.render(tone(hz), k*1000L/30).rgb();
                assertEquals(852, frame.length);
                if (k == 30) frames[i] = frame;
                if (k > 30) {
                    int delta = 0;
                    for (int j = 0; j < frame.length; j++)
                        delta += Math.abs((frame[j]&255)-(previous[j]&255));
                    assertTrue(delta < frame.length*12, "abrupt change at " + k);
                }
                previous = frame;
            }
            assertTrue(sum(frames[i]) > 0);
            assertFalse(Arrays.equals(frames[i], previous));
            i++;
        }
        for (int j = 0; j < 3; j++) assertFalse(Arrays.equals(frames[j], frames[(j+1)%3]));
    }

    @ParameterizedTest @MethodSource("modes")
    void silenceAndStaleInputFadeThenResume(int mode) {
        CoreConfig.barsColorMode = mode;
        CoreConfig.harmonicSilence = StripRenderer.DARK;
        var renderer = new StripRenderer();
        for (int k = 0; k <= 30; k++) renderer.render(tone(440), k*1000L/30);
        var quiet = List.of(new FrequencyBar(440, 0));
        assertTrue(sum(renderer.render(quiet, 1150).rgb()) > 0);
        assertEquals(0, sum(renderer.render(quiet, 1550).rgb()));
        var sound = tone(90);
        assertTrue(sum(renderer.render(sound, 1583).rgb()) > 0);
        assertEquals(0, sum(renderer.render(sound, 2200).rgb()));
        CoreConfig.harmonicSilence = StripRenderer.DIM;
        assertTrue(sum(renderer.render(quiet, 2400).rgb()) > 0);
        CoreConfig.harmonicSilence = StripRenderer.ANIMATED;
        assertFalse(Arrays.equals(renderer.render(quiet, 2600).rgb(), renderer.render(quiet, 3100).rgb()));
        CoreConfig.barsColorMode = 0;
        assertFalse(renderer.render(sound, 3200).isRgb());
    }
}
