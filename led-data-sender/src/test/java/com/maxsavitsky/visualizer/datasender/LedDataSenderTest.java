package com.maxsavitsky.visualizer.datasender;

import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;
import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer;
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

    @Test
    void fullRgbOnlyAndBigEndianSequence() {
        assertThrows(IllegalArgumentException.class, () -> LedDataSenderService.rgbPacket(new byte[851], 1));
        assertThrows(IllegalArgumentException.class, () -> LedDataSenderService.rgbPacket(new byte[853], 1));
        var payload = new byte[852];
        payload[851] = -1;
        var packet = LedDataSenderService.rgbPacket(payload, 0x1234);
        assertEquals(857, packet.length);
        assertArrayEquals(new byte[]{3, 87, 2, 18, 52}, java.util.Arrays.copyOf(packet, 5));
        assertEquals(-1, packet[856]);
        assertArrayEquals(new byte[]{3, 87, 2, 0, 0},
                java.util.Arrays.copyOf(LedDataSenderService.rgbPacket(payload, 65536), 5));
    }

    @Test
    void rgbReprobesAfterResetAndKeepsSequence() throws Exception {
        try (var server = new ServerSocket(0)) {
            server.setSoTimeout(5000);
            var events = new LinkedBlockingQueue<Boolean>();
            var sender = new LedDataSenderService(new FrequencyBarsFFTService(), 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), events::add);
            byte[] rgb = new byte[852];
            rgb[0] = 17;
            sender.useRgb(() -> rgb);
            sender.start();
            try {
                for (int i = 0; i < 2; i++) {
                    try (var peer = server.accept()) {
                        peer.setSoTimeout(3000);
                        var input = new DataInputStream(peer.getInputStream());
                        assertArrayEquals(new byte[]{0, 1, -4}, input.readNBytes(3));
                        peer.getOutputStream().write(new byte[]{0, 4, 2, 0, 0, 0});
                        assertEquals(855, input.readUnsignedShort());
                        assertEquals(2, input.readUnsignedByte());
                        int number = input.readUnsignedShort();
                        if (i == 0) assertEquals(0, number);
                        else assertTrue(number > 0);
                        assertArrayEquals(rgb, input.readNBytes(852));
                        assertEquals(true, events.poll(2, TimeUnit.SECONDS));
                        if (i == 0) peer.setSoLinger(true, 0);
                        else {
                            assertTrue(sender.stopAndReport());
                            var rest = input.readAllBytes();
                            assertArrayEquals(new byte[]{0, 1, -2},
                                    java.util.Arrays.copyOfRange(rest, rest.length - 3, rest.length));
                        }
                    }
                    if (i == 0) assertEquals(false, events.poll(2, TimeUnit.SECONDS));
                }
            } finally {
                sender.stop();
            }
        }
    }

    @Test
    void oldFirmwareReceivesOnlyProbe() throws Exception {
        try (var server = new ServerSocket(0)) {
            server.setSoTimeout(4000);
            var events = new LinkedBlockingQueue<Boolean>();
            var sender = new LedDataSenderService(new FrequencyBarsFFTService(), 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), events::add);
            sender.useRgb(() -> new byte[852]);
            sender.start();
            try (var peer = server.accept()) {
                peer.setSoTimeout(3000);
                assertArrayEquals(new byte[]{0, 1, -4}, peer.getInputStream().readNBytes(3));
                peer.shutdownOutput();
                assertEquals(false, events.poll(2, TimeUnit.SECONDS));
                assertFalse(sender.stopAndReport());
                assertEquals(-1, peer.getInputStream().read());
            } finally {
                sender.stopAndReport();
            }
        }
    }

    @Test
    void switchBackToSilentSpectrumDoesNotLeaveRgbOnStrip() throws Exception {
        var spectrum = new FrequencyBarsFFTService();
        spectrum.frame(new double[]{440}, new double[]{-100});
        try (var server = new ServerSocket(0)) {
            server.setSoTimeout(4000);
            var sender = new LedDataSenderService(spectrum, 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), ignored -> {});
            sender.start();
            try (var peer = server.accept()) {
                peer.setSoTimeout(3000);
                var input = new DataInputStream(peer.getInputStream());
                byte[] silent = {0, 4, 0, 0, -1, 0};
                assertArrayEquals(silent, input.readNBytes(6));
                var frames = new LinkedBlockingQueue<byte[]>();
                frames.add(new byte[851]);
                frames.add(new byte[852]);
                sender.useRgb(frames::poll);
                assertArrayEquals(new byte[]{0, 1, -4}, input.readNBytes(3));
                peer.getOutputStream().write(new byte[]{0, 4, 2, 0, 0, 0});
                assertEquals(855, input.readUnsignedShort());
                assertEquals(855, input.readNBytes(855).length);
                sender.useSpectrum();
                assertArrayEquals(silent, input.readNBytes(6));
                assertTrue(sender.stopAndReport());
                assertArrayEquals(new byte[]{0, 1, -2}, input.readAllBytes());
            } finally {
                sender.stop();
            }
        }
    }

    @Test
    void livePreviewAndPacketUseTheSameFrameWhileSwitching() throws Exception {
        var spectrum = new FrequencyBarsFFTService();
        int oldMode = CoreConfig.barsColorMode;
        int oldSilence = CoreConfig.harmonicSilence;
        CoreConfig.barsColorMode = 0;
        CoreConfig.harmonicSilence = StripRenderer.DIM;
        spectrum.frame(new double[]{440}, new double[]{-100});
        try (var server = new ServerSocket(0)) {
            server.setSoTimeout(4000);
            var sender = new LedDataSenderService(spectrum, 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), ignored -> {});
            sender.startVisualization();
            try (var peer = server.accept()) {
                peer.setSoTimeout(3000);
                var input = new DataInputStream(peer.getInputStream());
                assertArrayEquals(sender.preview().spectrumPacket(), input.readNBytes(6));
                CoreConfig.barsColorMode = StripRenderer.HARMONIC;
                assertArrayEquals(new byte[]{0, 1, -4}, input.readNBytes(3));
                peer.getOutputStream().write(new byte[]{0, 4, 2, 0, 0, 0});
                assertEquals(855, input.readUnsignedShort());
                assertEquals(2, input.readUnsignedByte());
                assertEquals(0, input.readUnsignedShort());
                assertArrayEquals(sender.preview().rgb(), input.readNBytes(852));
                CoreConfig.barsColorMode = 0;
                for (int i = 0; i < 30; i++) {
                    int size = input.readUnsignedShort();
                    if (size == 4) {
                        assertArrayEquals(new byte[]{0, 0, -1, 0}, input.readNBytes(4));
                        break;
                    }
                    assertEquals(855, size);
                    input.skipNBytes(size);
                }
                assertFalse(sender.preview().isRgb());
                assertTrue(sender.stopAndReport());
                assertArrayEquals(new byte[]{0, 1, -2}, input.readAllBytes());
            } finally {
                sender.stop();
            }
        } finally {
            CoreConfig.barsColorMode = oldMode;
            CoreConfig.harmonicSilence = oldSilence;
        }
    }

    @Test
    void previewKeepsRenderingDuringOfflineRetry() throws Exception {
        int oldMode = CoreConfig.barsColorMode;
        CoreConfig.barsColorMode = StripRenderer.HARMONIC;
        var spectrum = new FrequencyBarsFFTService();
        spectrum.frame(new double[]{440}, new double[]{-100});
        var events = new LinkedBlockingQueue<Boolean>();
        int port;
        try (var unused = new ServerSocket(0)) { port = unused.getLocalPort(); }
        var sender = new LedDataSenderService(spectrum, 30,
                new InetSocketAddress("127.0.0.1", port), events::add);
        sender.startVisualization();
        try {
            assertEquals(false, events.poll(4, TimeUnit.SECONDS));
            var dark = sender.preview();
            assertEquals(0, dark.color(283));
            for (int i = 0; i < 12 && sender.preview().color(283) == 0; i++) {
                spectrum.frame(new double[]{440}, new double[]{-10});
                Thread.sleep(35);
            }
            assertNotEquals(0, sender.preview().color(283));
            assertEquals(0, dark.color(283));
        } finally {
            sender.stopAndReport();
            CoreConfig.barsColorMode = oldMode;
        }
    }

    @Test
    void previewOnlyDoesNotOpenAnyConnection() throws Exception {
        var spectrum = new FrequencyBarsFFTService();
        spectrum.frame(new double[]{440}, new double[]{-5});
        try (var server = new ServerSocket(0)) {
            var sender = new LedDataSenderService(spectrum, 30,
                    new InetSocketAddress("127.0.0.1", server.getLocalPort()), ignored -> {});
            try {
                sender.startPreview();
                server.setSoTimeout(1200);
                assertThrows(java.net.SocketTimeoutException.class, server::accept);
                assertNotNull(sender.preview());
                assertTrue(sender.stopAndReport());
                server.setSoTimeout(100);
                assertThrows(java.net.SocketTimeoutException.class, server::accept);
            } finally {
                sender.stop();
            }
        }
    }
}
