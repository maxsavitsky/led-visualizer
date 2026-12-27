package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.concurrent.ThreadLocalRandom;

/** A single immutable snapshot per wave type, including the limiter. */
public final class WaveStyle {
    public static final int SCREEN = 0, ADD = 1, LIGHTEN = 2;
    public static final int POSITION = 0, FIXED = 1, RANDOM = 2, STRENGTH = 3, SEQUENCE = 4;
    public static final WaveStyle DEFAULT = new WaveStyle(SCREEN,POSITION,50,100,new SoftClip(100,60,0));
    public final int blend, color, fixed, response;
    public final SoftClip clip;

    public WaveStyle(int blend, int color, int fixed, int response, SoftClip clip) {
        this.blend = blend >= 0 && blend <= LIGHTEN ? blend : SCREEN;
        this.color = color >= 0 && color <= SEQUENCE ? color : POSITION;
        this.fixed = Math.max(0,Math.min(100,fixed));
        this.response = Math.max(0,Math.min(100,response));
        this.clip = clip;
    }

    public static String settings(int type) {
        return switch (type) {
            case WaveType.MULTIPLE -> CoreConfig.multipleStyle;
            case WaveType.SHOCKWAVE -> CoreConfig.shockStyle;
            case WaveType.PULSE -> CoreConfig.pulseStyle;
            case WaveType.RIPPLE -> CoreConfig.rippleStyle;
            default -> CoreConfig.classicStyle;
        };
    }

    public String save(int type) {
        String data = blend+","+color+","+fixed+","+response+","+clip.gain()+","+clip.threshold()+","+clip.strength();
        switch (type) {
            case WaveType.MULTIPLE -> CoreConfig.multipleStyle = data;
            case WaveType.SHOCKWAVE -> CoreConfig.shockStyle = data;
            case WaveType.PULSE -> CoreConfig.pulseStyle = data;
            case WaveType.RIPPLE -> CoreConfig.rippleStyle = data;
            default -> CoreConfig.classicStyle = data;
        }
        return data;
    }

    public static WaveStyle parse(String data) {
        if (data == null || data.isEmpty()) return DEFAULT;
        String[] parts = data.split(",",5);
        if (parts.length != 5) return DEFAULT;
        try {
            return new WaveStyle(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),Integer.parseInt(parts[3]),SoftClip.parse(parts[4]));
        } catch (NumberFormatException ignored) {
            return DEFAULT;
        }
    }

    double intensity(double strength) {
        return response == 100 ? strength : 1 - (1-strength)*response/100.0;
    }

    /** Ripple echoes refer to the same hit. Palette changes still affect active waves. */
    static final class Hit {
        final double strength, random, sequence;
        Hit(double strength, int ordinal) {
            this.strength = strength;
            random = ThreadLocalRandom.current().nextDouble();
            sequence = Math.floorMod(ordinal, 8)/7.0;
        }

        double position(WaveStyle style, double spatial) {
            return switch (style.color) {
                case FIXED -> style.fixed/100.0;
                case RANDOM -> random;
                case STRENGTH -> strength;
                case SEQUENCE -> sequence;
                default -> spatial;
            };
        }
    }
}
