package com.lazydash.audio.visualizer.spectrum.core.strip;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** One portable sRGB palette. Decoding never changes application settings. */
public final class PaletteFile {
    private static final int LIMIT = 16 * 1024;
    private static final String TYPE = "led-palette";
    private final String name;
    private final ColorGradient gradient;

    public PaletteFile(String name, ColorGradient gradient) {
        if (!PaletteBook.validName(name)) throw new IllegalArgumentException("Invalid palette name");
        this.name = name.trim();
        this.gradient = gradient;
    }

    public static PaletteFile selected(int index) {
        var book = PaletteBook.current();
        return new PaletteFile(book.names()[index], book.get(index));
    }

    public String name() { return name; }
    public ColorGradient gradient() { return gradient; }

    public String fileName() {
        return "palette-" + name.replaceAll("[^\\p{L}\\p{N} _.-]", "_") + ".json";
    }

    public byte[] encode() {
        StringWriter text = new StringWriter();
        try (JsonWriter out = new JsonWriter(text)) {
            out.setIndent("  ");
            out.beginObject().name("type").value(TYPE).name("version").value(1).name("name").value(name);
            out.name("stops").beginArray();
            for (int i = 0; i < gradient.size(); i++) {
                out.beginObject().name("position").value(gradient.position(i))
                        .name("color").value(String.format(Locale.ROOT, "#%06X", gradient.rgb(i))).endObject();
            }
            out.endArray().endObject();
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
        return (text + "\n").getBytes(StandardCharsets.UTF_8);
    }

    public static PaletteFile read(InputStream input) throws IOException {
        byte[] bytes = new byte[LIMIT + 1];
        int length = 0;
        while (length < bytes.length) {
            int read = input.read(bytes, length, bytes.length - length);
            if (read < 0) break;
            if (read == 0) throw new IOException("Empty read");
            length += read;
        }
        if (length > LIMIT) throw new IOException("Palette exceeds 16 KiB");
        try (var in = new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes, 0, length),
                StandardCharsets.UTF_8.newDecoder()))) {
            in.setStrictness(Strictness.STRICT);
            boolean type = false, version = false;
            String name = null;
            ColorGradient gradient = null;
            in.beginObject();
            while (in.hasNext()) {
                switch (in.nextName()) {
                    case "type" -> {
                        require(!type && TYPE.equals(string(in)));
                        type = true;
                    }
                    case "version" -> {
                        require(!version && in.peek() == JsonToken.NUMBER);
                        if (!"1".equals(in.nextString())) throw new UnsupportedVersion();
                        version = true;
                    }
                    case "name" -> {
                        require(name == null);
                        name = string(in);
                    }
                    case "stops" -> {
                        require(gradient == null);
                        gradient = readStops(in);
                    }
                    default -> throw new IOException("Unknown palette field");
                }
            }
            in.endObject();
            require(type && version && gradient != null && name != null && in.peek() == JsonToken.END_DOCUMENT);
            return new PaletteFile(name, gradient);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new IOException("Invalid palette", e);
        }
    }

    public static final class UnsupportedVersion extends IOException {
        private UnsupportedVersion() { super("Unsupported palette version"); }
    }

    private static ColorGradient readStops(JsonReader in) throws IOException {
        double[] positions = new double[16];
        int[] rgb = new int[16];
        int n = 0;
        in.beginArray();
        while (in.hasNext()) {
            require(n < 16);
            boolean position = false, color = false;
            in.beginObject();
            while (in.hasNext()) {
                switch (in.nextName()) {
                    case "position" -> {
                        require(!position && in.peek() == JsonToken.NUMBER);
                        positions[n] = in.nextDouble();
                        position = true;
                    }
                    case "color" -> {
                        require(!color);
                        String hex = string(in);
                        require(hex.matches("#[0-9a-fA-F]{6}"));
                        rgb[n] = Integer.parseInt(hex.substring(1), 16);
                        color = true;
                    }
                    default -> throw new IOException("Unknown color stop field");
                }
            }
            in.endObject();
            require(position && color);
            n++;
        }
        in.endArray();
        return new ColorGradient(java.util.Arrays.copyOf(positions, n), java.util.Arrays.copyOf(rgb, n));
    }

    private static String string(JsonReader in) throws IOException {
        require(in.peek() == JsonToken.STRING);
        return in.nextString();
    }

    private static void require(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid palette");
    }
}
