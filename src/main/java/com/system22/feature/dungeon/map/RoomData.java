package com.system22.feature.dungeon.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.reflect.TypeToken;
import com.system22.util.ErrorReport;
import net.minecraft.core.BlockPos;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RoomData {

    private String name;
    private Room.Type type;
    private List<Integer> cores;
    private int secrets;
    private int findableSecrets;
    private Room.Shape shape;
    private boolean prince;
    private Map<String, List<BlockPos>> secretDetails;

    public String getName()         { return name; }
    public Room.Type getType()      { return type; }
    public int getSecrets()         { return secrets; }
    public int getFindableSecrets() { return Math.max(findableSecrets, secrets); }
    public Room.Shape getShape()    { return shape; }
    public boolean getPrince()      { return prince; }
    public Map<String, List<BlockPos>> getSecretDetails() { return secretDetails; }

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(Room.Shape.class,
                    (JsonDeserializer<Room.Shape>) (json, t, ctx) -> {
                        if (json == null || json.isJsonNull() || !json.isJsonPrimitive()) return Room.Shape.UNKNOWN;
                        Room.Shape s = Room.Shape.fromStr(json.getAsString());
                        return s == null ? Room.Shape.UNKNOWN : s;
                    })
            .registerTypeAdapter(BlockPos.class,
                    (JsonDeserializer<BlockPos>) (json, t, ctx) -> {
                        try {
                            if (json.isJsonObject()) {
                                var o = json.getAsJsonObject();
                                return new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
                            }
                            String[] p = json.getAsString().split(",\\s*");
                            return new BlockPos(
                                    p.length > 0 ? Integer.parseInt(p[0].trim()) : 0,
                                    p.length > 1 ? Integer.parseInt(p[1].trim()) : 0,
                                    p.length > 2 ? Integer.parseInt(p[2].trim()) : 0);
                        } catch (Exception e) {
                            ErrorReport.send("E1207", "Room Data Position", e);
                            return new BlockPos(0, 0, 0);
                        }
                    })
            .create();

    private static final String ROOMS_RESOURCE = "assets/system22/map/rooms.json";

    private static Map<Integer, RoomData> roomMap = new HashMap<>();
    private static boolean loaded = false;

    public static RoomData getRoomData(int core) {
        return roomMap.get(core);
    }

    public static boolean isLoaded() { return loaded; }

    public static RoomData byName(String name) {
        for (RoomData rd : roomMap.values()) if (name.equals(rd.name)) return rd;
        return null;
    }

    public static boolean isPuzzle(String name) {
        for (RoomData rd : roomMap.values()) {
            if (rd.type == Room.Type.PUZZLE && rd.name != null && rd.name.equals(name)) return true;
        }
        return false;
    }

    public static void loadRoomData() {
        try {
            Map<Integer, RoomData> built = readFromClasspath();
            if (built == null) return;
            roomMap = built;
            loaded = true;
        } catch (Exception e) {
            ErrorReport.send("E206", "Room Data", e);
        }
    }

    private static Map<Integer, RoomData> readFromClasspath() {
        try (InputStream in = RoomData.class.getClassLoader().getResourceAsStream(ROOMS_RESOURCE)) {
            if (in == null) {
                ErrorReport.alert("E1208", "Room Data", "missing " + ROOMS_RESOURCE + " in the jar, rooms have no names or secrets");
                return null;
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return parse(reader);
            }
        } catch (Exception e) {
            ErrorReport.send("E1209", "Room Data File", e);
            return null;
        }
    }

    private static Map<Integer, RoomData> parse(Reader reader) {
        Type listType = new TypeToken<List<RoomData>>() {}.getType();
        List<RoomData> all = GSON.fromJson(reader, listType);
        if (all == null) return null;
        Map<Integer, RoomData> built = new HashMap<>();
        for (RoomData rd : all) {
            if (rd == null || rd.cores == null) continue;
            for (Integer core : rd.cores) {
                if (core != null) built.put(core, rd);
            }
        }
        return built;
    }
}
