package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.Palette;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.paint.Color;

public class SpectralColorController {
    public ComboBox<String> barsColor, preview, silence, direction;
    public ComboBox<Palette> palette;
    public CheckBox showWindowCheckBox, invert;
    public GridPane harmonic, gradient;
    public Slider radius;
    public Label radiusText;
    public Canvas swatch;

    public void initialize() {
        barsColor.getItems().addAll("Bars' height", "Music mood", "Harmonic Spectrum", "Frequency Gradient");
        direction.getItems().addAll("Start to end", "Center to edges", "Edges to center");
        direction.getSelectionModel().select(valid(direction, CoreConfig.gradientDirection));
        invert.setSelected(CoreConfig.gradientInverted);
        gradient.managedProperty().bind(gradient.visibleProperty());
        preview.getItems().addAll("Strip", "Room");
        palette.getItems().addAll(Palette.values());
        silence.getItems().addAll("Fade to black", "Dim background", "Slow waves");
        barsColor.getSelectionModel().select(valid(barsColor, CoreConfig.barsColorMode));
        preview.getSelectionModel().select(CoreConfig.roomPreview ? 1 : 0);
        palette.getSelectionModel().select(valid(palette, CoreConfig.harmonicPalette));
        silence.getSelectionModel().select(valid(silence, CoreConfig.harmonicSilence));
        radius.setValue(CoreConfig.harmonicRadius);
        showWindowCheckBox.setSelected(CoreConfig.showColorMapWindow);
        harmonic.managedProperty().bind(harmonic.visibleProperty());
        direction.setOnAction(e -> apply());
        invert.setOnAction(e -> apply());
        barsColor.setOnAction(e -> apply());
        preview.setOnAction(e -> apply());
        palette.setOnAction(e -> apply());
        silence.setOnAction(e -> apply());
        showWindowCheckBox.setOnAction(e -> apply());
        radius.valueProperty().addListener((o, a, b) -> apply());
        apply();
    }

    private int valid(ComboBox<?> box, int index) {
        return index >= 0 && index < box.getItems().size() ? index : 0;
    }

    private void apply() {
        CoreConfig.harmonicRadius = (int) Math.round(radius.getValue());
        CoreConfig.harmonicPalette = palette.getSelectionModel().getSelectedIndex();
        CoreConfig.harmonicSilence = silence.getSelectionModel().getSelectedIndex();
        CoreConfig.roomPreview = preview.getSelectionModel().getSelectedIndex() == 1;
        CoreConfig.showColorMapWindow = showWindowCheckBox.isSelected();
        CoreConfig.barsColorMode = barsColor.getSelectionModel().getSelectedIndex();
        CoreConfig.gradientDirection = direction.getSelectionModel().getSelectedIndex();
        CoreConfig.gradientInverted = invert.isSelected();
        boolean frequency = CoreConfig.barsColorMode == StripRenderer.FREQUENCY;
        gradient.setVisible(frequency);
        harmonic.setVisible(frequency || CoreConfig.barsColorMode == StripRenderer.HARMONIC);
        radiusText.setText(CoreConfig.harmonicRadius + " LEDs");
        var gc = swatch.getGraphicsContext2D();
        for (int x = 0; x < swatch.getWidth(); x++) {
            double position = frequency ? StripRenderer.gradientPosition(x, (int) swatch.getWidth(),
                    CoreConfig.gradientDirection, CoreConfig.gradientInverted) : x / (swatch.getWidth() - 1);
            int rgb = palette.getValue().color(position, 1);
            gc.setFill(Color.rgb(rgb >> 16, rgb >> 8 & 255, rgb & 255));
            gc.fillRect(x, 0, 1, swatch.getHeight());
        }
    }
}
