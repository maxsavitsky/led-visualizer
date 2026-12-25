package com.maxsavitsky.visualizer.datasender;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProtocolException;
import java.net.Socket;
import java.util.List;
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
            if (rgbSource != null) {
                // Fixed-rate tasks can run back-to-back after a slow connect or write.
                long started = System.nanoTime();
                if (rgbResumeAt != 0 && started - rgbResumeAt < 0) return;
                byte[] rgb = rgbSource.get();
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
                sequence = (sequence + 1) & 0xffff;
                long interval = TimeUnit.MILLISECONDS.toNanos(1000 / fps);
                long finished = System.nanoTime();
                rgbResumeAt = (finished - started >= interval ? finished : started) + interval / 2;
            } else if (!sendSpectrum()) {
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

    private boolean sendSpectrum() throws IOException {
        List<FrequencyBar> list = frequencyBarsFFTService.getFrequencyBarList();
        int mode = CoreConfig.barsColorMode;
        if (list.isEmpty() || (mode != 0 && mode != 1)) return false;
        int count = Math.min(CoreConfig.ledCount, list.size());
        byte[] bytes = new byte[5 + count];
        int length = bytes.length - 2;
        bytes[0] = (byte) (length >>> 8);
        bytes[1] = (byte) length;
        bytes[2] = (byte) mode;
        bytes[3] = mode == 0 ? 0 : (byte) (255 * (list.get(0).getColorHue() / 360));
        bytes[4] = mode == 0 ? (byte) 255 : (byte) (255 * list.get(0).getColorSaturation());
        boolean silent = true;
        for (int i = 0; i < count; i++) {
            var bar = list.get(i);
            bytes[5 + i] = (byte) ((mode == 0 ? bar.getColorHue() / 360.0 : bar.getHeightRatio()) * 255);
            silent &= bar.getHeightRatio() <= 0.02;
        }
        if (silent && previousSilent) return false;
        sendBytes(bytes);
        previousSilent = silent;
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
