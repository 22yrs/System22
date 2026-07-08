package com.system22.feature.dungeon.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Per-room database entry (name, secrets, crypts, shape, prince, core hashes) loaded from the
 * bundled {@code assets/system22/map/rooms.json} (140 rooms, taken verbatim from the source mod).
 *
 * {@code rooms.json} is a JSON <b>array</b> of these objects; field names below must match its keys.
 * Rooms are matched at scan time by a "core" hash computed from the room's block columns
 * ({@code Scan.calculateCore}); {@link #getRoomData(int)} maps that hash to an entry.
 *
 * Ported from Legitcat's {@code RoomData.kt} (its Kotlin failed to decompile; loader reconstructed
 * from the decompiled-Java companion + the JSON schema). {@code secretDetails}/{@code trappedChests}
 * (used only by Mimic / 3D secret waypoints) are intentionally not mapped in M3.
 */
public final class RoomData {

    private String name;
    private Room.Type type;
    private List<Integer> cores;
    private int crypts;
    private int secrets;
    private Room.Shape shape;
    private boolean prince;
    private Map<String, List<BlockPos>> secretDetails;

    public String getName()         { return name; }
    public Room.Type getType()      { return type; }
    public void setType(Room.Type t) { this.type = t; }
    public List<Integer> getCores() { return cores; }
    public int getCrypts()          { return crypts; }
    public int getSecrets()         { return secrets; }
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
                            return new BlockPos(0, 0, 0);
                        }
                    })
            .create();

    private static final Identifier ROOMS_JSON = Identifier.fromNamespaceAndPath("system22", "map/rooms.json");

    private static Map<Integer, RoomData> roomMap = new HashMap<>();
    private static boolean loaded = false;

    /** Look up a RoomData by world-scanned core hash, or null. */
    public static RoomData getRoomData(int core) {
        return roomMap.get(core);
    }

    public static boolean isLoaded() { return loaded; }

    /** Load rooms.json from resources into the core->RoomData map. Safe to call repeatedly. */
    public static void loadRoomData() {
        try {
            Minecraft mc = Minecraft.getInstance();
            Optional<Resource> res = mc.getResourceManager().getResource(ROOMS_JSON);
            if (res.isEmpty()) return;
            Type listType = new TypeToken<List<RoomData>>() {}.getType();
            Map<Integer, RoomData> built = new HashMap<>();
            try (Reader reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                List<RoomData> all = GSON.fromJson(reader, listType);
                if (all != null) {
                    for (RoomData rd : all) {
                        if (rd == null || rd.cores == null) continue;
                        for (Integer core : rd.cores) {
                            if (core != null) built.put(core, rd);
                        }
                    }
                }
            }
            roomMap = built;
            loaded = true;
        } catch (Exception e) {
        }
    }
}
