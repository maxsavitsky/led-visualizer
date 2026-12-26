package com.lazydash.audio.visualizer.spectrum;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.TarsosAudioEngine;
import com.lazydash.audio.visualizer.spectrum.core.algorithm.FrequencyBarsColorCalculator;
import com.lazydash.audio.visualizer.spectrum.core.strip.MoodPalette;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import py4j.GatewayServer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.io.IOException;
import java.io.PipedInputStream;
import java.util.concurrent.TimeUnit;

public class MusicMoodRecognition {

    private static final Logger LOGGER = LoggerFactory.getLogger(MusicMoodRecognition.class);

    private final FrequencyBarsColorCalculator barsColorCalculator;
    private final TarsosAudioEngine tarsosAudioEngine;
    private static final int BUFFER_SIZE = 1024 * 1024;
    private final PipedInputStream pipedInputStream = new PipedInputStream(BUFFER_SIZE);

    public MusicMoodRecognition(FrequencyBarsColorCalculator barsColorCalculator, TarsosAudioEngine tarsosAudioEngine) {
        this.barsColorCalculator = barsColorCalculator;
        this.tarsosAudioEngine = tarsosAudioEngine;

        tarsosAudioEngine.setSplittedInputStream(pipedInputStream, BUFFER_SIZE);
    }

    public PipedInputStream getPipedInputStream() {
        return pipedInputStream;
    }

    public void newColorDetected(int red, int green, int blue) {
        LOGGER.info("rgb received: {}, {}, {}", red, green, blue);
        barsColorCalculator.setNextColor(Color.rgb(red, green, blue));
        MoodPalette.publish(red << 16 | green << 8 | blue);
    }

    public void log(String message) {
        LOGGER.info(message);
    }

    public Reader getReader() {
        AudioInputStream sourceStream = new AudioInputStream(pipedInputStream, TarsosAudioEngine.getAudioFormat(), AudioSystem.NOT_SPECIFIED);
        AudioFormat audioFormat = new AudioFormat(8000, 16, 1, true, false);
        var stream = AudioSystem.getAudioInputStream(audioFormat, sourceStream);
        return new Reader(stream);
    }

    public boolean showWindow() {
        return CoreConfig.barsColorMode == 1 && CoreConfig.showColorMapWindow;
    }

    private final Thread worker = new Thread(this::run, "Mood recognition");

    public void start() {
        worker.start();
    }

    public void stop() {
        worker.interrupt();
    }

    private void run() {
        LOGGER.info("Waiting for stream...");
        try {
            tarsosAudioEngine.getCountDownLatch().await();
        } catch (InterruptedException stoppedBeforeAudio) {
            return;
        }

        GatewayServer server = new GatewayServer(this);
        server.start();
        try {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            Process python = new ProcessBuilder("python", "main.py")
                    .directory(new File("color_your_music_mood"))
                    .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
            try {
                LOGGER.info("Mood recognition exited with code {}", python.waitFor());
            } catch (InterruptedException stopping) {
                // Keep Py4J available while Python reads EOF and closes its connection.
                try {
                    if (!python.waitFor(3, TimeUnit.SECONDS)) {
                        LOGGER.warn("Mood recognition did not exit after audio stopped");
                        python.destroyForcibly();
                    }
                } catch (InterruptedException interrupted) {
                    python.destroyForcibly();
                    Thread.currentThread().interrupt();
                }
            }
        } catch (IOException e) {
            LOGGER.error("Cannot start mood recognition", e);
        } finally {
            MoodPalette.clear();
            server.shutdown();
        }
    }

    static class Reader {

        private final AudioInputStream stream;

        public Reader(AudioInputStream stream) {
            this.stream = stream;
        }

        public byte[] read(int frames) throws IOException {
            int bytesCount = frames * stream.getFormat().getFrameSize();
            return stream.readNBytes(bytesCount);
        }

    }

}
