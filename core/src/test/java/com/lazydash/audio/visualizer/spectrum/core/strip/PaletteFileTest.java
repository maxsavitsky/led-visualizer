package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaletteFileTest {
    private static final String STOP = "{\"position\":0.25,\"color\":\"#01abFF\"}";
    private static final String JSON = "{\"type\":\"led-palette\",\"version\":1,\"name\":\"Arctic\",\"stops\":[" + STOP + "]}";

    private PaletteFile read(String json) throws IOException {
        return PaletteFile.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    private void roundTrip(PaletteFile original) throws IOException {
        var file = PaletteFile.read(new ByteArrayInputStream(original.encode()));
        assertEquals(original.name(), file.name());
        assertEquals(original.gradient().size(), file.gradient().size());
        for (int i = 0; i < file.gradient().size(); i++) {
            assertEquals(original.gradient().position(i), file.gradient().position(i));
            assertEquals(original.gradient().rgb(i), file.gradient().rgb(i));
        }
        assertArrayEquals(original.encode(), file.encode());
    }

    @Test void allBuiltInsAndSixteenStopsRoundTrip() throws IOException {
        for (int i = 0; i < PaletteBook.BUILT_INS; i++) roundTrip(PaletteFile.selected(i));
        var draft = new PaletteDraft(Palette.Arctic.gradient());
        while (draft.size() < 16) draft.add();
        draft.move(.4567);
        roundTrip(new PaletteFile("Лёд 🎨 / \"Море\"", draft.snapshot()));
        assertFalse(new PaletteFile("../demo", draft.snapshot()).fileName().contains("/"));
    }

    @Test void conflictAndCancelDoNotMutateTheBook() throws IOException {
        String before = CoreConfig.customPalettes;
        int selection = CoreConfig.harmonicPalette;
        var file = read("\ufeff" + JSON);
        assertEquals(0x01abff, file.gradient().color(.9, 1));
        assertEquals("Arctic 2", PaletteBook.current().unique(file.name()));
        assertEquals(before, CoreConfig.customPalettes);
        assertEquals(selection, CoreConfig.harmonicPalette);
        roundTrip(file);
    }

    @Test void longConflictKeepsCompleteUnicodeCharactersAndSuffix() {
        String oldBook = CoreConfig.customPalettes;
        int selection = CoreConfig.harmonicPalette;
        try {
            String name = "a".repeat(61) + "🎨x";
            PaletteBook.current().save(-1, name, Palette.Arctic.gradient());
            String copy = PaletteBook.current().unique(name);
            assertEquals("a".repeat(61) + " 2", copy);
            assertTrue(PaletteBook.current().available(copy, -1));
        } finally {
            CoreConfig.customPalettes = oldBook;
            CoreConfig.harmonicPalette = selection;
        }
    }

    @Test void malformedFilesRejected() {
        for (String invalid : new String[]{"", "[]", JSON + "{}", JSON + " garbage",
                JSON.replace("led-palette", "other"), JSON.replace("Arctic", "  "),
                JSON.replace("Arctic", "a|b"), JSON.replace("Arctic", "x".repeat(65)),
                JSON.replace("Arctic", "foo\\u0000bar"), JSON.replace("Arctic", "\\ud800"),
                JSON.replace("0.25", "NaN"), JSON.replace("0.25", "1.01"),
                JSON.replace("0.25", "-1"), JSON.replace("0.25", "\"0.25\""),
                JSON.replace(STOP, ""), JSON.replace(STOP, STOP + "," + STOP),
                JSON.replace(STOP, STOP + "," + STOP.replace("0.25","0.1")),
                JSON.replace("#01abFF", "#xyz123"), JSON.replace("#01abFF", "010203"),
                JSON.replace("\"name\"", "\"name\":\"A\",\"name\""),
                JSON.replace("\"color\"", "\"color\":\"#000000\",\"color\""),
                JSON.replace("\"version\":1,", ""), JSON.replace("\"version\":1", "\"version\":\"1\""),
                JSON.replace("\"type\"", "type"), JSON + " ".repeat(16384)})
            assertThrows(IOException.class, () -> read(invalid));
        assertThrows(PaletteFile.UnsupportedVersion.class, () -> read(JSON.replace(":1,", ":2,")));
        assertThrows(IOException.class, () -> PaletteFile.read(new ByteArrayInputStream(new byte[]{(byte)0xff})));
    }

    @Test void tooManyStopsRejected() {
        StringBuilder stops = new StringBuilder();
        for (int i = 0; i <= 16; i++) {
            if (i > 0) stops.append(',');
            stops.append(STOP.replace("0.25", Double.toString(i/16.0)));
        }
        assertThrows(IOException.class, () -> read(JSON.replace(STOP, stops)));
    }
}
