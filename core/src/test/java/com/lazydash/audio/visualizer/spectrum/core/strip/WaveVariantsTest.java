package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.WaveType.*;

class WaveVariantsTest {
    private final int type=CoreConfig.waveType, mode=CoreConfig.barsColorMode, dir=CoreConfig.multiDirection,
            count=CoreConfig.rippleCount, interval=CoreConfig.rippleIntervalMs, flash=CoreConfig.shockFlash,
            life=CoreConfig.waveLifeMs, travel=CoreConfig.waveTravelMs;
    private final MultipleWaves waves = new MultipleWaves();
    private final BeatDetector.Beat beat = new BeatDetector.Beat(0,400,1,1);

    @AfterEach void restore() {
        CoreConfig.waveType=type;
        CoreConfig.barsColorMode=mode;
        CoreConfig.multiDirection=dir;
        CoreConfig.rippleCount=count;
        CoreConfig.rippleIntervalMs=interval;
        CoreConfig.shockFlash=flash;
        CoreConfig.waveLifeMs=life;
        CoreConfig.waveTravelMs=travel;
    }

    @Test void shockFlashIsLocalAndWaveWeakens() {
        CoreConfig.multiDirection=0;
        CoreConfig.waveTravelMs=CoreConfig.waveLifeMs=800;
        CoreConfig.shockFlash=0;
        waves.update(beat,0,201,0,SHOCKWAVE);
        double initial=waves.light(0);
        CoreConfig.shockFlash=100;
        waves.update(beat,0,201,0,SHOCKWAVE);
        assertTrue(waves.light(0)>initial);
        assertEquals(0,waves.light(100),.001);
        waves.update(beat,400,201,0,SHOCKWAVE);
        assertTrue(waves.light(100)>0 && waves.light(100)<initial);
        assertTrue(waves.light(120)>.2*waves.light(100));
    }

    @Test void pulseIsUniformAndExpires() {
        CoreConfig.waveLifeMs=400;
        waves.update(beat,0,284,4,PULSE);
        waves.update(beat,65,284,4,PULSE);
        double peak=waves.light(0);
        assertTrue(peak>0);
        for (int i=1;i<284;i++) assertEquals(peak,waves.light(i));
        waves.update(null,300,284,4,PULSE);
        assertTrue(waves.light(0)>0 && waves.light(0)<peak);
        waves.update(null,400,284,4,PULSE);
        assertEquals(0,waves.size());
        assertEquals(0,waves.light(0));
    }

    @ParameterizedTest @CsvSource({"2,50","3,180","8,500"})
    void rippleSharesOriginAndSurvivesSilence(int number,int spacing) {
        CoreConfig.rippleCount=number;
        CoreConfig.rippleIntervalMs=spacing;
        CoreConfig.multiDirection=4;
        CoreConfig.waveTravelMs=200;
        CoreConfig.waveLifeMs=100;
        waves.update(beat,0,284,0,RIPPLE);
        assertEquals(number,waves.size());
        int origin=0;
        for(int i=1;i<284;i++) if(waves.light(i)>waves.light(origin)) origin=i;
        for(int i=1;i<number;i++) {
            waves.update(null,i*spacing-1,284,0,RIPPLE);
            assertTrue(waves.light(origin)<.02);
            waves.update(null,i*spacing,284,0,RIPPLE);
            assertEquals(.85*Math.pow(.72,i),waves.light(origin),.02);
        }
        waves.update(null,spacing*(number-1)+100,284,0,RIPPLE);
        assertEquals(0,waves.size());
    }

    @Test void typeChangeClearsScheduledEchoes() {
        CoreConfig.barsColorMode=StripRenderer.BEAT_WAVES;
        CoreConfig.waveType=RIPPLE;
        var renderer=new StripRenderer();
        var bars=List.of(new FrequencyBar(80,300));
        assertFalse(Arrays.equals(new byte[852],renderer.render(bars,beat,0).rgb()));
        CoreConfig.waveType=PULSE;
        assertArrayEquals(new byte[852],renderer.render(bars,beat,180).rgb());
    }
}
