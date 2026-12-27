package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import com.lazydash.audio.visualizer.spectrum.core.model.FrequencyBar;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import static com.lazydash.audio.visualizer.spectrum.core.strip.AutoSettings.*;

/** Capture-local scheduler. No timer or JSON decoding is needed on ordinary frames. */
public final class AutoPlayer {
    // Android API 33 cannot reference java.lang.Record in the public API.
    public static final class Status {
        private final String preset;
        private final int state,energy,bpm,progress;
        private final long timestamp=System.nanoTime();

        Status(String preset,int state,int energy,int bpm,int progress) {
            this.preset=preset;
            this.state=state;
            this.energy=energy;
            this.bpm=bpm;
            this.progress=progress;
        }
        public String preset() { return preset; }
        public int state() { return state; }
        public int energy() { return energy; }
        public int bpm() { return bpm; }
        public int progress() { return progress; }
    }

    private static final List<FrequencyBar> SILENCE=Collections.singletonList(new FrequencyBar(80,0));
    private record Plan(String config,String library,AutoSettings settings,PresetFile.Scene[] scenes) {}
    private static volatile Plan prepared;
    private static volatile Status latest;
    private static final AtomicLong request=new AtomicLong();

    public static void next() { request.incrementAndGet(); }
    public static Status status() {
        Status s=latest;
        return s!=null && System.nanoTime()-s.timestamp<1_000_000_000L ? s : null;
    }

    public static void prepare(PresetBook book) {
        String config=CoreConfig.automation, library=CoreConfig.presetLibrary;
        var settings=AutoSettings.current(book);
        var names=Arrays.asList(book.names());
        var scenes=new ArrayList<PresetFile.Scene>();
        if (settings.trigger==ADAPTIVE) {
            for (String name:settings.states) scenes.add(book.file(names.indexOf(name)).scene());
        } else {
            for (int i=0;i<names.size();i++)
                if (settings.selected.contains(names.get(i))) scenes.add(book.file(i).scene());
        }
        prepared=new Plan(config,library,settings,scenes.toArray(new PresetFile.Scene[0]));
    }

    private Plan plan;
    private AutoSettings settings;
    private FusionRenderer current, outgoing;
    private int index, oldIndex, count, state, candidate;
    private long started, duration, last, lastHit, pendingSince, quietSince, requestId;
    private long audioAt;
    private boolean armed;
    private double energy, baseline;
    private List<FrequencyBar> previous;

    private void reset(Plan next,long now) {
        plan=next;
        settings=plan.settings();
        current=new FusionRenderer();
        outgoing=null;
        index=count=state=candidate=0;
        started=last=pendingSince=audioAt=now;
        lastHit=quietSince=Long.MIN_VALUE;
        energy=baseline=0;
        armed=false;
        previous=null;
        requestId=request.get();
    }

    private boolean analyze(List<FrequencyBar> bars,long now) {
        if (previous!=bars) {
            previous=bars;
            audioAt=now;
        }
        double sum=0, peak=0;
        if (now-audioAt<=150) for (FrequencyBar bar:bars) {
            double level=bar.getHeight()<=CoreConfig.minBarHeight ? 0 : bar.getHeightRatio();
            if (!Double.isFinite(level)) continue;
            sum+=level*level;
            peak=Math.max(peak,level);
        }
        boolean quiet=peak<=.025;
        if (quiet) {
            if (quietSince==Long.MIN_VALUE) quietSince=now;
        } else {
            armed=true;
            quietSince=Long.MIN_VALUE;
        }
        double rms=Math.sqrt(sum/Math.max(1,bars.size()));
        double target=Math.min(1,(1.6*rms+.2*peak)*settings.sensitivity/100.0);
        long dt=Math.max(0,now-last);
        energy+=(target-energy)*(-Math.expm1(-dt/(target>energy ? 320.0 : 850.0)));
        baseline+=(energy-baseline)*(-Math.expm1(-dt/4200.0));
        // Hysteresis and dwell prevent one kick from changing the musical section.
        int wanted=energy>=(state==2 ? .59 : .74) ? 2 :
                energy>=(state==1 ? .24 : .39) || energy>.22 && energy-baseline>.14 ? 1 : 0;
        if (candidate!=wanted) {
            candidate=wanted;
            pendingSince=now;
        }
        if (now-pendingSince>=650) state=candidate;
        last=now;
        return quiet;
    }

    private int advance(int size) {
        if (size<2) return index;
        return settings.shuffle ? (index+1+ThreadLocalRandom.current().nextInt(size-1))%size : (index+1)%size;
    }

    private int choose(BeatDetector.Beat beat,long now,boolean quiet) {
        boolean hit=beat!=null && beat.time>lastHit && now>=beat.time && now-beat.time<=150;
        if (hit) {
            // The first onset establishes the downbeat. Four intervals form a full 4/4 bar.
            if (lastHit==Long.MIN_VALUE || beat.time-lastHit>=2500) count=0;
            else count++;
            lastHit=beat.time;
        }
        if (outgoing!=null) return index;
        long elapsed=now-started;
        if (requestId!=request.get()) {
            requestId=request.get();
            return advance(plan.scenes.length);
        }
        boolean due=switch (settings.trigger) {
            case STRONG -> elapsed>=settings.seconds*1000L && hit && beat.strength*100>=settings.strength;
            case MEASURES -> hit && count>=settings.measures*4;
            case PAUSE -> quiet && armed && now-quietSince>=settings.pauseMs;
            case ADAPTIVE -> elapsed>=settings.hold*1000L && state!=index;
            default -> elapsed>=settings.seconds*1000L;
        };
        if (!due) return index;
        if (settings.trigger==PAUSE) armed=false;
        return settings.trigger==ADAPTIVE ? state : advance(plan.scenes.length);
    }

    private StripFrame frame(FusionRenderer renderer,int slot,List<FrequencyBar> bars,BeatDetector.Beat beat,long now) {
        double gain=settings.trigger==ADAPTIVE ? 1-(1-energy)*settings.dynamics/100.0 : 1;
        return renderer.automated(bars,beat,now,plan.scenes[slot],gain);
    }

    StripFrame render(List<FrequencyBar> bars,BeatDetector.Beat beat,long now) {
        if (plan==null || now<last || !Objects.equals(plan.config,CoreConfig.automation)
                || !Objects.equals(plan.library,CoreConfig.presetLibrary)) {
            Plan next=prepared;
            if (next==null || !Objects.equals(next.config,CoreConfig.automation)
                    || !Objects.equals(next.library,CoreConfig.presetLibrary)) {
                prepare(new PresetBook(false));
                next=prepared;
            }
            reset(next,now);
        }
        boolean quiet=analyze(bars,now);
        // A newly started scene must not treat a stalled capture as a fresh onset.
        if (now-audioAt>150) bars=SILENCE;
        int bpm=beat==null ? 0 : beat.bpm(now);
        if (outgoing!=null && now-started>=duration) outgoing=null;
        int target=choose(beat,now,quiet);
        if (target!=index) {
            duration=settings.sync>0 && bpm>0 ? Math.round(beat.period*BEATS[settings.sync]) : settings.fade*1000L;
            if (settings.trigger==TIMER) duration=Math.min(duration,settings.seconds*1000L);
            outgoing=duration>0 ? current : null;
            oldIndex=index;
            current=new FusionRenderer();
            index=target;
            started=now;
            count=0;
        }
        StripFrame result=frame(current,index,bars,beat,now);
        double t=outgoing==null ? 1 : (now-started)/(double)duration;
        latest=new Status(plan.scenes[index].name(),state,(int)Math.round(100*energy),bpm,
                (int)Math.round(t*100));
        if (outgoing==null) return result;
        StripFrame from=frame(outgoing,oldIndex,bars,beat,now);
        byte[] rgb=from.rgb(), dest=result.rgb();
        double alpha=t*t*(3-2*t);
        for (int i=0;i<rgb.length;i++)
            rgb[i]=(byte)Math.round((rgb[i]&255)*(1-alpha)+(dest[i]&255)*alpha);
        return new StripFrame(rgb,null,from.silent() && result.silent(),-1,0,StripRenderer.AUTO,0,
                bpm,result.beatConfidence);
    }
}
