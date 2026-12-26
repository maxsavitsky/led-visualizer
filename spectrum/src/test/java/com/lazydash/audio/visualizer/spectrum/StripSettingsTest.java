package com.lazydash.audio.visualizer.spectrum;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.system.persistance.ConfigFilePersistence;
import org.junit.Test;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class StripSettingsTest {
    @Test public void roundTripWithoutOpeningJavaFx() throws Exception {
        var store = new ConfigFilePersistence();
        var path = Files.createTempFile("strip-settings", ".properties");
        var backup = Files.createTempFile("strip-original", ".properties");
        store.persist(CoreConfig.class, backup.toString());
        try {
            CoreConfig.barsColorMode = 2;
            CoreConfig.harmonicRadius = 11;
            CoreConfig.harmonicPalette = 6;
            CoreConfig.harmonicSilence = 1;
            CoreConfig.roomPreview = true;
            store.persist(CoreConfig.class, path.toString());
            store.load(CoreConfig.class, backup.toString());
            store.load(CoreConfig.class, path.toString());
            assertEquals(2, CoreConfig.barsColorMode);
            assertEquals(11, CoreConfig.harmonicRadius);
            assertEquals(6, CoreConfig.harmonicPalette);
            assertEquals(1, CoreConfig.harmonicSilence);
            assertTrue(CoreConfig.roomPreview);
        } finally {
            store.load(CoreConfig.class, backup.toString());
            Files.delete(path);
            Files.delete(backup);
        }
    }
}
