package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteBook;
import com.lazydash.audio.visualizer.spectrum.core.strip.RotationSettings;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Window;
import java.util.ArrayList;

final class RotationDialog {
    static void show(Window owner) {
        var book = PaletteBook.current();
        var settings = RotationSettings.current();
        var dialog = new Dialog<ButtonType>();
        dialog.initOwner(owner);
        dialog.setTitle("Automatic palette rotation");
        var pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        var enabled = new CheckBox("Rotate palettes during capture");
        enabled.setSelected(settings.enabled);
        var order = new ComboBox<String>();
        order.getItems().addAll("In list order", "Random without immediate repeats");
        order.getSelectionModel().select(settings.random ? 1 : 0);
        var interval = new TextField(String.valueOf(settings.interval));
        var fade = new TextField(String.valueOf(settings.fade));
        var fields = new GridPane();
        fields.setHgap(16);
        fields.setVgap(8);
        fields.addRow(0, new Label("Order"), order);
        fields.addRow(1, new Label("Interval (seconds)"), interval);
        fields.addRow(2, new Label("Transition (seconds)"), fade);

        var all = new Button("All");
        var none = new Button("None");
        var count = new Label();
        var error = new Label();
        var choices = new ArrayList<CheckBox>();
        var rows = new VBox(7);
        rows.setPadding(new Insets(8));
        String[] names = book.names();
        for (int i = 0; i < names.length; i++) {
            var box = new CheckBox(names[i]);
            box.setSelected(settings.selected[i]);
            box.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(box, Priority.ALWAYS);
            var sample = new Canvas(112, 14);
            var gc = sample.getGraphicsContext2D();
            for (int x = 0; x < 112; x++) {
                int rgb = book.get(i).color(x / 111.0, 1);
                gc.setFill(Color.rgb(rgb >> 16, rgb >> 8 & 255, rgb & 255));
                gc.fillRect(x, 0, 1, 14);
            }
            rows.getChildren().add(new HBox(10, box, sample));
            choices.add(box);
        }
        var scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(220);
        pane.setContent(new VBox(10, enabled, fields, new HBox(10, all, none, count), scroll, error));
        Runnable validate = () -> {
            settings.enabled = enabled.isSelected();
            for (int i = 0; i < choices.size(); i++) settings.selected[i] = choices.get(i).isSelected();
            count.setText(settings.count() + " of " + choices.size() + " palettes");
            String message = "";
            try {
                settings.interval = Integer.parseInt(interval.getText().trim());
                settings.fade = Integer.parseInt(fade.getText().trim());
                if (settings.interval < 1 || settings.interval > 86400) message = "Interval must be 1–86400 seconds.";
                else if (!settings.validTimes()) message = "Transition must be between zero and the interval.";
                else if (settings.enabled && settings.count() < 2) message = "Select at least two palettes.";
            } catch (NumberFormatException e) {
                message = "Enter times in whole seconds.";
            }
            error.setText(message);
            pane.lookupButton(ButtonType.OK).setDisable(!message.isEmpty());
        };
        all.setOnAction(e -> { choices.forEach(c -> c.setSelected(true)); validate.run(); });
        none.setOnAction(e -> { choices.forEach(c -> c.setSelected(false)); validate.run(); });
        choices.forEach(c -> c.setOnAction(e -> validate.run()));
        enabled.setOnAction(e -> validate.run());
        interval.textProperty().addListener((o, a, b) -> validate.run());
        fade.textProperty().addListener((o, a, b) -> validate.run());
        validate.run();
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            settings.random = order.getSelectionModel().getSelectedIndex() == 1;
            settings.save();
        }
    }
}
