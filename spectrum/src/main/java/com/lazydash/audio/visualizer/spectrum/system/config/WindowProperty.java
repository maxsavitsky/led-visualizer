package com.lazydash.audio.visualizer.spectrum.system.config;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;

public class WindowProperty {
    public static final IntegerProperty paletteIndex = new SimpleIntegerProperty(-1);
    public static ReadOnlyDoubleProperty widthProperty;
    public static ReadOnlyDoubleProperty heightProperty;
}
