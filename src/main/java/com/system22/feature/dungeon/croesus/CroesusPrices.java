package com.system22.feature.dungeon.croesus;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.Http;
import com.system22.util.Roman;
import net.fabricmc.loader.api.FabricLoader;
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

    public static final String[] MODES = {"Instasell", "Sell Offer", "NPC Sell"};

    private static final String ITEMS_URL  = "https://api.hypixel.net/v2/resources/skyblock/items";
    private static final String BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";
    private static final String LBIN_URL   = "https://sky.coflnet.com/api/prices/neu";

    private static final Path ITEMS_FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("System22").resolve("dungeon").resolve("croesus_items.json");
    private static final Path ITEMS_TMP  = ITEMS_FILE.resolveSibling("croesus_items.json.tmp");

    private static final long PRICE_TTL_MS = 5 * 60_000L;
    private static final long ITEMS_TTL_MS = 12 * 3_600_000L;

    private static final Map<String, String> REPLACEMENTS = Map.ofEntries(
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
            Map.entry("Livid Dye", "DYE_LIVID"));

    private static final Set<String> ULTIMATES = Set.of(
            "Bank", "Bobbin Time", "Chimera", "Combo", "Duplex", "Fatal Tempo", "Flash",
            "Habanero Tactics", "Inferno", "Last Stand", "Legion", "No Pain No Gain", "One For All",
            "Rend", "Soul Eater", "Swarm", "The One", "Ultimate Jerry", "Ultimate Wise", "Wisdom");

    private static final Pattern BOOK    = Pattern.compile("Enchanted Book \\(([\\w' ]+) ([IVX]+|\\d+)\\)");
    private static final Pattern ESSENCE = Pattern.compile("(\\w+) Essence");

    private static volatile Map<String, String> names     = Map.of();
    private static volatile Map<String, Double> npc       = Map.of();
    private static volatile Map<String, Double> instasell = Map.of();
    private static volatile Map<String, Double> sellOffer = Map.of();
    private static volatile Map<String, Double> lbin      = Map.of();

    private static final AtomicInteger VERSION = new AtomicInteger();
    private static volatile long itemsAt, bazaarAt, lbinAt;

    private interface Parser { void read(JsonReader r) throws IOException; }

    public static int version() {
        return VERSION.get();
    }

    public static void refresh() {
        long now = System.currentTimeMillis();
        if (now - itemsAt > ITEMS_TTL_MS) {
            itemsAt = now;
            Background.SCHEDULER.execute(CroesusPrices::loadItems);
        }
        if (now - bazaarAt > PRICE_TTL_MS) {
            bazaarAt = now;
            fetch(BAZAAR_URL, CroesusPrices::readBazaar, () -> bazaarAt = 0);
        }
        if (now - lbinAt > PRICE_TTL_MS) {
            lbinAt = now;
            fetch(LBIN_URL, CroesusPrices::readLbin, () -> lbinAt = 0);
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

    private static String id(String name) {
        String id = REPLACEMENTS.get(name);
        if (id != null) return id;
        Matcher m = BOOK.matcher(name);
        if (m.matches()) {
            String key = m.group(1).toUpperCase(Locale.ROOT).replace(' ', '_').replace("'", "");
            if (ULTIMATES.contains(m.group(1)) && !key.startsWith("ULTIMATE_")) key = "ULTIMATE_" + key;
            String lvl = m.group(2);
            int level = Character.isDigit(lvl.charAt(0)) ? Integer.parseInt(lvl) : Roman.toInt(lvl);
            return "ENCHANTMENT_" + key + "_" + level;
        }
        m = ESSENCE.matcher(name);
        if (m.matches()) return "ESSENCE_" + m.group(1).toUpperCase(Locale.ROOT);
        return names.getOrDefault(name, "");
    }

    public static String fmt(double v) {
        double a = Math.abs(v);
        if (a >= 1e9) return String.format(Locale.US, "%.2fb", v / 1e9);
        if (a >= 1e6) return String.format(Locale.US, "%.2fm", v / 1e6);
        if (a >= 1e3) return String.format(Locale.US, "%.1fk", v / 1e3);
        return String.format(Locale.US, "%.0f", v);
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
                    Files.move(ITEMS_TMP, ITEMS_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    readItemsFile();
                } catch (Exception e) {
                    fail(ITEMS_URL, e, () -> itemsAt = 0);
                }
            })
            .exceptionally(t -> { fail(ITEMS_URL, t, () -> itemsAt = 0); return null; });
    }

    private static void readItemsFile() throws IOException {
        try (JsonReader r = new JsonReader(Files.newBufferedReader(ITEMS_FILE))) {
            readItems(r);
        }
    }

    private static void readItems(JsonReader r) throws IOException {
        Map<String, String> n = new HashMap<>();
        Map<String, Double> p = new HashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            if (!r.nextName().equals("items")) { r.skipValue(); continue; }
            r.beginArray();
            while (r.hasNext()) {
                String id = null, name = null;
                double sell = 0;
                r.beginObject();
                while (r.hasNext()) {
                    switch (r.nextName()) {
                        case "id"             -> id = r.nextString();
                        case "name"           -> name = r.nextString();
                        case "npc_sell_price" -> sell = r.nextDouble();
                        default               -> r.skipValue();
                    }
                }
                r.endObject();
                if (id == null) continue;
                if (name != null && !id.startsWith("STARRED_")) n.put(ChatUtil.stripColor(name).trim(), id);
                if (sell > 0) p.put(id, sell);
            }
            r.endArray();
        }
        r.endObject();
        if (n.isEmpty()) throw new IOException("no items");
        names = n;
        npc = p;
        VERSION.incrementAndGet();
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
        VERSION.incrementAndGet();
    }

    private static void readLbin(JsonReader r) throws IOException {
        Map<String, Double> m = new HashMap<>();
        r.beginObject();
        while (r.hasNext()) {
            String id = r.nextName();
            if (r.peek() == JsonToken.NUMBER) m.put(id, r.nextDouble());
            else r.skipValue();
        }
        r.endObject();
        if (m.isEmpty()) throw new IOException("no prices");
        lbin = m;
        VERSION.incrementAndGet();
    }
}
