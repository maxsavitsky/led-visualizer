package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings;
import com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import static org.junit.Assert.*;

/** Called on the JavaFX thread by SettingsFxmlTest. */
public final class FusionEditorProbe {
    public static void verify() {
        var auto=new AutoDialog(new com.lazydash.audio.visualizer.spectrum.core.strip.PresetBook());
        var pane=auto.dialog.getDialogPane();
        var panel=(VBox)pane.getContent();
        var triggers=(ComboBox<?>)panel.lookup(".combo-box");
        assertEquals(5,triggers.getItems().size());
        var options=(VBox)((ScrollPane)panel.getChildren().get(1)).getContent();
        for (int i=0;i<5;i++) {
            triggers.getSelectionModel().select(i);
            triggers.fireEvent(new javafx.event.ActionEvent());
            assertEquals(i==4 ? 4 : 1,options.lookupAll(".combo-box").size());
            assertFalse(pane.lookupButton(ButtonType.OK).isDisabled());
        }
        String saved = CoreConfig.fusionLayers;
        try {
            new FusionSettings().save();
            var content = new FusionDialog().content();
            var scroll = (ScrollPane) content.getChildren().get(2);
            var rows = (VBox) scroll.getContent();
            var first = (VBox) rows.getChildren().get(0);
            ((Button) first.lookupAll(".button").stream()
                    .filter(n -> ((Button)n).getText().equals("Duplicate")).findFirst().orElseThrow()).fire();
            assertEquals(7,FusionSettings.current().layers.length);
            first = (VBox) rows.getChildren().get(0);
            ((Button) first.lookupAll(".button").stream()
                    .filter(n -> ((Button)n).getText().contains("Settings")).findFirst().orElseThrow()).fire();
            var parameters = (VBox) rows.getChildren().get(1);
            int radius = CoreConfig.harmonicRadius;
            int changed = (radius+1)%13;
            ((Slider) parameters.lookup(".slider")).setValue(changed);
            var mix = FusionSettings.current();
            assertEquals(changed,mix.layers[0].options.get(Key.RADIUS));
            assertEquals(radius,mix.layers[1].options.get(Key.RADIUS));
            assertEquals(radius,CoreConfig.harmonicRadius);
            ((ToggleButton) rows.lookup(".toggle-button")).fire();
            assertEquals(mix.layers[0].id,FusionSettings.solo);
            ((Button) rows.lookupAll(".button").stream()
                    .filter(n -> ((Button)n).getText().equals("Remove")).findFirst().orElseThrow()).fire();
            assertEquals(-1,FusionSettings.solo);
            assertEquals(6,FusionSettings.current().layers.length);
            first=(VBox)rows.getChildren().get(0);
            ComboBox<?> blend=(ComboBox<?>)first.lookupAll(".combo-box").stream()
                    .filter(n -> "Blend mode".equals(n.getAccessibleText())).findFirst().orElseThrow();
            blend.getSelectionModel().select(FusionSettings.BRIGHTNESS_MASK);
            var controls=(VBox)rows.getChildren().get(1);
            var target=(ComboBox<?>)controls.lookup(".combo-box");
            assertEquals(6,target.getItems().size());
            target.getSelectionModel().select(2);
            target.fireEvent(new javafx.event.ActionEvent());
            ((Slider)controls.lookup(".slider")).setValue(20);
            mix=FusionSettings.current();
            assertEquals(mix.layers[2].id,mix.layers[0].target);
            assertEquals(20,mix.layers[0].minimum);
        } finally {
            CoreConfig.fusionLayers=saved;
            FusionSettings.solo=-1;
        }
    }
}
