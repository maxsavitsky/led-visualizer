package com.lazydash.audio.visualizer.spectrum.core.algorithm;

import com.lazydash.audio.visualizer.spectrum.core.model.BarColor;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class FrequencyBarsCreator {

    public static List<FrequencyBar> createFrequencyBars(double[] binsHz, double[] amplitudes, Function<FrequencyBar, BarColor> colorCalculator) {
        List<FrequencyBar> frequencyBars = new ArrayList<>(binsHz.length);
        for (int i = 0; i < binsHz.length; i++) {
            FrequencyBar bar = new FrequencyBar(binsHz[i], amplitudes[i]);
            bar.setColor(colorCalculator.apply(bar));
            frequencyBars.add(bar);
        }

        return frequencyBars;
    }
}
