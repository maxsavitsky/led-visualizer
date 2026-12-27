package com.lazydash.audio.visualizer.spectrum.ui.code.spectral;

import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.system.config.WindowProperty;
import com.maxsavitsky.visualizer.datasender.LedDataSenderService;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripFrame;
import com.lazydash.audio.visualizer.spectrum.core.strip.MoodPalette;
import java.util.concurrent.TimeUnit;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;

public class SpectralView extends GridPane {
    private List<FrequencyView> frequencyViewList = new ArrayList<>();

    public final StripPreview preview = new StripPreview();
    private final LedDataSenderService sender;
    private StripFrame frame;

    public SpectralView(LedDataSenderService sender) {
        this.sender = sender;
        setMinSize(0, 0);
    }

    public void configure() {
        this.setAlignment(Pos.BOTTOM_CENTER);

        RowConstraints rowConstraintsAmplitudes = new RowConstraints();
        rowConstraintsAmplitudes.setVgrow(Priority.NEVER);
        this.getRowConstraints().add(rowConstraintsAmplitudes);

        RowConstraints rowConstraintsHz = new RowConstraints();
        rowConstraintsHz.setMinHeight(CoreConfig.hzLabelHeight);
        this.getRowConstraints().add(rowConstraintsHz);



        WindowProperty.heightProperty.addListener((observable, oldValue, newValue) -> {
            CoreConfig.maxBarHeight = Math.max(1, newValue.intValue() - CoreConfig.hzLabelHeight);
        });

        WindowProperty.widthProperty.addListener((observable, oldValue, newValue) -> {
            this.setPrefWidth(newValue.doubleValue());
            frequencyViewList.forEach(frequencyView -> {
                int rectangleWidth = (int) (this.getWidth() / frequencyViewList.size()) - CoreConfig.barGap;
                frequencyView.getRectangle().setWidth(Math.max(0, rectangleWidth));
            });
        });
    }

    public void updateState(List<FrequencyBar> frequencyBarList) {
        frame = sender.preview();
        WindowProperty.moodColors.set(MoodPalette.detected(CoreConfig.moodScheme,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime())));
        WindowProperty.autoStatus.set(com.lazydash.audio.visualizer.spectrum.core.strip.AutoPlayer.status());
        WindowProperty.paletteIndex.set(frame == null ? -1 : frame.paletteIndex());
        WindowProperty.tempo.set(frame == null || frame.bpm == 0 ? "— BPM"
                : frame.bpm + " BPM   ·   " + frame.beatConfidence + "% stability");
        WindowProperty.overLimitTenths.set(frame == null ? 0 : frame.overLimitTenths(CoreConfig.barsColorMode));
        preview.draw(frame, getScene().getHeight());
        boolean effect = CoreConfig.effectChart();
        setSnapToPixel(!effect);
        // Match the ten-pixel margins and fractional pitch of the linear strip preview.
        double pitch = Math.max(0, getWidth() - 20) / CoreConfig.MAX_LED_COUNT;
        setHgap(effect ? Math.min(CoreConfig.barGap, Math.max(0, pitch - 1)) : CoreConfig.barGap);
        int count = effect ? CoreConfig.MAX_LED_COUNT : frequencyBarList.size();
        if (count != frequencyViewList.size()) createBars(count);
        for (int i = 0; i < count; i++) {
            FrequencyView view = frequencyViewList.get(i);
            var rectangle = view.getRectangle();
            double height;
            if (effect) {
                view.getHzLabel().setText("");
                rectangle.setFill(frame == null ? Color.BLACK : StripPreview.color(frame.color(i)));
                height = frame == null ? 0 : frame.brightness(i);
            } else {
                FrequencyBar bar = frequencyBarList.get(i);
                view.setHzValue(bar.getHz());
                var color = bar.getColor();
                rectangle.setFill(frame != null && frame.isRgb()
                        ? StripPreview.color(frame.barColor(i, count))
                        : Color.hsb(color.hue(), color.saturation(), color.brightness(), color.opacity()));
                height = bar.getHeightRatio();
            }
            rectangle.setHeight(Math.round(height * Math.max(0, getHeight() - CoreConfig.hzLabelHeight)));
            rectangle.setWidth(effect ? pitch - getHgap()
                    : Math.max(0, (int) (getWidth() / count) - CoreConfig.barGap));
        }
    }

    private void createBars(int count) {
        frequencyViewList.clear();
        this.getChildren().clear();

        for (int i = 0; i < count; i++) {
            FrequencyView frequencyView = new FrequencyView();
            frequencyViewList.add(frequencyView);

            this.add(frequencyView.getRectangle(), i, 0);
            this.add(frequencyView.getHzLabel(), i, 1);

            GridPane.setValignment(frequencyView.getRectangle(), VPos.BOTTOM);
            GridPane.setHalignment(frequencyView.getHzLabel(), HPos.CENTER);
        }
    }
}
