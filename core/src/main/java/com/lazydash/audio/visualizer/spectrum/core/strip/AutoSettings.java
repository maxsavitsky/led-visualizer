package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.util.*;

/** Auto DJ uses preset names, so importing a copy cannot shift an assignment. */
public final class AutoSettings {
    public static final int TIMER=0, STRONG=1, MEASURES=2, PAUSE=3, ADAPTIVE=4;
    public static final int[] BEATS={0,1,2,4,8};
    public int trigger, seconds=30, fade=2, sync, measures=8, strength=75, pauseMs=1000;
    public int sensitivity=100, dynamics=65, hold=6;
    public boolean shuffle;
    public final String[] states={"Forest Mist","Aurora Wake","Neon Club"};
    public final Set<String> selected=new LinkedHashSet<>();

    public static AutoSettings current(PresetBook book) {
        AutoSettings s=parse(CoreConfig.automation);
        List<String> names=Arrays.asList(book.names());
        s.selected.retainAll(names);
        if (s.selected.size()<2) {
            s.selected.clear();
            for (int i=0;i<names.size();i++)
                if (!book.file(i).hasStrobe()) s.selected.add(names.get(i));
        }
        for (int i=0;i<3;i++) if (!names.contains(s.states[i])) s.states[i]=names.get(i);
        return s;
    }

    private static int read(String value,int min,int max) {
        int n=Integer.parseInt(value);
        if (n<min || n>max) throw new IllegalArgumentException();
        return n;
    }

    private static AutoSettings parse(String encoded) {
        var s=new AutoSettings();
        if (encoded==null || !encoded.startsWith("1|")) return s;
        String[] parts=encoded.split("\\|",-1);
        if (parts.length<15) return s;
        try {
            s.trigger=read(parts[1],0,4);
            s.seconds=read(parts[2],2,3600);
            s.fade=read(parts[3],0,30);
            s.sync=read(parts[4],0,BEATS.length-1);
            s.measures=read(parts[5],1,64);
            s.strength=read(parts[6],1,100);
            s.pauseMs=read(parts[7],200,10000);
            s.sensitivity=read(parts[8],25,300);
            s.dynamics=read(parts[9],0,100);
            s.hold=read(parts[10],1,60);
            s.shuffle=read(parts[11],0,1)==1;
            System.arraycopy(parts,12,s.states,0,3);
            for (int i=15;i<parts.length;i++) if (!parts[i].isEmpty()) s.selected.add(parts[i]);
            return s;
        } catch (IllegalArgumentException ex) { return new AutoSettings(); }
    }

    public String save() {
        String data="1|"+trigger+"|"+seconds+"|"+fade+"|"+sync+"|"+measures+"|"+strength+"|"+pauseMs+
                "|"+sensitivity+"|"+dynamics+"|"+hold+"|"+(shuffle?1:0)+"|"+String.join("|",states)+
                "|"+String.join("|",selected);
        return CoreConfig.automation=data;
    }

    static void relink(String old,String replacement) {
        if (CoreConfig.automation.isEmpty()) return;
        AutoSettings s=parse(CoreConfig.automation);
        if (s.selected.remove(old) && replacement!=null) s.selected.add(replacement);
        for (int i=0;i<3;i++) if (s.states[i].equals(old))
            s.states[i]=replacement==null ? new AutoSettings().states[i] : replacement;
        s.save();
    }
}
