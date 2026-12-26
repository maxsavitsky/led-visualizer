package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteBook;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

final class FusionDialog {
    private static final String[] MODES = {"Harmonic Spectrum","Frequency Gradient","Aurora",
            "Cinematic","Fluid","Beat Waves"};
    private FusionSettings settings = FusionSettings.current();
    private final VBox rows = new VBox(10);
    private final CheckBox advanced = new CheckBox("Advanced blending");

    static void show(Window owner) {
        String saved = CoreConfig.fusionLayers;
        var dialog = new Dialog<ButtonType>();
        dialog.initOwner(owner);
        dialog.setTitle("Fusion layers");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        dialog.getDialogPane().setContent(new FusionDialog().content());
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK)
            CoreConfig.fusionLayers = saved;
    }

    VBox content() {
        var reset = new Button("Restore defaults");
        reset.setOnAction(e -> {
            settings = new FusionSettings();
            publishAndRebuild();
        });
        var gap = new Region();
        HBox.setHgrow(gap,Priority.ALWAYS);
        var actions = new HBox(10,advanced,gap,reset);
        actions.setAlignment(Pos.CENTER_LEFT);
        var hint = new Label("The first active layer is the base. Layers below it are applied in order.\n"
                + "Shared follows palette rotation. Edit each effect’s other settings in its own mode.");
        var scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(444);
        scroll.setPrefViewportWidth(562);
        rows.setPadding(new Insets(8));
        rebuild();
        return new VBox(12,hint,actions,scroll);
    }

    private void publishAndRebuild() {
        settings.save();
        rebuild();
    }

    private Button move(int index,int offset) {
        var button = new Button(offset<0 ? "↑" : "↓");
        button.setAccessibleText(offset<0 ? "Move earlier" : "Move later");
        button.setDisable(index+offset<0 || index+offset>=settings.layers.length);
        button.setOnAction(e -> {
            settings.move(index,offset);
            publishAndRebuild();
        });
        return button;
    }

    private void rebuild() {
        rows.getChildren().clear();
        var names = PaletteBook.current().names();
        for (int i=0;i<settings.layers.length;i++) {
            var layer = settings.layers[i];
            var enabled = new CheckBox((i+1)+"   "+MODES[layer.mode-2]);
            enabled.setPrefWidth(200);
            enabled.setSelected(layer.enabled);
            enabled.selectedProperty().addListener((o,a,b) -> {
                layer.enabled=b;
                settings.save();
            });
            var intensity = new Slider(0,100,layer.intensity);
            intensity.setAccessibleText("Intensity");
            intensity.setBlockIncrement(1);
            intensity.setPrefWidth(190);
            intensity.valueProperty().addListener((o,a,b) -> {
                layer.intensity=(int)Math.round(b.doubleValue());
                settings.save();
            });
            var percent = new Label();
            percent.setPrefWidth(42);
            percent.textProperty().bind(intensity.valueProperty().asString("%.0f%%"));
            var top = new HBox(8,enabled,intensity,percent,move(i,-1),move(i,1));
            top.setAlignment(Pos.CENTER_LEFT);
            var palette = new ComboBox<String>();
            palette.setAccessibleText("Layer palette");
            palette.getItems().add("Shared palette");
            palette.getItems().addAll(names);
            palette.getSelectionModel().select(layer.palette+1);
            palette.setPrefWidth(200);
            palette.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
                layer.palette=b.intValue()-1;
                settings.save();
            });
            var blend = new ComboBox<String>();
            blend.setAccessibleText("Blend mode");
            blend.getItems().addAll("Normal","Add","Screen","Multiply","Lighten");
            blend.getSelectionModel().select(layer.blend);
            blend.setPrefWidth(150);
            blend.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
                layer.blend=b.intValue();
                settings.save();
            });
            blend.visibleProperty().bind(advanced.selectedProperty());
            rows.getChildren().add(new VBox(5,top,new HBox(8,palette,blend)));
            if (i+1 < settings.layers.length) rows.getChildren().add(new Separator());
        }
    }
}
