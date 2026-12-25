package com.maxsavitsky.visualizer.datasender;

import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LedDataSenderTest {
    @Test
    void rejectsControlEndpoint() {
        assertThrows(IllegalArgumentException.class, () -> new LedDataSenderService(
                new FrequencyBarsFFTService(), 30, new InetSocketAddress("127.0.0.1", 80), ok -> {}));
    }

    @Test
    void silenceKeepsStreamAndStopIsSentOnce() throws Exception {
        var spectrum = new FrequencyBarsFFTService();
        spectrum.frame(new double[]{440}, new double[]{-100});
        try (var server = new ServerSocket(0)) {
            server.setSoTimeout(4000);
            var events = new LinkedBlockingQueue<Boolean>();
            var sender = new LedDataSenderService(spectrum, 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), events::add);
            sender.start();
            try (var peer = server.accept()) {
                peer.setSoTimeout(3000);
                var input = new DataInputStream(peer.getInputStream());
                assertEquals(true, events.poll(2, TimeUnit.SECONDS));
                assertArrayEquals(new byte[]{0,4,0,0,-1,0}, input.readNBytes(6));
                Thread.sleep(150);
                assertTrue(sender.stopAndReport());
                sender.stop();
                assertArrayEquals(new byte[]{0,1,-2}, input.readAllBytes());
            } finally {
                sender.stop();
            }
        }
    }

    @Test
    void reconnectsAfterResetAndReportsFailedStop() throws Exception {
        var spectrum = new FrequencyBarsFFTService();
        spectrum.frame(new double[]{440}, new double[]{-15});
        try (var server = new ServerSocket(0)) {
            server.setSoTimeout(4000);
            var events = new LinkedBlockingQueue<Boolean>();
            var sender = new LedDataSenderService(spectrum, 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), events::add);
            sender.start();
            try {
                for (int i = 0; i < 2; i++) {
                    try (var peer = server.accept()) {
                        assertEquals(true, events.poll(2, TimeUnit.SECONDS));
                        peer.setSoLinger(true, 0);
                        if (i == 1) server.close();
                    }
                    assertEquals(false, events.poll(2, TimeUnit.SECONDS));
                }
                assertFalse(sender.stopAndReport());
            } finally {
                sender.stop();
            }
        }
    }
}
