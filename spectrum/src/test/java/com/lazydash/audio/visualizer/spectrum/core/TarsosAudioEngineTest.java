package com.lazydash.audio.visualizer.spectrum.core;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.PipedInputStream;
import java.io.InputStream;
import java.net.SocketException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class TarsosAudioEngineTest {
    @Test(timeout = 3000)
    public void stalledMoodReaderCannotBlockAudio() throws Exception {
        var engine = new TarsosAudioEngine();
        try (var mood = new PipedInputStream(4)) {
            engine.setSplittedInputStream(mood, 4);
            byte[] data = {1,2,3,4,5,6,7,8};
            try (var stream = engine.getAudioInputStream(true, new ByteArrayInputStream(data))) {
                assertArrayEquals(new byte[]{1,2,3,4}, stream.readNBytes(4));
                assertArrayEquals(new byte[]{5,6,7,8}, stream.readNBytes(4));
                assertEquals(4, mood.available());
            }
        }
    }

    @Test
    public void moodStreamSurvivesAudioReconnect() throws Exception {
        var engine = new TarsosAudioEngine();
        try (var mood = new PipedInputStream()) {
            engine.setSplittedInputStream(mood);
            for (byte[] pcm : new byte[][]{{1, 2}, {3, 4}}) {
                try (var audio = engine.getAudioInputStream(true, new ByteArrayInputStream(pcm))) {
                    assertArrayEquals(pcm, audio.readAllBytes());
                }
            }
            assertEquals(4, mood.available());
            assertArrayEquals(new byte[]{1, 2, 3, 4}, mood.readNBytes(4));
        }
    }

    @Test
    public void asioConnectionResetEndsCurrentStream() throws Exception {
        var engine = new TarsosAudioEngine();
        var disconnected = new InputStream() {
            @Override
            public int read() throws SocketException {
                throw new SocketException("Connection reset");
            }
        };
        try (var audio = engine.getAudioInputStream(false, disconnected)) {
            assertEquals(-1, audio.read(new byte[8]));
        }
    }
}
