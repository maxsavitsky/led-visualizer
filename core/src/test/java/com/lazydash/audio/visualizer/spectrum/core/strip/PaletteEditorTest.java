package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaletteEditorTest {
    private final String settings = CoreConfig.customPalettes;
    private final int selection = CoreConfig.harmonicPalette;

    @AfterEach void reset() {
        CoreConfig.customPalettes = settings;
        CoreConfig.harmonicPalette = selection;
        PaletteBook.preview(null);
    }

    @Test void markerLimitsAndSpacing() {
        var draft = new PaletteDraft(Palette.Arctic.gradient());
        for (int i = 0; i < 20; i++) draft.remove();
        assertEquals(1, draft.size());
        draft.color(0x102030);
        assertEquals(0x102030, draft.snapshot().color(.9, 1));
        for (int i = 0; i < 20; i++) draft.add();
        assertEquals(16, draft.size());
        draft.distribute();
        draft.select(.2);
        draft.move(1);
        assertTrue(draft.position(3) < draft.position(4));
        draft.move(-1);
        assertTrue(draft.position(3) > draft.position(2));
        draft.snapshot();
    }

    @Test void reverseMirrorsPositionsAndColors() {
        var draft = new PaletteDraft(Palette.Arctic.gradient());
        draft.select(.3);
        draft.move(.2);
        draft.reverse();
        assertEquals(2, draft.selected());
        assertEquals(.8, draft.position(2), 1e-10);
        assertEquals(Palette.Arctic.gradient().rgb(1), draft.rgb(2));
    }

    @Test void saveReloadRenameDeleteAndProtectBuiltIns() {
        CoreConfig.customPalettes = "";
        var book = PaletteBook.current();
        var copy = new PaletteDraft(book.get(0));
        copy.color(0x123456);
        int i = book.save(-1, "Лёд", copy.snapshot());
        String text = CoreConfig.customPalettes;
        CoreConfig.customPalettes = "";
        assertEquals(PaletteBook.BUILT_INS, PaletteBook.current().names().length);
        CoreConfig.customPalettes = text;
        var loaded = PaletteBook.current();
        assertEquals("Лёд", loaded.names()[i]);
        assertEquals(0x123456, PaletteBook.active().rgb(0));
        assertFalse(loaded.available(" лёд ", -1));
        assertFalse(loaded.available("a|b", -1));
        assertThrows(IllegalArgumentException.class, () -> loaded.delete(0));
        assertThrows(IllegalArgumentException.class, () -> loaded.save(0, "Other", copy.snapshot()));
        loaded.save(i, "Ice 2", copy.snapshot());
        assertEquals("Ice 2", PaletteBook.current().names()[i]);
        assertEquals(0, PaletteBook.current().delete(i));
        assertEquals("", CoreConfig.customPalettes);
    }

    @Test void cancelRestoresOriginalAndIgnoresMalformedLines() {
        CoreConfig.customPalettes = "bad|0,abc|0,123\nvalid|0,ff00\n";
        CoreConfig.harmonicPalette = PaletteBook.BUILT_INS;
        assertEquals(0xff00, PaletteBook.active().rgb(0));
        PaletteBook.preview(Palette.Sunset.gradient());
        assertSame(Palette.Sunset.gradient(), PaletteBook.active());
        PaletteBook.preview(null);
        assertEquals(0xff00, PaletteBook.active().rgb(0));
    }
}
