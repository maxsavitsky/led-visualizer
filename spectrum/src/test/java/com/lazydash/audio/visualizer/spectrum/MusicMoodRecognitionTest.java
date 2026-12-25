package com.lazydash.audio.visualizer.spectrum;

import com.lazydash.audio.visualizer.spectrum.core.TarsosAudioEngine;
import org.junit.Test;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;

import static org.junit.Assert.assertArrayEquals;

public class MusicMoodRecognitionTest {
    @Test
    public void returnsFinalSamplesThenEmptyBlockInsteadOfSilence() throws Exception {
        byte[] pcm = {1, 2, 3, 4};
        try (var audio = new AudioInputStream(new ByteArrayInputStream(pcm),
                TarsosAudioEngine.getAudioFormat(), AudioSystem.NOT_SPECIFIED)) {
            var reader = new MusicMoodRecognition.Reader(audio);
            assertArrayEquals(pcm, reader.read(8));
            assertArrayEquals(new byte[0], reader.read(8));
        }
    }
}
