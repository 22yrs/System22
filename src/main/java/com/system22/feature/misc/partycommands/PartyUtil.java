package com.system22.feature.misc.partycommands;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.auth.Whitelist;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.Http;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

public class PartyUtil {

    public static final String PARTY_PFX  = "^Party > (?:\\[.*?] )?";
    public static final String SENDER     = "(\\w+)";
    public static final String CMD        = "[!.]";

    public static final long   COOLDOWN_MS    = 29_750L;
    public static final long   DELAY_MS       = 300L;
    private static      long   cooldownStart  = 0L;
    private static volatile boolean lookupBusy;

    public static final String[] PB_FIELDS   = {"fastest_time_s_plus", "fastest_time_s", "fastest_time"};
    public static final String[] TIER_LABELS = {"S+", "S", ""};

    public static final long[] CATA_XP = {
        50, 75, 110, 160, 230, 330, 470, 670, 950, 1_340,
        1_890, 2_665, 3_760, 5_260, 7_380, 10_300, 14_400, 20_000, 27_600, 38_000,
        52_500, 71_500, 97_000, 132_000, 180_000, 243_000, 328_000, 445_000, 600_000, 800_000,
        1_065_000, 1_410_000, 1_900_000, 2_500_000, 3_300_000, 4_300_000, 5_600_000, 7_200_000, 9_200_000, 12_000_000,
        15_000_000, 19_000_000, 24_000_000, 30_000_000, 38_000_000, 48_000_000, 60_000_000, 75_000_000, 93_000_000, 116_250_000
    };

    public static final long CATA_LVL50_XP   = 569_809_640L;
    public static final long OVERFLOW_XP = 200_000_000L;

    public static final String[] CLASS_NAMES = {"Healer", "Mage", "Berserk", "Archer", "Tank"};
    public static final String[] CLASS_KEYS  = {"healer", "mage", "berserk", "archer", "tank"};

    public static final String[] FLOOR_LABELS = {
        "Entrance", "F1", "F2", "F3", "F4", "F5", "F6", "F7",
        "M1", "M2", "M3", "M4", "M5", "M6", "M7"
    };

    public static final double PASSIVE_RATIO = 0.2;

    public static final int M7_IDX = 14;

    public static int floorIndex(String arg) {
        if (arg == null) return -1;
        String f = arg.toLowerCase(Locale.ROOT);
        if (f.equals("e")) return 0;
        if (f.length() != 2) return -1;
        char n = f.charAt(1);
        if (n < '1' || n > '7') return -1;
        if (f.charAt(0) == 'f') return n - '0';
        if (f.charAt(0) == 'm') return 7 + (n - '0');
        return -1;
    }

    public static String floorLabel(int idx) {
        return idx < 0 ? null : FLOOR_LABELS[idx];
    }

    public record FloorRef(String dungeon, String tier, String label) {}

    public static FloorRef floorRef(String arg) {
        int idx = arg == null ? M7_IDX : "entrance".equalsIgnoreCase(arg) ? 0 : floorIndex(arg);
        if (idx < 0) return null;
        boolean master = idx > 7;
        return new FloorRef(master ? "master_catacombs" : "catacombs",
                String.valueOf(master ? idx - 7 : idx), floorLabel(idx));
    }

    public static Integer tryParseInt(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }

    public record TargetArgs(String ign, Integer level, int floorIdx) {}

    public static TargetArgs parseTargetArgs(String sender, String... args) {
        String ign = null; Integer level = null; int floorIdx = -1;
        for (String a : args) {
            if (a == null) continue;
            int fi = floorIndex(a);
            if (fi >= 0 && floorIdx < 0) { floorIdx = fi; continue; }
            Integer n = tryParseInt(a);
            if (n != null && level == null) { level = n; continue; }
            if (ign == null) ign = a;
        }
        return new TargetArgs(ign != null ? ign : sender, level, floorIdx);
    }

    public static double cataXpPerRun(int floorIdx) {
        return DataStore.getFloorXp(FLOOR_LABELS[floorIdx], "Catacombs");
    }

    public static double activeClassXpPerRun(int floorIdx) {
        return DataStore.getFloorXp(FLOOR_LABELS[floorIdx], "Active");
    }

    public static double passiveClassXpPerRun(int floorIdx) {
        double active = activeClassXpPerRun(floorIdx);
        double t = DataStore.getFloorXp(FLOOR_LABELS[floorIdx], "Passive");
        return t > 0 && t < active ? t : active * PASSIVE_RATIO;
    }

    public static boolean hasTrackedXp(int floorIdx, String kind, String replyTarget) {
        if (DataStore.getFloorXp(FLOOR_LABELS[floorIdx], kind) > 0) return true;
        String f = FLOOR_LABELS[floorIdx];
        fail(replyTarget, "§cNo §f" + f + " §cXP tracked yet §8| §7Finish an §f" + f + " §7run to unlock this", true);
        return false;
    }

    public static boolean isOnCooldown() {
        return cooldownStart > 0 && System.currentTimeMillis() - cooldownStart < COOLDOWN_MS;
    }

    public static void startCooldown() {
        cooldownStart = System.currentTimeMillis();
    }

    public static long remainingCooldownMs() {
        return Math.max(0, COOLDOWN_MS - (System.currentTimeMillis() - cooldownStart));
    }

    public static void sendDelayed(String cmd, String replyTarget) {
        if (IrcCommands.isIrc(replyTarget)) {
            if (cmd.startsWith("pc ")) IrcCommands.answer(replyTarget, cmd.substring(3), false);
            return;
        }
        String finalCmd = (replyTarget != null && cmd.startsWith("pc "))
                ? "msg " + replyTarget + " " + cmd.substring(3)
                : cmd;
        ChatUtil.sendCommandLater(finalCmd, DELAY_MS);
    }

    public static void mc(Runnable r) { Minecraft.getInstance().execute(r); }

    public static void fail(String replyTarget, String msg, boolean retry) {
        if (IrcCommands.isIrc(replyTarget)) IrcCommands.answer(replyTarget, msg, retry);
        else mc(() -> ChatUtil.msg(msg));
    }

    private record CachedProfile(JsonObject member, long fetchedAt) {}

    private static final Map<String, CachedProfile> PROFILE_CACHE = new ConcurrentHashMap<>();
    private static final long PROFILE_TTL_MS = 5 * 60 * 1000L;

    private static JsonObject cachedProfile(String uuid) {
        CachedProfile c = PROFILE_CACHE.get(uuid);
        if (c == null) return null;
        if (System.currentTimeMillis() - c.fetchedAt() > PROFILE_TTL_MS) {
            PROFILE_CACHE.remove(uuid);
            return null;
        }
        return c.member();
    }

    private static void cacheProfile(String uuid, JsonObject member) {
        long now = System.currentTimeMillis();
        PROFILE_CACHE.values().removeIf(v -> now - v.fetchedAt() > PROFILE_TTL_MS);
        PROFILE_CACHE.put(uuid, new CachedProfile(member, now));
    }

    private static final String PROXY_URL = "https://system22-auth.22yrs.workers.dev/hypixel/profiles?uuid=";

    private record Lookup(String uuid, int code, JsonObject cached, String body) {}

    public static void fetchProfiles(String ign, String replyTarget, BiConsumer<String, JsonObject> onMember) {
        IrcCommands.touch(replyTarget);
        if (Whitelist.getTokenB64() == null) {
            fail(replyTarget, "§cNot whitelisted for API access", true);
            return;
        }
        if (lookupBusy) {
            fail(replyTarget, "§cLookup in progress §8| §7Ask again for §f" + ign, true);
            return;
        }
        lookupBusy = true;

        CompletableFuture
            .supplyAsync(() -> {
                try {
                    return Http.mojangUuid(ign);
                } catch (IOException | InterruptedException e) {
                    throw new RuntimeException(e.getMessage());
                }
            }, Background.SCHEDULER)
            .thenCompose(uuid -> {
                if (uuid == null) {
                    if (IrcCommands.isIrc(replyTarget)) IrcCommands.answer(replyTarget, ign + " not found", false);
                    return CompletableFuture.completedFuture(null);
                }
                JsonObject hit = cachedProfile(uuid);
                if (hit != null)
                    return CompletableFuture.completedFuture(new Lookup(uuid, 200, hit, null));
                return Http.sendWithToken(token -> HttpRequest.newBuilder()
                        .uri(URI.create(PROXY_URL + uuid))
                        .header("X-Auth-Token", token)
                        .header("User-Agent", Http.USER_AGENT)
                        .timeout(Duration.ofSeconds(6)).build())
                    .thenApply(pr -> pr == null
                        ? new Lookup(uuid, 403, null, null)
                        : new Lookup(uuid, pr.statusCode(), null, pr.body()));
            })
            .thenAccept(result -> {
                if (result == null) return;
                String uuid = result.uuid();
                int code = result.code();
                if (code == 401) { fail(replyTarget, "§cAuth token rejected | Restart Minecraft", true); return; }
                if (code == 403) {
                    boolean removed = result.body() != null && result.body().contains("api access removed");
                    fail(replyTarget, removed ? "§cAPI access was removed for this account" : "§cNot whitelisted for API access", true);
                    return;
                }
                if (code != 200) { fail(replyTarget, "§cAPI error " + code, true); return; }
                if (result.cached() != null) { onMember.accept(uuid, result.cached()); return; }
                JsonObject member = getMember(result.body(), uuid);
                if (member == null) { fail(replyTarget, "§c" + ign + " has no SkyBlock data", false); return; }
                cacheProfile(uuid, member);
                onMember.accept(uuid, member);
            })
            .exceptionally(e -> {
                Throwable c = e.getCause() != null ? e.getCause() : e;
                if (!(c instanceof IOException) && c.getClass() != RuntimeException.class) ErrorReport.send("E1601", "Party Command Lookup", c);
                String msg = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
                if (msg != null) fail(replyTarget, "§cLookup failed: " + msg, true);
                return null;
            })
            .whenComplete((v, e) -> Background.SCHEDULER.schedule(() -> lookupBusy = false, DELAY_MS, TimeUnit.MILLISECONDS));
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
        } catch (Exception t) {
            ErrorReport.send("E405", "Party Command Personal Best", t);
        }
        return new long[]{-1, -1};
    }

    public static String formatTime(long ms) {
        long totalSec = ms / 1000;
        long cs       = (ms % 1000) / 10;
        long mins     = totalSec / 60;
        long secs     = totalSec % 60;
        return mins + ":" + String.format(Locale.US, "%02d", secs) + "." + String.format(Locale.US, "%02d", cs);
    }

    public static String tierSuffix(long tierIdx) {
        String label = TIER_LABELS[(int) Math.min(tierIdx, TIER_LABELS.length - 1)];
        return label.isEmpty() ? "" : " " + label;
    }

    private static String trimZeros(String s) {
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '0') end--;
        if (end > 0 && s.charAt(end - 1) == '.') end--;
        return s.substring(0, end);
    }

    public static String formatXp(double xp) {
        if (xp >= 1_000_000_000) {
            return trimZeros(String.format(Locale.US, "%.2f", xp / 1_000_000_000.0)) + "b";
        }
        if (xp >= 1_000_000) {
            return trimZeros(String.format(Locale.US, "%.1f", xp / 1_000_000.0)) + "m";
        }
        return String.format(Locale.US, "%.0f", xp);
    }

    public static double classXp(JsonObject member, String classKey) {
        try {
            return member.getAsJsonObject("dungeons")
                .getAsJsonObject("player_classes")
                .getAsJsonObject(classKey)
                .get("experience").getAsDouble();
        } catch (Exception e) {
            return 0;
        }
    }

    public static double cataXp(JsonObject member) {
        return member.getAsJsonObject("dungeons")
            .getAsJsonObject("dungeon_types")
            .getAsJsonObject("catacombs")
            .get("experience").getAsDouble();
    }

    public static String formatCataLevel(JsonObject member) {
        try {
            return String.format(Locale.US, "C%.2f", cataLevel(cataXp(member)));
        } catch (Exception e) { return "C?"; }
    }

    public static long totalRuns(JsonObject member) {
        JsonObject types = member.getAsJsonObject("dungeons").getAsJsonObject("dungeon_types");
        long runs = 0;
        for (String dng : new String[]{"catacombs", "master_catacombs"}) {
            if (!types.has(dng)) continue;
            JsonObject d = types.getAsJsonObject(dng);
            if (!d.has("tier_completions")) continue;
            for (var e : d.getAsJsonObject("tier_completions").entrySet())
                if (e.getKey().chars().allMatch(Character::isDigit))
                    runs += e.getValue().getAsLong();
        }
        return runs;
    }

    public static String formatSecretsPerRun(JsonObject member) {
        try {
            JsonObject dungeons = member.getAsJsonObject("dungeons");
            long secrets = dungeons.has("secrets") ? dungeons.get("secrets").getAsLong() : 0;
            long runs = totalRuns(member);
            if (runs == 0) return "0";
            return String.format(Locale.US, "%.1f", (double) secrets / runs);
        } catch (Exception e) { return "?"; }
    }

    public static String formatMagicPower(JsonObject member) {
        try {
            for (String path : new String[]{"accessory_bag_storage", "player_data"}) {
                if (!member.has(path)) continue;
                JsonObject obj = member.getAsJsonObject(path);
                if (obj.has("magical_power"))
                    return String.valueOf(obj.get("magical_power").getAsInt());
            }
            for (String path : new String[]{"accessory_bag_storage", "player_data"}) {
                if (!member.has(path)) continue;
                JsonObject obj = member.getAsJsonObject(path);
                if (obj.has("highest_magical_power"))
                    return String.valueOf(obj.get("highest_magical_power").getAsInt());
            }
        } catch (Exception t) {
            ErrorReport.send("E406", "Party Command Magical Power", t);
        }
        return "?";
    }

    public static double cataLevel(double xp) { return levelForXp(xp, OVERFLOW_XP); }
    public static double classLevel(double xp) { return levelForXp(xp, OVERFLOW_XP); }

    public static double cataLevelToXp(int level) { return xpForLevel(level, OVERFLOW_XP); }
    public static double classLevelToXp(int level) { return xpForLevel(level, OVERFLOW_XP); }

    private static double levelForXp(double xp, long overflowXp) {
        if (xp >= CATA_LVL50_XP)
            return 50.0 + (xp - CATA_LVL50_XP) / overflowXp;
        double remaining = xp;
        for (int i = 0; i < CATA_XP.length; i++) {
            long cost = CATA_XP[i];
            if (remaining < cost) return i + (remaining / cost);
            remaining -= cost;
        }
        return 50.0;
    }

    private static double xpForLevel(int level, long overflowXp) {
        if (level <= 0) return 0;
        if (level >= 50) return CATA_LVL50_XP + (level - 50) * (double) overflowXp;
        long total = 0;
        for (int i = 0; i < level; i++) total += CATA_XP[i];
        return total;
    }
}
