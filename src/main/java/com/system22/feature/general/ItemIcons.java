package com.system22.feature.general;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.croesus.CroesusIcons;
import com.system22.feature.general.InventoryButtons.Icon;
import com.system22.gui.settings.Model;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ItemIcons {

    private ItemIcons() {}

    private static final Logger LOG = LoggerFactory.getLogger("System22/ItemIcons");

    public static final int VANILLA = 0, SKYBLOCK = 1, NPC = 2;

    private static final String ITEMS_URL = "https://api.hypixel.net/v2/resources/skyblock/items";
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("data").resolve("skyblock_items.json");
    private static final Path DOWNLOAD = FILE.resolveSibling("skyblock_items.json.download");
    private static final long TTL_MS = 24 * 3_600_000L;

    private static final Map<String, String> MATERIALS = new HashMap<>();

    static {
        for (String pair : (
            "ACACIA_DOOR_ITEM=acacia_door BANNER=white_banner BED=red_bed BIRCH_DOOR_ITEM=birch_door BIRCH_WOOD_STAIRS=birch_stairs BOAT=oak_boat "
            + "BREWING_STAND_ITEM=brewing_stand BRICK=bricks CAULDRON_ITEM=cauldron CLAY_BRICK=brick COAL:1=charcoal COBBLE_WALL=cobblestone_wall "
            + "COMMAND=command_block COOKED_FISH:1=cooked_salmon DARK_OAK_DOOR_ITEM=dark_oak_door DIAMOND_BARDING=diamond_horse_armor DIODE=repeater "
            + "DIRT:1=coarse_dirt DIRT:2=podzol DOUBLE_PLANT:1=lilac DOUBLE_PLANT:2=tall_grass DOUBLE_PLANT:3=large_fern DOUBLE_PLANT:4=rose_bush "
            + "DOUBLE_PLANT:5=peony ENCHANTMENT_TABLE=enchanting_table ENDER_PORTAL_FRAME=end_portal_frame ENDER_STONE=end_stone EXPLOSIVE_MINECART=tnt_minecart "
            + "EYE_OF_ENDER=ender_eye FENCE=oak_fence FENCE_GATE=oak_fence_gate FLOWER_POT_ITEM=flower_pot GOLDEN_APPLE:1=enchanted_golden_apple "
            + "GOLD_BARDING=golden_horse_armor GOLD_PLATE=light_weighted_pressure_plate GRASS=grass_block GRILLED_PORK=cooked_porkchop HARD_CLAY=terracotta "
            + "HUGE_MUSHROOM_1=brown_mushroom_block HUGE_MUSHROOM_2=red_mushroom_block IRON_BARDING=iron_horse_armor IRON_FENCE=iron_bars "
            + "IRON_PLATE=heavy_weighted_pressure_plate JUNGLE_DOOR_ITEM=jungle_door JUNGLE_WOOD_STAIRS=jungle_stairs LEASH=lead LEAVES:1=spruce_leaves "
            + "LEAVES:2=birch_leaves LEAVES:3=jungle_leaves LEAVES_2:0=acacia_leaves LEAVES_2:1=dark_oak_leaves LOG:1=spruce_log LOG:2=birch_log LOG:3=jungle_log "
            + "LOG_2:0=acacia_log LOG_2:1=dark_oak_log LONG_GRASS=short_grass LONG_GRASS:2=fern MELON=melon_slice MELON_BLOCK=melon MOB_SPAWNER=spawner "
            + "MUSHROOM_SOUP=mushroom_stew MYCEL=mycelium NETHER_BRICK=nether_bricks NETHER_BRICK_ITEM=nether_brick NETHER_FENCE=nether_brick_fence "
            + "PISTON_BASE=piston PISTON_STICKY_BASE=sticky_piston POWERED_MINECART=furnace_minecart PRISMARINE:1=prismarine_bricks PRISMARINE:2=dark_prismarine "
            + "QUARTZ_ORE=nether_quartz_ore RAILS=rail RAW_CHICKEN=chicken RAW_FISH:1=salmon RAW_FISH:2=tropical_fish RAW_FISH:3=pufferfish "
            + "REDSTONE_COMPARATOR=comparator REDSTONE_LAMP_OFF=redstone_lamp REDSTONE_TORCH_ON=redstone_torch RED_ROSE:1=blue_orchid RED_ROSE:2=allium "
            + "RED_ROSE:3=azure_bluet RED_ROSE:4=red_tulip RED_ROSE:5=orange_tulip RED_ROSE:6=white_tulip RED_ROSE:7=pink_tulip RED_ROSE:8=oxeye_daisy "
            + "RED_SANDSTONE:1=chiseled_red_sandstone RED_SANDSTONE:2=cut_red_sandstone SAND:1=red_sand SANDSTONE:1=chiseled_sandstone SANDSTONE:2=cut_sandstone "
            + "SAPLING:1=spruce_sapling SAPLING:2=birch_sapling SAPLING:3=jungle_sapling SAPLING:4=acacia_sapling SAPLING:5=dark_oak_sapling SIGN=oak_sign "
            + "SMOOTH_BRICK=stone_bricks SMOOTH_BRICK:1=mossy_stone_bricks SMOOTH_BRICK:2=cracked_stone_bricks SMOOTH_BRICK:3=chiseled_stone_bricks "
            + "SMOOTH_STAIRS=stone_brick_stairs SPECKLED_MELON=glistering_melon_slice SPONGE:1=wet_sponge SPRUCE_DOOR_ITEM=spruce_door "
            + "SPRUCE_WOOD_STAIRS=spruce_stairs STEP:1=sandstone_slab STEP:3=cobblestone_slab STEP:4=brick_slab STEP:5=stone_brick_slab STEP:6=nether_brick_slab "
            + "STEP:7=quartz_slab STONE:1=granite STONE:2=polished_granite STONE:3=diorite STONE:4=polished_diorite STONE:5=andesite STONE:6=polished_andesite "
            + "STONE_PLATE=stone_pressure_plate STORAGE_MINECART=chest_minecart THIN_GLASS=glass_pane TRAP_DOOR=oak_trapdoor WATER_LILY=lily_pad "
            + "WOOD:1=spruce_planks WOOD:2=birch_planks WOOD:3=jungle_planks WOOD:4=acacia_planks WOOD:5=dark_oak_planks WOOD_BUTTON=oak_button WOOD_DOOR=oak_door "
            + "WOOD_PLATE=oak_pressure_plate WOOD_STAIRS=oak_stairs WOOD_STEP:0=oak_slab WOOD_STEP:1=spruce_slab WOOD_STEP:2=birch_slab WOOD_STEP:3=jungle_slab "
            + "WOOD_STEP:4=acacia_slab WOOD_STEP:5=dark_oak_slab WORKBENCH=crafting_table").split(" ")) {
            int i = pair.indexOf('=');
            MATERIALS.put(pair.substring(0, i), pair.substring(i + 1));
        }
    }

    public static final class Entry {
        public final String name;
        public final Icon icon;
        public final int cat, color;
        private final String find;
        private ItemStack stack;

        private Entry(int cat, String name, String id, int color, Icon icon) {
            this.cat = cat;
            this.name = name;
            this.color = color;
            this.icon = icon;
            this.find = words(name + " " + id);
        }

        public ItemStack stack() {
            if (stack != null) return stack;
            stack = ItemStack.EMPTY;
            ErrorReport.run("E1543", "Inventory Button Icon", () -> stack = InventoryButtons.build(icon));
            return stack;
        }
    }

    private static List<Entry> vanilla, npcs;
    private static volatile List<Entry> skyblock;
    private static volatile boolean loading;

    public static void open() {
        if (skyblock != null || loading) return;
        loading = true;
        Background.SCHEDULER.execute(ItemIcons::load);
    }

    public static void release() {
        vanilla = npcs = null;
        skyblock = null;
    }

    public static boolean loading() {
        return loading;
    }

    public static List<Entry> list(int cat) {
        if (cat == SKYBLOCK) return skyblock;
        if (cat == NPC) return npcs == null ? npcs = readNpcs() : npcs;
        return vanilla == null ? vanilla = readVanilla() : vanilla;
    }

    public static List<Entry> find(int cat, String query) {
        List<Entry> all = list(cat);
        String q = words(query);
        if (all == null || q.isEmpty()) return all;
        String[] parts = q.split(" +");
        List<Entry> out = new ArrayList<>();
        next:
        for (Entry e : all) {
            for (String p : parts) if (!e.find.contains(p)) continue next;
            out.add(e);
        }
        out.sort(Comparator.comparing(e -> !e.find.startsWith(q)));
        return out;
    }

    public static Entry of(Icon icon) {
        int cat = !icon.skyblock().isEmpty() ? SKYBLOCK : !icon.skin().isEmpty() ? NPC : VANILLA;
        List<Entry> all = list(cat);
        if (all == null) return null;
        for (Entry e : all) if (same(e.icon, icon)) return e;
        return null;
    }

    public static boolean same(Icon a, Icon b) {
        return a.skyblock().equals(b.skyblock()) && a.skin().equals(b.skin()) && Identifier.parse(a.item()).equals(Identifier.parse(b.item()));
    }

    private static String words(String s) {
        return s.toLowerCase(Locale.ROOT).replace('_', ' ').replace("'", "").trim();
    }

    private static List<Entry> readVanilla() {
        Map<String, Integer> seen = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) seen.merge(vanillaName(item), 1, Integer::sum);
        List<Entry> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            String name = vanillaName(item);
            if (seen.get(name) > 1) name = Model.title(id.getPath().replace('_', ' '));
            out.add(new Entry(VANILLA, name, id.getPath(), 0xFFFFFFFF, new Icon(id.toString(), "", "", "", -1, false)));
        }
        return sorted(out);
    }

    private static String vanillaName(Item item) {
        return Component.translatable(item.getDescriptionId()).getString();
    }

    private static List<Entry> readNpcs() {
        List<Entry> out = new ArrayList<>();
        ErrorReport.run("E1542", "NPC Heads", () -> {
            try (Reader r = new InputStreamReader(ItemIcons.class.getResourceAsStream("/assets/system22/npc_heads.json"), StandardCharsets.UTF_8)) {
                for (JsonElement e : JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("npcs")) {
                    JsonArray a = e.getAsJsonArray();
                    out.add(new Entry(NPC, a.get(1).getAsString(), a.get(0).getAsString(), 0xFFFFFFFF,
                            new Icon("minecraft:player_head", "", a.get(2).getAsString(), "", -1, false)));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        return out;
    }

    private static List<Entry> sorted(List<Entry> list) {
        list.sort(Comparator.comparing(e -> e.name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    private static void load() {
        try {
            if (Files.exists(FILE)) {
                readFile();
                if (System.currentTimeMillis() - Files.getLastModifiedTime(FILE).toMillis() < TTL_MS) {
                    loading = false;
                    return;
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not read {}: {}", FILE.getFileName(), e.toString());
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(ITEMS_URL)).header("User-Agent", Http.USER_AGENT).timeout(Duration.ofSeconds(20)).build();
        Http.CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofFile(DOWNLOAD)).whenComplete((resp, t) -> {
            try {
                if (t != null) throw new IOException(t);
                if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode());
                trim();
                readFile();
            } catch (Exception e) {
                if (resp != null && resp.statusCode() == 200) ErrorReport.send("E1541", "SkyBlock Item List", e);
                LOG.warn("SkyBlock item list failed: {}", e.toString());
            }
            loading = false;
        });
    }

    private static void trim() throws IOException {
        JsonArray rows = new JsonArray();
        try (JsonReader r = new JsonReader(Files.newBufferedReader(DOWNLOAD))) {
            r.beginObject();
            while (r.hasNext()) {
                if (!r.nextName().equals("items")) { r.skipValue(); continue; }
                r.beginArray();
                while (r.hasNext()) {
                    JsonArray row = row(JsonParser.parseReader(r).getAsJsonObject());
                    if (row != null) rows.add(row);
                }
                r.endArray();
            }
            r.endObject();
        }
        Files.deleteIfExists(DOWNLOAD);
        if (rows.isEmpty()) throw new IOException("no items");
        DataStore.writeAtomic(FILE, rows.toString());
    }

    private static JsonArray row(JsonObject o) {
        String id = text(o, "id"), name = ChatUtil.stripColor(text(o, "name")).replaceAll("%%\\w+%%", "").trim(), skin = "";
        if (id.isEmpty() || name.isEmpty()) return null;
        if (o.get("skin") instanceof JsonObject s) {
            String hash = CroesusIcons.texture(text(s, "value"));
            if (hash != null) skin = hash;
        }
        String material = text(o, "material");
        int damage = o.has("durability") ? o.get("durability").getAsInt() : 0;
        String item = MATERIALS.getOrDefault(material + ":" + damage, MATERIALS.get(material));
        if (item == null) {
            ItemStack s = skin.isEmpty() ? CroesusIcons.stack(material, damage) : new ItemStack(Items.PLAYER_HEAD);
            if (s.isEmpty()) return null;
            item = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        }
        JsonArray row = new JsonArray();
        row.add(id);
        row.add(name);
        row.add(text(o, "tier"));
        row.add(item);
        row.add(skin);
        row.add(text(o, "item_model"));
        row.add(rgb(text(o, "color")));
        row.add(o.has("glowing") && text(o, "glowing").equals("true"));
        return row;
    }

    private static String text(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
    }

    private static int rgb(String color) {
        if (!color.matches("\\d{1,3}, *\\d{1,3}, *\\d{1,3}")) return -1;
        String[] c = color.split(", *");
        return Integer.parseInt(c[0]) << 16 | Integer.parseInt(c[1]) << 8 | Integer.parseInt(c[2]);
    }

    private static void readFile() throws IOException {
        List<Entry> out = new ArrayList<>();
        try (Reader r = Files.newBufferedReader(FILE)) {
            for (JsonElement e : JsonParser.parseReader(r).getAsJsonArray()) {
                JsonArray a = e.getAsJsonArray();
                String id = a.get(0).getAsString();
                out.add(new Entry(SKYBLOCK, a.get(1).getAsString(), id, tier(a.get(2).getAsString()),
                        new Icon("minecraft:" + a.get(3).getAsString(), id, a.get(4).getAsString(), a.get(5).getAsString(), a.get(6).getAsInt(), a.get(7).getAsBoolean())));
            }
        }
        skyblock = sorted(out);
    }

    private static int tier(String tier) {
        return switch (tier) {
            case "UNCOMMON" -> 0xFF55FF55;
            case "RARE" -> 0xFF6B6BFF;
            case "EPIC" -> 0xFFB94FD0;
            case "LEGENDARY" -> 0xFFFFAA00;
            case "MYTHIC" -> 0xFFFF55FF;
            case "SUPREME" -> 0xFF55FFFF;
            case "SPECIAL", "VERY_SPECIAL", "UNOBTAINABLE" -> 0xFFFF5555;
            default -> 0xFFFFFFFF;
        };
    }
}
