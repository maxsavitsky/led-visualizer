package com.lazydash.audio.visualizer.spectrum.system.config;

import com.lazydash.audio.visualizer.spectrum.core.strip.ColorGradient;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;

public class WindowProperty {
    public static final ObjectProperty<com.lazydash.audio.visualizer.spectrum.core.strip.AutoPlayer.Status> autoStatus = new SimpleObjectProperty<>();
    public static final ObjectProperty<ColorGradient> moodColors = new SimpleObjectProperty<>();
    public static final javafx.beans.property.StringProperty tempo = new javafx.beans.property.SimpleStringProperty("— BPM");
    public static final IntegerProperty overLimitTenths = new SimpleIntegerProperty();
    public static final IntegerProperty paletteIndex = new SimpleIntegerProperty(-1);
    public static ReadOnlyDoubleProperty widthProperty;
    public static ReadOnlyDoubleProperty heightProperty;
}
