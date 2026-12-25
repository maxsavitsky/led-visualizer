package com.maxsavitsky.visualizer.datasender;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class LedDataSenderService {

    private static final String HOST = System.getProperty("led.host", "192.168.100.60");
    private static final int PORT = Integer.getInteger("led.stream.port", 81);
    private static final byte[] STOP = {0, 1, (byte) 254};

    public static final int DEFAULT_FPS = 30;

    private final int fps;
    private final InetSocketAddress endpoint;
    private final Consumer<Boolean> connectionChanged;
    private Boolean connected;
    private long retryAt;
    private boolean stopWritten;
    private final ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor();

    private boolean previousSilent;

    private final FrequencyBarsFFTService frequencyBarsFFTService;
    private Socket socket;
    private boolean isSocketSetManually = false;

    private final ScheduledExecutorService scheduledExecutorService = Executors.newSingleThreadScheduledExecutor();

    public LedDataSenderService(FrequencyBarsFFTService frequencyBarsFFTService){
        this(frequencyBarsFFTService, DEFAULT_FPS);
    }

    public LedDataSenderService(FrequencyBarsFFTService frequencyBarsFFTService, int fps) {
        this(frequencyBarsFFTService, fps, new InetSocketAddress(HOST, PORT), ignored -> {});
    }

    public LedDataSenderService(FrequencyBarsFFTService service, int fps,
                                InetSocketAddress endpoint, Consumer<Boolean> connectionChanged) {
        if (fps < 1 || fps > 1000) throw new IllegalArgumentException("Invalid frame rate");
        if (endpoint.getPort() == 80) throw new IllegalArgumentException("Control port cannot stream");
        this.frequencyBarsFFTService = service;
        this.fps = fps;
        this.endpoint = endpoint;
        this.connectionChanged = connectionChanged;
    }

    @Deprecated
    public void setSocket(Socket socket){
        if (socket.getPort() == 80) throw new IllegalArgumentException("Control port cannot stream");
        this.socket = socket;
        isSocketSetManually = true;
    }

    public void start(){
        scheduledExecutorService.scheduleAtFixedRate(this::send, 1000, 1000 / fps, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (!stopAndReport()) System.err.println("Could not write LED visualization stop");
    }

    /** Blocks until the stop was written or failed. The protocol has no acknowledgement. */
    public synchronized boolean stopAndReport() {
        if (scheduledExecutorService.isShutdown()) return stopWritten;
        scheduledExecutorService.shutdownNow();
        try {
            if (!isSocketSetManually && connected != null) sendBytes(STOP);
            stopWritten = true;
        } catch (IOException e) {
            stopWritten = false;
        } finally {
            if (!isSocketSetManually) closeSocket();
            watchdog.shutdownNow();
        }
        return stopWritten;
    }

    private void updateConnection(boolean value) {
        if (connected == null || connected != value) {
            connected = value;
            connectionChanged.accept(value);
        }
    }

    private synchronized void send(){
        if (scheduledExecutorService.isShutdown()) return;
        if (Boolean.FALSE.equals(connected) && System.nanoTime() - retryAt < 0) return;
        List<FrequencyBar> list = frequencyBarsFFTService.getFrequencyBarList();
        if(list.isEmpty()) return;
        int sz = Math.min(CoreConfig.ledCount, list.size());
        byte[] bytes = new byte[5 + sz];
        int len = bytes.length - 2;
        bytes[0] = (byte) (len >> 8);
        bytes[1] = (byte) (len & 0xFF);
        bytes[2] = (byte) CoreConfig.barsColorMode; // color mode
        // args
        bytes[3] = (byte) (255 * (CoreConfig.barsColorMode == 0 ? 0 : list.get(0).getColorHue() / 360)); // hue
        bytes[4] = (byte) (255 * (CoreConfig.barsColorMode == 0 ? 1.0 : list.get(0).getColorSaturation())); // saturation
        boolean areAllEmpty = true;
        for(int i = 0; i < sz; i++){
            var bar = list.get(i);
            byte value = 0;
            if (CoreConfig.barsColorMode == 0) {
                var hueVal = bar.getColorHue() / 360.0;
                value = (byte) (hueVal * 255);
            } else if (CoreConfig.barsColorMode == 1) {
                value = (byte) (bar.getHeightRatio() * 255);
            }
            bytes[5 + i] = value;
            areAllEmpty &= bar.getHeightRatio() <= 0.02;
        }
        if (areAllEmpty && previousSilent) return; // just skip
        try {
            sendBytes(bytes);
            previousSilent = areAllEmpty;
            updateConnection(true);
        } catch (IOException e) {
            if (isSocketSetManually) throw new RuntimeException(e);
            closeSocket();
            retryAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            updateConnection(false);
        }
    }

    private void sendBytes(byte[] bytes) throws IOException {
        if (socket == null) {
            socket = new Socket();
            socket.setKeepAlive(true);
            socket.connect(endpoint, 1500);
            socket.setTcpNoDelay(true);
        }
        if (isSocketSetManually) {
            socket.getOutputStream().write(bytes);
            return;
        }
        Socket current = socket;
        // SO_TIMEOUT only bounds reads. Close a stalled write from another thread.
        var timeout = watchdog.schedule(() -> {
            try {
                current.close();
            } catch (IOException ignored) {
            }
        }, 1500, TimeUnit.MILLISECONDS);
        try {
            current.getOutputStream().write(bytes);
        } finally {
            timeout.cancel(false);
        }
    }

    private void closeSocket() {
        if (socket == null) return;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
        socket = null;
    }
}
