package com.system22.feature.misc.partycommands;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

public class PartyUtil {

    // ── Constants ──────────────────────────────────────────────────────────

    public static final String PARTY_PFX  = "^Party > (?:\\[.*?] )?";
    public static final String SENDER     = "(\\w+)";
    public static final String CMD        = "[!.]";

    public static final long   COOLDOWN_MS    = 29_750L;
    public static final long   DELAY_MS       = 200L;
    public static       long   cooldownStart  = 0L;
    /** When non-null, sendDelayed replies via /msg instead of /pc. */
    public static       String replyTarget    = null;

    public static final String[] PB_FIELDS   = {"fastest_time_s_plus", "fastest_time_s", "fastest_time"};
    public static final String[] TIER_LABELS = {"S+", "S", ""};

    // Catacombs XP per level (index 0 = level 0→1, index 49 = level 49→50)
    public static final long[] CATA_XP = {
        50, 75, 110, 160, 230, 330, 470, 670, 950, 1_340,
        1_890, 2_665, 3_760, 5_260, 7_380, 10_300, 14_400, 20_000, 27_600, 38_000,
        52_500, 71_500, 97_000, 132_000, 180_000, 243_000, 328_000, 445_000, 600_000, 800_000,
        1_065_000, 1_410_000, 1_900_000, 2_500_000, 3_300_000, 4_300_000, 5_600_000, 7_200_000, 9_200_000, 12_000_000,
        15_000_000, 19_000_000, 24_000_000, 30_000_000, 38_000_000, 48_000_000, 60_000_000, 75_000_000, 93_000_000, 116_250_000
    };

    public static final long CATA_LVL50_XP   = 569_809_640L;
    public static final long CATA_OVERFLOW_XP = 200_000_000L;

    public static final long CATA_XP_PER_RUN = 504_000L;

    public static final long   ACTIVE_CLASS_XP  = 420_000L;
    public static final long   PASSIVE_CLASS_XP = 84_000L;
    public static final long   CLASS_XP_DIFF    = ACTIVE_CLASS_XP - PASSIVE_CLASS_XP;
    public static final long   CLASS_OVERFLOW_XP = 200_000_000L * 420_000L / 504_000L;

    public static final String[] CLASS_NAMES = {"Healer", "Mage", "Berserk", "Archer", "Tank"};
    public static final String[] CLASS_KEYS  = {"healer", "mage", "berserk", "archer", "tank"};

    // ── HTTP / scheduler ───────────────────────────────────────────────────

    static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(6))
        .build();

    static final ScheduledExecutorService SCHEDULER =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "System22-PartyCmd");
            t.setDaemon(true);
            return t;
        });

    // ── Utility methods ────────────────────────────────────────────────────

    public static boolean isOnCooldown() {
        return cooldownStart > 0 && System.currentTimeMillis() - cooldownStart < COOLDOWN_MS;
    }

    public static void sendDelayed(String cmd) {
        // If replying to a whisper, redirect /pc responses to /msg <ign>
        String finalCmd = (replyTarget != null && cmd.startsWith("pc "))
                ? "msg " + replyTarget + " " + cmd.substring(3)
                : cmd;
        SCHEDULER.schedule(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null)
                mc.execute(() -> mc.getConnection().sendCommand(finalCmd));
        }, DELAY_MS, TimeUnit.MILLISECONDS);
    }

    public static void mc(Runnable r) { Minecraft.getInstance().execute(r); }

    public static void fetchProfiles(String ign, String apiKey, BiConsumer<String, JsonObject> onMember) {
        // Capture reply target now (main thread) — it gets cleared before the async callback fires
        final String capturedTarget = replyTarget;

        HttpRequest uuidReq = HttpRequest.newBuilder()
            .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + ign))
            .timeout(Duration.ofSeconds(6)).build();

        HTTP.sendAsync(uuidReq, HttpResponse.BodyHandlers.ofString())
            .thenCompose(r -> {
                if (r.statusCode() == 404) {
                    replyTarget = capturedTarget;
                    sendDelayed("pc " + ign + " not found");
                    replyTarget = null;
                    throw new RuntimeException("skip");
                }
                if (r.statusCode() != 200) throw new RuntimeException("Mojang error " + r.statusCode());
                String uuid = JsonParser.parseString(r.body()).getAsJsonObject().get("id").getAsString();
                return HTTP.sendAsync(
                    HttpRequest.newBuilder()
                        .uri(URI.create("https://api.hypixel.net/v2/skyblock/profiles?uuid=" + uuid))
                        .header("API-Key", apiKey).header("User-Agent", "System22-Mod/1.0")
                        .timeout(Duration.ofSeconds(6)).build(),
                    HttpResponse.BodyHandlers.ofString()
                ).thenApply(pr -> new String[]{uuid, String.valueOf(pr.statusCode()), pr.body()});
            })
            .thenAccept(parts -> {
                int code = Integer.parseInt(parts[1]);
                if (code == 403) { mc(() -> ChatUtil.msg("§cAPI key invalid/expired — run §e/22 key <key>")); return; }
                if (code != 200) { mc(() -> ChatUtil.msg("§cHypixel API error " + code)); return; }
                JsonObject member = getMember(parts[2], parts[0]);
                if (member == null) { mc(() -> ChatUtil.msg("§c" + ign + " has no SkyBlock data")); return; }
                replyTarget = capturedTarget;
                onMember.accept(parts[0], member);
                replyTarget = null;
            })
            .exceptionally(e -> {
                String msg = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
                if (msg != null && !msg.equals("skip")) mc(() -> ChatUtil.msg("§cLookup failed: " + msg));
                return null;
            });
    }

    public static JsonObject getMember(String body, String uuid) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonObject best = null;
            for (var el : root.getAsJsonArray("profiles")) {
                JsonObject p = el.getAsJsonObject();
                if (best == null || (p.has("selected") && p.get("selected").getAsBoolean())) best = p;
            }
            if (best == null || !best.has("members")) return null;
            JsonObject members = best.getAsJsonObject("members");
            return members.has(uuid) ? members.getAsJsonObject(uuid) : null;
        } catch (Exception e) { return null; }
    }

    public static long[] extractPb(JsonObject member, String dng, String fl) {
        try {
            JsonObject types = member.getAsJsonObject("dungeons").getAsJsonObject("dungeon_types");
            if (!types.has(dng)) return new long[]{-1, -1};
            JsonObject floorData = types.getAsJsonObject(dng);
            for (int i = 0; i < PB_FIELDS.length; i++) {
                if (!floorData.has(PB_FIELDS[i])) continue;
                JsonObject times = floorData.getAsJsonObject(PB_FIELDS[i]);
                if (times.has(fl)) return new long[]{times.get(fl).getAsLong(), i};
            }
        } catch (Exception ignored) {}
        return new long[]{-1, -1};
    }

    public static String formatTime(long ms) {
        long totalSec = ms / 1000;
        long cs       = (ms % 1000) / 10; // centiseconds (2 digits)
        long mins     = totalSec / 60;
        long secs     = totalSec % 60;
        return mins + ":" + String.format("%02d", secs) + ":" + String.format("%02d", cs);
    }

    public static String tierSuffix(long tierIdx) {
        String label = TIER_LABELS[(int) Math.min(tierIdx, TIER_LABELS.length - 1)];
        return label.isEmpty() ? "" : " " + label;
    }

    public static String formatXp(double xp) {
        if (xp >= 1_000_000_000) {
            String s = String.format("%.2f", xp / 1_000_000_000.0).replaceAll("0+$", "").replaceAll("\\.$", "");
            return s + "b";
        }
        if (xp >= 1_000_000) {
            String s = String.format("%.1f", xp / 1_000_000.0).replaceAll("0+$", "").replaceAll("\\.$", "");
            return s + "m";
        }
        return String.format("%.0f", xp);
    }

    public static String formatCataLevel(JsonObject member) {
        try {
            double xp = member.getAsJsonObject("dungeons")
                .getAsJsonObject("dungeon_types")
                .getAsJsonObject("catacombs")
                .get("experience").getAsDouble();
            return String.format("C%.2f", cataLevel(xp));
        } catch (Exception e) { return "C?"; }
    }

    public static String formatSecretsPerRun(JsonObject member) {
        try {
            JsonObject dungeons = member.getAsJsonObject("dungeons");
            JsonObject types    = dungeons.getAsJsonObject("dungeon_types");
            long secrets = dungeons.has("secrets") ? dungeons.get("secrets").getAsLong() : 0;
            long runs = 0;
            for (String dng : new String[]{"catacombs", "master_catacombs"}) {
                if (!types.has(dng)) continue;
                JsonObject d = types.getAsJsonObject(dng);
                if (!d.has("tier_completions")) continue;
                for (var e : d.getAsJsonObject("tier_completions").entrySet())
                    if (e.getKey().chars().allMatch(Character::isDigit))
                        runs += e.getValue().getAsLong();
            }
            if (runs == 0) return "0";
            return String.format("%.1f", (double) secrets / runs);
        } catch (Exception e) { return "?"; }
    }

    public static String formatMagicPower(JsonObject member) {
        try {
            // Prefer current MP over historical peak
            for (String path : new String[]{"accessory_bag_storage", "player_data"}) {
                if (!member.has(path)) continue;
                JsonObject obj = member.getAsJsonObject(path);
                if (obj.has("magical_power"))
                    return String.valueOf(obj.get("magical_power").getAsInt());
            }
            // Fall back to highest ever if current field isn't present
            for (String path : new String[]{"accessory_bag_storage", "player_data"}) {
                if (!member.has(path)) continue;
                JsonObject obj = member.getAsJsonObject(path);
                if (obj.has("highest_magical_power"))
                    return String.valueOf(obj.get("highest_magical_power").getAsInt());
            }
        } catch (Exception ignored) {}
        return "?";
    }

    public static double cataLevel(double xp) {
        if (xp >= CATA_LVL50_XP)
            return 50.0 + (xp - CATA_LVL50_XP) / CATA_OVERFLOW_XP;
        double remaining = xp;
        for (int i = 0; i < CATA_XP.length; i++) {
            long cost = CATA_XP[i];
            if (remaining < cost) return i + (remaining / cost);
            remaining -= cost;
        }
        return 50.0;
    }

    public static double cataLevelToXp(int level) {
        if (level <= 0) return 0;
        if (level >= 50) return CATA_LVL50_XP + (level - 50) * (double) CATA_OVERFLOW_XP;
        long total = 0;
        for (int i = 0; i < level; i++) total += CATA_XP[i];
        return total;
    }

    public static double classLevelToXp(int level) {
        if (level <= 0) return 0;
        if (level >= 50) return CATA_LVL50_XP + (level - 50) * (double) CLASS_OVERFLOW_XP;
        long total = 0;
        for (int i = 0; i < level; i++) total += CATA_XP[i];
        return total;
    }

    public static double classLevel(double xp) {
        if (xp >= CATA_LVL50_XP)
            return 50.0 + (xp - CATA_LVL50_XP) / CLASS_OVERFLOW_XP;
        double remaining = xp;
        for (int i = 0; i < CATA_XP.length; i++) {
            long cost = CATA_XP[i];
            if (remaining < cost) return i + (remaining / cost);
            remaining -= cost;
        }
        return 50.0;
    }
}
