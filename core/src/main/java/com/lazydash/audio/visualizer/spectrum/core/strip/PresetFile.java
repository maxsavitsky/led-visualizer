package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.google.gson.*;
import com.google.gson.stream.*;
import com.lazydash.audio.visualizer.spectrum.core.CoreConfig;
import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.lazydash.audio.visualizer.spectrum.core.strip.FusionSettings.*;

/** Portable v1 snapshots. Palette numbers refer only to this document. */
public final class PresetFile {
    private static final int LIMIT_BYTES=65536;
    private static final String TYPE="led-fusion";
    private final JsonObject data;

    private PresetFile(JsonObject data) { this.data=data; }
    boolean hasStrobe() {
        for (var layer:data.getAsJsonArray("layers"))
            if (layer.getAsJsonObject().get("mode").getAsInt()==StripRenderer.STROBE) return true;
        return false;
    }

    public String name() { return data.get("name").getAsString(); }
    public byte[] encode() { return data.toString().getBytes(UTF_8); }
    public String fileName() { return "fusion-"+name().replaceAll("[^\\p{L}\\p{N} _.-]","_")+".json"; }

    PresetFile renamed(String name) {
        var copy=data.deepCopy();
        copy.addProperty("name",name);
        return new PresetFile(copy);
    }

    public static PresetFile capture(String name) {
        return create(name,FusionSettings.current(),CoreConfig.harmonicPalette,
                CoreConfig.moodFallback,CoreConfig.harmonicSilence);
    }

    static PresetFile create(String name,FusionSettings mix,int shared,int fallback,int silence) {
        if (!PaletteBook.validName(name)) throw new IllegalArgumentException();
        var out=new JsonObject();
        out.addProperty("type",TYPE);
        out.addProperty("version",1);
        out.addProperty("name",name.trim());
        out.addProperty("silence",silence);
        var colors=new ArrayList<Integer>();
        colors.add(shared);
        if (!colors.contains(fallback)) colors.add(fallback);
        out.addProperty("fallback",colors.indexOf(fallback));
        var layers=new JsonArray();
        for (Layer layer:mix.layers) {
            var obj=new JsonObject();
            obj.addProperty("id",layer.id);
            obj.addProperty("mode",layer.mode);
            obj.addProperty("enabled",layer.enabled);
            obj.addProperty("intensity",layer.intensity);
            obj.addProperty("blend",layer.blend);
            obj.addProperty("target",layer.target);
            obj.addProperty("minimum",layer.minimum);
            obj.addProperty("contrast",layer.contrast);
            obj.addProperty("smoothing",layer.smoothing);
            if (layer.palette!=SHARED && !colors.contains(layer.palette)) colors.add(layer.palette);
            obj.addProperty("palette",colors.indexOf(layer.palette));
            var options=new JsonObject();
            for (var key:LayerOptions.Key.values()) options.addProperty(key.name(),layer.options.get(key));
            obj.add("options",options);
            layers.add(obj);
        }
        out.add("layers",layers);
        var palettes=new JsonArray();
        for (int index:colors) {
            if (index<0 || index>=PaletteBook.current().size()) index=0;
            palettes.add(JsonParser.parseString(new String(PaletteFile.selected(index).encode(),UTF_8)));
        }
        out.add("palettes",palettes);
        return new PresetFile(out);
    }

    private static void require(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid Fusion preset");
    }

    // Reject duplicate keys, deep nesting and trailing data before touching local settings.
    private static JsonElement element(JsonReader in,int depth) throws IOException {
        require(depth<9);
        switch (in.peek()) {
            case BEGIN_OBJECT -> {
                var obj=new JsonObject();
                in.beginObject();
                while (in.hasNext()) {
                    String name=in.nextName();
                    require(!obj.has(name));
                    obj.add(name,element(in,depth+1));
                }
                in.endObject();
                return obj;
            }
            case BEGIN_ARRAY -> {
                var array=new JsonArray();
                in.beginArray();
                while (in.hasNext()) {
                    require(array.size()<16);
                    array.add(element(in,depth+1));
                }
                in.endArray();
                return array;
            }
            case NUMBER -> {
                String number=in.nextString();
                require(number.length()<=32 && Double.isFinite(Double.parseDouble(number)));
                return JsonParser.parseString(number);
            }
            case STRING -> { return new JsonPrimitive(in.nextString()); }
            case BOOLEAN -> { return new JsonPrimitive(in.nextBoolean()); }
            default -> throw new IOException("Unexpected JSON value");
        }
    }

    private static int number(JsonObject o,String key,int min,int max) throws IOException {
        require(o.has(key) && o.get(key).isJsonPrimitive() && o.getAsJsonPrimitive(key).isNumber());
        int n=Integer.parseInt(o.get(key).getAsString());
        require(n>=min && n<=max);
        return n;
    }

    public static PresetFile read(InputStream input) throws IOException {
        byte[] bytes=new byte[LIMIT_BYTES+1];
        int length=0;
        while (length<bytes.length) {
            int read=input.read(bytes,length,bytes.length-length);
            if (read<0) break;
            require(read>0);
            length+=read;
        }
        require(length<=LIMIT_BYTES);
        try (var in=new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes,0,length),UTF_8.newDecoder()))) {
            in.setStrictness(Strictness.STRICT);
            JsonObject obj=element(in,0).getAsJsonObject();
            require(in.peek()==JsonToken.END_DOCUMENT && obj.size()==7);
            require(new JsonPrimitive(TYPE).equals(obj.get("type")));
            number(obj,"version",1,1);
            require(obj.has("name") && obj.getAsJsonPrimitive("name").isString()
                    && PaletteBook.validName(obj.get("name").getAsString()));
            var file=new PresetFile(obj);
            file.decode(false,null);
            return file;
        } catch (RuntimeException e) {
            throw new IOException("Invalid Fusion preset",e);
        }
    }

    record Scene(String name,FusionSettings mix,ColorGradient[] colors,int silence) {}

    Scene scene() {
        ColorGradient[] colors=new ColorGradient[data.getAsJsonArray("palettes").size()];
        try {
            return new Scene(name(),decode(false,colors),colors,data.get("silence").getAsInt());
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private FusionSettings decode(boolean install,ColorGradient[] colorsOut) throws IOException {
        JsonArray colors=data.getAsJsonArray("palettes");
        require(colors.size()>0 && colors.size()<=LIMIT+2);
        PaletteFile[] files=new PaletteFile[colors.size()];
        for (int i=0;i<files.length;i++)
            files[i]=PaletteFile.read(new ByteArrayInputStream(colors.get(i).toString().getBytes(UTF_8)));
        if (colorsOut!=null) for (int i=0;i<files.length;i++) colorsOut[i]=files[i].gradient();
        int fallback=number(data,"fallback",0,files.length-1);
        int silence=number(data,"silence",0,2);
        JsonArray rows=data.getAsJsonArray("layers");
        require(rows.size()>0 && rows.size()<=LIMIT);
        FusionSettings mix=new FusionSettings();
        mix.layers=new Layer[rows.size()];
        int seen=0;
        boolean[] used=new boolean[files.length];
        used[0]=used[fallback]=true;
        for (int i=0;i<rows.size();i++) {
            var o=rows.get(i).getAsJsonObject();
            require(o.size()==11 && o.getAsJsonPrimitive("enabled").isBoolean());
            int id=number(o,"id",0,LIMIT-1);
            require((seen & (1<<id))==0);
            seen|=1<<id;
            int mode=number(o,"mode",2,StripRenderer.STROBE);
            require(validMode(mode));
            Layer l=new Layer(id,mode,o.get("enabled").getAsBoolean(),
                    number(o,"intensity",0,100),number(o,"blend",0,INVERSE_MASK));
            l.target=number(o,"target",STACK,LIMIT-1);
            l.minimum=number(o,"minimum",0,100);
            l.contrast=number(o,"contrast",0,300);
            l.smoothing=number(o,"smoothing",0,24);
            l.palette=number(o,"palette",SHARED,files.length-1);
            if (l.palette!=SHARED) used[l.palette]=true;
            var options=o.getAsJsonObject("options");
            require(options.size()==LayerOptions.Key.values().length);
            for (var key:LayerOptions.Key.values())
                l.options.set(key,number(options,key.name(),key.min,key.max));
            mix.layers[i]=l;
        }
        for (Layer l:mix.layers) if (l.target!=STACK) {
            int i=mix.indexOf(l.target);
            require(l.isMask() && i>=0 && !mix.layers[i].isMask());
        }
        for (boolean referenced:used) require(referenced);
        if (install) {
            int[] ids=new int[files.length];
            for (int i=0;i<files.length;i++) ids[i]=resolve(files[i]);
            for (Layer l:mix.layers) if (l.palette!=SHARED) l.palette=ids[l.palette];
            CoreConfig.moodFallback=ids[fallback];
            CoreConfig.harmonicSilence=silence;
            PaletteBook.select(ids[0]);
        }
        return mix;
    }

    private static int resolve(PaletteFile file) {
        PaletteBook book=PaletteBook.current();
        ColorGradient a=file.gradient();
        outer: for (int i=0;i<book.size();i++) {
            ColorGradient b=book.get(i);
            if (a.size()!=b.size()) continue;
            for (int j=0;j<a.size();j++)
                if (a.rgb(j)!=b.rgb(j) || a.position(j)!=b.position(j)) continue outer;
            return i;
        }
        int index=book.size();
        book.save(-1,book.unique(file.name()),a);
        return index;
    }

    void apply() {
        try { decode(true,null).save(); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
}
