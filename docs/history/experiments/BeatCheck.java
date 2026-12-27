import be.tarsos.dsp.io.jvm.JVMAudioInputStream;
import com.lazydash.audio.visualizer.spectrum.core.audio.TarsosCoreAudioEngine;
import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.strip.*;
import javax.sound.sampled.*;
import java.util.*;
import java.nio.*;
import java.io.*;

class BeatCheck {
    public static void main(String[] args) {
        CoreConfig.useStripSpectrum();
        CoreConfig.barsColorMode=StripRenderer.BEAT_WAVES;
        for(int tempo:new int[]{90,120,0,-1,-2}) run(tempo);
    }
    static void run(int tempo) {
        int rate=48000, seconds=12;
        var pcm=ByteBuffer.allocate(seconds*rate*2).order(ByteOrder.LITTLE_ENDIAN);
        List<Integer> expected=new ArrayList<>();
        for(int i=0;i<seconds*rate;i++){
            int period=rate*60/(tempo>0?tempo:tempo==0&&i<7*rate?90:120);
            int k=(i-rate)%period;
            if(i>=rate && i<11*rate && k==0 && tempo>=0) expected.add(i/48);
            double t=k/(double)rate;
            double kick=i<rate || i>=11*rate ? 0 : (tempo<0?.0003:.7)*Math.sin(2*Math.PI*85*t)*Math.exp(-25*t);
            double pad=.075*Math.sin(2*Math.PI*440*i/rate)*Math.min(1,i/(double)rate);
            if (tempo==-2) {
                // A slow crossfade between two sustained chords without percussion.
                double time=i/(double)rate, blend=.5-.5*Math.cos(time*.7);
                pad=0;
                for(int hz:new int[]{220,277,330,392}) {
                    pad+=.04*((1-blend)*Math.sin(2*Math.PI*hz*time)
                            +blend*Math.sin(2*Math.PI*hz*1.12*time));
                }
                pad*=Math.min(1,time/2)*Math.min(1,(seconds-time)/2);
                kick=0;
            }
            pcm.putShort((short)(30000*(kick+pad)));
        }
        var engine=new TarsosCoreAudioEngine();
        var detector=new BeatDetector();
        int[] clock={60};
        List<BeatDetector.Beat> events=new ArrayList<>();
        List<Integer> times=new ArrayList<>(), bpms=new ArrayList<>();
        engine.getFttListenerList().add((hz,db)->{
            int now=clock[0]+=30;
            detector.frame(hz,db,now,50);
            var beat=detector.latest();
            if(beat!=null && beat.time==now){
                events.add(beat);
                times.add(now);
                bpms.add(beat.bpm(now));
            }
        });
        engine.start(new JVMAudioInputStream(new AudioInputStream(new ByteArrayInputStream(pcm.array()),
            new AudioFormat(rate,16,1,true,false),seconds*rate)),rate);
        if (expected.size()!=times.size()) throw new AssertionError(times);
        var renderer=new StripRenderer();
        var bars=List.of(new com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar(85,300));
        var delay=new IntSummaryStatistics();
        var error=new IntSummaryStatistics();
        BeatDetector.Beat current=null;
        int index=0;
        for(int now=0;now<14000;now+=33){
            boolean onset=index<events.size() && events.get(index).time<=now;
            if(onset) current=events.get(index++);
            var frame=renderer.render(bars,current,now);
            boolean dark=Arrays.equals(frame.rgb(),new byte[852]);
            if(onset){
                if(dark) throw new AssertionError("no wave");
                delay.accept(now-expected.get(index-1));
                if(tempo>0 && frame.bpm>0) error.accept(Math.abs(tempo-frame.bpm));
            }
            if((now>=12000 || tempo<0) && !dark) throw new AssertionError("residual light");
        }
        if(tempo>0 && (error.getCount()==0 || error.getMax()>3 || delay.getMax()>90))
            throw new AssertionError("tempo or delay");
        if(tempo==0 && (bpms.get(7)!=90 || Math.abs(bpms.get(13)-120)>2))
            throw new AssertionError("switch");
        System.out.println(tempo+" hits="+times.size()+"/"+expected.size()+" BPM="+bpms);
        if(tempo>0) System.out.println("Flash ms "+delay+" absolute BPM error "+error);
    }
}
