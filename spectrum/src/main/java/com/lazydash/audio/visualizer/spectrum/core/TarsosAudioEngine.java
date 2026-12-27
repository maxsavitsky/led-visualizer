package com.lazydash.audio.visualizer.spectrum.core;

import be.tarsos.dsp.io.jvm.JVMAudioInputStream;
import com.lazydash.audio.visualizer.spectrum.core.audio.FFTListener;
import com.lazydash.audio.visualizer.spectrum.core.audio.TarsosCoreAudioEngine;
import org.apache.commons.io.input.TeeInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;
import java.util.concurrent.CountDownLatch;

public class TarsosAudioEngine {

    private final Logger LOGGER = LoggerFactory.getLogger(this.getClass());

    private final TarsosCoreAudioEngine coreAudioEngine = new TarsosCoreAudioEngine();

    private ServerSocket serverSocket;
    private Socket currentSocket;
    private Thread audioThread;

    private final CountDownLatch countDownLatch = new CountDownLatch(1);

    private OutputStream moodOutput;

    public CountDownLatch getCountDownLatch() {
        return countDownLatch;
    }

    public void setSplittedInputStream(PipedInputStream splittedInputStream) {
        setSplittedInputStream(splittedInputStream, 1024);
    }

    public void setSplittedInputStream(PipedInputStream splittedInputStream, int capacity) {
        try {
            moodOutput = new FilterOutputStream(new PipedOutputStream(splittedInputStream)) {
                // One audio writer. A stalled or absent Python reader must never stall FFT.
                private boolean disconnected;

                @Override public void write(byte[] buffer, int offset, int length) {
                    if (disconnected) return;
                    try {
                        if (length <= capacity - splittedInputStream.available())
                            out.write(buffer, offset, length);
                    } catch (IOException e) {
                        disconnected = true;
                        LOGGER.warn("Mood reader disconnected, continuing audio processing", e);
                    }
                }

                @Override public void write(int value) {
                    write(new byte[]{(byte) value}, 0, 1);
                }
            };
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot connect mood recognition stream", e);
        }
    }

    public void start(boolean isNativeReceive){
        audioThread = new Thread(()->{
            try {
                serverSocket = new ServerSocket(isNativeReceive ? 13486 : 13485);
                while(!serverSocket.isClosed() && !Thread.currentThread().isInterrupted()) {
                    LOGGER.info("waiting for socket " + serverSocket.isClosed() );
                    currentSocket = serverSocket.accept();
                    currentSocket.setKeepAlive(true);
                    try (InputStream is = currentSocket.getInputStream()) {
                        AudioInputStream audioStream = getAudioInputStream(isNativeReceive, is);
                        countDownLatch.countDown();
                        coreAudioEngine.start(new JVMAudioInputStream(audioStream),
                                (int) audioStream.getFormat().getSampleRate());
                    }
                }
            } catch (IOException e) {
                if (serverSocket == null || !serverSocket.isClosed()) {
                    LOGGER.error("Audio listener failed", e);
                }
            }
            LOGGER.info("Audio thread stopping");
        }, "Audio dispatching");
        audioThread.setDaemon(true);
        audioThread.start();
    }

    AudioInputStream getAudioInputStream(boolean isNativeReceive, InputStream is) throws IOException {
        // Treat a TCP reset as EOF so the dispatcher can finish and accept the next source.
        InputStream socketStream = new FilterInputStream(is) {
            @Override
            public int read(byte[] bytes, int offset, int length) throws IOException {
                try {
                    return super.read(bytes, offset, length);
                } catch (SocketException e) {
                    LOGGER.info("Audio source disconnected: {}", e.getMessage());
                    return -1;
                }
            }
        };
        InputStream inputStream = isNativeReceive ? socketStream : new NetworkInputStream(socketStream);
        if (moodOutput != null) {
            // The same Python reader spans all audio connections.
            inputStream = new TeeInputStream(inputStream, moodOutput, false);
        }
        return new AudioInputStream(inputStream, getAudioFormat(), AudioSystem.NOT_SPECIFIED);
    }

    public void stop() {
        try {
            try {
                if (serverSocket != null)
                    serverSocket.close();
                coreAudioEngine.stop();
                if(currentSocket != null)
                    currentSocket.close();
                if (moodOutput != null)
                    moodOutput.close();
            }catch (IOException e){
                LOGGER.error("failed to close server socket", e);
            }

            audioThread.join();

        } catch (InterruptedException e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
        LOGGER.info(String.valueOf(audioThread.getState()));
    }

    public List<FFTListener> getFttListenerList(){
        return coreAudioEngine.getFttListenerList();
    }

    public static AudioFormat getAudioFormat() {
        return new AudioFormat(48000, 16, 1, true, false);
    }

    private static class NetworkInputStream extends InputStream {

        private final static int FIRST_PACKET_SIZE = 60;
        private final static int BYTES_TO_SKIP_COUNT = 36;

        private final byte[] buffer = new byte[4096];
        private int bufferOffset = 0;
        private int bufferLength = 0;

        private final InputStream is;

        public NetworkInputStream(InputStream is) {
            this.is = is;
        }

        private boolean fillBuffer() throws IOException {
            int len = is.read(buffer);
            if(len == FIRST_PACKET_SIZE) // skip
                return fillBuffer();
            if(len == -1)
                return false;
            if(len < BYTES_TO_SKIP_COUNT){
                bufferOffset = bufferLength = len;
            }else{
                bufferLength = len;
                bufferOffset = BYTES_TO_SKIP_COUNT;
            }
            return true;
        }

        @Override
        public int read() throws IOException {
            if(bufferOffset == bufferLength){
                if(!fillBuffer())
                    return -1;
            }
            return buffer[bufferOffset++] & 0xFF;
        }
    }

}
