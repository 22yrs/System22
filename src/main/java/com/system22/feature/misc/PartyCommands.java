package com.system22.feature.misc;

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
import java.time.LocalTime;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PartyCommands {

    // ── Constants ──────────────────────────────────────────────────────────

    private static final long   COOLDOWN_MS = 29_750L;
    private static final long   DELAY_MS    = 200L;
    private static       long   cooldownStart = 0L;

    private static final String[] PB_FIELDS = {"fastest_time_s_plus", "fastest_time_s", "fastest_time"};
    private static final String[] TIER_LABELS = {"S+", "S", ""};

    // Catacombs XP per level (index 0 = level 0→1, index 49 = level 49→50)
    private static final long[] CATA_XP = {
        50, 75, 110, 160, 230, 330, 470, 670, 950, 1340,
        1890, 2665, 3760, 5260, 7380, 10300, 14400, 20000, 27600, 38000,
        52500, 71500, 97000, 132000, 180000, 243000, 328000, 440000, 590000, 790000,
        1050000, 1400000, 1870000, 2500000, 3300000, 4400000, 5800000, 7700000, 10000000, 13100000,
        17200000, 22600000, 29500000, 38600000, 50000000, 65000000, 85000000, 110000000, 142000000, 184000000
    };

    // ── HTTP / scheduler ───────────────────────────────────────────────────

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(6))
        .build();

    private static final ScheduledExecutorService SCHEDULER =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "System22-PartyCmd");
            t.setDaemon(true);
            return t;
        });

    // ── Instance maps ──────────────────────────────────────────────────────

    private static final Map<String, String> FLOOR_CMDS = Map.of(
        "0", "CATACOMBS_ENTRANCE",  "1", "CATACOMBS_FLOOR_ONE",
        "2", "CATACOMBS_FLOOR_TWO", "3", "CATACOMBS_FLOOR_THREE",
        "4", "CATACOMBS_FLOOR_FOUR","5", "CATACOMBS_FLOOR_FIVE",
        "6", "CATACOMBS_FLOOR_SIX", "7", "CATACOMBS_FLOOR_SEVEN"
    );

    private static final Map<String, String> MASTER_CMDS = Map.of(
        "1", "MASTER_CATACOMBS_FLOOR_ONE",  "2", "MASTER_CATACOMBS_FLOOR_TWO",
        "3", "MASTER_CATACOMBS_FLOOR_THREE","4", "MASTER_CATACOMBS_FLOOR_FOUR",
        "5", "MASTER_CATACOMBS_FLOOR_FIVE", "6", "MASTER_CATACOMBS_FLOOR_SIX",
        "7", "MASTER_CATACOMBS_FLOOR_SEVEN"
    );

    private static final Map<String, String> KUUDRA_CMDS = Map.of(
        "1", "KUUDRA_NORMAL", "2", "KUUDRA_HOT",   "3", "KUUDRA_BURNING",
        "4", "KUUDRA_FIERY",  "5", "KUUDRA_INFERNAL"
    );

    // ── Patterns ───────────────────────────────────────────────────────────
    // [!.] matches both ! and . prefixes

    private static final String  PARTY_PFX  = "^Party > (?:\\[.*?] )?";
    private static final String  CMD        = "[!.]";   // command prefix
    private static final Pattern STRIP      = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    private static final Pattern FLOOR_ARG  = Pattern.compile("^(?:e|[fm][1-7])$");

    private static final Pattern TIME_CMD     = Pattern.compile(PARTY_PFX + "\\S+: "   + CMD + "(?i)(time|clock)$");
    private static final Pattern FLOOR_CMD    = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)f([0-7])$");
    private static final Pattern ENTRANCE_CMD = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)e$");
    private static final Pattern MASTER_CMD   = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)m([1-7])$");
    private static final Pattern KUUDRA_CMD   = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)t([1-5])$");
    private static final Pattern ALL_INV_CMD  = Pattern.compile(PARTY_PFX + "\\S+: "   + CMD + "(?i)(ai|allinv)$");
    private static final Pattern DISBAND_CMD  = Pattern.compile(PARTY_PFX + "\\S+: "   + CMD + "(?i)(disband|d|dis)$");
    private static final Pattern INVITE_CMD   = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)inv (.+)$");
    private static final Pattern PB_CMD       = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)pb(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");
    private static final Pattern STATS_CMD    = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)stats(?:\\s+(\\S+))?$");
    private static final Pattern FPS_CMD      = Pattern.compile(PARTY_PFX + "\\S+: "   + CMD + "(?i)fps$");
    // !rtca [target]  OR  !rtca <ign> [target]
    private static final Pattern RTCA_CMD     = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)rtca(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");
    // !cata [ign]  /  !c [ign]
    private static final Pattern CATA_CMD     = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)(?:cata|c)(?:\\s+(\\S+))?$");
    // !secrets [ign]  /  !s [ign]  /  !s/r [ign]
    private static final Pattern SECRETS_CMD  = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)(?:secrets|s/r|s)(?:\\s+(\\S+))?$");
    // !rtc <level>  OR  !rtc <ign> <level>
    private static final Pattern RTC_CMD      = Pattern.compile(PARTY_PFX + "(.+?): "  + CMD + "(?i)rtc(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");

    private static final Pattern DUNGEON_ENTRY = Pattern.compile("entered (?:MM? )?The Catacombs, Floor");
    private static final Pattern KUUDRA_ENTRY  = Pattern.compile("entered Kuudra's Hollow");

    // ── Entry point ────────────────────────────────────────────────────────

    public static void onChatMessage(String raw) {
        String text = STRIP.matcher(raw).replaceAll("");

        if (DUNGEON_ENTRY.matcher(text).find() || KUUDRA_ENTRY.matcher(text).find()) {
            cooldownStart = System.currentTimeMillis();
            return;
        }

        if (!text.contains("Party > ") || !DataStore.settings.partyCommands) return;

        if (DataStore.settings.partyTime && TIME_CMD.matcher(text).matches()) {
            handleTime(); return;
        }

        if (DataStore.settings.partyInstance) {
            Matcher f = FLOOR_CMD.matcher(text);
            if (f.matches())                          { handleInstance(FLOOR_CMDS.get(f.group(2)));  return; }
            if (ENTRANCE_CMD.matcher(text).matches()) { handleInstance("CATACOMBS_ENTRANCE");         return; }
            Matcher m = MASTER_CMD.matcher(text);
            if (m.matches())                          { handleInstance(MASTER_CMDS.get(m.group(2))); return; }
            Matcher k = KUUDRA_CMD.matcher(text);
            if (k.matches())                          { handleInstance(KUUDRA_CMDS.get(k.group(2))); return; }
        }

        if (DataStore.settings.partyAllInvite && ALL_INV_CMD.matcher(text).matches()) {
            sendDelayed("p setting allinvite"); return;
        }

        if (DataStore.settings.partyDisband && DISBAND_CMD.matcher(text).matches()) {
            sendDelayed("p disband"); return;
        }

        if (DataStore.settings.partyInvite) {
            Matcher inv = INVITE_CMD.matcher(text);
            if (inv.matches()) { sendDelayed("p " + inv.group(2)); return; }
        }

        if (DataStore.settings.partyPb) {
            Matcher pb = PB_CMD.matcher(text);
            if (pb.matches()) {
                String arg2 = pb.group(2), arg3 = pb.group(3);
                String target, floorArg;
                if (arg2 == null || FLOOR_ARG.matcher(arg2.toLowerCase()).matches()) {
                    target = pb.group(1); floorArg = arg2;
                } else {
                    target = arg2; floorArg = arg3;
                }
                handlePb(target, floorArg);
                return;
            }
        }

        if (DataStore.settings.partyStats) {
            Matcher st = STATS_CMD.matcher(text);
            if (st.matches()) {
                String target = st.group(2) != null ? st.group(2) : st.group(1);
                handleStats(target);
                return;
            }
        }

        if (DataStore.settings.partyRtca) {
            Matcher rt = RTCA_CMD.matcher(text);
            if (rt.matches()) {
                String sender = rt.group(1);
                String arg2   = rt.group(2);  // either target-CA or ign
                String arg3   = rt.group(3);  // target-CA if arg2 is ign
                String ign; int targetCa;
                if (arg2 == null) {
                    ign = sender; targetCa = 50;
                } else if (arg3 != null) {
                    // !rtca <ign> <target>
                    ign = arg2;
                    try { targetCa = Integer.parseInt(arg3); } catch (NumberFormatException e) { return; }
                } else {
                    // !rtca <number>  or  !rtca <ign>
                    try { targetCa = Integer.parseInt(arg2); ign = sender; }
                    catch (NumberFormatException e) { ign = arg2; targetCa = 50; }
                }
                handleRtca(ign, targetCa);
                return;
            }
        }

        if (DataStore.settings.partyCata) {
            Matcher ct = CATA_CMD.matcher(text);
            if (ct.matches()) {
                String ign = ct.group(2) != null ? ct.group(2) : ct.group(1);
                handleCata(ign);
                return;
            }
        }

        if (DataStore.settings.partySecrets) {
            Matcher sc = SECRETS_CMD.matcher(text);
            if (sc.matches()) {
                String ign = sc.group(2) != null ? sc.group(2) : sc.group(1);
                handleSecrets(ign);
                return;
            }
        }

        if (DataStore.settings.partyRtc) {
            Matcher rc = RTC_CMD.matcher(text);
            if (rc.matches()) {
                String sender = rc.group(1);
                String arg2   = rc.group(2);
                String arg3   = rc.group(3);
                String ign; int targetLevel;
                if (arg2 == null) { return; } // level required
                else if (arg3 != null) {
                    ign = arg2;
                    try { targetLevel = Integer.parseInt(arg3); } catch (NumberFormatException e) { return; }
                } else {
                    try { targetLevel = Integer.parseInt(arg2); ign = sender; }
                    catch (NumberFormatException e) { return; }
                }
                handleRtc(ign, targetLevel);
                return;
            }
        }

        if (DataStore.settings.partyFps && FPS_CMD.matcher(text).matches()) {
            handleFps();
        }
    }

    // ── Command handlers ───────────────────────────────────────────────────

    private static void handleTime() {
        LocalTime t = LocalTime.now();
        int h = t.getHour(), m = t.getMinute(), s = t.getSecond();
        String ampm = h >= 12 ? "PM" : "AM";
        h = h % 12; if (h == 0) h = 12;
        sendDelayed(String.format("pc %d:%02d:%02d %s", h, m, s, ampm));
    }

    private static void handleInstance(String code) {
        if (code == null) return;
        if (isOnCooldown()) {
            long rem = (COOLDOWN_MS - (System.currentTimeMillis() - cooldownStart)) / 1000;
            ChatUtil.msg("§cInstance cooldown active §7(" + rem + "s)");
            return;
        }
        sendDelayed("joininstance " + code);
    }

    private static void handleFps() {
        sendDelayed("pc FPS: " + Minecraft.getInstance().getFps());
    }

    private static void handlePb(String ign, String floorArg) {
        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one."); return;
        }
        // Parse floor
        final String dng, fl, lbl;
        if (floorArg == null) {
            dng = "master_catacombs"; fl = "7"; lbl = "M7";
        } else {
            String f = floorArg.toLowerCase();
            if      (f.equals("e"))                              { dng = "catacombs";        fl = "0"; lbl = "E";       }
            else if (f.length() == 2 && f.charAt(0) == 'f')     { dng = "catacombs";        fl = String.valueOf(f.charAt(1)); lbl = "F" + fl; }
            else if (f.length() == 2 && f.charAt(0) == 'm')     { dng = "master_catacombs"; fl = String.valueOf(f.charAt(1)); lbl = "M" + fl; }
            else { ChatUtil.msg("§cInvalid floor — use e, f1–f7, or m1–m7"); return; }
        }
        fetchProfiles(ign, apiKey, (uuid, member) -> {
            long[] pb = extractPb(member, dng, fl);
            String out = pb[0] < 0
                ? ign + " has no " + lbl + " PB"
                : ign + ": " + formatTime(pb[0]) + tierSuffix(pb[1]) + " " + lbl;
            sendDelayed("pc " + out);
        });
    }

    private static void handleStats(String ign) {
        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one."); return;
        }
        fetchProfiles(ign, apiKey, (uuid, member) -> {
            String cata = formatCataLevel(member);
            String spr  = formatSecretsPerRun(member);
            String mp   = formatMagicPower(member);
            long[] pb   = extractPb(member, "master_catacombs", "7");
            String pbStr = pb[0] < 0 ? "No M7 PB" : formatTime(pb[0]) + tierSuffix(pb[1]) + " M7";
            sendDelayed("pc " + cata + ", " + spr + " S/R, " + mp + " MP, " + pbStr);
        });
    }

    private static final long   CATA_XP_PER_RUN = 504_000L;

    private static void handleCata(String ign) {
        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one."); return;
        }
        fetchProfiles(ign, apiKey, (uuid, member) -> {
            try {
                double xp = member.getAsJsonObject("dungeons")
                    .getAsJsonObject("dungeon_types")
                    .getAsJsonObject("catacombs")
                    .get("experience").getAsDouble();
                double level = cataLevel(xp);
                if (level >= 1000) return;
                sendDelayed("pc " + ign + " is " + String.format("C%.2f", level) + " " + formatXp(xp));
            } catch (Exception ignored) {
                mc(() -> ChatUtil.msg("§c" + ign + " has no catacombs data"));
            }
        });
    }

    private static String formatXp(double xp) {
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

    private static void handleSecrets(String ign) {
        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one."); return;
        }
        fetchProfiles(ign, apiKey, (uuid, member) -> {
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
                String spr = runs == 0 ? "0" : String.format("%.1f", (double) secrets / runs);
                sendDelayed("pc " + ign + " has " + secrets + " secrets. " + spr + " S/R");
            } catch (Exception ignored) {
                mc(() -> ChatUtil.msg("§c" + ign + " has no dungeon data"));
            }
        });
    }

    private static void handleRtc(String ign, int targetLevel) {
        if (targetLevel >= 1001) return;
        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one."); return;
        }
        fetchProfiles(ign, apiKey, (uuid, member) -> {
            try {
                double xp = member.getAsJsonObject("dungeons")
                    .getAsJsonObject("dungeon_types")
                    .getAsJsonObject("catacombs")
                    .get("experience").getAsDouble();
                double targetXp = cataLevelToXp(targetLevel);
                if (xp >= targetXp) {
                    sendDelayed("pc " + ign + " is already Cata " + targetLevel);
                    return;
                }
                long runs = (long) Math.ceil((targetXp - xp) / CATA_XP_PER_RUN);
                sendDelayed("pc " + runs + " until Cata " + targetLevel);
            } catch (Exception ignored) {
                mc(() -> ChatUtil.msg("§c" + ign + " has no catacombs data"));
            }
        });
    }

    private static final long   ACTIVE_CLASS_XP   = 420_000L;
    private static final String[] CLASS_NAMES      = {"Healer", "Mage", "Berserk", "Archer", "Tank"};
    private static final String[] CLASS_KEYS       = {"healer", "mage", "berserk", "archer", "tank"};

    // Class XP per run = 420K, total cata XP per run = 504K → same runs/level means class overflow = 200M × (420/504)
    private static final long CLASS_OVERFLOW_XP = 200_000_000L * 420_000L / 504_000L; // 166_666_666

    /** XP required to reach an integer cata level. */
    private static double cataLevelToXp(int level) {
        if (level <= 0) return 0;
        if (level >= 50) return CATA_LVL50_XP + (level - 50) * (double) CATA_OVERFLOW_XP;
        double total = 0;
        for (int i = 0; i < level; i++) total += CATA_XP[i] * CATA_XP_SCALE;
        return total;
    }

    /** XP required to reach an integer class level (uses class-specific overflow past 50). */
    private static double classLevelToXp(int level) {
        if (level <= 0) return 0;
        if (level >= 50) return CATA_LVL50_XP + (level - 50) * (double) CLASS_OVERFLOW_XP;
        double total = 0;
        for (int i = 0; i < level; i++) total += CATA_XP[i] * CATA_XP_SCALE;
        return total;
    }

    private static final long PASSIVE_CLASS_XP = 84_000L;  // 0.2 × ACTIVE_CLASS_XP
    private static final long CLASS_XP_DIFF    = ACTIVE_CLASS_XP - PASSIVE_CLASS_XP; // 336_000

    private static void handleRtca(String ign, int targetCa) {
        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one."); return;
        }
        if (targetCa > 1000) return;
        final int ca = Math.max(0, targetCa);
        fetchProfiles(ign, apiKey, (uuid, member) -> {
            double targetXp = classLevelToXp(ca);

            // Read raw class XP deficits
            double[] deficits = new double[CLASS_KEYS.length];
            for (int i = 0; i < CLASS_KEYS.length; i++) {
                double classXp = 0;
                try {
                    classXp = member.getAsJsonObject("dungeons")
                        .getAsJsonObject("player_classes")
                        .getAsJsonObject(CLASS_KEYS[i])
                        .get("experience").getAsDouble();
                } catch (Exception ignored) {}
                deficits[i] = Math.max(0, targetXp - classXp);
            }

            // Passive-aware formula: while playing class A, all others gain PASSIVE_CLASS_XP/run.
            // Solve: n_i = (X_i - PASSIVE * T) / DIFF,  T = sum(n_i)
            // → T = sum(X_i) / (DIFF + k * PASSIVE)
            // Iterate in case some classes need 0 active runs (passive from others is sufficient).
            boolean[] active = new boolean[CLASS_KEYS.length];
            for (int i = 0; i < CLASS_KEYS.length; i++) active[i] = deficits[i] > 0;

            double T;
            for (;;) {
                double sumDef = 0; int k = 0;
                for (int i = 0; i < CLASS_KEYS.length; i++) if (active[i]) { sumDef += deficits[i]; k++; }
                if (k == 0) { T = 0; break; }
                T = sumDef / (CLASS_XP_DIFF + k * (double) PASSIVE_CLASS_XP);
                // Check if any active class is actually covered by passive XP alone
                boolean changed = false;
                for (int i = 0; i < CLASS_KEYS.length; i++) {
                    if (active[i] && deficits[i] <= PASSIVE_CLASS_XP * T) {
                        active[i] = false; changed = true;
                    }
                }
                if (!changed) break;
            }

            // Build per-class run counts
            long totalRuns = 0;
            StringBuilder parts = new StringBuilder();
            for (int i = 0; i < CLASS_KEYS.length; i++) {
                if (!active[i]) continue;
                long n = (long) Math.ceil((deficits[i] - PASSIVE_CLASS_XP * T) / CLASS_XP_DIFF);
                totalRuns += n;
                if (parts.length() > 0) parts.append(" | ");
                parts.append(CLASS_NAMES[i]).append(' ').append(n);
            }

            if (totalRuns == 0) {
                sendDelayed("pc " + ign + " has Class Average " + ca);
                return;
            }
            sendDelayed("pc " + ign + " is " + totalRuns + " M7 away from CA" + ca
                + " (" + parts + ")");
        });
    }

    // ── Profile fetch ──────────────────────────────────────────────────────

    /** Async: IGN → UUID (Mojang) → profiles (Hypixel) → member data → callback. */
    private static void fetchProfiles(String ign, String apiKey, BiConsumer<String, JsonObject> onMember) {
        HttpRequest uuidReq = HttpRequest.newBuilder()
            .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + ign))
            .timeout(Duration.ofSeconds(6)).build();

        HTTP.sendAsync(uuidReq, HttpResponse.BodyHandlers.ofString())
            .thenCompose(r -> {
                if (r.statusCode() == 404) { sendDelayed("pc " + ign + " not found"); throw new RuntimeException("skip"); }
                if (r.statusCode() != 200)  throw new RuntimeException("Mojang error " + r.statusCode());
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
                onMember.accept(parts[0], member);
            })
            .exceptionally(e -> {
                String msg = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
                if (msg != null && !msg.equals("skip")) mc(() -> ChatUtil.msg("§cLookup failed: " + msg));
                return null;
            });
    }

    // ── Data extraction ────────────────────────────────────────────────────

    /** Find the selected (or first) profile and return the member object for the given uuid. */
    private static JsonObject getMember(String body, String uuid) {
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

    /** Returns {ms, tierIndex} for the best available PB, or {-1, -1} if none. */
    private static long[] extractPb(JsonObject member, String dng, String fl) {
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

    private static String formatCataLevel(JsonObject member) {
        try {
            double xp = member.getAsJsonObject("dungeons")
                .getAsJsonObject("dungeon_types")
                .getAsJsonObject("catacombs")
                .get("experience").getAsDouble();
            return String.format("C%.2f", cataLevel(xp));
        } catch (Exception e) { return "C?"; }
    }

    private static String formatSecretsPerRun(JsonObject member) {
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
                    if (e.getKey().chars().allMatch(Character::isDigit)) // skip "total" and other non-floor keys
                        runs += e.getValue().getAsLong();
            }
            if (runs == 0) return "0";
            return String.format("%.1f", (double) secrets / runs);
        } catch (Exception e) { return "?"; }
    }

    private static String formatMagicPower(JsonObject member) {
        try {
            int best = -1;
            for (String path : new String[]{"accessory_bag_storage", "player_data"}) {
                if (!member.has(path)) continue;
                JsonObject obj = member.getAsJsonObject(path);
                if (obj.has("highest_magical_power"))
                    best = Math.max(best, obj.get("highest_magical_power").getAsInt());
            }
            if (best >= 0) return String.valueOf(best);
        } catch (Exception ignored) {}
        return "?";
    }

    // ── Formatting helpers ─────────────────────────────────────────────────

    /** Converts ms to "m:ss" format, e.g. 270000 → "4:30". */
    private static String formatTime(long ms) {
        long s = ms / 1000;
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    /** Returns " S+" / " S" / "" based on which PB_FIELDS index was matched. */
    private static String tierSuffix(long tierIdx) {
        String label = TIER_LABELS[(int) Math.min(tierIdx, TIER_LABELS.length - 1)];
        return label.isEmpty() ? "" : " " + label;
    }

    // Empirically derived: total XP to reach level 50 = API_XP − (overflow_levels × 200M) − progress_XP
    // The CATA_XP table sums to ~798M but the actual threshold is 569M, so we scale each entry uniformly.
    private static final long   CATA_LVL50_XP   = 569_809_640L;
    private static final long   CATA_OVERFLOW_XP = 200_000_000L;
    private static final double CATA_XP_SCALE;   // scales table so entries sum to CATA_LVL50_XP
    static {
        long sum = 0;
        for (long v : CATA_XP) sum += v;
        CATA_XP_SCALE = (double) CATA_LVL50_XP / sum;
    }

    /** Converts catacombs XP to level with decimal precision. */
    private static double cataLevel(double xp) {
        if (xp >= CATA_LVL50_XP)
            return 50.0 + (xp - CATA_LVL50_XP) / CATA_OVERFLOW_XP;
        double remaining = xp;
        for (int i = 0; i < CATA_XP.length; i++) {
            double cost = CATA_XP[i] * CATA_XP_SCALE;
            if (remaining < cost) return i + (remaining / cost);
            remaining -= cost;
        }
        return 50.0;
    }

    // ── Utilities ──────────────────────────────────────────────────────────

    private static boolean isOnCooldown() {
        return cooldownStart > 0 && System.currentTimeMillis() - cooldownStart < COOLDOWN_MS;
    }

    private static void sendDelayed(String cmd) {
        SCHEDULER.schedule(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null)
                mc.execute(() -> mc.getConnection().sendCommand(cmd));
        }, DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private static void mc(Runnable r) { Minecraft.getInstance().execute(r); }
}
