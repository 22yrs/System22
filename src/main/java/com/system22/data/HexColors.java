package com.system22.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import com.system22.util.ErrorReport;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class HexColors implements TypeAdapterFactory {
    private static final Set<String> OTHER = Set.of("mapPlayerHeadBackground", "mapPlayerHeadOwnBackground",
            "splitsRealCompleted", "splitsRealInactive", "splitsRealOngoing", "splitsTickCompleted", "splitsTickInactive", "splitsTickOngoing");
    private static final String MAP = "splitsNameColors";
    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{8}");
    static final Set<String> FIELDS = fields();

    private static Set<String> fields() {
        Set<String> out = new LinkedHashSet<>();
        for (Field f : Settings.class.getDeclaredFields()) {
            if (f.getType() == int.class && !Modifier.isStatic(f.getModifiers())
                    && (f.getName().contains("Color") || OTHER.contains(f.getName()))) out.add(f.getName());
        }
        return out;
    }

    @Override
    public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
        if (type.getRawType() != Settings.class) return null;
        TypeAdapter<T> delegate = gson.getDelegateAdapter(this, type);
        TypeAdapter<JsonElement> tree = gson.getAdapter(JsonElement.class);
        return new TypeAdapter<>() {
            @Override
            public void write(JsonWriter out, T value) throws IOException {
                JsonElement e = delegate.toJsonTree(value);
                if (e.isJsonObject()) {
                    JsonObject o = e.getAsJsonObject();
                    for (String k : FIELDS) toHex(o, k);
                    if (o.get(MAP) instanceof JsonObject m) for (String k : m.keySet()) toHex(m, k);
                }
                tree.write(out, e);
            }

            @Override
            public T read(JsonReader in) throws IOException {
                JsonElement e = tree.read(in);
                if (e != null && e.isJsonObject()) {
                    JsonObject o = e.getAsJsonObject();
                    List<String> bad = new ArrayList<>();
                    for (String k : FIELDS) fromHex(o, k, k, bad);
                    if (o.get(MAP) instanceof JsonObject m) for (String k : List.copyOf(m.keySet())) fromHex(m, k, MAP + "." + k, bad);
                    if (!bad.isEmpty()) ErrorReport.send("E118", "Settings Colour", new IllegalArgumentException(String.join(", ", bad) + " not #AARRGGBB, default used"));
                }
                return delegate.fromJsonTree(e);
            }
        };
    }

    private static void toHex(JsonObject o, String k) {
        if (o.get(k) instanceof JsonPrimitive p && p.isNumber()) o.addProperty(k, String.format("#%08X", p.getAsInt()));
    }

    private static void fromHex(JsonObject o, String k, String label, List<String> bad) {
        if (!(o.get(k) instanceof JsonPrimitive p) || !p.isString()) return;
        String s = p.getAsString();
        String h = s.length() == 7 && s.charAt(0) == '#' ? "#FF" + s.substring(1) : s;
        if (HEX.matcher(h).matches()) {
            o.addProperty(k, (int) Long.parseLong(h.substring(1), 16));
            return;
        }
        o.remove(k);
        bad.add(label + " = \"" + s + "\"");
    }
}
