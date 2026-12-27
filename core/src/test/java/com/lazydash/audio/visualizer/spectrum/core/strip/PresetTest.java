package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class PresetTest {
    private final String mix=CoreConfig.fusionLayers, colors=CoreConfig.customPalettes,
            library=CoreConfig.presetLibrary, active=CoreConfig.activePreset, backup=CoreConfig.fusionBackup;
    private final int silence=CoreConfig.harmonicSilence, palette=CoreConfig.harmonicPalette,
            fallback=CoreConfig.moodFallback;

    @BeforeEach void clean() {
        CoreConfig.customPalettes=CoreConfig.activePreset=CoreConfig.presetLibrary=CoreConfig.fusionBackup="";
        CoreConfig.harmonicSilence=CoreConfig.harmonicPalette=CoreConfig.moodFallback=0;
        new FusionSettings().save();
    }

    @AfterEach void restore() {
        CoreConfig.fusionLayers=mix;
        CoreConfig.customPalettes=colors;
        CoreConfig.presetLibrary=library;
        CoreConfig.activePreset=active;
        CoreConfig.fusionBackup=backup;
        CoreConfig.harmonicSilence=silence;
        CoreConfig.harmonicPalette=palette;
        CoreConfig.moodFallback=fallback;
    }

    @Test void builtInsRestoreOriginalAndProtectNames() throws Exception {
        String original=CoreConfig.fusionLayers;
        var book=new PresetBook();
        assertEquals(19,book.names().length);
        var distinct=new HashSet<String>();
        for (int i=0;i<19;i++) {
            book.select(i);
            assertFalse(book.editable());
            assertThrows(IllegalStateException.class,book::delete);
            assertTrue(distinct.add(CoreConfig.fusionLayers));
            byte[] data=PresetFile.capture(book.title()).encode();
            assertArrayEquals(data,PresetFile.read(new ByteArrayInputStream(data)).encode());
        }
        book.select(-1);
        assertEquals(original,CoreConfig.fusionLayers);
        assertEquals(0,CoreConfig.harmonicSilence);
        assertEquals(0,CoreConfig.harmonicPalette);
    }

    @Test void existingNamesTakePriorityAndFlashesAreOptIn() {
        CoreConfig.presetLibrary=new String(PresetFile.capture("Audio Fire").encode(),UTF_8);
        var book=new PresetBook();
        assertTrue(Arrays.asList(book.names()).contains("Audio Fire 2"));
        book.select(Arrays.asList(book.names()).indexOf("Audio Fire"));
        assertTrue(book.editable());
        assertFalse(AutoSettings.current(book).selected.contains("Strobe"));
    }

    @Test void editCopyRenameRestartDelete() {
        var book=new PresetBook();
        book.select(7);
        book.saveAs("Две маски");
        var settings=FusionSettings.current();
        settings.move(1,2);
        String changed=settings.save();
        CoreConfig.harmonicSilence=2;
        book.update();
        book.rename("Вечер");
        assertThrows(IllegalArgumentException.class,()->book.saveAs("вечер"));
        book.saveAs("Копия");
        var restart=new PresetBook();
        assertEquals("Копия",restart.title());
        restart.delete();
        assertEquals(20,restart.names().length);
        restart.select(19);
        assertEquals("Вечер",restart.title());
        assertEquals(changed,CoreConfig.fusionLayers);
        assertEquals(2,CoreConfig.harmonicSilence);
    }

    @Test void transferBothWaysWithConflictingPaletteAndModeNames() throws Exception {
        int custom=PaletteBook.current().size();
        var red=new ColorGradient(new double[]{0,1},new int[]{0xff0000,0xff8822});
        PaletteBook.current().save(-1,"Sky",red);
        var mix=FusionSettings.current();
        mix.layers[2].palette=custom;
        mix.layers[2].target=0;
        mix.layers[2].blend=FusionSettings.INVERSE_MASK;
        mix.save();
        byte[] source=PresetFile.capture("Travel").encode();
        clean();
        PaletteBook.current().save(-1,"Sky",new ColorGradient(new double[]{0},new int[]{42}));
        var destination=new PresetBook();
        destination.importFile(PresetFile.read(new ByteArrayInputStream(source)));
        destination.importFile(PresetFile.read(new ByteArrayInputStream(source)));
        assertEquals("Travel 2",destination.title());
        assertEquals(custom+2,PaletteBook.current().size());
        assertEquals(42,PaletteBook.current().get(custom).rgb(0));
        assertEquals(custom+1,FusionSettings.current().layers[2].palette);
        byte[] back=PresetFile.capture(destination.title()).encode();
        clean();
        new PresetBook().importFile(PresetFile.read(new ByteArrayInputStream(back)));
        assertEquals(custom,FusionSettings.current().layers[2].palette);
        assertEquals(0xff8822,PaletteBook.current().get(custom).rgb(1));
        assertEquals(0,FusionSettings.current().layers[2].target);
    }

    @Test void rejectDamageBeforeMutation() {
        String snapshot=new String(PresetFile.capture("Test").encode(),UTF_8);
        String before=CoreConfig.fusionLayers;
        for (String invalid:new String[]{snapshot+"{}",snapshot.substring(2),"[]","{}",
                snapshot.replaceFirst("\"version\":1","\"version\":2"),
                snapshot.replaceFirst("\"version\":1","\"version\":1,\"version\":1"),
                snapshot.replaceFirst("\"target\":-1","\"target\":0"),
                snapshot.replaceFirst("\"enabled\":true","\"enabled\":1"),
                snapshot.replaceFirst("\"palette\":-1","\"palette\":99"),
                snapshot.replaceFirst("\"GAIN\":100","\"GAIN\":900"),
                snapshot.replaceFirst("\"id\":1","\"id\":0")," ".repeat(65537)})
            assertThrows(IOException.class,()->PresetFile.read(new ByteArrayInputStream(invalid.getBytes(UTF_8))));
        assertEquals(before,CoreConfig.fusionLayers);
        assertEquals("",CoreConfig.presetLibrary);
    }
}
