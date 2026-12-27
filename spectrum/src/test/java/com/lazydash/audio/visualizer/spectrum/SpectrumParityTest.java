package com.lazydash.audio.visualizer.spectrum;

import be.tarsos.dsp.io.jvm.JVMAudioInputStream;
import com.lazydash.audio.visualizer.spectrum.core.algorithm.FrequencyBarsColorCalculator;
import com.lazydash.audio.visualizer.spectrum.core.audio.TarsosCoreAudioEngine;
import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;
import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer;
import org.junit.Test;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.Assert.*;

public class SpectrumParityTest {
    @Test public void samePcmProducesSameHuesOnDesktopAndAndroid() {
        int mode = CoreConfig.barsColorMode;
        int octave = CoreConfig.octave, threshold = CoreConfig.signalThreshold;
        int smoothness = CoreConfig.timeFilterSize, gap = CoreConfig.barGap;
        double height = CoreConfig.maxBarHeight;
        try {
            CoreConfig.useStripSpectrum();
            compareSpectrum();
            CoreConfig.barsColorMode = StripRenderer.HARMONIC;
            compareSpectrum();
            CoreConfig.barsColorMode = StripRenderer.FREQUENCY;
            compareSpectrum();
            CoreConfig.barsColorMode = StripRenderer.AURORA;
            compareSpectrum();
            CoreConfig.barsColorMode = StripRenderer.CINEMATIC;
            compareSpectrum();
            CoreConfig.barsColorMode = StripRenderer.FLUID;
            compareSpectrum();
            CoreConfig.barsColorMode = StripRenderer.FUSION;
            compareSpectrum();
        } finally {
            CoreConfig.barsColorMode = mode;
            CoreConfig.octave = octave;
            CoreConfig.signalThreshold = threshold;
            CoreConfig.timeFilterSize = smoothness;
            CoreConfig.maxBarHeight = height;
            CoreConfig.barGap = gap;
        }
    }

    private void compareSpectrum() {
        for (int hz : new int[]{0, 440, 880}) {
            var desktop = new FrequencyBarsFFTService(new FrequencyBarsColorCalculator());
            var mobile = new FrequencyBarsFFTService();
            var engine = new TarsosCoreAudioEngine();
            engine.getFttListenerList().add(desktop);
            engine.getFttListenerList().add(mobile);
            var pcm = ByteBuffer.allocate(4320 * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < 4320; i++) {
                pcm.putShort((short) (4000 * Math.sin(2 * Math.PI * hz * i / 48000)));
            }
            var input = new AudioInputStream(new ByteArrayInputStream(pcm.array()),
                    new AudioFormat(48000, 16, 1, true, false), 4320);
            engine.start(new JVMAudioInputStream(input), 48000);
            var expected = desktop.getFrequencyBarList();
            var actual = mobile.getFrequencyBarList();
            assertEquals(296, expected.size());
            if (StripRenderer.rgbMode(CoreConfig.barsColorMode)) {
                var rgb = new StripRenderer().render(expected, 0).rgb();
                assertArrayEquals(rgb, new StripRenderer().render(actual, 0).rgb());
                assertEquals(hz == 0, java.util.Arrays.equals(rgb, new byte[852]));
            }
            assertEquals(expected.size(), actual.size());
            for (int i = 0; i < actual.size(); i++) {
                assertEquals(expected.get(i).getHz(), actual.get(i).getHz(), 0);
                assertEquals(expected.get(i).getColorHue(), actual.get(i).getColorHue(), 0);
            }
        }
    }
}
