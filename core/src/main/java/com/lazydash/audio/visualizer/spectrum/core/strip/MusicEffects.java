package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.List;
import java.util.Random;
import static com.lazydash.audio.visualizer.spectrum.core.strip.LayerOptions.Key.*;
import static com.lazydash.audio.visualizer.spectrum.core.strip.StripRenderer.*;

/** One history per Fusion slot. Time is in milliseconds, distances in strip lengths. */
final class MusicEffects {
    private final Random random = new Random();
    private double[] history = new double[CoreConfig.MAX_LED_COUNT];
    private double[] scratch = new double[CoreConfig.MAX_LED_COUNT];
    final double[] position = new double[CoreConfig.MAX_LED_COUNT];
    final double[] light = new double[CoreConfig.MAX_LED_COUNT];
    private final double[] bands = new double[3];
    private final double[] sums = new double[3];
    private final int[] counts = new int[3];
    private long previous = -1, onset = -10000;
    private double strength, phase;

    private static double unit(double x) { return Math.min(1,Math.max(0,x)); }

    boolean update(int mode, LayerOptions p, double[] energy, List<FrequencyBar> bars, int n, long now, BeatDetector.Beat beat) {
        double dt=previous<0 ? 33 : Math.max(0,now-previous);
        previous=now;
        double life=p.get(LIFE), travel=p.get(TRAVEL), width=p.get(WIDTH)*.01;
        double decay=Math.exp(-dt/life);
        double power=p.get(POWER)*.01;
        java.util.Arrays.fill(sums,0);
        java.util.Arrays.fill(counts,0);
        for (int i=0;i<n;i++) {
            int bin=i*(Math.min(n,bars.size())-1)/Math.max(1,n-1);
            double hz=bars.isEmpty() ? 0 : bars.get(bin).getHz();
            int band=hz<250 ? 0 : hz<4000 ? 1 : 2;
            sums[band]+=energy[i]*energy[i];
            counts[band]++;
        }
        for (int b=0;b<3;b++) {
            double rms=Math.sqrt(sums[b]/Math.max(1,counts[b]));
            bands[b]+=(rms-bands[b])*(1-Math.exp(-dt/(mode==MUSIC_GRADIENT ? life : 90)));
        }
        double bass=bands[0], mid=bands[1], high=bands[2];
        double total=bass+mid+high;
        double volume=unit(total*.85);
        phase+=dt/travel*(.45+volume);
        if (beat!=null && beat.time>onset && beat.time<=now && now-beat.time<150 &&
                (mode!=STROBE || beat.time-onset>=Math.max(500,travel))) {
            onset=beat.time;
            strength=unit(beat.strength);
        }
        double age=now-onset;
        double peak=0;
        for (int i=0;i<n;i++) {
            double x=i/(double)Math.max(1,n-1), e=energy[i];
            double v=0, hue=x;
            switch (mode) {
                case AUDIO_FIRE -> {
                    double heat=history[i]*.55+.225*(history[Math.max(0,i-1)]+history[Math.min(n-1,i+1)]);
                    double fuel=(.18*bass+e)*(.12+random.nextDouble()*.96);
                    v=scratch[i]=unit(heat*decay+fuel*(1-Math.exp(-dt/75)));
                    hue=v;
                }
                case STARFIELD -> {
                    v=history[i]*decay;
                    if (random.nextDouble()<1-Math.exp(-dt*e*width/130)) {
                        v=.45+.55*e;
                        position[i]=random.nextDouble();
                    }
                    history[i]=v;
                    hue=position[i];
                }
                case LIQUID_PLASMA -> {
                    double warp=Math.sin(9*x+phase*3+mid*4);
                    hue=.5+.5*Math.sin(6*x+warp+3*bass-phase*2);
                    v=volume*(.6+.4*Math.sin(12*x-warp+phase*4+high*5))+.3*e;
                }
                case BASS_TUNNEL -> {
                    double distance=Math.abs(2*x-1);
                    double d=(distance-age/travel)/width;
                    v=strength*(.35+.65*bass)*Math.exp(-d*d-age/life);
                    hue=distance;
                }
                case SPECTRAL_COMETS -> {
                    double source=i-dt*Math.max(1,n-1)/travel;
                    int j=Math.max(0,(int)source);
                    double tail=source<0 ? 0 : history[j]+(history[Math.min(n-1,j+1)]-history[j])*(source-j);
                    boolean launch=random.nextDouble()<1-Math.exp(-dt*e*e*width/180);
                    v=scratch[i]=Math.max(tail*decay,launch ? Math.sqrt(e) : 0);
                    hue=unit(.25*x+.75*v);
                }
                case MUSIC_GRADIENT -> {
                    double balance=(high-bass)/(total+.001);
                    hue=unit(.5+balance*.4+(x-.5)*width+.2*mid*Math.sin(Math.PI*x));
                    v=volume*(.7+.3*Math.cos(Math.PI*(x-.5-balance*.5)));
                }
                case STROBE -> {
                    hue=p.get(FIXED)*.01;
                    v=strength*Math.max(0,1-age/(double)p.get(INTERVAL));
                }
            }
            position[i]=hue;
            light[i]=power*v;
            peak=Math.max(peak,light[i]);
        }
        if (mode==AUDIO_FIRE || mode==SPECTRAL_COMETS) {
            double[] swap=history;
            history=scratch;
            scratch=swap;
        }
        return peak>.002;
    }
}
