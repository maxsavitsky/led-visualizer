package com.lazydash.audio.visualizer.spectrum;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.algorithm.FrequencyBarsColorCalculator;
import com.lazydash.audio.visualizer.spectrum.core.model.BarColor;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import javafx.scene.paint.Color;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BarColorTest {
    @Test
    public void defaultPaletteMatchesDesktopWithoutMoodInput() {
        int previous = CoreConfig.barsColorMode;
        try {
            var desktop = new FrequencyBarsColorCalculator();
            for (int mode : new int[]{0, 1}) {
                CoreConfig.barsColorMode = mode;
                for (double ratio : new double[]{0, 0.1, 0.5, 0.99, 1, 1.2}) {
                    var bar = new FrequencyBar(440, ratio * CoreConfig.maxBarHeight);
                    var actual = desktop.apply(bar);
                    var expected = BarColor.forHeight(bar);
                    assertEquals(expected.hue(), actual.hue(), 0.0001);
                    assertEquals(expected.opacity(), actual.opacity(), 0.0001);
                    assertEquals(1, actual.saturation(), 0.0001);
                    assertEquals(1, actual.brightness(), 0.0001);
                    Color rendered = Color.hsb(actual.hue(), actual.saturation(),
                            actual.brightness(), actual.opacity());
                    assertEquals(desktop.getColorForFrequencyBar(bar), rendered);
                }
            }
        } finally {
            CoreConfig.barsColorMode = previous;
        }
    }
}
