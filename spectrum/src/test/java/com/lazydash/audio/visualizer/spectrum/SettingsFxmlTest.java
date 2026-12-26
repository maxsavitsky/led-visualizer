package com.lazydash.audio.visualizer.spectrum;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.system.config.WindowProperty;
import com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.SettingsController;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import org.junit.Test;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class SettingsFxmlTest {
    @Test public void selectSpectralColorAndFollowRotation() throws Exception {
        System.setProperty("glass.platform", "Headless");
        System.setProperty("prism.order", "sw");
        Platform.startup(() -> {});
        int original = CoreConfig.harmonicPalette;
        try {
            var task = new FutureTask<Void>(() -> {
                var loader = new FXMLLoader(getClass().getResource("/ui/fxml/spectrum/spectrum.fxml"));
                loader.load();
                SettingsController settings = loader.getController();
                Label tab = settings.sideBarSettings.getChildren().stream().map(Label.class::cast)
                        .filter(label -> label.getText().equals("Spectral color")).findFirst().orElseThrow();
                settings.select(tab);
                ComboBox<?> picker = (ComboBox<?>) settings.centerPane.lookup("#palette");
                assertNotNull("The actual Spectral color panel must load", picker);
                assertNotNull(settings.centerPane.lookup("#rotation"));
                assertNotNull(settings.centerPane.lookup("#importPalette"));
                assertNotNull(settings.centerPane.lookup("#exportPalette"));
                WindowProperty.paletteIndex.set(2);
                assertEquals(2, picker.getSelectionModel().getSelectedIndex());
                assertEquals(original, CoreConfig.harmonicPalette);
                picker.getSelectionModel().select(3);
                assertEquals(3, CoreConfig.harmonicPalette);
                WindowProperty.paletteIndex.set(-1);
                ComboBox<?> mood = (ComboBox<?>) settings.centerPane.lookup("#mood");
                mood.getSelectionModel().select(4);
                assertEquals(4, CoreConfig.moodScheme);
                assertEquals(0, picker.getSelectionModel().getSelectedIndex());
                picker.getSelectionModel().select(5);
                assertEquals(5, CoreConfig.moodFallback);
                assertEquals(3, CoreConfig.harmonicPalette);
                assertTrue(settings.centerPane.lookup("#rotation").isDisabled());
                mood.getSelectionModel().select(0);
                assertEquals(3, picker.getSelectionModel().getSelectedIndex());
                ComboBox<?> modes = (ComboBox<?>) settings.centerPane.lookup("#barsColor");
                int initial = CoreConfig.barsColorMode;
                modes.getSelectionModel().select(7);
                ComboBox<?> direction = (ComboBox<?>) settings.centerPane.lookup("#beatDirection");
                assertTrue(direction.isVisible());
                assertEquals(7, direction.getItems().size());
                direction.getSelectionModel().select(6);
                assertTrue(settings.centerPane.lookup("#origin").isVisible());
                ComboBox<?> type = (ComboBox<?>) settings.centerPane.lookup("#waveType");
                ComboBox<?> speed = (ComboBox<?>) settings.centerPane.lookup("#waveSpeed");
                assertEquals("Classic", type.getValue());
                assertFalse(speed.isVisible());
                type.getSelectionModel().select(1);
                assertEquals(0, direction.getSelectionModel().getSelectedIndex());
                direction.getSelectionModel().select(4);
                assertTrue(settings.centerPane.lookup("#waveTravel").isVisible());
                speed.getSelectionModel().select(1);
                assertFalse(settings.centerPane.lookup("#waveTravel").isVisible());
                assertTrue(settings.centerPane.lookup("#waveSync").isVisible());
                var life = (javafx.scene.control.Slider) settings.centerPane.lookup("#waveLife");
                life.setValue(16);
                assertEquals(1600, CoreConfig.waveLifeMs);
                life.setValue(20);
                speed.getSelectionModel().select(0);
                type.getSelectionModel().select(0);
                assertEquals(6, direction.getSelectionModel().getSelectedIndex());
                assertEquals(4, CoreConfig.multiDirection);
                CoreConfig.multiDirection = 0;
                direction.getSelectionModel().select(0);
                modes.getSelectionModel().select(2);
                ComboBox<?> reaction = (ComboBox<?>) settings.centerPane.lookup("#beatReaction");
                reaction.getSelectionModel().select(3);
                modes.getSelectionModel().select(3);
                assertEquals("Off", reaction.getValue());
                modes.getSelectionModel().select(2);
                assertEquals("Both", reaction.getValue());
                reaction.getSelectionModel().select(0);
                assertEquals(java.util.List.of("Bars' height", "Music mood", "Harmonic Spectrum",
                        "Frequency Gradient", "Aurora", "Cinematic", "Fluid", "Beat Waves"), modes.getItems());
                for (int i = 4; i <= 6; i++) {
                    modes.getSelectionModel().select(i);
                    assertEquals(i, CoreConfig.barsColorMode);
                    assertTrue(settings.centerPane.lookup("#harmonic").isVisible());
                    assertFalse(settings.centerPane.lookup("#gradient").isVisible());
                }
                var gain = (javafx.scene.control.Slider) settings.centerPane.lookup("#gain");
                assertTrue(settings.centerPane.lookup("#compression").isVisible());
                gain.setValue(172);
                modes.getSelectionModel().select(4);
                assertEquals(100, gain.getValue(), .01);
                modes.getSelectionModel().select(6);
                assertEquals(172, gain.getValue(), .01);
                gain.setValue(100);
                WindowProperty.overLimitTenths.set(123);
                assertTrue(((Label) settings.centerPane.lookup("#overLimit")).getText().replace(',', '.').equals("12.3%"));
                ComboBox<?> chart = (ComboBox<?>) settings.centerPane.lookup("#chart");
                assertEquals("Effect", chart.getValue());
                chart.getSelectionModel().select(0);
                assertFalse(CoreConfig.effectChart());
                modes.getSelectionModel().select(4);
                assertEquals("Effect", chart.getValue());
                modes.getSelectionModel().select(0);
                assertEquals("Spectrum", chart.getValue());
                assertFalse(settings.centerPane.lookup("#compression").isVisible());
                chart.getSelectionModel().select(1);
                assertTrue(CoreConfig.effectChart());
                modes.getSelectionModel().select(6);
                assertEquals("Spectrum", chart.getValue());
                modes.getSelectionModel().select(0);
                assertEquals("Effect", chart.getValue());
                CoreConfig.chartOverrides = 0;
                modes.getSelectionModel().select(initial);
                return null;
            });
            Platform.runLater(task);
            task.get(20, TimeUnit.SECONDS);
        } finally {
            CoreConfig.harmonicPalette = original;
            CoreConfig.moodScheme = CoreConfig.moodFallback = 0;
            Platform.exit();
        }
    }
}
