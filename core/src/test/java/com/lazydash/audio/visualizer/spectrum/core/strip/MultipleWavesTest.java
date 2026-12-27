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

class MultipleWavesTest {
    private final int mode=CoreConfig.barsColorMode, type=CoreConfig.waveType, speed=CoreConfig.waveSpeed,
            stride=CoreConfig.waveStride, sync=CoreConfig.waveSync, width=CoreConfig.waveWidth,
            life=CoreConfig.waveLifeMs, travel=CoreConfig.waveTravelMs, dir=CoreConfig.multiDirection;
    private final MultipleWaves waves = new MultipleWaves();

    @AfterEach void restore() {
        CoreConfig.barsColorMode=mode;
        CoreConfig.waveType=type;
        CoreConfig.waveSpeed=speed;
        CoreConfig.waveStride=stride;
        CoreConfig.waveSync=sync;
        CoreConfig.waveWidth=width;
        CoreConfig.waveLifeMs=life;
        CoreConfig.waveTravelMs=travel;
        CoreConfig.multiDirection=dir;
    }

    private BeatDetector.Beat beat(long time) { return new BeatDetector.Beat(time,400,1,1); }

    @Test void simultaneousWavesAndSilence() {
        for(int i=0;i<5;i++) {
            var hit = beat(i*400);
            waves.update(hit,hit.time,201,0);
            waves.update(hit,hit.time+33,201,0);
            assertEquals(i+1,waves.size());
        }
        assertTrue(waves.light(3)>.7);
        assertTrue(waves.light(43)>.7);
        assertTrue(waves.light(83)>.7);
        waves.update(null,2000,201,0);
        assertEquals(4,waves.size());
        waves.update(null,3590,201,0);
        assertTrue(waves.mix()>0 && waves.mix()<.1);
        waves.update(null,3600,201,0);
        assertEquals(0,waves.size());
        assertEquals(0,waves.mix());
    }

    @ParameterizedTest @CsvSource({"0,1","1,2","2,3","3,4","4,8"})
    void everyNthMeasuredBeat(int option,int interval) {
        CoreConfig.waveStride=option;
        CoreConfig.waveTravelMs=CoreConfig.waveLifeMs=10000;
        for(int i=0;i<16;i++){
            waves.update(beat(i*400),i*400,284,4);
            assertEquals(i/interval+1,waves.size());
        }
    }

    @ParameterizedTest @CsvSource({"0,100","1,200","2,400","3,800","4,1600"})
    void syncedHalfway(int option,int halfway) {
        CoreConfig.waveSpeed=1;
        CoreConfig.waveSync=option;
        CoreConfig.waveLifeMs=5000;
        var hit=beat(0);
        waves.update(hit,0,201,0);
        waves.update(hit,halfway,201,0);
        assertEquals(.85,waves.light(100),.001);
    }

    @Test void trajectoriesStayIndependentAndWidthIsLive() {
        var hit=beat(0);
        waves.update(hit,0,201,0);
        CoreConfig.multiDirection=1;
        CoreConfig.waveTravelMs=1000;
        var next=beat(400);
        waves.update(next,400,201,0);
        waves.update(next,600,201,0);
        assertEquals(.85,waves.light(60),.001);
        assertEquals(.85,waves.light(160),.001);
        assertEquals(0,waves.light(100),.001);
        CoreConfig.waveWidth=100;
        waves.update(next,600,201,0);
        assertTrue(waves.light(100)>.5 && waves.light(100)<=1);
    }

    @Test void switchingDoesNotReplayAnOldBeat() {
        CoreConfig.barsColorMode=StripRenderer.BEAT_WAVES;
        CoreConfig.waveType=1;
        var bars=List.of(new FrequencyBar(80,300));
        var renderer=new StripRenderer();
        var hit=beat(0);
        assertFalse(Arrays.equals(new byte[852],renderer.render(bars,hit,0).rgb()));
        CoreConfig.waveType=0;
        renderer.render(bars,hit,33);
        CoreConfig.waveType=1;
        assertArrayEquals(new byte[852],renderer.render(bars,hit,66).rgb());
    }
}
