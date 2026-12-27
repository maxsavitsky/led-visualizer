package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.WaveStyle.*;

class WaveStyleTest {
    private final int oldMode=CoreConfig.barsColorMode, oldType=CoreConfig.waveType;
    private final String[] saved = {settings(0),settings(1),settings(2),settings(3),settings(4)};
    private final List<FrequencyBar> bars = List.of(new FrequencyBar(80,230));

    @AfterEach void restore() {
        CoreConfig.barsColorMode=oldMode;
        CoreConfig.waveType=oldType;
        CoreConfig.classicStyle=saved[0];
        CoreConfig.multipleStyle=saved[1];
        CoreConfig.shockStyle=saved[2];
        CoreConfig.pulseStyle=saved[3];
        CoreConfig.rippleStyle=saved[4];
    }

    @Test void mixingPreservesHeadroomAndHue() {
        var mix = new WaveMix();
        for (int mode=SCREEN;mode<=LIGHTEN;mode++) {
            mix.add(mode,mode,0xff0000,.8);
            mix.add(mode,mode,0xff00ff,.6);
        }
        assertEquals(.92,mix.peak(SCREEN),1e-9);
        assertEquals(1.4,mix.peak(ADD),1e-9);
        assertEquals(0xff006d,mix.color(ADD,1));
        assertEquals(0xcc0000,mix.color(LIGHTEN,mix.peak(LIGHTEN)));
        mix.clear();
        assertEquals(0,mix.peak(ADD));
    }

    @Test void hitKeepsColorAndSeparatesPowerFromAttenuation() {
        var hit = new Hit(.3,3);
        var random = new WaveStyle(SCREEN,RANDOM,0,0,DEFAULT.clip);
        assertEquals(hit.position(random,.1),hit.position(random,.9));
        assertEquals(1,random.intensity(.3));
        assertEquals(.3,hit.position(new WaveStyle(SCREEN,STRENGTH,0,0,DEFAULT.clip),.8));
        assertEquals(3/7.0,hit.position(new WaveStyle(SCREEN,SEQUENCE,0,0,DEFAULT.clip),.8));
        assertEquals(.65,new WaveStyle(SCREEN,POSITION,0,50,DEFAULT.clip).intensity(.3),.001);
        assertSame(DEFAULT,parse("broken"));
    }

    @ParameterizedTest @ValueSource(ints={0,1,2,3,4})
    void gainAndCompressionHaveSamePreLimitMeter(int type) {
        CoreConfig.barsColorMode=StripRenderer.BEAT_WAVES;
        CoreConfig.waveType=type;
        var beat = new BeatDetector.Beat(0,400,1,1);
        var renderer = new StripRenderer();
        long t = type==WaveType.PULSE ? 65 : 0;
        new WaveStyle(SCREEN,FIXED,0,100,new SoftClip(200,60,0)).save(type);
        var hard = renderer.render(bars,beat,t);
        new WaveStyle(SCREEN,FIXED,0,100,new SoftClip(200,60,100)).save(type);
        var soft = renderer.render(bars,beat,t);
        assertTrue(hard.overLimitTenths(7)>0);
        assertEquals(hard.overLimitTenths(7),soft.overLimitTenths(7));
        assertTrue(soft.brightness(0)<hard.brightness(0));
        assertEquals(0,renderer.render(bars,null,6000).overLimitTenths(7));
    }

    @Test void allCombinationsRemainBoundedDuringOverlap() {
        CoreConfig.barsColorMode=StripRenderer.BEAT_WAVES;
        for(int type=0;type<=4;type++) {
            CoreConfig.waveType=type;
            for(int color=0;color<=4;color++) for(int blend=0;blend<=2;blend++) {
                new WaveStyle(blend,color,40,75,new SoftClip(160,60,90)).save(type);
                var renderer = new StripRenderer();
                for(int t=0;t<=1200;t+=400) {
                    var beat = new BeatDetector.Beat(t,400,.75,1);
                    var frame = renderer.render(bars,beat,t+33);
                    assertEquals(852,frame.rgb().length);
                    assertTrue(frame.brightness(0)>0);
                    assertTrue(frame.overLimitTenths(7)<=1000);
                }
            }
        }
    }
}
