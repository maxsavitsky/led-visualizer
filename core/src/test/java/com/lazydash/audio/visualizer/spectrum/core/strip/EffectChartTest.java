package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EffectChartTest {
    @Test void brightnessUsesPeakChannelOfFinalPixelForBothProtocols() {
        for (byte[] packet : new byte[][]{null, new byte[1]}) {
            byte[] rgb = {0,0,0, (byte)255,3,7, 0,(byte)160,1, 10,20,45};
            var frame = new StripFrame(rgb, packet, false, 0, 0);
            assertEquals(0, frame.brightness(0));
            assertEquals(1, frame.brightness(1));
            assertEquals(160/255.0, frame.brightness(2));
            assertEquals(45/255.0, frame.brightness(3));
        }
    }

    @Test void allModesKeepIndependentOverrides() {
        int initial = CoreConfig.barsColorMode, saved = CoreConfig.chartOverrides;
        try {
            CoreConfig.chartOverrides = 0;
            for (int i = 0; i <= 6; i++) {
                CoreConfig.barsColorMode = i;
                assertEquals(i >= 4, CoreConfig.effectChart());
                CoreConfig.setEffectChart(i < 4);
                CoreConfig.setEffectChart(i < 4);
            }
            for (int i = 0; i <= 6; i++) {
                CoreConfig.barsColorMode = i;
                assertEquals(i < 4, CoreConfig.effectChart());
            }
        } finally {
            CoreConfig.barsColorMode = initial;
            CoreConfig.chartOverrides = saved;
        }
    }
}
