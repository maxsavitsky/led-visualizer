package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class SoftClipTest {
    @Test void linearBelowThresholdAndMonotonicAbove() {
        var soft = SoftClip.DEFAULT;
        assertEquals(.6, soft.compress(.6));
        assertEquals(.3, soft.compress(.3));
        assertEquals(.853, soft.compress(1), .001);
        assertEquals(1, new SoftClip(100, 60, 0).compress(1.2));
        assertEquals(SoftClip.DEFAULT, SoftClip.parse(null));
        assertEquals(SoftClip.DEFAULT, SoftClip.parse("bad"));
        for (int i=1; i<=350; i++) {
            double x = i / 100.0;
            assertTrue(soft.compress(x) > soft.compress(x-.01));
            assertTrue(soft.compress(x) < 1);
        }
    }

    @ParameterizedTest @ValueSource(ints={4,5,6})
    void compareIdenticalInputs(int mode) {
        int initial = CoreConfig.barsColorMode;
        var saved = SoftClip.parse(SoftClip.settings(mode));
        try {
            CoreConfig.barsColorMode = mode;
            var hard = new StripRenderer();
            var soft = new StripRenderer();
            var bypass = new SoftClip(200, 60, 0);
            var active = new SoftClip(200, 60, 100);
            int peak = 0;
            boolean different = false;
            for (int i=0; i<90; i++) {
                double height = CoreConfig.maxBarHeight;
                var bars = List.of(new FrequencyBar(80,height), new FrequencyBar(750,height),
                                   new FrequencyBar(6500,height));
                bypass.save(mode);
                var a = hard.render(bars, 33L*i);
                active.save(mode);
                var b = soft.render(bars, 33L*i);
                assertEquals(a.overLimitTenths(mode), b.overLimitTenths(mode));
                assertEquals(0, b.overLimitTenths(0));
                peak = Math.max(peak, b.overLimitTenths(mode));
                different |= !java.util.Arrays.equals(a.rgb(), b.rgb());
            }
            assertTrue(peak > 0 && peak <= 1000);
            assertTrue(different);
            assertEquals(0, soft.render(List.of(), 4000).overLimitTenths(mode));
        } finally {
            saved.save(mode);
            CoreConfig.barsColorMode = initial;
        }
    }
}
