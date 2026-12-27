package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteBook;
import com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key;
import com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings.Layer;
import javafx.animation.*;
import javafx.util.Duration;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

final class FusionDialog {
    private static final String[] MODES = FusionSettings.modeNames();
    private FusionSettings settings = FusionSettings.current();
    private final VBox rows = new VBox(10);
    private final CheckBox advanced = new CheckBox("Advanced blending");

    private Layer expanded;
    private final java.util.Map<Layer,Label> meters = new java.util.HashMap<>();
    private final MenuButton add = new MenuButton("Add layer");
    private static final String[] LABELS = {
        "Smoothing (LEDs)",
        "Gradient direction",
        "Invert palette",
        "Beat reaction",
        "Wave type",
        "Direction",
        "Origin X (%)",
        "Origin Y (%)",
        "Speed",
        "Beats per pass",
        "Travel (ms)",
        "Lifetime (ms)",
        "Width (%)",
        "Launch",
        "Flash (%)",
        "Wave count",
        "Interval (ms)",
        "Strength (%)",
        "Decay (%)",
        "Wave blending",
        "Wave color",
        "Palette position (%)",
        "Beat response (%)",
        "Gain (%)",
        "Threshold (%)",
        "Compression (%)"
    };

    static void show(Window owner) {
        String saved = CoreConfig.fusionLayers;
        var dialog = new Dialog<ButtonType>();
        dialog.initOwner(owner);
        dialog.setTitle("Fusion layers");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        var editor = new FusionDialog();
        dialog.getDialogPane().setContent(editor.content());
        var timer = new Timeline(new KeyFrame(Duration.millis(150), e ->
                editor.meters.forEach((layer,label) -> label.setText("Over 100%   " + layer.overload()/10.0 + "%"))));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
        try {
            if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK)
                CoreConfig.fusionLayers = saved;
        } finally {
            timer.stop();
            FusionSettings.solo = -1;
        }
    }

    VBox content() {
        var reset = new Button("Restore defaults");
        reset.setOnAction(e -> {
            FusionSettings.solo = -1;
            expanded = null;
            settings = new FusionSettings();
            publishAndRebuild();
        });
        var gap = new Region();
        HBox.setHgrow(gap,Priority.ALWAYS);
        for (int i=0;i<MODES.length;i++) {
            var item = new MenuItem(MODES[i]);
            int mode = FusionSettings.modeAt(i);
            item.setOnAction(e -> {
                settings.add(mode);
                publishAndRebuild();
            });
            add.getItems().add(item);
        }
        var actions = new HBox(10,advanced,gap,add,reset);
        actions.setAlignment(Pos.CENTER_LEFT);
        var hint = new Label("The first active layer is the base. Layers below it are applied in order.\n"
                + "Advanced blending includes masks. Solo shows mask transmission in grayscale.");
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
        meters.clear();
        add.setDisable(settings.layers.length>=FusionSettings.LIMIT);
        var names = PaletteBook.current().names();
        for (int i=0;i<settings.layers.length;i++) {
            var layer = settings.layers[i];
            var enabled = new CheckBox((i+1)+"   "+MODES[FusionSettings.indexOfMode(layer.mode)]);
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
            blend.getItems().addAll("Normal","Add","Screen","Multiply","Lighten","Brightness Mask","Inverse Mask");
            blend.getSelectionModel().select(layer.blend);
            blend.setPrefWidth(150);
            blend.getSelectionModel().selectedIndexProperty().addListener((o,a,b) -> {
                if (b.intValue()<0) return;
                boolean mask=layer.isMask();
                settings.setBlend(layer,b.intValue());
                settings.save();
                if (mask!=layer.isMask()) {
                    expanded=layer;
                    rebuild();
                }
            });
            if (!layer.isMask()) blend.visibleProperty().bind(advanced.selectedProperty());
            int index = i;
            var edit = new Button(expanded==layer ? "Hide settings" : "⚙ Settings");
            edit.setOnAction(e -> {
                expanded = expanded==layer ? null : layer;
                rebuild();
            });
            var solo = new ToggleButton("Solo");
            solo.setSelected(FusionSettings.solo==layer.id);
            solo.setOnAction(e -> {
                FusionSettings.solo = solo.isSelected() ? layer.id : -1;
                rebuild();
            });
            var duplicate = new Button("Duplicate");
            duplicate.setDisable(settings.layers.length>=FusionSettings.LIMIT);
            duplicate.setOnAction(e -> {
                settings.duplicate(index);
                publishAndRebuild();
            });
            var remove = new Button("Remove");
            remove.setDisable(settings.layers.length==1);
            remove.setOnAction(e -> {
                settings.remove(index);
                publishAndRebuild();
            });
            var tools = new HBox(8,edit,solo,duplicate,remove);
            tools.setAlignment(Pos.CENTER_LEFT);
            if (layer.options.visible(Key.GAIN)) {
                var meter = new Label();
                meters.put(layer,meter);
                tools.getChildren().add(meter);
            }
            rows.getChildren().add(new VBox(6,top,new HBox(8,palette,blend),tools));
            if (layer.isMask()) rows.getChildren().add(maskControls(layer));
            if (expanded==layer) rows.getChildren().add(parameters(layer));
            if (i+1 < settings.layers.length) rows.getChildren().add(new Separator());
        }
    }

    private VBox maskControls(Layer layer) {
        var box=new VBox(6);
        var target=new ComboBox<String>();
        var ids=settings.targets();
        target.getItems().add("All layers above");
        target.getSelectionModel().select(0);
        for (int i=1;i<ids.length;i++) {
            int index=settings.indexOf(ids[i]);
            target.getItems().add((index+1)+"   "+MODES[FusionSettings.indexOfMode(settings.layers[index].mode)]);
            if (ids[i]==layer.target) target.getSelectionModel().select(i);
        }
        target.setOnAction(e -> {
            int index=target.getSelectionModel().getSelectedIndex();
            if (index<0) return;
            layer.target=ids[index];
            settings.save();
        });
        var label=new Label("Mask target");
        label.setLabelFor(target);
        label.setPrefWidth(190);
        target.setPrefWidth(220);
        box.getChildren().add(new HBox(8,label,target));
        if (expanded==layer) {
            box.getChildren().addAll(
                    maskSlider("Minimum light (%)",100,layer.minimum,v -> layer.minimum=v),
                    maskSlider("Contrast (%)",300,layer.contrast,v -> layer.contrast=v),
                    maskSlider("Smoothing radius (LEDs)",24,layer.smoothing,v -> layer.smoothing=v));
        }
        return box;
    }

    private HBox maskSlider(String title,int maximum,int value,java.util.function.IntConsumer change) {
        var label=new Label(title);
        label.setPrefWidth(190);
        var slider=new Slider(0,maximum,value);
        label.setLabelFor(slider);
        slider.setBlockIncrement(1);
        slider.setPrefWidth(220);
        var text=new Label();
        text.textProperty().bind(slider.valueProperty().asString("%.0f"));
        slider.valueProperty().addListener((o,a,b) -> {
            change.accept((int)Math.round(b.doubleValue()));
            settings.save();
        });
        return new HBox(8,label,slider,text);
    }

    private VBox parameters(Layer layer) {
        var box = new VBox(6);
        var copy = new Button("Copy from standalone mode");
        copy.setOnAction(e -> {
            layer.copyFromMode();
            publishAndRebuild();
        });
        var reset = new Button("Reset parameters");
        reset.setOnAction(e -> {
            layer.reset();
            publishAndRebuild();
        });
        box.getChildren().add(effect(layer.mode) ? reset : new HBox(8,copy,reset));
        for (Key key : Key.values()) {
            if (!layer.options.visible(key)) continue;
            String name = LABELS[key.ordinal()];
            if ((layer.mode==STROBE) && key==Key.TRAVEL) name="Minimum gap (ms)";
            if ((layer.mode==STROBE) && key==Key.INTERVAL) name="Flash duration (ms)";
            if ((layer.mode==STARFIELD || layer.mode==SPECTRAL_COMETS) && key==Key.WIDTH) name="Density (%)";
            if ((layer.mode==MUSIC_GRADIENT) && key==Key.LIFE) name="Smoothing (ms)";
            var label = new Label(name);
            label.setPrefWidth(190);
            var row = new HBox(8,label);
            row.setAlignment(Pos.CENTER_LEFT);
            String[] items = switch (key) {
                case GRADIENT -> new String[]{"Start to end","Center to edges","Edges to center"};
                case INVERT -> new String[]{"Off","On"};
                case REACTION -> new String[]{"Off","Brightness","Palette shift","Both"};
                case TYPE -> new String[]{"Classic","Multiple Waves","Shockwave","Pulse","Ripple"};
                case DIRECTION -> new String[]{"Start to end","End to start","From center","To center","Random origin","Room center","Point in room"};
                case SPEED -> new String[]{"Manual","BPM Sync"};
                case SYNC -> new String[]{"½","1","2","4","8"};
                case STRIDE -> new String[]{"Every beat","Every 2nd beat","Every 3rd beat","Every 4th beat","Every 8th beat"};
                case MIX -> new String[]{"Screen","Add","Lighten"};
                case COLOR -> new String[]{"Position","Fixed","Random per beat","Beat strength","Sequence"};
                default -> null;
            };
            int current = layer.options.get(key);
            if (items!=null) {
                var choice = new ComboBox<String>();
                choice.getItems().addAll(items);
                choice.setPrefWidth(220);
                choice.getSelectionModel().select(current);
                choice.setOnAction(e -> {
                    layer.options.set(key,choice.getSelectionModel().getSelectedIndex());
                    publishAndRebuild();
                });
                row.getChildren().add(choice);
            } else {
                var slider = new Slider(layer.options.min(key),key.max,current);
                slider.setPrefWidth(220);
                slider.setBlockIncrement(1);
                var value = new Label();
                value.textProperty().bind(slider.valueProperty().asString("%.0f"));
                slider.valueProperty().addListener((o,a,b) -> {
                    layer.options.set(key,(int)Math.round(b.doubleValue()));
                    settings.save();
                });
                row.getChildren().addAll(slider,value);
            }
            box.getChildren().add(row);
        }
        return box;
    }
}
