package com.lazydash.audio.visualizer.spectrum.core;

public class CoreConfig {
    // Audio Input
    public static int audioWindowSize = 30;
    public static int audioWindowNumber = 3;

    // Spectral View
    public static volatile int signalAmplification = 120;
    public static int signalThreshold = -34;
    public static String maxLevel = "RMS";
    public static String weight = "dBB";
    public static int frequencyStart = 39;
    public static int frequencyCenter = 8000;
    public static int frequencyEnd = 16001;
    public static int octave = 18;
    public static int minBarHeight = 2;
    public static int barGap = 1;

    public static volatile double maxBarHeight = 352;
    public static int hzLabelHeight = 20;

    public static volatile int barsColorMode = 0;
    public static volatile String automation = "";
    public static volatile String fusionLayers = "";
    public static volatile String presetLibrary = "", activePreset = "", fusionBackup = "";
    // One bit per renderer mode. Only deviations from its default are persisted.
    public static volatile int chartOverrides = 0;

    public static boolean effectChart() {
        int mode = barsColorMode;
        return (com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.ambient(mode)
                || mode == com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.BEAT_WAVES
                || mode == com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.FUSION
                || mode == com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.AUTO)
                ^ ((chartOverrides & (1 << mode)) != 0);
    }

    public static void setEffectChart(boolean effect) {
        if (effect != effectChart()) chartOverrides ^= 1 << barsColorMode;
    }
    public static volatile int gradientDirection = 0;
    public static volatile boolean gradientInverted = false;
    public static volatile int moodScheme = 0;
    public static volatile int moodFallback = 0;
    public static volatile String paletteRotation = "";
    public static volatile String customPalettes = "";
    public static volatile int harmonicPalette = 0;
    public static volatile String auroraCompression = "";
    public static volatile String cinematicCompression = "";
    public static volatile String fluidCompression = "";
    public static volatile String classicStyle = "", multipleStyle = "", shockStyle = "", pulseStyle = "", rippleStyle = "";
    public static volatile int waveType = 0;
    public static volatile int shockFlash = 100, rippleCount = 3, rippleIntervalMs = 180;
    // Inactive desktop profiles. The current profile uses the original 6.1 fields.
    public static volatile String multipleProfile = "", shockProfile = "", pulseProfile = "", rippleProfile = "";
    public static volatile int multiDirection = 0, multiX = 50, multiY = 50;
    public static volatile int multiSensitivity = 50, multiStrength = 85, multiDecay = 45;
    public static volatile int waveSpeed = 0, waveSync = 2, waveStride = 0;
    public static volatile int waveTravelMs = 2000, waveLifeMs = 2000, waveWidth = 10;

    public static boolean multipleWaves() {
        return barsColorMode == com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.BEAT_WAVES && waveType >= 1 && waveType <= 4;
    }

    public static volatile int beatDirection = 0, beatX = 50, beatY = 50;
    public static volatile int beatSensitivity = 50, beatStrength = 85, beatDecay = 45;
    public static volatile int beatFlashModes = 0, beatColorModes = 0;

    public static int beatReaction(int mode) {
        int mask = 1 << mode;
        return ((beatFlashModes & mask) == 0 ? 0 : 1) + ((beatColorModes & mask) == 0 ? 0 : 2);
    }

    public static void setBeatReaction(int mode, int effect) {
        int mask = 1 << mode;
        beatFlashModes = (effect & 1) != 0 ? beatFlashModes | mask : beatFlashModes & ~mask;
        beatColorModes = (effect & 2) != 0 ? beatColorModes | mask : beatColorModes & ~mask;
    }

    public static volatile int harmonicRadius = 4;
    public static volatile int harmonicSilence = 0;
    public static volatile boolean roomPreview = false;
    public static boolean showColorMapWindow = true;


    // bar acceleration
    public static int millisToZero = 400;
    public static int accelerationFactor = 4;
    public static volatile int timeFilterSize = 2;
    public static String smoothnessType = "WMA";

    // window
    public static double windowWidth = 1700;
    public static double windowHeight = 400;

    public static final int MAX_LED_COUNT = 284;
    public static int ledCount = 284;

    /** FFT settings from the 284-LED Windows installation. Apply before starting audio. */
    public static void useStripSpectrum() {
        barsColorMode = 0;
        octave = 34;
        signalThreshold = -37;
        signalAmplification = 120;
        timeFilterSize = 4;
        maxBarHeight = 323;
        barGap = 0;
        ledCount = MAX_LED_COUNT;
    }
}
