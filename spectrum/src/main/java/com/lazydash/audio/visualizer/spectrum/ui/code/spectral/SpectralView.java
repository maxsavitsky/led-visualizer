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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class SpectralView extends GridPane {
    private static final Logger LOGGER = LoggerFactory.getLogger(SpectralView.class);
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
        WindowProperty.paletteIndex.set(frame == null ? -1 : frame.paletteIndex());
        preview.draw(frame, getScene().getHeight());
        this.setHgap(CoreConfig.barGap);

        if (frequencyBarList.size() != frequencyViewList.size()) {
            createBars(frequencyBarList);
            updateBars(frequencyBarList);
            LOGGER.info("create bars: " + frequencyBarList.size());

        } else {
            updateBars(frequencyBarList);
//            LOGGER.info("update bars");
        }
    }

    private void updateBars(List<FrequencyBar> frequencyBarList) {
        for (int i = 0; i < frequencyViewList.size(); i++) {
            FrequencyView frequencyView = frequencyViewList.get(i);
            FrequencyBar frequencyBar = frequencyBarList.get(i);

            frequencyView.setHzValue(frequencyBar.getHz());

            var color = frequencyBar.getColor();
            frequencyView.getRectangle().setFill(frame != null && frame.isRgb()
                    ? StripPreview.color(frame.barColor(i, frequencyBarList.size())) : Color.hsb(
                    color.hue(), color.saturation(), color.brightness(), color.opacity()));
            // rounding is needed because of the subpixel rendering
            frequencyView.getRectangle().setHeight(Math.round(frequencyBar.getHeightRatio() * Math.max(0, getHeight() - CoreConfig.hzLabelHeight)));

            int rectangleWidth = (int) (this.getWidth() / frequencyViewList.size()) - CoreConfig.barGap;
            frequencyView.getRectangle().setWidth(Math.max(0, rectangleWidth));
        }
    }

    private void createBars(List<FrequencyBar> frequencyBarList) {
        frequencyViewList.clear();
        this.getChildren().clear();

        for (int i = 0; i < frequencyBarList.size(); i++) {
            FrequencyView frequencyView = new FrequencyView();
            frequencyViewList.add(frequencyView);

            this.add(frequencyView.getRectangle(), i, 0);
            this.add(frequencyView.getHzLabel(), i, 1);

            GridPane.setValignment(frequencyView.getRectangle(), VPos.BOTTOM);
            GridPane.setHalignment(frequencyView.getHzLabel(), HPos.CENTER);
        }
    }
}
