package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import static com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.WaveType.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/** Each onset keeps its own trajectory, even when the tempo or the origin changes. */
final class MultipleWaves {
    LayerOptions options;
    private static final int[] STRIDES = {1, 2, 3, 4, 8};
    private static final double[] BEATS = {.5, 1, 2, 4, 8};
    private final ArrayList<Front> fronts = new ArrayList<>();
    private final double[] levels = new double[CoreConfig.MAX_LED_COUNT];
    private BeatDetector.Beat seen;
    private int stride, next, count;
    private double mix;
    private int ordinal;
    private final WaveMix channels = new WaveMix();
    private WaveStyle style = WaveStyle.DEFAULT;
    private PaletteRotation palette;
    private boolean colored;

    void style(WaveStyle value, PaletteRotation colors) {
        style = value;
        palette = colors;
        // A shared color at a given LED can be applied once after mixing intensities.
        colored = style.color >= WaveStyle.RANDOM;
    }

    private void add(int i, double light, int rgb) {
        if (colored) channels.add(i,style.blend,rgb,light);
        else levels[i] = WaveMix.blend(style.blend,levels[i],light);
    }

    int color(int i, double position, double brightness) {
        if (colored) return channels.color(uniform ? 0 : i,brightness);
        return palette.color(style.color == WaveStyle.FIXED ? style.fixed/100.0 : position,brightness);
    }

    private final class Front {
        final long start;
        final double[] distances;
        final double duration, life, attenuation;
        final WaveStyle.Hit hit;

        Front(BeatDetector.Beat beat, int n, int type, int ordinal) {
            start = beat.time;
            hit = new WaveStyle.Hit(beat.strength,ordinal);
            attenuation = 1;
            life = Math.max(100, Math.min(10000, (options == null ? CoreConfig.waveLifeMs : options.get(LIFE))));
            duration = (options == null ? CoreConfig.waveSpeed : options.get(SPEED)) == 1
                    ? beat.period * BEATS[Math.max(0, Math.min(4, (options == null ? CoreConfig.waveSync : options.get(SYNC))))]
                    : Math.max(200, Math.min(10000, (options == null ? CoreConfig.waveTravelMs : options.get(TRAVEL))));
            if (type == PULSE) {
                distances = null;
                return;
            }
            distances = new double[n];
            BeatWave.calculateDistances(distances, n, (options == null ? CoreConfig.multiDirection : options.get(DIRECTION)),
                    (options == null ? CoreConfig.multiX : options.get(X)), (options == null ? CoreConfig.multiY : options.get(Y)), ThreadLocalRandom.current().nextDouble());
        }

        // Echoes share the first front’s origin, including a randomly selected one.
        Front(Front first, int echo, int interval) {
            start = first.start + (long)echo*interval;
            hit = first.hit;
            attenuation = Math.pow(.72,echo);
            life = first.life;
            duration = first.duration;
            distances = first.distances;
        }
    }

    private void launch(BeatDetector.Beat beat, int n, int type) {
        Front first = new Front(beat,n,type,ordinal++);
        fronts.add(first);
        if (type == RIPPLE) {
            int echoes = Math.max(2,Math.min(8,(options == null ? CoreConfig.rippleCount : options.get(COUNT))));
            int interval = Math.max(50,Math.min(500,(options == null ? CoreConfig.rippleIntervalMs : options.get(INTERVAL))));
            for (int i=1;i<echoes;i++) fronts.add(new Front(first,i,interval));
        }
    }

    void reset(BeatDetector.Beat current) {
        fronts.clear();
        ordinal = 0;
        next = 0;
        seen = current;
    }

    void update(BeatDetector.Beat beat, long now, int n, int radius) {
        update(beat, now, n, radius, MULTIPLE);
    }

    void update(BeatDetector.Beat beat, long now, int n, int radius, int type) {
        if (count != n) {
            fronts.clear();
            count = n;
        }
        int every = STRIDES[Math.max(0, Math.min(4, (options == null ? CoreConfig.waveStride : options.get(STRIDE))))];
        if (stride != every || beat == null || seen != null && now-seen.time > 2400) next = 0;
        stride = every;
        if (beat != null && beat != seen && now-beat.time <= 150) {
            if (next == 0) launch(beat,n,type);
            next = (next+1)%stride;
        }
        seen = beat;
        if (colored) channels.clear();
        else Arrays.fill(levels, 0);
        mix = 0;
        double width = Math.max(1, Math.min(100, (options == null ? CoreConfig.waveWidth : options.get(WIDTH))))/100.0;
        // Full width at half maximum of a Gaussian. Decay extends only its trailing side.
        double leading = Math.hypot(width / (2*Math.sqrt(Math.log(2))), radius/(double)Math.max(1,n));
        double trailing = leading * (1 + (options == null ? CoreConfig.multiDecay : options.get(DECAY))/50.0);
        double pulse = 0;
        for (int j=fronts.size()-1;j>=0;j--) {
            Front front = fronts.get(j);
            if (front.start > now) continue;
            double age = now-front.start;
            double progress = age/front.duration;
            if (age >= front.life || (type != PULSE && progress > 1+3*trailing)) {
                fronts.remove(j);
                continue;
            }
            double power = style.intensity(front.hit.strength)*front.attenuation;
            int rgb = colored ? palette.color(front.hit.position(style,0),1) : 0;
            double fade = Math.min(1, (1-age/front.life)*4);
            if (type == PULSE) {
                // Start on the beat, then ease into the peak over the next two display frames.
                double attack = Math.min(65, front.life*.25);
                double t = Math.max(0,age-attack)/(front.life-attack);
                double envelope = age < attack ? .25+.75*Math.sin(.5*Math.PI*age/attack)
                        : Math.pow(1-t, 3.5-.025*(options == null ? CoreConfig.multiDecay : options.get(DECAY)));
                double level = power * (options == null ? CoreConfig.multiStrength : options.get(POWER))/100.0 * envelope;
                if (colored) channels.add(0,style.blend,rgb,level);
                else pulse = WaveMix.blend(style.blend,pulse,level);
                mix = Math.max(mix,fade);
                continue;
            }
            double outside = Math.max(0,progress-1)/trailing;
            mix = Math.max(mix,fade*Math.exp(-outside*outside));
            double amplitude = power * (options == null ? CoreConfig.multiStrength : options.get(POWER))/100.0 * fade;
            double flash = 0, spread = 1;
            if (type == SHOCKWAVE) {
                flash = amplitude * (options == null ? CoreConfig.shockFlash : options.get(FLASH))/100.0 * Math.exp(-age/65);
                amplitude *= .8*Math.exp(-1.65*progress);
                spread += 2*progress;
            }
            for (int i=0;i<n;i++) {
                double delta = progress-front.distances[i];
                double z = delta/((delta < 0 ? leading : trailing)*spread);
                if (flash > .001) {
                    double distance = front.distances[i]/(leading*1.6);
                    add(i,flash*Math.exp(-distance*distance),rgb);
                }
                if (Math.abs(z) <= 3) {
                    double level = amplitude*Math.exp(-z*z);
                    add(i,level,rgb);
                }
            }
        }
        if (type == PULSE && !colored) Arrays.fill(levels,0,n,pulse);
        uniform = type == PULSE && colored;
    }

    private boolean uniform;
    double light(int i) { return colored ? channels.peak(uniform ? 0 : i) : levels[i]; }
    double mix() { return mix; }
    int size() { return fronts.size(); }
}
