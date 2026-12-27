package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import static com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key.*;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;

import static com.lazydash.audio.visualizer.spectrum.core.CoreConfig.MAX_LED_COUNT;

/** One instance per capture. FFT publishes a new list for each complete audio window. */
public final class StripRenderer {
    public static final int HARMONIC = 2;
    public static final int FREQUENCY = 3;
    public static final int AURORA = 4;
    public static final int CINEMATIC = 5;
    public static final int FLUID = 6;
    public static final int BEAT_WAVES = 7;
    public static final int FUSION = 8;
    private LayerOptions previousOptions;
    public static final int AUTO = 9;
    public static final int AUDIO_FIRE=10, STARFIELD=11, LIQUID_PLASMA=12, BASS_TUNNEL=13,
            SPECTRAL_COMETS=14, MUSIC_GRADIENT=15, STROBE=16;
    public static boolean effect(int mode) { return mode>=AUDIO_FIRE && mode<=STROBE; }
    private MusicEffects effects;
    private AutoPlayer player;
    private FusionRenderer fusion;
    private final BeatWave wave = new BeatWave();
    private final MultipleWaves multiple = new MultipleWaves();
    private int previousWaveType;
    private String waveSettings;
    private WaveStyle style = WaveStyle.DEFAULT;
    private BeatDetector.Beat lastBeat;
    public static boolean ambient(int mode) { return mode >= AURORA && mode <= FLUID; }
    public static boolean rgbMode(int mode) { return mode == HARMONIC || mode == FREQUENCY || ambient(mode) || mode == BEAT_WAVES || mode == FUSION || mode == AUTO; }

    public static final int LINEAR = 0, FROM_CENTER = 1, TO_CENTER = 2;

    public static double gradientPosition(int i, int count, int direction, boolean inverted) {
        double position = i / (double) Math.max(1, count - 1);
        if (direction == FROM_CENTER || direction == TO_CENTER) {
            int half = (count - 1) / 2;
            double inward = Math.min(i, count - 1 - i) / (double) Math.max(1, half);
            position = direction == FROM_CENTER ? 1 - inward : inward;
        }
        return inverted ? 1 - position : position;
    }

    public static final int DARK = 0, DIM = 1, ANIMATED = 2;
    private String clipSettings;
    private SoftClip clip = SoftClip.DEFAULT;
    private final AmbientField field = new AmbientField();
    private final PaletteRotation colors = new PaletteRotation();
    private final double[] input = new double[MAX_LED_COUNT];
    private final double[] energy = new double[MAX_LED_COUNT];
    private List<FrequencyBar> lastInput;
    private long lastAudioMs;
    private long lastSoundMs;
    private StripFrame previous;
    private int lastMode = -1;
    private boolean hadSound;

    private static double level(FrequencyBar bar) {
        return bar.getHeight() <= CoreConfig.minBarHeight ? 0 : bar.getHeightRatio();
    }

    public StripFrame render(List<FrequencyBar> bars, long nowMs) {
        return render(bars, null, nowMs);
    }

    public StripFrame render(List<FrequencyBar> bars, BeatDetector.Beat beat, long nowMs) {
        int mode = CoreConfig.barsColorMode;
        if (mode == AUTO) {
            if (player==null) {
                fusion=null;
                lastMode=previousWaveType=-1;
                player=new AutoPlayer();
            }
            return player.render(bars,beat,nowMs);
        }
        player=null;
        if (mode == FUSION) {
            if (fusion == null) {
                fusion = new FusionRenderer();
                lastMode = -1;
                previousWaveType = -1;
            }
            colors.update(nowMs);
            return fusion.render(bars,beat,nowMs,colors);
        }
        fusion = null;
        return renderLayer(bars,beat,nowMs,mode,null,null,CoreConfig.harmonicSilence);
    }

    StripFrame renderLayer(List<FrequencyBar> bars, BeatDetector.Beat beat, long nowMs,
                           int mode, PaletteRotation shared, LayerOptions options, int silence) {
        wave.options = multiple.options = options;
        if (options!=null && options!=previousOptions) {
            if (mode==BEAT_WAVES) style=options.style();
            else if (ambient(mode) || effect(mode)) clip=options.clip();
            previousOptions=options;
        }
        if (bars != lastInput) {
            lastAudioMs = nowMs;
            lastInput = bars;
        }
        int type = mode == BEAT_WAVES ? (options == null ? CoreConfig.waveType : options.get(TYPE)) : 0;
        boolean multi = type >= 1 && type <= WaveType.RIPPLE;
        if (type != previousWaveType) {
            multiple.reset(lastBeat);
            previousWaveType = type;
        }
        lastBeat = beat;
        if (mode != lastMode) {
            hadSound = false;
            field.reset();
            lastMode = mode;
        }
        boolean special=effect(mode) && options!=null;
        if (!special && !rgbMode(mode)) {
            colors.reset();
            previous = StripFrame.spectrum(bars, mode, previous);
            return previous;
        }
        if (bars.isEmpty() && previous == null) return null;
        int n = Math.min(CoreConfig.ledCount, MAX_LED_COUNT);
        int bins = Math.min(n, bars.size());
        int radius = Math.max(0, Math.min(12, (options == null ? CoreConfig.harmonicRadius : options.get(RADIUS))));
        PaletteRotation colors = shared == null ? this.colors : shared;
        if (shared == null) colors.update(nowMs);
        int direction = (options == null ? CoreConfig.gradientDirection : options.get(GRADIENT));
        boolean inverted = (options == null ? CoreConfig.gradientInverted : options.get(INVERT) != 0);
        boolean active = false;
        boolean fresh = bins > 0 && nowMs - lastAudioMs <= 150;
        boolean ambient = ambient(mode);
        boolean waves = mode == BEAT_WAVES;
        int reaction = waves || special ? 0 : (options == null ? CoreConfig.beatReaction(mode) : options.get(REACTION));
        double pulse = 0;
        if (beat != null && reaction != 0) {
            double age = Math.max(0, nowMs-beat.time)/beat.period;
            if (age < 1) pulse = beat.strength * (options == null ? CoreConfig.beatStrength : options.get(POWER))/100.0
                    * Math.exp(-age/(.025+.003*(options == null ? CoreConfig.beatDecay : options.get(DECAY)))) * (1-age);
        }
        if (waves) {
            String saved = WaveStyle.settings(type);
            if (options==null && !java.util.Objects.equals(saved,waveSettings)) {
                style = WaveStyle.parse(saved);
                waveSettings = saved;
            }
            if (multi) multiple.style(style,colors);
            else wave.style(style);
        }
        if (multi) {
            multiple.update(beat, nowMs, n, radius, type);
            active = multiple.size() > 0;
        } else if (waves) {
            wave.update(beat, nowMs, n);
            active = wave.active();
        } else if (ambient) {
            active = field.update(mode, bars, fresh, n, radius, nowMs);
        } else if (fresh) {
            // Keep the MAXPC first-284 convention. Stretch shorter FFT profiles over the strip.
            for (int i = 0; i < n; i++) {
                double position = i * (bins - 1.0) / Math.max(1, n - 1);
                int left = (int) position;
                double a = level(bars.get(left));
                double b = level(bars.get(Math.min(left + 1, bins - 1)));
                input[i] = a + (b - a) * (position - left);
                active |= input[i] > .02;
            }
        }
        if (active) {
            hadSound = true;
            lastSoundMs = nowMs;
        }
        if (active && !ambient && !waves) {
            // Triangular RMS window, renormalized at the two open ends.
            for (int i = 0; i < n; i++) {
                double sum = 0;
                int weights = 0;
                for (int j = Math.max(0, i-radius); j <= Math.min(n-1, i+radius); j++) {
                    int w = radius + 1 - Math.abs(j-i);
                    double level = input[j];
                    sum += level * level * w;
                    weights += w;
                }
                energy[i] = Math.sqrt(sum / weights);
            }
        }
        if (special) {
            if (effects==null) effects=new MusicEffects();
            if (!active) java.util.Arrays.fill(energy,0);
            active=effects.update(mode,options,energy,bars,n,nowMs,beat);
        }
        double mix = hadSound ? Math.max(0, 1 - (nowMs-lastSoundMs) / 500.0) : 0;
        if (special && active) mix=1;
        if (waves) mix = multi ? multiple.mix() : wave.mix();
        int over = 0;
        if (ambient) {
            mix = field.mix();
            String settings = SoftClip.settings(mode);
            if (options==null && !java.util.Objects.equals(clipSettings, settings)) {
                clipSettings = settings;
                clip = SoftClip.parse(settings);
            }
        }
        byte[] rgb = new byte[MAX_LED_COUNT * 3];
        for (int i = 0; i < n; i++) {
            double level = energy[i];
            double position = ambient ? field.position[i]
                    : mode == FREQUENCY ? gradientPosition(i, n, direction, inverted) : level;
            double brightness;
            if (special) {
                position=effects.position[i];
                double value=clip.amplify(effects.light[i]);
                if (value>1) over++;
                brightness=clip.compress(value);
            } else if (multi) {
                position = i/(double)Math.max(1,n-1);
                brightness = multiple.light(i);
            } else if (waves) {
                position = wave.position(i);
                brightness = wave.light(i);
            } else if (ambient) {
                double amplified = clip.amplify(field.light[i]);
                if (mix > 0 && amplified > 1) over++;
                brightness = clip.compress(amplified);
            } else {
                brightness = Math.sqrt(level);
            }
            if ((reaction & 1) != 0) brightness += pulse*(1-brightness);
            if ((reaction & 2) != 0) position += pulse*(position < .5 ? .5 : -.5);
            if (waves) {
                double amplified = style.clip.amplify(brightness);
                if (amplified > 1) over++;
                brightness = style.clip.compress(amplified);
            }
            int live = multi ? multiple.color(i,position,brightness) : colors.color(position, brightness);
            int idle = 0;
            if (mix < 1 && silence == DIM) idle = colors.color(mode == FREQUENCY ? position : .35, .16);
            if (mix < 1 && silence == ANIMATED) {
                double t = .5 + .5 * Math.sin(i * .035 - nowMs * .00065);
                idle = colors.color(mode == FREQUENCY ? position : t, .12 + .12 * t);
            }
            for (int c = 0; c < 3; c++) {
                int shift = 16 - c * 8;
                int a = (live >> shift) & 255, b = (idle >> shift) & 255;
                rgb[i*3+c] = (byte) Math.round(multi ? Math.min(255, a + b*(1-mix)) : b + (a-b)*mix);
            }
        }
        int bpm = beat == null ? 0 : beat.bpm(nowMs);
        previous = new StripFrame(rgb, null, !active, colors.target(), colors.revision(),
                mode, n > 0 ? (int) Math.round(1000.0 * over / n) : 0,
                bpm, bpm == 0 ? 0 : (int)Math.round(100*beat.confidence));
        return previous;
    }
}
