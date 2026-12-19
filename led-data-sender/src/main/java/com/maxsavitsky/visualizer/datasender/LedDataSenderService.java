package com.maxsavitsky.visualizer.datasender;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import com.lazydash.audio.visualizer.spectrum.core.service.FrequencyBarsFFTService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class LedDataSenderService {

    private static final String HOST = System.getProperty("led.host", "192.168.100.60");
    private static final int PORT = Integer.getInteger("led.stream.port", 81);
    private static final byte[] STOP = {0, 1, (byte) 254};

    public static final int DEFAULT_FPS = 30;

    private final int FPS;

    private boolean isPreviousDataWasEmpty = false;

    private final FrequencyBarsFFTService frequencyBarsFFTService;
    private Socket socket;
    private boolean isSocketSetManually = false;

    private final ScheduledExecutorService scheduledExecutorService = Executors.newSingleThreadScheduledExecutor();

    public LedDataSenderService(FrequencyBarsFFTService frequencyBarsFFTService){
        this(frequencyBarsFFTService, DEFAULT_FPS);
    }

    public LedDataSenderService(FrequencyBarsFFTService frequencyBarsFFTService, int fps) {
        this.frequencyBarsFFTService = frequencyBarsFFTService;
        this.FPS = fps;
    }

    public void setSocket(Socket socket){
        this.socket = socket;
        isSocketSetManually = true;
    }

    public void start(){
        scheduledExecutorService.scheduleAtFixedRate(this::send, 1000, 1000 / FPS, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop(){
        if (scheduledExecutorService.isShutdown()) return;
        scheduledExecutorService.shutdownNow();
        if (isSocketSetManually) return;
        try {
            sendBytes(STOP);
        } catch (IOException e) {
            System.err.println("Could not stop LED visualization: " + e);
        } finally {
            closeSocket();
        }
    }

    private synchronized void send(){
        if (scheduledExecutorService.isShutdown()) return;
        List<FrequencyBar> list = frequencyBarsFFTService.getFrequencyBarList();
        if(list.isEmpty()) return;
        int sz = Math.min(CoreConfig.ledCount, list.size());
        byte[] bytes = new byte[5 + sz];
        int len = bytes.length - 2;
        //LOGGER.info(String.valueOf(len));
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
        if (areAllEmpty && isPreviousDataWasEmpty) return; // just skip
        try {
            sendBytes(bytes);
            isPreviousDataWasEmpty = areAllEmpty;
        } catch (IOException e) {
            if (isSocketSetManually) throw new RuntimeException(e);
            closeSocket();
        }
    }

    private void sendBytes(byte[] bytes) throws IOException {
        if (socket == null) {
            socket = new Socket();
            socket.setKeepAlive(true);
            socket.connect(new InetSocketAddress(HOST, PORT), 1500);
        }
        socket.getOutputStream().write(bytes);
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
