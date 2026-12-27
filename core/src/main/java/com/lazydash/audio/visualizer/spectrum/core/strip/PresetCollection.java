package com.lazydash.audio.visualizer.spectrum.core.strip;

import java.util.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.Palette.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.WaveType.*;

final class PresetCollection {
    private static Layer layer(int mode,Palette color,int intensity,int blend) {
        var l=new Layer(0,mode,true,intensity,blend);
        l.reset();
        l.palette=color.ordinal();
        return l;
    }

    private static Layer wave(int type,Palette color,int power,int blend,int direction,int sync,int width,int decay) {
        var l=layer(BEAT_WAVES,color,power,blend);
        var p=l.options;
        p.set(TYPE,type);
        p.set(DIRECTION,direction);
        p.set(SPEED,1);
        p.set(SYNC,sync);
        p.set(WIDTH,width);
        p.set(DECAY,decay);
        p.set(POWER,100);
        p.set(RADIUS,2);
        p.set(LIFE,type==PULSE ? 400 : sync==3 ? 3600 : 2000);
        p.set(RESPONSE,70);
        return l;
    }

    private static Layer mask(Layer l,int minimum,int contrast,int radius) {
        l.target=1;
        l.minimum=minimum;
        l.contrast=contrast;
        l.smoothing=radius;
        return l;
    }

    private static PresetFile mix(String name,int silence,Layer... layers) {
        var mix=new FusionSettings();
        for (int i=0;i<layers.length;i++) {
            var l=layers[i];
            var row=new Layer(i,l.mode,true,l.intensity,l.blend);
            row.options=l.options.copy();
            row.palette=l.palette;
            row.target=l.target;
            row.minimum=l.minimum;
            row.contrast=l.contrast;
            row.smoothing=l.smoothing;
            layers[i]=row;
        }
        int base=layers[0].palette;
        layers[0].palette=SHARED;
        mix.layers=layers;
        return PresetFile.create(name,mix,base,base,silence);
    }

    static List<PresetFile> effects() {
        Palette[] colors={Magma,Ice,NorthernLights,Cyberpunk,Candy,Tropical,WarmWhite};
        var result=new ArrayList<PresetFile>();
        String[] names=modeNames();
        for (int mode=AUDIO_FIRE;mode<=STROBE;mode++)
            result.add(mix(names[indexOfMode(mode)],DARK,layer(mode,colors[mode-AUDIO_FIRE],100,NORMAL)));
        return result;
    }

    static List<PresetFile> create() {
        var fire=wave(MULTIPLE,Fire,100,SCREEN,2,2,8,35);
        fire.options.set(COLOR,WaveStyle.SEQUENCE);
        var shock=wave(SHOCKWAVE,Ice,100,ADD,2,2,6,40);
        shock.options.set(FLASH,40);
        var inward=wave(MULTIPLE,Ice,90,SCREEN,3,3,10,45);
        inward.options.set(STRIDE,1);
        var gradient=layer(FREQUENCY,Tropical,70,NORMAL);
        gradient.options.set(GRADIENT,1);
        var pulse=wave(PULSE,WarmWhite,55,SCREEN,0,1,10,50);
        pulse.options.set(STRIDE,1);
        return Arrays.asList(
            mix("Ocean Fire",DARK,layer(HARMONIC,Ocean,65,NORMAL),fire),
            mix("Neon Club",DARK,layer(HARMONIC,Cyberpunk,70,NORMAL),shock),
            mix("Polar Echo",DIM,layer(HARMONIC,NorthernLights,75,NORMAL),wave(RIPPLE,Lavender,85,SCREEN,2,2,5,45)),
            mix("Counterflow",DARK,layer(HARMONIC,DeepSpace,65,NORMAL),wave(MULTIPLE,Fire,90,SCREEN,2,2,7,40),inward),
            mix("Aurora Wake",DIM,layer(HARMONIC,Ocean,65,NORMAL),layer(AURORA,Cyberpunk,80,SCREEN),
                    mask(wave(MULTIPLE,Ice,100,BRIGHTNESS_MASK,2,3,25,75),15,130,8),
                    wave(MULTIPLE,Fire,95,SCREEN,2,2,6,30)),
            mix("Sunset Gaps",ANIMATED,layer(HARMONIC,Arctic,85,NORMAL),layer(AURORA,Sunset,60,SCREEN),
                    mask(layer(HARMONIC,Ice,100,INVERSE_MASK),5,150,6),wave(MULTIPLE,Ice,100,ADD,2,2,7,40)),
            mix("Aurora Cut",DARK,layer(HARMONIC,DeepSpace,75,NORMAL),layer(AURORA,NorthernLights,65,SCREEN),
                    mask(wave(MULTIPLE,Ice,100,INVERSE_MASK,2,2,20,40),0,100,2),
                    wave(MULTIPLE,Fire,100,SCREEN,2,2,5,40)),
            mix("Double Veil",DIM,layer(HARMONIC,Midnight,75,NORMAL),layer(AURORA,Synthwave,95,SCREEN),
                    mask(layer(HARMONIC,Ice,100,INVERSE_MASK),8,125,5),
                    mask(wave(MULTIPLE,Ice,100,BRIGHTNESS_MASK,2,3,32,70),10,130,8),fire),
            mix("Forest Mist",ANIMATED,layer(FLUID,Forest,75,NORMAL),layer(CINEMATIC,Ocean,40,SCREEN)),
            mix("Solar Pulse",DIM,layer(CINEMATIC,Magma,75,NORMAL),pulse),
            mix("Tidal Mirror",DARK,gradient,wave(RIPPLE,Ice,80,LIGHTEN,3,2,5,30)),
            mix("Midnight Rain",ANIMATED,layer(AURORA,Midnight,60,NORMAL),
                    wave(RIPPLE,Candy,70,SCREEN,4,1,4,25),layer(FLUID,Lavender,25,SCREEN)));
    }
}
