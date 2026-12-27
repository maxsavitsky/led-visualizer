package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import static com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;

/** Local to one layer. The order of keys is the v2 storage order. */
public final class LayerOptions {
    public enum Key {
        RADIUS(0,12,4), GRADIENT(2), INVERT(1), REACTION(3), TYPE(4), DIRECTION(6),
        X(0,100,50), Y(0,100,50), SPEED(1), SYNC(0,4,2), TRAVEL(200,10000,2000),
        LIFE(100,10000,2000), WIDTH(1,100,10), STRIDE(4), FLASH(0,100,100),
        COUNT(2,8,3), INTERVAL(50,500,180), POWER(0,100,85), DECAY(0,100,45),
        MIX(2), COLOR(4), FIXED(0,100,50), RESPONSE(0,100,100),
        GAIN(0,200,100), THRESHOLD(10,95,60), COMPRESSION(0,100,100);

        public final int min, max, initial;
        Key(int max) { this(0,max,0); }
        Key(int min,int max,int initial) {
            this.min=min;
            this.max=max;
            this.initial=initial;
        }
    }

    private static final Key[] KEYS = Key.values();
    private final int[] values = new int[KEYS.length];
    private final int mode;

    public LayerOptions(int mode) {
        this.mode = mode;
        for (Key key : KEYS) values[key.ordinal()] = key.initial;
        if (effect(mode)) {
            set(RADIUS,mode==STARFIELD || mode==SPECTRAL_COMETS ? 0 : 3);
            set(LIFE,switch(mode) {
                case AUDIO_FIRE -> 180;
                case STARFIELD -> 450;
                case MUSIC_GRADIENT -> 300;
                case SPECTRAL_COMETS -> 260;
                default -> 1200;
            });
            set(WIDTH,mode==MUSIC_GRADIENT ? 75 : mode==BASS_TUNNEL ? 18 : 10);
            set(TRAVEL,mode==BASS_TUNNEL ? 450 : mode==STROBE ? 500 : 2400);
            set(INTERVAL,120);
            set(POWER,mode==STROBE ? 30 : 100);
        }
        if (mode == BEAT_WAVES) set(COMPRESSION,0);
    }

    LayerOptions copy() {
        LayerOptions result = new LayerOptions(mode);
        System.arraycopy(values,0,result.values,0,values.length);
        return result;
    }

    public int get(Key key) { return values[key.ordinal()]; }

    public int min(Key key) { return mode==STROBE && key==TRAVEL ? 500 : key.min; }

    public void set(Key key,int value) {
        values[key.ordinal()] = Math.max(min(key),Math.min(key.max,value));
    }

    public boolean visible(Key key) {
        if (effect(mode)) return switch(key) {
            case GAIN, THRESHOLD, COMPRESSION, POWER -> true;
            case RADIUS -> mode!=STROBE;
            case LIFE -> mode!=LIQUID_PLASMA && mode!=STROBE;
            case TRAVEL -> mode==STROBE || mode==LIQUID_PLASMA || mode==BASS_TUNNEL || mode==SPECTRAL_COMETS;
            case WIDTH -> mode==STARFIELD || mode==SPECTRAL_COMETS || mode==BASS_TUNNEL || mode==MUSIC_GRADIENT;
            case INTERVAL, FIXED -> mode==STROBE;
            default -> false;
        };
        boolean wave = mode == BEAT_WAVES;
        int type = get(TYPE);
        boolean multi = wave && type != WaveType.CLASSIC;
        boolean moving = wave && type != WaveType.PULSE;
        return switch (key) {
            case RADIUS -> !wave || moving;
            case GRADIENT, INVERT -> mode == FREQUENCY;
            case REACTION -> !wave;
            case TYPE, COLOR, RESPONSE -> wave;
            case DIRECTION -> moving;
            case X,Y -> moving && get(DIRECTION)==6;
            case SPEED, WIDTH -> multi && moving;
            case SYNC -> multi && moving && get(SPEED)==1;
            case TRAVEL -> multi && moving && get(SPEED)==0;
            case LIFE, STRIDE, MIX -> multi;
            case FLASH -> wave && type==WaveType.SHOCKWAVE;
            case COUNT, INTERVAL -> wave && type==WaveType.RIPPLE;
            case POWER, DECAY -> wave || get(REACTION)!=0;
            case FIXED -> wave && get(COLOR)==WaveStyle.FIXED;
            case GAIN, THRESHOLD, COMPRESSION -> wave || ambient(mode);
        };
    }

    static LayerOptions capture(int mode) {
        var p = new LayerOptions(mode);
        if (effect(mode)) return p;
        p.set(RADIUS,CoreConfig.harmonicRadius);
        p.set(GRADIENT,CoreConfig.gradientDirection);
        p.set(INVERT,CoreConfig.gradientInverted ? 1 : 0);
        p.set(REACTION,CoreConfig.beatReaction(mode));
        boolean wave = mode==BEAT_WAVES;
        int type = wave ? CoreConfig.waveType : 0;
        p.set(TYPE,type);
        p.set(DIRECTION,type==0 ? CoreConfig.beatDirection : CoreConfig.multiDirection);
        p.set(X,type==0 ? CoreConfig.beatX : CoreConfig.multiX);
        p.set(Y,type==0 ? CoreConfig.beatY : CoreConfig.multiY);
        p.set(POWER,type==0 ? CoreConfig.beatStrength : CoreConfig.multiStrength);
        p.set(DECAY,type==0 ? CoreConfig.beatDecay : CoreConfig.multiDecay);
        p.set(SPEED,CoreConfig.waveSpeed);
        p.set(SYNC,CoreConfig.waveSync);
        p.set(TRAVEL,CoreConfig.waveTravelMs);
        p.set(LIFE,CoreConfig.waveLifeMs);
        p.set(WIDTH,CoreConfig.waveWidth);
        p.set(STRIDE,CoreConfig.waveStride);
        p.set(FLASH,CoreConfig.shockFlash);
        p.set(COUNT,CoreConfig.rippleCount);
        p.set(INTERVAL,CoreConfig.rippleIntervalMs);
        WaveStyle style = WaveStyle.parse(WaveStyle.settings(type));
        p.set(MIX,style.blend);
        p.set(COLOR,style.color);
        p.set(FIXED,style.fixed);
        p.set(RESPONSE,style.response);
        SoftClip clip = wave ? style.clip : SoftClip.parse(SoftClip.settings(mode));
        p.set(GAIN,clip.gain());
        p.set(THRESHOLD,clip.threshold());
        p.set(COMPRESSION,clip.strength());
        return p;
    }

    SoftClip clip() { return new SoftClip(get(GAIN),get(THRESHOLD),get(COMPRESSION)); }
    WaveStyle style() { return new WaveStyle(get(MIX),get(COLOR),get(FIXED),get(RESPONSE),clip()); }

    void appendTo(StringBuilder out) {
        for (int value : values) out.append(',').append(value);
    }

    void read(String[] fields,int offset) {
        if (fields.length!=offset+KEYS.length) throw new IllegalArgumentException();
        for (Key key : KEYS) set(key,Integer.parseInt(fields[offset++]));
    }
}
