package com.lazydash.audio.visualizer.spectrum.core;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.PipedInputStream;
import java.io.InputStream;
import java.net.SocketException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class TarsosAudioEngineTest {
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
