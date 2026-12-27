package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.strip.ColorGradient;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteBook;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteDraft;
import com.lazydash.audio.visualizer.spectrum.core.strip.PaletteFile;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Window;
import java.util.Locale;

final class PaletteEditor {
    private final PaletteBook book = PaletteBook.current();
    private final PaletteDraft draft;
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final TextField name = new TextField();
    private final Canvas strip = new Canvas(460, 66);
    private final ColorPicker picker = new ColorPicker();
    private final Label status = new Label();
    private final Label error = new Label();
    private final TextField hex = new TextField();
    private final Slider position = new Slider(0, 1000, 0);
    private final Button add = new Button("Add"), remove = new Button("Remove");
    private final int index;
    private boolean syncing;

    PaletteEditor(Window owner, int source, boolean editing, boolean blank) {
        this(owner, editing ? source : -1, blank
                ? new PaletteFile("New palette", new ColorGradient(new double[]{0}, new int[]{0x00adff}))
                : PaletteFile.selected(source));
    }

    PaletteEditor(Window owner, int index, PaletteFile file) {
        this.index = index;
        draft = new PaletteDraft(file.gradient());
        name.setText(index >= 0 ? file.name() : book.unique(file.name()));
        dialog.initOwner(owner);
        dialog.setTitle("Palette editor");
        var pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        var reverse = new Button("Reverse");
        var even = new Button("Space evenly");
        hex.setPrefColumnCount(8);
        pane.setContent(new VBox(10, new Label("Palette name"), name, strip,
                new HBox(8, add, remove, reverse, even), status, position,
                new HBox(8, new Label("RGB / HSV"), picker, new Label("HEX"), hex), error));
        strip.setOnMousePressed(e -> { draft.select((e.getX()-10)/440); refresh(); });
        strip.setOnMouseDragged(e -> { draft.move((e.getX()-10)/440); refresh(); });
        add.setOnAction(e -> { draft.add(); refresh(); });
        remove.setOnAction(e -> { draft.remove(); refresh(); });
        reverse.setOnAction(e -> { draft.reverse(); refresh(); });
        even.setOnAction(e -> { draft.distribute(); refresh(); });
        position.valueProperty().addListener((o, a, b) -> {
            if (!syncing) { draft.move(b.doubleValue()/1000); refresh(); }
        });
        picker.setOnAction(e -> {
            if (syncing) return;
            Color c = picker.getValue();
            draft.color((int) Math.round(c.getRed()*255) << 16 | (int) Math.round(c.getGreen()*255) << 8
                    | (int) Math.round(c.getBlue()*255));
            refresh();
        });
        name.textProperty().addListener((o, a, b) -> validate());
        hex.textProperty().addListener((o, a, b) -> {
            if (syncing) return;
            if (b.matches("#?[a-fA-F0-9]{6}")) {
                draft.color(Integer.parseInt(b.replace("#", ""), 16));
                refresh();
            } else validate();
        });
    }

    void show() {
        try {
            refresh();
            if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK)
                book.save(index, name.getText(), draft.snapshot());
        } finally {
            PaletteBook.preview(null);
        }
    }

    private void validate() {
        String message = !book.available(name.getText(), index) ? "Choose a unique name (1–64 characters, no |)."
                : !hex.getText().matches("#?[a-fA-F0-9]{6}") ? "Enter six hexadecimal digits." : "";
        error.setText(message);
        dialog.getDialogPane().lookupButton(ButtonType.OK).setDisable(!message.isEmpty());
    }

    private static Color color(int rgb) { return Color.rgb(rgb >> 16, rgb >> 8 & 255, rgb & 255); }

    private void refresh() {
        syncing = true;
        int selected = draft.selected();
        int rgb = draft.rgb(selected);
        position.setValue(draft.position(selected)*1000);
        picker.setValue(color(rgb));
        String value = String.format(Locale.ROOT, "#%06X", rgb);
        if (!hex.getText().equalsIgnoreCase(value)) hex.setText(value);
        status.setText(String.format(Locale.ROOT, "Stop %d of %d     Position %.1f%%",
                selected+1, draft.size(), draft.position(selected)*100));
        add.setDisable(draft.size() == 16);
        remove.setDisable(draft.size() == 1);
        var gradient = draft.snapshot();
        PaletteBook.preview(gradient);
        var g = strip.getGraphicsContext2D();
        g.clearRect(0, 0, 460, 66);
        for (int x = 0; x <= 440; x++) {
            g.setFill(color(gradient.color(x/440.0, 1)));
            g.fillRect(10+x, 0, 1, 42);
        }
        for (int i = 0; i < draft.size(); i++) {
            double x = 10 + draft.position(i)*440;
            g.setFill(i == selected ? Color.DODGERBLUE : Color.GRAY);
            g.fillOval(x-10, 36, 20, 20);
            g.setFill(color(draft.rgb(i)));
            g.fillOval(x-6, 40, 12, 12);
        }
        syncing = false;
        validate();
    }
}
