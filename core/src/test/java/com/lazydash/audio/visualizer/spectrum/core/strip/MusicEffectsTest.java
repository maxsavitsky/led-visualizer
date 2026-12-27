package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;

class MusicEffectsTest {
    private final List<FrequencyBar> bars=List.of(new FrequencyBar(80,1),
            new FrequencyBar(800,1),new FrequencyBar(6000,1));
    private final BeatDetector.Beat hit=new BeatDetector.Beat(0,500,1,1);

    @Test void allEffectsRenderAndFade() {
        for (int mode=AUDIO_FIRE;mode<=STROBE;mode++) {
            assertEquals(mode,FusionSettings.modeAt(FusionSettings.indexOfMode(mode)));
            var field=new MusicEffects();
            var options=new LayerOptions(mode);
            double[] signal=new double[284];
            Arrays.fill(signal,.75);
            boolean lit=false;
            for (int t=0;t<1000;t+=33)
                lit|=field.update(mode,options,signal,bars,284,t,hit);
            assertTrue(lit,"mode "+mode);
            Arrays.fill(signal,0);
            for (int t=1000;t<10000;t+=100)
                field.update(mode,options,signal,List.of(),284,t,hit);
            assertFalse(field.update(mode,options,signal,List.of(),284,10000,hit));
        }
    }

    @Test void strobeRejectsRapidBeats() {
        var field=new MusicEffects();
        var p=new LayerOptions(STROBE);
        for (int t:new int[]{0,125,250,375,500}) {
            var beat=new BeatDetector.Beat(t,125,1,1);
            assertEquals(t%500==0,field.update(STROBE,p,new double[1],bars,1,t,beat));
        }
    }

    @Test void trebleShiftsGradientAndBassPulseTravelsOutward() {
        var p=new LayerOptions(MUSIC_GRADIENT);
        var field=new MusicEffects();
        field.update(MUSIC_GRADIENT,p,new double[]{1,0,0},bars,3,0,null);
        assertTrue(field.position[1]<.5);
        field.update(MUSIC_GRADIENT,p,new double[]{0,0,1},bars,3,1500,null);
        assertTrue(field.position[1]>.5);
        field=new MusicEffects();
        p=new LayerOptions(BASS_TUNNEL);
        field.update(BASS_TUNNEL,p,new double[]{1,0,0},bars,3,0,hit);
        assertTrue(field.light[1]>field.light[0]);
        field.update(BASS_TUNNEL,p,new double[]{1,0,0},bars,3,450,hit);
        assertTrue(field.light[1]<field.light[0]);
        assertEquals(field.light[0],field.light[2]);
    }
}
