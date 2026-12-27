package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** UI-thread library. The audio thread only sees the existing Fusion snapshot. */
public final class PresetBook {
    private final List<PresetFile> files=new ArrayList<>(PresetCollection.create());
    private final int builtIns;
    private static final List<String> RESERVED=Arrays.asList("Bars' height","Music mood","Harmonic Spectrum",
            "Frequency Gradient","Aurora","Cinematic","Fluid","Beat Waves","Fusion");

    public PresetBook() { this(true); }

    PresetBook(boolean restore) {
        int insert=files.size();
        for (String line:CoreConfig.presetLibrary.split("\n")) {
            if (line.isEmpty()) continue;
            try {
                PresetFile file=parse(line);
                if (available(file.name(),-1)) files.add(file);
            } catch (IOException ignored) { /* isolate damaged records */ }
        }
        // Older libraries may already contain a user preset with an effect name.
        for (PresetFile effect:PresetCollection.effects()) {
            String name=unique(effect.name());
            files.add(insert++,name.equals(effect.name()) ? effect : effect.renamed(name));
        }
        builtIns=insert;
        if (restore && active()<0 && !CoreConfig.activePreset.isEmpty()) select(-1);
    }

    PresetFile file(int i) { return files.get(i); }

    private static PresetFile parse(String line) throws IOException {
        return PresetFile.read(new ByteArrayInputStream(line.getBytes(UTF_8)));
    }

    public String[] names() {
        String[] result=new String[files.size()];
        for (int i=0;i<result.length;i++) result[i]=files.get(i).name();
        return result;
    }

    public int active() {
        for (int i=0;i<files.size();i++)
            if (files.get(i).name().equals(CoreConfig.activePreset)) return i;
        return -1;
    }

    public boolean editable() { return active()>=builtIns; }
    public String title() { return active()<0 ? "Fusion" : CoreConfig.activePreset; }

    private boolean available(String name,int except) {
        if (!PaletteBook.validName(name)) return false;
        for (String reserved:RESERVED) if (reserved.equalsIgnoreCase(name.trim())) return false;
        for (int i=0;i<files.size();i++)
            if (i!=except && files.get(i).name().equalsIgnoreCase(name.trim())) return false;
        return true;
    }

    public String unique(String source) {
        if (!PaletteBook.validName(source)) throw new IllegalArgumentException();
        String base=source.trim();
        if (available(base,-1)) return base;
        for (int i=2;;i++) {
            String suffix=" "+i;
            int n=Math.min(64-suffix.length(),base.length());
            if (Character.isHighSurrogate(base.charAt(n-1))) n--;
            String name=base.substring(0,n).trim()+suffix;
            if (available(name,-1)) return name;
        }
    }

    private void persist() {
        var out=new StringBuilder();
        for (int i=builtIns;i<files.size();i++) out.append(new String(files.get(i).encode(),UTF_8)).append('\n');
        CoreConfig.presetLibrary=out.toString();
    }

    public void select(int index) {
        if (index<0) {
            if (!CoreConfig.fusionBackup.isEmpty()) {
                try { parse(CoreConfig.fusionBackup).apply(); }
                catch (IOException ignored) { /* keep the working mix */ }
            }
            CoreConfig.fusionBackup="";
            CoreConfig.activePreset="";
            return;
        }
        PresetFile file=files.get(index);
        if (CoreConfig.fusionBackup.isEmpty())
            CoreConfig.fusionBackup=new String(PresetFile.capture("Fusion").encode(),UTF_8);
        file.apply();
        CoreConfig.activePreset=file.name();
    }

    public void importFile(PresetFile file) {
        files.add(file.renamed(unique(file.name())));
        persist();
        select(files.size()-1);
    }

    public void saveAs(String name) {
        if (!available(name,-1)) throw new IllegalArgumentException();
        importFile(PresetFile.capture(name));
    }

    public void update() {
        if (!editable()) throw new IllegalStateException();
        files.set(active(),PresetFile.capture(title()));
        persist();
    }

    public void rename(String name) {
        if (!editable() || !available(name,active())) throw new IllegalArgumentException();
        AutoSettings.relink(title(),name.trim());
        files.set(active(),files.get(active()).renamed(name.trim()));
        CoreConfig.activePreset=name.trim();
        persist();
    }

    public void delete() {
        if (!editable()) throw new IllegalStateException();
        AutoSettings.relink(title(),null);
        files.remove(active());
        persist();
        select(-1);
    }
}
