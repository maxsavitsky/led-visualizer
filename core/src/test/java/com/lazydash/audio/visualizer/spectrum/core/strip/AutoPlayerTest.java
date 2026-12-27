package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.AutoSettings.*;

class AutoPlayerTest {
    private final String original=CoreConfig.automation;
    private final int mode=CoreConfig.barsColorMode;
    private final StripRenderer renderer=new StripRenderer();
    private final AutoSettings s=new AutoSettings();

    @BeforeEach void init() {
        CoreConfig.barsColorMode=StripRenderer.AUTO;
        s.selected.add("Ocean Fire");
        s.selected.add("Neon Club");
        s.seconds=2;
        s.fade=0;
    }

    @AfterEach void restore() {
        CoreConfig.automation=original;
        CoreConfig.barsColorMode=mode;
    }

    private StripFrame frame(long now,double level,BeatDetector.Beat beat) {
        return renderer.render(List.of(new FrequencyBar(80,level*CoreConfig.maxBarHeight)),beat,now);
    }

    private String name() { return AutoPlayer.status().preset(); }

    @Test void timerAndLiveBlendDoNotChangeEditingState() {
        var before=CoreConfig.fusionLayers;
        var colors=CoreConfig.customPalettes;
        var active=CoreConfig.activePreset;
        s.fade=1;
        s.save();
        frame(0,.5,null);
        assertEquals("Ocean Fire",name());
        frame(2000,.5,null);
        assertEquals("Neon Club",name());
        assertEquals(0,AutoPlayer.status().progress());
        byte[] rgb=frame(2500,.5,null).rgb();
        assertEquals(50,AutoPlayer.status().progress());
        var book=new PresetBook();
        var bars=List.of(new FrequencyBar(80,.5*CoreConfig.maxBarHeight));
        byte[] a=new FusionRenderer().automated(bars,null,2500,book.file(0).scene(),1).rgb();
        byte[] b=new FusionRenderer().automated(bars,null,2500,book.file(1).scene(),1).rgb();
        assertFalse(Arrays.equals(a,b));
        for (int i=0;i<rgb.length;i++) assertEquals(((a[i]&255)+(b[i]&255)+1)/2,rgb[i]&255);
        frame(3000,.5,null);
        assertEquals(100,AutoPlayer.status().progress());
        assertEquals(before,CoreConfig.fusionLayers);
        assertEquals(colors,CoreConfig.customPalettes);
        assertEquals(active,CoreConfig.activePreset);
    }

    @Test void strongBeatAndTempoDuration() {
        s.trigger=STRONG;
        s.sync=2;
        s.save();
        frame(0,1,null);
        frame(1500,1,new BeatDetector.Beat(1500,500,1,1));
        frame(2000,1,new BeatDetector.Beat(2000,500,.5,1));
        assertEquals("Ocean Fire",name());
        var beat=new BeatDetector.Beat(2500,500,1,1);
        frame(2500,1,beat);
        frame(3000,1,beat);
        assertEquals("Neon Club",name());
        assertEquals(50,AutoPlayer.status().progress());
    }

    @Test void measuresCountEachHitOnce() {
        s.trigger=MEASURES;
        s.measures=1;
        s.sync=3;
        s.fade=2;
        s.save();
        for (int i=0;i<=4;i++) {
            var beat=new BeatDetector.Beat(i*500,500,1,0);
            frame(i*500,1,beat);
            frame(i*500+50,1,beat);
            assertEquals(i<4 ? "Ocean Fire" : "Neon Club",name());
        }
        frame(3000,.2,null);
        assertEquals(50,AutoPlayer.status().progress());
    }

    @Test void pauseArmsOnlyAfterSound() {
        s.trigger=PAUSE;
        s.save();
        frame(0,0,null);
        frame(5000,0,null);
        assertEquals("Ocean Fire",name());
        frame(5100,1,null);
        frame(5200,0,null);
        frame(6199,0,null);
        assertEquals("Ocean Fire",name());
        frame(6200,0,null);
        frame(9900,0,null);
        assertEquals("Neon Club",name());
        frame(10000,1,null);
        frame(10100,0,null);
        frame(11100,0,null);
        assertEquals("Ocean Fire",name());
    }

    @Test void sectionsRejectTransientAndReturnToCalm() {
        s.trigger=ADAPTIVE;
        s.hold=1;
        s.save();
        for (int t=0;t<2000;t+=50) frame(t,t==1200 ? 1 : .05,null);
        assertEquals("Forest Mist",name());
        for (int t=2000;t<5000;t+=50) frame(t,.28,null);
        assertEquals("Aurora Wake",name());
        for (int t=5000;t<8000;t+=50) frame(t,.8,null);
        assertEquals("Neon Club",name());
        for (int t=8000;t<13000;t+=50) frame(t,0,null);
        assertEquals("Forest Mist",name());
    }

    @Test void shuffleManualNextAndPersistence() {
        s.shuffle=true;
        s.selected.add("Aurora Wake");
        s.save();
        assertEquals(s.selected,current(new PresetBook()).selected);
        frame(0,1,null);
        for (int i=1;i<=12;i++) {
            String last=name();
            AutoPlayer.next();
            frame(i*33,1,null);
            assertNotEquals(last,name());
            assertTrue(s.selected.contains(name()));
        }
    }

    @Test void staleCaptureDoesNotFlashOnPause() {
        s.trigger=PAUSE;
        s.pauseMs=500;
        s.save();
        var bars=List.of(new FrequencyBar(80,230));
        renderer.render(bars,0);
        renderer.render(bars,200);
        assertArrayEquals(new byte[852],renderer.render(bars,700).rgb());
        assertEquals("Neon Club",name());
    }

    @Test void userPresetReferencesSurviveRenameAndDeletion() {
        var book=new PresetBook();
        String library=CoreConfig.presetLibrary, mix=CoreConfig.fusionLayers,
                active=CoreConfig.activePreset, backup=CoreConfig.fusionBackup;
        int color=CoreConfig.harmonicPalette, fallback=CoreConfig.moodFallback;
        try {
            book.saveAs("Example");
            s.selected.add("Example");
            s.states[2]="Example";
            s.save();
            book.rename("Renamed");
            assertEquals("Renamed",current(book).states[2]);
            assertTrue(current(book).selected.contains("Renamed"));
            book.delete();
            assertFalse(current(book).selected.contains("Renamed"));
            assertEquals("Neon Club",current(book).states[2]);
        } finally {
            CoreConfig.presetLibrary=library;
            CoreConfig.fusionLayers=mix;
            CoreConfig.activePreset=active;
            CoreConfig.fusionBackup=backup;
            CoreConfig.harmonicPalette=color;
            CoreConfig.moodFallback=fallback;
        }
    }
}
