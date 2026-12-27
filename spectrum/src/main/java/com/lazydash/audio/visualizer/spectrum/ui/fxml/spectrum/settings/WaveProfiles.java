package com.lazydash.audio.visualizer.spectrum.ui.fxml.spectrum.settings;

import static com.lazydash.audio.visualizer.spectrum.core.CoreConfig.*;
import com.lazydash.audio.visualizer.spectrum.core.strip.WaveType;
import java.util.Arrays;

/** The properties store serializes primitive and String fields of CoreConfig. */
final class WaveProfiles {
    private WaveProfiles() {}

    static void select(int type) {
        if (type == waveType) return;
        // Classic has separate controls. Leave the Multiple Waves fields ready for 6.1 files.
        int previous = Math.max(1,waveType);
        int target = Math.max(1,type);
        if (previous != target) {
            String state = multiDirection+","+multiX+","+multiY+","+multiSensitivity+","+multiStrength+","
                    +multiDecay+","+waveSpeed+","+waveSync+","+waveStride+","+waveTravelMs+","+waveLifeMs+","+waveWidth;
            switch (previous) {
                case WaveType.MULTIPLE -> multipleProfile = state;
                case WaveType.SHOCKWAVE -> shockProfile = state;
                case WaveType.PULSE -> pulseProfile = state;
                case WaveType.RIPPLE -> rippleProfile = state;
            }
            String saved = switch (target) {
                case WaveType.SHOCKWAVE -> shockProfile;
                case WaveType.PULSE -> pulseProfile;
                case WaveType.RIPPLE -> rippleProfile;
                default -> multipleProfile;
            };
            restore(target,saved);
        }
        waveType = type;
    }

    private static void restore(int type, String saved) {
        int[] values = {WaveType.direction(type),50,50,50,85,45,0,2,0,
                WaveType.travel(type),WaveType.lifetime(type),WaveType.width(type)};
        if (saved != null && !saved.isEmpty()) {
            try {
                int[] parsed = Arrays.stream(saved.split(",")).mapToInt(Integer::parseInt).toArray();
                if (parsed.length == values.length) values = parsed;
            } catch (NumberFormatException ignored) {
                // Keep defaults for an unreadable profile.
            }
        }
        multiDirection=values[0]; multiX=values[1]; multiY=values[2];
        multiSensitivity=values[3]; multiStrength=values[4]; multiDecay=values[5];
        waveSpeed=values[6]; waveSync=values[7]; waveStride=values[8];
        waveTravelMs=values[9]; waveLifeMs=values[10]; waveWidth=values[11];
    }
}
