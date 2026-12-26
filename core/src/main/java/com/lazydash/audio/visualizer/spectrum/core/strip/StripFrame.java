package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;

/** Immutable output shared by the preview and the network thread. */
public final class StripFrame {
    private final byte[] rgb;
    private final byte[] spectrumPacket;
    private final boolean silent;
    private final int paletteIndex;
    private final long selectionRevision;
    public final int bpm, beatConfidence;
    private final int meterMode, overLimitTenths;

    /** Percentage in tenths, before compression. Discard frames from a previous mode. */
    public int overLimitTenths(int mode) {
        return mode == meterMode ? overLimitTenths : 0;
    }

    /** The destination is selected as soon as its transition starts. Ignore queued pre-click frames. */
    public int paletteIndex() {
        return selectionRevision == PaletteBook.manualRevision() ? paletteIndex : -1;
    }

    StripFrame(byte[] rgb, byte[] spectrumPacket, boolean silent, int paletteIndex, long selectionRevision) {
        this(rgb, spectrumPacket, silent, paletteIndex, selectionRevision, -1, 0, 0, 0);
    }

    StripFrame(byte[] rgb, byte[] spectrumPacket, boolean silent, int paletteIndex, long selectionRevision,
               int meterMode, int overLimitTenths, int bpm, int beatConfidence) {
        this.bpm = bpm;
        this.beatConfidence = beatConfidence;
        this.meterMode = meterMode;
        this.overLimitTenths = overLimitTenths;
        this.paletteIndex = paletteIndex;
        this.selectionRevision = selectionRevision;
        this.rgb = rgb;
        this.spectrumPacket = spectrumPacket;
        this.silent = silent;
    }

    public boolean isRgb() { return spectrumPacket == null; }
    public boolean silent() { return silent; }
    public byte[] rgb() { return rgb.clone(); }
    public byte[] spectrumPacket() { return spectrumPacket.clone(); }
    /** Use the same frequency-to-pixel mapping for chart bars as for the strip. */
    public int barColor(int bar, int total) {
        int n = Math.min(CoreConfig.MAX_LED_COUNT, CoreConfig.ledCount);
        if (n <= 0) return 0;
        int i = total >= n ? Math.min(bar, n - 1)
                : (int) Math.round(bar * (n - 1.0) / Math.max(1, total - 1));
        return color(i);
    }

    /** HSV value of the final pixel, including palette and silence transitions. */
    public double brightness(int i) {
        int j = i * 3;
        return Math.max(rgb[j] & 255, Math.max(rgb[j+1] & 255, rgb[j+2] & 255)) / 255.0;
    }

    public int color(int i) {
        int j = i * 3;
        return (rgb[j] & 255) << 16 | (rgb[j+1] & 255) << 8 | (rgb[j+2] & 255);
    }

    // Reproduce the Pico's logical RGB from the quantized HSV packet.
    public static StripFrame spectrum(List<FrequencyBar> bars, int mode, StripFrame previous) {
        int n = Math.min(Math.min(CoreConfig.ledCount, CoreConfig.MAX_LED_COUNT), bars.size());
        if (n <= 0 || (mode != 0 && mode != 1)) return null;
        byte[] rgb = previous == null ? new byte[CoreConfig.MAX_LED_COUNT * 3] : previous.rgb();
        byte[] packet = new byte[5 + n];
        packet[0] = (byte) ((n + 3) >>> 8);
        packet[1] = (byte) (n + 3);
        packet[2] = (byte) mode;
        packet[3] = mode == 0 ? 0 : (byte) (255 * (bars.get(0).getColorHue() / 360));
        packet[4] = mode == 0 ? (byte) 255 : (byte) (255 * bars.get(0).getColorSaturation());
        boolean silent = true;
        for (int i = 0; i < n; i++) {
            var bar = bars.get(i);
            packet[5+i] = (byte) ((mode == 0 ? bar.getColorHue() / 360 : bar.getHeightRatio()) * 255);
            silent &= bar.getHeightRatio() <= .02;
            double x = (packet[5+i] & 255) / 255.0;
            double h = mode == 0 ? x : (packet[3] & 255) / 255.0;
            double s = (packet[4] & 255) / 255.0;
            double v = mode == 0 ? Math.min(1, (1-x) / .2) : x;
            for (int c = 0; c < 3; c++) {
                double k = (h * 6 + 5 - 2 * c) % 6;
                rgb[i*3+c] = (byte) (255 * v * (1 - s * Math.max(0, Math.min(1, Math.min(k, 4-k)))));
            }
        }
        return new StripFrame(rgb, packet, silent, -1, 0);
    }
}
