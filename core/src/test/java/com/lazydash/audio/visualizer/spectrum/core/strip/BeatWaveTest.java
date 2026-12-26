package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class BeatWaveTest {
    private final int mode = CoreConfig.barsColorMode, direction = CoreConfig.beatDirection;
    private final int flash = CoreConfig.beatFlashModes, color = CoreConfig.beatColorModes;
    private final int x = CoreConfig.beatX, y = CoreConfig.beatY;
    private final BeatDetector.Beat beat = new BeatDetector.Beat(0,500,1,1);
    private final List<FrequencyBar> bars = List.of(new FrequencyBar(80,CoreConfig.maxBarHeight*.4));

    @AfterEach void restore() {
        CoreConfig.barsColorMode = mode;
        CoreConfig.beatDirection = direction;
        CoreConfig.beatFlashModes = flash;
        CoreConfig.beatColorModes = color;
        CoreConfig.beatX = x;
        CoreConfig.beatY = y;
    }

    @Test void pathsStartAtSelectedOrigin() {
        BeatWave wave = new BeatWave();
        CoreConfig.beatX = CoreConfig.beatY = 0;
        // The inner corner at LED 250 (79.5,64) is closest to the room center (66.5,41.5).
        int[] first = {0,283,141,0,-1,250,0};
        for (int i=0;i<7;i++) {
            CoreConfig.beatDirection = i;
            wave.update(beat,0,284);
            if (first[i]>=0) assertEquals(0,wave.position(first[i]),1e-8);
            int brightest = 0;
            for (int j=0;j<284;j++) if (wave.light(j)>wave.light(brightest)) brightest=j;
            assertTrue(wave.light(brightest)>.8);
            wave.update(beat,250,284);
            assertEquals(0,wave.light(brightest),.01);
            wave.update(beat,500,284);
            assertFalse(wave.active());
        }
    }

    @Test void noSyntheticBeatsAfterStop() {
        CoreConfig.barsColorMode = StripRenderer.BEAT_WAVES;
        StripRenderer renderer = new StripRenderer();
        assertArrayEquals(new byte[852],renderer.render(bars,0).rgb());
        assertFalse(Arrays.equals(new byte[852],renderer.render(bars,beat,33).rgb()));
        assertEquals(120,renderer.render(bars,beat,33).bpm);
        assertArrayEquals(new byte[852],renderer.render(bars,beat,600).rgb());
        assertEquals(0,renderer.render(bars,beat,1100).bpm);
    }

    @ParameterizedTest @ValueSource(ints={2,3,4,5,6})
    void reactionOffIsIdentical(int mode) {
        CoreConfig.barsColorMode=mode;
        var control=new StripRenderer();
        var reactive=new StripRenderer();
        for(int effect:new int[]{0,1,2,3,0}) {
            CoreConfig.setBeatReaction(mode,effect);
            var expected=control.render(bars,33).rgb();
            var actual=reactive.render(bars,beat,33).rgb();
            assertEquals(effect==0,Arrays.equals(expected,actual));
        }
    }

    @Test void repeatedBassUnderSustainedLouderNoteSurvivesMissingHits() {
        var detector = new BeatDetector();
        int valid = 0;
        for (int t=0; t<12000; t+=30) {
            // Every fifth kick is absent. The loudest bin stays constant throughout.
            boolean kick = t%400 < 30 && (t/400)%5 != 4;
            detector.frame(new double[]{55,85,110}, new double[]{-6,kick ? -15 : -40,-30}, t, 50);
            if (t>=6000 && Math.abs(detector.latest().bpm(t)-150)<=4) valid++;
        }
        assertTrue(valid>150, "frames with correct tempo: " + valid);
    }

    @Test void tempoChangeAndPause() {
        var detector = new BeatDetector();
        for(int t=0;t<=6000;t+=30) {
            double db = t<3000 ? (t%600==0 ? -4 : -70) : ((t-3000)%450==0 ? -4 : -70);
            detector.frame(new double[]{80},new double[]{db},t,50);
            if(t==2400) assertEquals(100,detector.latest().bpm(t));
        }
        assertEquals(133,detector.latest().bpm(6000));
        detector.frame(new double[]{80},new double[]{-70},8000,50);
        assertNull(detector.latest());
    }
}
