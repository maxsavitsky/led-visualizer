package com.maxsavitsky.visualizer.datasender;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripFrame;
import com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer;
import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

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
    private ScheduledExecutorService renderClock;
    private volatile StripFrame preview;

    /** Generate the preview even while connect() or reconnect backoff delays the sender. */
    public void startVisualization() {
        startPreview();
        start();
    }

    /** Preview without a connection, network retries or a stop command. */
    public synchronized void startPreview() {
        if (renderClock != null || scheduledExecutorService.isShutdown())
            throw new IllegalStateException("Preview already started or stopped");
        var renderer = new StripRenderer();
        renderClock = Executors.newSingleThreadScheduledExecutor();
        renderClock.scheduleAtFixedRate(() -> {
            var next = renderer.render(frequencyBarsFFTService.getFrequencyBarList(), frequencyBarsFFTService.latestBeat(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime()));
            if (next != null) preview = next;
        }, 0, 1000 / fps, TimeUnit.MILLISECONDS);
    }

    public StripFrame preview() { return preview; }

    private Supplier<byte[]> rgbSource;
    private boolean rgbNegotiated;
    private long rgbResumeAt;
    private int sequence;
    private boolean sentFrame;
    private static final byte[] STATUS = {0, 1, (byte) 0xfc};

    private final FrequencyBarsFFTService frequencyBarsFFTService;
    private Socket socket;
    private boolean isSocketSetManually = false;

    private final ScheduledExecutorService scheduledExecutorService = Executors.newSingleThreadScheduledExecutor();

    /** Supply 284 RGB triples in strip order, or null to skip a tick. */
    public synchronized void useRgb(Supplier<byte[]> source) {
        rgbSource = Objects.requireNonNull(source);
        previousSilent = false;
    }

    /** Resume the original height/mood encoder on the same connection. */
    public synchronized void useSpectrum() {
        rgbSource = null;
        previousSilent = false;
    }

    static byte[] rgbPacket(byte[] rgb, int number) {
        if (rgb.length != CoreConfig.MAX_LED_COUNT * 3)
            throw new IllegalArgumentException("Expected 284 RGB triples");
        byte[] packet = new byte[5 + rgb.length];
        int length = packet.length - 2;
        packet[0] = (byte) (length >>> 8);
        packet[1] = (byte) length;
        packet[2] = 2;
        packet[3] = (byte) (number >>> 8);
        packet[4] = (byte) number;
        System.arraycopy(rgb, 0, packet, 5, rgb.length);
        return packet;
    }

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
        if (renderClock != null) renderClock.shutdownNow();
        try {
            if (!isSocketSetManually && sentFrame) sendBytes(STOP);
            if (!sentFrame && Boolean.FALSE.equals(connected)) return false;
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
        try {
            StripFrame frame = preview;
            if (renderClock != null && frame == null) return;
            if (rgbSource != null || (frame != null && frame.isRgb())) {
                // Fixed-rate tasks can run back-to-back after a slow connect or write.
                long started = System.nanoTime();
                if (rgbResumeAt != 0 && started - rgbResumeAt < 0) return;
                byte[] rgb = rgbSource != null ? rgbSource.get() : frame.rgb();
                if (rgb == null) return;
                // A malformed frame must not cancel future scheduled ticks.
                if (rgb.length != CoreConfig.MAX_LED_COUNT * 3) {
                    updateConnection(false);
                    return;
                }
                byte[] packet = rgbPacket(rgb, sequence);
                if (!rgbNegotiated) {
                    readStatus();
                    rgbNegotiated = true;
                }
                sendBytes(packet);
                previousSilent = false;
                sequence = (sequence + 1) & 0xffff;
                long interval = TimeUnit.MILLISECONDS.toNanos(1000 / fps);
                long finished = System.nanoTime();
                rgbResumeAt = (finished - started >= interval ? finished : started) + interval / 2;
            } else if (!sendSpectrum(frame)) {
                return;
            }
            sentFrame = true;
            updateConnection(true);
        } catch (IOException e) {
            if (isSocketSetManually) throw new RuntimeException(e);
            closeSocket();
            retryAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            updateConnection(false);
        }
    }

    private boolean sendSpectrum(StripFrame frame) throws IOException {
        if (frame == null) frame = StripFrame.spectrum(frequencyBarsFFTService.getFrequencyBarList(),
                CoreConfig.barsColorMode, null);
        if (frame == null || (frame.silent() && previousSilent)) return false;
        sendBytes(frame.spectrumPacket());
        previousSilent = frame.silent();
        return true;
    }

    /** Optional diagnostic barrier on the current socket. Returns -1 before RGB. */
    public synchronized int lastProcessedRgb() throws IOException {
        if (socket == null || !rgbNegotiated) return -1;
        try {
            return readStatus();
        } catch (IOException e) {
            if (!isSocketSetManually) {
                closeSocket();
                updateConnection(false);
            }
            throw e;
        }
    }

    private int readStatus() throws IOException {
        sendBytes(STATUS);
        int timeout = socket.getSoTimeout();
        try {
            socket.setSoTimeout(1500);
            DataInputStream input = new DataInputStream(socket.getInputStream());
            if (input.readUnsignedShort() != 4 || input.readUnsignedByte() != 2)
                throw new ProtocolException("Expected RGB888 status");
            int valid = input.readUnsignedByte();
            if (valid > 1) throw new ProtocolException("Invalid RGB888 status");
            int number = input.readUnsignedShort();
            return valid == 0 ? -1 : number;
        } finally {
            socket.setSoTimeout(timeout);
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
        rgbNegotiated = false;
    }
}
