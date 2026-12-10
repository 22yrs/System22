package com.system22.feature.dungeon.croesus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import com.system22.util.Roman;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CroesusPrices {

    private CroesusPrices() {}

    private static final Logger LOG = LoggerFactory.getLogger("System22/Croesus");

    private static final String ITEMS_URL  = "https://api.hypixel.net/v2/resources/skyblock/items";
    private static final String BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";
    private static final String LBIN_URL   = "https://sky.coflnet.com/api/prices/neu";

    private static final Path ITEMS_FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("System22").resolve("dungeon").resolve("croesus_items.json");
    private static final Path ITEMS_TMP  = ITEMS_FILE.resolveSibling("croesus_items.json.tmp");

    private static final long PRICE_TTL_MS = 5 * 60_000L;
    private static final long ITEMS_TTL_MS = 12 * 3_600_000L;

    private static final Map<String, String> REPLACEMENTS = Map.ofEntries(
            Map.entry("Auto Recombobulator", "AUTO_RECOMBOBULATOR"),
            Map.entry("Shiny Wither Boots", "WITHER_BOOTS"),
            Map.entry("Shiny Wither Leggings", "WITHER_LEGGINGS"),
            Map.entry("Shiny Wither Chestplate", "WITHER_CHESTPLATE"),
            Map.entry("Shiny Wither Helmet", "WITHER_HELMET"),
            Map.entry("Necron's Handle", "NECRON_HANDLE"),
            Map.entry("Shiny Necron's Handle", "NECRON_HANDLE"),
            Map.entry("Wither Shard", "SHARD_WITHER"),
            Map.entry("Thorn Shard", "SHARD_THORN"),
            Map.entry("Apex Dragon Shard", "SHARD_APEX_DRAGON"),
            Map.entry("Power Dragon Shard", "SHARD_POWER_DRAGON"),
            Map.entry("Scarf Shard", "SHARD_SCARF"),
            Map.entry("Necron Dye", "DYE_NECRON"),
            Map.entry("Livid Dye", "DYE_LIVID"),
            Map.entry("Tentacle Dye", "TENTACLE_DYE"),
            Map.entry("Wither Spectre Shard", "SHARD_WITHER_SPECTER"));

    private static final Set<String> ULTIMATES = Set.of(
            "Bank", "Bobbin Time", "Chimera", "Combo", "Duplex", "Fatal Tempo", "Flash",
            "Habanero Tactics", "Inferno", "Last Stand", "Legion", "No Pain No Gain", "One For All",
            "Rend", "Soul Eater", "Swarm", "The One", "Ultimate Jerry", "Ultimate Wise", "Wisdom");

    private static final Set<String> DROPS = Set.of(
            "ESSENCE_WITHER", "ESSENCE_UNDEAD", "ESSENCE_CRIMSON",
            "ENCHANTMENT_ULTIMATE_BANK", "ENCHANTMENT_ULTIMATE_COMBO", "ENCHANTMENT_ULTIMATE_JERRY",
            "ENCHANTMENT_ULTIMATE_LAST_STAND", "ENCHANTMENT_ULTIMATE_LEGION", "ENCHANTMENT_ULTIMATE_NO_PAIN_NO_GAIN",
            "ENCHANTMENT_ULTIMATE_ONE_FOR_ALL", "ENCHANTMENT_ULTIMATE_REND", "ENCHANTMENT_ULTIMATE_SOUL_EATER",
            "ENCHANTMENT_ULTIMATE_SWARM", "ENCHANTMENT_ULTIMATE_WISE", "ENCHANTMENT_ULTIMATE_WISDOM",
            "ENCHANTMENT_ULTIMATE_FATAL_TEMPO", "ENCHANTMENT_ULTIMATE_INFERNO",
            "ENCHANTMENT_FEATHER_FALLING", "ENCHANTMENT_INFINITE_QUIVER", "ENCHANTMENT_LETHALITY",
            "ENCHANTMENT_OVERLOAD", "ENCHANTMENT_REJUVENATE", "ENCHANTMENT_THUNDERLORD",
            "ENCHANTMENT_HARDENED_MANA", "ENCHANTMENT_STRONG_MANA", "ENCHANTMENT_MANA_VAMPIRE", "ENCHANTMENT_FEROCIOUS_MANA",
            "ADAPTIVE_BELT", "STONE_BLADE", "ADAPTIVE_HELMET", "ADAPTIVE_CHESTPLATE", "ADAPTIVE_LEGGINGS", "ADAPTIVE_BOOTS",
            "AUTO_RECOMBOBULATOR", "RECOMBOBULATOR_3000", "FUMING_POTATO_BOOK", "HOT_POTATO_BOOK", "BALLOON_SNAKE",
            "BONZO_MASK", "BONZO_STAFF", "RED_NOSE", "RED_SCARF", "SCARF_STUDIES",
            "NECROMANCER_LORD_HELMET", "NECROMANCER_LORD_CHESTPLATE", "NECROMANCER_LORD_LEGGINGS", "NECROMANCER_LORD_BOOTS",
            "NECROMANCER_SWORD", "NECROMANCER_BROOCH", "SADAN_BROOCH", "SUMMONING_RING", "FEL_SKULL", "GIANT_TOOTH",
            "GIANTS_SWORD", "PRECURSOR_EYE", "SOULWEAVER_GLOVES", "LIVID_DAGGER", "SHADOW_FURY",
            "SHADOW_ASSASSIN_HELMET", "SHADOW_ASSASSIN_CHESTPLATE", "SHADOW_ASSASSIN_LEGGINGS", "SHADOW_ASSASSIN_BOOTS",
            "SHADOW_ASSASSIN_CLOAK", "LAST_BREATH", "SPIRIT_BONE", "SPIRIT_WING", "SPIRIT_DECOY", "SPIRIT_SWORD",
            "ITEM_SPIRIT_BOW", "THORNS_BOOTS", "SPIRIT_MASK", "SPIRIT;3", "SPIRIT;4", "AOTE_STONE", "DARK_ORB",
            "SUSPICIOUS_VIAL", "PRECURSOR_GEAR", "WITHER_BLOOD", "WITHER_CATALYST", "WITHER_CLOAK",
            "WITHER_HELMET", "WITHER_CHESTPLATE", "WITHER_LEGGINGS", "WITHER_BOOTS", "NECRON_HANDLE",
            "IMPLOSION_SCROLL", "SHADOW_WARP_SCROLL", "WITHER_SHIELD_SCROLL", "DARK_CLAYMORE",
            "MAXOR_THE_FISH", "STORM_THE_FISH", "GOLDOR_THE_FISH", "DYE_NECRON", "DYE_LIVID",
            "DUNGEON_DISC_1", "DUNGEON_DISC_2", "DUNGEON_DISC_3", "DUNGEON_DISC_4", "DUNGEON_DISC_5",
            "FIRST_MASTER_STAR", "SECOND_MASTER_STAR", "THIRD_MASTER_STAR", "FOURTH_MASTER_STAR", "FIFTH_MASTER_STAR",
            "MASTER_SKULL_TIER_1", "MASTER_SKULL_TIER_2", "MASTER_SKULL_TIER_3", "MASTER_SKULL_TIER_4", "MASTER_SKULL_TIER_5",
            "SHARD_WITHER", "SHARD_THORN", "SHARD_SCARF", "SHARD_BONZO", "SHARD_POWER_DRAGON", "SHARD_APEX_DRAGON",
            "KUUDRA_TEETH", "KUUDRA_MANDIBLE", "KUUDRA_TENTACLE", "BURNING_KUUDRA_CORE", "TENTACLE_DYE", "HEAVY_PEARL",
            "MANDRAA", "TORMENTOR", "WHEEL_OF_FATE", "ANANKE_FEATHER", "NETHER_FORTRESS_BOSS_TRAVEL_SCROLL",
            "RUNIC_STAFF", "HOLLOW_WAND", "HELLSTORM_STAFF", "MOLTEN_BELT", "MOLTEN_CLOAK", "MOLTEN_BRACELET", "MOLTEN_NECKLACE",
            "CRIMSON_HELMET", "CRIMSON_CHESTPLATE", "CRIMSON_LEGGINGS", "CRIMSON_BOOTS",
            "AURORA_HELMET", "AURORA_CHESTPLATE", "AURORA_LEGGINGS", "AURORA_BOOTS",
            "TERROR_HELMET", "TERROR_CHESTPLATE", "TERROR_LEGGINGS", "TERROR_BOOTS",
            "HOLLOW_HELMET", "HOLLOW_CHESTPLATE", "HOLLOW_LEGGINGS", "HOLLOW_BOOTS",
            "FERVOR_HELMET", "FERVOR_CHESTPLATE", "FERVOR_LEGGINGS", "FERVOR_BOOTS",
            "SHARD_ANANKE", "SHARD_BARBARIAN_DUKE_X", "SHARD_BEZAL", "SHARD_CINDER_BAT", "SHARD_DAEMON", "SHARD_FIRE_EEL",
            "SHARD_FLARE", "SHARD_HELLWISP", "SHARD_KADA_KNIGHT", "SHARD_KRAKEN", "SHARD_LAVA_FLAME", "SHARD_LORD_JAWBUS",
            "SHARD_MAGMA_SLUG", "SHARD_MATCHO", "SHARD_MOLTENFISH", "SHARD_TAURUS", "SHARD_WITHER_SPECTER", "SHARD_XYZ",
            "ENCHANTED_RED_SAND", "ENCHANTED_MYCELIUM", "CORRUPTED_NETHER_STAR", "KISMET_FEATHER");

    private static final Map<String, String> BOOK_KEYS = Map.of(
            "Vivacious Vitality", "FEROCIOUS_MANA",
            "Hardened Vitality", "HARDENED_MANA",
            "Strong Vitality", "STRONG_MANA",
            "Vampiric Vitality", "MANA_VAMPIRE");

    private static boolean drop(String id) {
        return DROPS.contains(id.startsWith("ENCHANTMENT_") ? id.substring(0, id.lastIndexOf('_')) : id);
    }

    private static final Pattern BOOK    =Pattern.compile("Enchanted Book \\(([\\w' ]+) ([IVX]+|\\d+)\\)");
    private static final Pattern ESSENCE = Pattern.compile("(\\w+) Essence");

    private static volatile Map<String, String> names     = Map.of();
    private static volatile Map<String, Double> npc       = Map.of();
    private static volatile Map<String, Double> instasell = Map.of();
    private static volatile Map<String, Double> sellOffer = Map.of();
    private static volatile Map<String, Double> lbin      = Map.of();
    private static volatile Map<String, CroesusIcons.Look> looks = Map.of();

    private static final AtomicInteger VERSION = new AtomicInteger();
    private static final AtomicInteger DOWN = new AtomicInteger();
    private static final String[] SOURCES = {"items", "bazaar", "LBIN"};
    private static volatile long itemsAt, bazaarAt, lbinAt, pricedAt;

    private interface Parser { void read(JsonReader r) throws IOException; }

    public static int version() {
        return VERSION.get();
    }

    public static long pricedAt() {
        return pricedAt;
    }

    public static int down() {
        return DOWN.get();
    }

    public static String downNames(int mask) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SOURCES.length; i++) {
            if ((mask & 1 << i) == 0) continue;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(SOURCES[i]);
        }
        return sb.toString();
    }

    private static void up(int bit, boolean ok) {
        DOWN.getAndUpdate(v -> ok ? v & ~bit : v | bit);
    }

    public static String displayName(String name) {
        Matcher m = BOOK.matcher(name);
        return m.matches() ? m.group(1) + " " + m.group(2) : name;
    }

    static Map<String, CroesusIcons.Look> looks() {
        return looks;
    }

    static CroesusIcons.Look look(String name) {
        return looks.get(id(name));
    }

    private static final Map<String, String> SHARD_TIERS = Map.of(
            "SHARD_WITHER", "RARE",
            "SHARD_THORN", "EPIC",
            "SHARD_SCARF", "EPIC",
            "SHARD_POWER_DRAGON", "LEGENDARY",
            "SHARD_APEX_DRAGON", "LEGENDARY");

    public static String tier(String name) {
        String id = id(name);
        String shard = SHARD_TIERS.get(id);
        if (shard != null) return shard;
        CroesusIcons.Look l = look(name);
        return l == null ? null : l.tier();
    }

    public static boolean ultimateBook(String name) {
        return id(name).startsWith("ENCHANTMENT_ULTIMATE_");
    }

    public static String category(String name) {
        if (ESSENCE.matcher(name).matches()) return "ESSENCE";
        if (BOOK.matcher(name).matches()) return "BOOK";
        if (id(name).startsWith("SHARD_")) return "SHARD";
        CroesusIcons.Look l = look(name);
        return l == null || l.tier() == null ? "OTHER" : l.tier();
    }

    public static void refresh() {
        long now = System.currentTimeMillis();
        if (now - itemsAt > ITEMS_TTL_MS) {
            itemsAt = now;
            Background.SCHEDULER.execute(CroesusPrices::loadItems);
        }
        if (now - bazaarAt > PRICE_TTL_MS) {
            bazaarAt = now;
            fetch(BAZAAR_URL, CroesusPrices::readBazaar, () -> { bazaarAt = 0; up(2, false); });
        }
        if (now - lbinAt > PRICE_TTL_MS) {
            lbinAt = now;
            fetch(LBIN_URL, CroesusPrices::readLbin, () -> { lbinAt = 0; up(4, false); });
        }
    }

    public static double value(String name) {
        String id = id(name);
        if (id.isEmpty()) return 0;
        int mode = DataStore.settings.croesusPriceMode;
        if (mode == 2) return npc.getOrDefault(id, 0.0);
        Double p = mode == 1 ? sellOffer.get(id) : null;
        if (p == null || p <= 0) p = instasell.get(id);
        if (p == null || p <= 0) p = lbin.get(id);
        return p == null ? 0 : p;
    }

    public static double buy(String id) {
        Double p = sellOffer.get(id);
        if (p == null || p <= 0) p = instasell.get(id);
        return p == null ? 0 : p;
    }

    static String id(String name) {
        String id = REPLACEMENTS.get(name);
        if (id != null) return id;
        Matcher m = BOOK.matcher(name);
        if (m.matches()) {
            String key = BOOK_KEYS.getOrDefault(m.group(1), m.group(1).toUpperCase(Locale.ROOT).replace(' ', '_').replace("'", ""));
            if (ULTIMATES.contains(m.group(1)) && !key.startsWith("ULTIMATE_")) key = "ULTIMATE_" + key;
            String lvl = m.group(2);
            int level = Character.isDigit(lvl.charAt(0)) ? Integer.parseInt(lvl) : Roman.toInt(lvl);
            return "ENCHANTMENT_" + key + "_" + level;
        }
        m = ESSENCE.matcher(name);
        if (m.matches()) return "ESSENCE_" + m.group(1).toUpperCase(Locale.ROOT);
        id = names.get(name);
        if (id != null) return id;
        if (name.endsWith(" Shard")) {
            id = "SHARD_" + name.substring(0, name.length() - 6).toUpperCase(Locale.ROOT).replace(' ', '_');
            if (drop(id)) return id;
        }
        if (!names.isEmpty()) ErrorReport.logOnce("E1419", "Croesus Item List | " + name, "not on the drop list, so no icon or price");
        return "";
    }

    private static HttpRequest get(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", Http.USER_AGENT)
                .timeout(Duration.ofSeconds(20))
                .build();
    }

    private static void fetch(String url, Parser parser, Runnable reset) {
        Http.CLIENT.sendAsync(get(url), HttpResponse.BodyHandlers.ofInputStream())
            .thenAccept(resp -> {
                try (JsonReader r = new JsonReader(new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
                    if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode());
                    parser.read(r);
                } catch (Exception e) {
                    if (resp.statusCode() == 200) ErrorReport.send("E1409", "Croesus Prices", e);
                    fail(url, e, reset);
                }
            })
            .exceptionally(t -> { fail(url, t, reset); return null; });
    }

    private static void fail(String url, Throwable t, Runnable reset) {
        reset.run();
        LOG.warn("[Croesus] {} failed: {}", url, t.getMessage());
    }

    private static void loadItems() {
        try {
            if (names.isEmpty() && Files.exists(ITEMS_FILE)) {
                readItemsFile();
                if (System.currentTimeMillis() - Files.getLastModifiedTime(ITEMS_FILE).toMillis() < ITEMS_TTL_MS) return;
            }
        } catch (Exception e) {
            LOG.warn("[Croesus] Failed to read croesus_items.json: {}", e.getMessage());
        }
        Http.CLIENT.sendAsync(get(ITEMS_URL), HttpResponse.BodyHandlers.ofFile(ITEMS_TMP))
            .thenAccept(resp -> {
                try {
                    if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode());
                    trimDownload();
                    readItemsFile();
                } catch (Exception e) {
                    if (resp.statusCode() == 200) ErrorReport.send("E1410", "Croesus Item List", e);
                    fail(ITEMS_URL, e, () -> { itemsAt = 0; up(1, false); });
                }
            })
            .exceptionally(t -> { fail(ITEMS_URL, t, () -> { itemsAt = 0; up(1, false); }); return null; });
    }

    private static void trimDownload() throws IOException {
        JsonArray kept = new JsonArray();
        try (JsonReader r = new JsonReader(Files.newBufferedReader(ITEMS_TMP))) {
            r.beginObject();
            while (r.hasNext()) {
                if (!r.nextName().equals("items")) { r.skipValue(); continue; }
                r.beginArray();
                while (r.hasNext()) {
                    JsonObject item = JsonParser.parseReader(r).getAsJsonObject();
                    JsonElement id = item.get("id");
                    if (id != null && drop(id.getAsString())) kept.add(item);
                }
                r.endArray();
            }
            r.endObject();
        }
        if (kept.isEmpty()) throw new IOException("no drops");
        JsonObject out = new JsonObject();
        out.add("items", kept);
        Files.writeString(ITEMS_TMP, out.toString());
        Files.move(ITEMS_TMP, ITEMS_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void readItemsFile() throws IOException {
        try (JsonReader r = new JsonReader(Files.newBufferedReader(ITEMS_FILE))) {
            readItems(r);
        }
    }

    private static void readItems(JsonReader r) throws IOException {
        Map<String, String> n = new HashMap<>();
        Map<String, Double> p = new HashMap<>();
        Map<String, CroesusIcons.Look> l = new HashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            if (!r.nextName().equals("items")) { r.skipValue(); continue; }
            r.beginArray();
            while (r.hasNext()) {
                String id = null, name = null, tier = null, material = null, texture = null, color = null;
                Identifier model = null;
                int damage = 0;
                boolean glow = false;
                double sell = 0;
                r.beginObject();
                while (r.hasNext()) {
                    switch (r.nextName()) {
                        case "id"             -> id = r.nextString();
                        case "name"           -> name = r.nextString();
                        case "npc_sell_price" -> sell = r.nextDouble();
                        case "tier"           -> tier = r.nextString().intern();
                        case "material"       -> material = r.nextString().intern();
                        case "durability"     -> damage = r.nextInt();
                        case "skin"           -> texture = readSkin(r);
                        case "item_model"     -> model = Identifier.tryParse(r.nextString());
                        case "color"          -> color = r.nextString();
                        case "glowing"        -> glow = r.peek() == JsonToken.BOOLEAN ? r.nextBoolean() : skip(r);
                        default               -> r.skipValue();
                    }
                }
                r.endObject();
                if (id == null || !drop(id)) continue;
                if (name != null && !id.startsWith("STARRED_")) n.put(ChatUtil.stripColor(name).trim(), id);
                if (sell > 0) p.put(id, sell);
                if (material != null) l.put(id, new CroesusIcons.Look(tier, material, damage, texture, model, rgb(color), glow));
            }
            r.endArray();
        }
        r.endObject();
        if (n.isEmpty()) throw new IOException("no items");
        names = n;
        npc = p;
        looks = l;
        up(1, true);
        VERSION.incrementAndGet();
    }

    private static boolean skip(JsonReader r) throws IOException {
        r.skipValue();
        return false;
    }

    private static String readSkin(JsonReader r) throws IOException {
        if (r.peek() != JsonToken.BEGIN_OBJECT) {
            r.skipValue();
            return null;
        }
        String value = null;
        r.beginObject();
        while (r.hasNext()) {
            if (r.nextName().equals("value") && r.peek() == JsonToken.STRING) value = r.nextString();
            else r.skipValue();
        }
        r.endObject();
        return value == null ? null : CroesusIcons.texture(value);
    }

    private static int rgb(String color) {
        if (color == null) return -1;
        String[] c = color.split(",");
        if (c.length != 3) return -1;
        try {
            return Integer.parseInt(c[0].trim()) << 16 | Integer.parseInt(c[1].trim()) << 8 | Integer.parseInt(c[2].trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static void readBazaar(JsonReader r) throws IOException {
        Map<String, Double> sell = new HashMap<>();
        Map<String, Double> buy  = new HashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            if (!r.nextName().equals("products")) { r.skipValue(); continue; }
            r.beginObject();
            while (r.hasNext()) {
                String id = r.nextName();
                if (!drop(id)) { r.skipValue(); continue; }
                r.beginObject();
                while (r.hasNext()) {
                    if (!r.nextName().equals("quick_status")) { r.skipValue(); continue; }
                    r.beginObject();
                    while (r.hasNext()) {
                        switch (r.nextName()) {
                            case "sellPrice" -> sell.put(id, r.nextDouble());
                            case "buyPrice"  -> buy.put(id, r.nextDouble());
                            default          -> r.skipValue();
                        }
                    }
                    r.endObject();
                }
                r.endObject();
            }
            r.endObject();
        }
        r.endObject();
        if (sell.isEmpty()) throw new IOException("no products");
        instasell = sell;
        sellOffer = buy;
        pricedAt = System.currentTimeMillis();
        up(2, true);
        VERSION.incrementAndGet();
    }

    private static void readLbin(JsonReader r) throws IOException {
        Map<String, Double> m = new HashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            String id = r.nextName();
            if (drop(id) && r.peek() == JsonToken.NUMBER) m.put(id, r.nextDouble());
            else r.skipValue();
        }
        r.endObject();
        if (m.isEmpty()) throw new IOException("no prices");
        lbin = m;
        pricedAt = System.currentTimeMillis();
        up(4, true);
        VERSION.incrementAndGet();
    }
}
