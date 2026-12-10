package com.system22.feature.kuudra;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.croesus.CroesusPrices;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import com.system22.util.WallClock;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class KuudraTracker {

    private KuudraTracker() {}

    public static final String[] TIERS = { "Basic", "Hot", "Burning", "Fiery", "Infernal" };
    private static final long[] KEY_COINS = { 160_000, 320_000, 600_000, 1_200_000, 2_400_000 };
    private static final int[]  KEY_MATS  = { 2, 4, 16, 40, 80 };

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("System22").resolve("kuudra").resolve("kuudra.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Pattern ENTER   = Pattern.compile("entered Kuudra's Hollow, (Basic|Hot|Burning|Fiery|Infernal) Tier!");
    private static final Pattern REWARDS = Pattern.compile("(PAID|FREE) CHEST REWARDS");
    private static final Pattern TIME    = Pattern.compile("Time: (?:(\\d+)m )?(\\d+)s");
    private static final Pattern AMOUNT  = Pattern.compile("(.+) x(\\d{1,9})");

    public static final String[] PHASES = { "Supplies", "Build", "Eaten", "Stun", "DPS", "Skip", "Boss" };
    private static final int[][] TIER_PHASES = { { 0, 1, 4 }, { 0, 1, 4 }, { 0, 1, 2, 3, 4 }, { 0, 1, 2, 3, 4 }, { 0, 1, 2, 3, 4, 5, 6 } };
    private static final Pattern MENU = Pattern.compile("Kuudra - (Basic|Hot|Burning|Fiery|Infernal)");

    public static final class Run {
        public int  tier;
        public long secs;
        public long at;
        public long[] phases;
    }

    public static final class Data {
        public List<Run> runs = new ArrayList<>();
        public Map<String, Integer> loot = new LinkedHashMap<>();
        public int free, paid, kismets;
        public int[] keys = new int[5];
    }

    public record Session(long start, long end, List<Run> runs) {}

    public static Data data = new Data();
    public static int version;

    private static int  tier, chestTier, pendingKismets;
    private static long downUntil, rewardsUntil, downAt;
    private static long[] marks = new long[7];
    private static List<Session> sessions = List.of();
    private static int sessionsKey = -1;

    public static void load() {
        String raw;
        try {
            raw = DataStore.readText(FILE);
        } catch (IOException e) {
            ErrorReport.send("E116", "Kuudra Tracker Load", e);
            return;
        }
        if (raw == null) return;
        try {
            Data d = GSON.fromJson(raw, Data.class);
            if (d == null) return;
            if (d.runs == null) d.runs = new ArrayList<>();
            d.runs.removeIf(r -> r == null || r.tier < 1 || r.tier > 5 || r.secs <= 0);
            for (Run r : d.runs) if (r.phases != null && r.phases.length != 7) r.phases = null;
            if (d.loot == null) d.loot = new LinkedHashMap<>();
            d.keys = Arrays.copyOf(d.keys == null ? new int[0] : d.keys, 5);
            data = d;
            version++;
        } catch (RuntimeException e) {
            ErrorReport.send("E116", "Kuudra Tracker Load", e);
            try {
                Files.copy(FILE, FILE.resolveSibling("kuudra.json.bak-bad"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
    }

    public static void save() {
        version++;
        String json = GSON.toJson(data);
        Background.IO.execute(() -> {
            try {
                DataStore.writeAtomic(FILE, json);
            } catch (IOException e) {
                ErrorReport.send("E117", "Kuudra Tracker Save", e);
            }
        });
    }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.kuudraTracker) return;
        String line = ChatUtil.stripColor(msg);
        long now = System.currentTimeMillis();
        if (rewardsUntil != 0) {
            if (now < rewardsUntil && line.length() > 4 && line.startsWith("    ") && line.charAt(4) != ' ') {
                add(line.substring(4).replace("✪", "").trim());
                return;
            }
            rewardsUntil = 0;
        }
        String t = line.trim();
        if (downUntil != 0) {
            if (t.startsWith("Time: ")) {
                downUntil = 0;
                endRun(t);
                return;
            }
            if (now > downUntil) {
                downUntil = 0;
                ErrorReport.textMissed("E1040", "Kuudra Tracker", "no Time line after KUUDRA DOWN");
            }
        }
        if (t.equals("KUUDRA DOWN!")) {
            downUntil = now + 3000;
            downAt = PacketClock.ms();
            return;
        }
        if (t.contains("entered Kuudra's Hollow")) {
            Matcher m = ENTER.matcher(t);
            if (m.find()) chestTier = tier = Arrays.asList(TIERS).indexOf(m.group(1)) + 1;
            return;
        }
        int p = phase(t);
        if (p >= 0) {
            if (p == 0) marks = new long[7];
            if ((p == 0 || marks[0] != 0) && marks[p] == 0) marks[p] = PacketClock.ms();
            return;
        }
        if (t.equals("You used a Kismet Feather!")) {
            pendingKismets++;
            return;
        }
        Matcher m = REWARDS.matcher(t);
        if (!m.matches()) {
            if (t.endsWith(" CHEST REWARDS")) pendingKismets = 0;
            return;
        }
        data.kismets += pendingKismets;
        pendingKismets = 0;
        if (m.group(1).equals("FREE")) data.free++;
        else {
            data.paid++;
            if (chestTier > 0) data.keys[chestTier - 1]++;
        }
        rewardsUntil = now + 1000;
        Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(KuudraTracker::save), 1, TimeUnit.SECONDS);
    }

    private static void endRun(String t) {
        Matcher m = TIME.matcher(t);
        if (!m.matches() || tier == 0) {
            ErrorReport.textMissed("E1040", "Kuudra Tracker", tier == 0 ? "run ended with no tier line" : t);
            return;
        }
        Run r = new Run();
        r.tier = tier;
        r.secs = (m.group(1) == null ? 0 : Long.parseLong(m.group(1)) * 60) + Long.parseLong(m.group(2));
        r.at = WallClock.ms();
        if (marks[0] != 0) {
            r.phases = new long[7];
            long next = downAt;
            for (int i = 6; i >= 0; i--) {
                if (marks[i] == 0 || marks[i] > next) continue;
                r.phases[i] = next - marks[i];
                next = marks[i];
            }
        }
        marks = new long[7];
        data.runs.add(r);
        save();
    }

    private static int phase(String t) {
        if (t.equals("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!")) return 0;
        if (t.equals("[NPC] Elle: OMG! Great work collecting my supplies!")) return 1;
        if (t.startsWith("[NPC] Elle: Phew! The Ballista is finally ready!")) return tier >= 3 ? 2 : 4;
        if (tier >= 3 && t.endsWith(" has been eaten by Kuudra!") && !t.startsWith("Elle ")) return 3;
        if (tier >= 3 && t.endsWith(" destroyed one of Kuudra's pods!")) return 4;
        if (tier == 5 && t.startsWith("[NPC] Elle: POW! SURELY THAT'S IT!")) return 5;
        if (tier == 5 && t.equals("[NPC] Elle: What just happened!? Is this Kuudra's real lair?")) return 6;
        return -1;
    }

    public static int[] phasesOf(int tier) {
        return TIER_PHASES[tier - 1];
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ErrorReport.run("E929", "Kuudra Tracker Screen", () -> {
            if (!DataStore.settings.kuudraTracker) return;
            Matcher m = MENU.matcher(ChatUtil.stripColor(screen.getTitle().getString()));
            if (m.matches()) chestTier = Arrays.asList(TIERS).indexOf(m.group(1)) + 1;
        }));
    }

    private static void add(String name) {
        Matcher m = AMOUNT.matcher(name);
        if (m.matches()) data.loot.merge(m.group(1), Integer.parseInt(m.group(2)), Integer::sum);
        else if (!name.isEmpty()) data.loot.merge(name, 1, Integer::sum);
    }

    public static void wipeLoot() {
        data.loot.clear();
        data.free = 0;
        data.paid = 0;
        data.kismets = 0;
        data.keys = new int[5];
        save();
    }

    public static double keyCost(int tier) {
        double red = CroesusPrices.buy("ENCHANTED_RED_SAND"), myc = CroesusPrices.buy("ENCHANTED_MYCELIUM");
        double mat = red <= 0 ? myc : myc <= 0 ? red : Math.min(red, myc);
        return KEY_COINS[tier - 1] + KEY_MATS[tier - 1] * mat + 2 * CroesusPrices.buy("CORRUPTED_NETHER_STAR");
    }

    public static double kismetsSpent() {
        return data.kismets * CroesusPrices.buy("KISMET_FEATHER");
    }

    public static double keysSpent() {
        double v = 0;
        for (int i = 0; i < 5; i++) if (data.keys[i] > 0) v += data.keys[i] * keyCost(i + 1);
        return v;
    }

    public static List<Session> sessions() {
        int key = version * 31 + DataStore.settings.trackerSessionIdleMins;
        if (key == sessionsKey) return sessions;
        sessionsKey = key;
        long gap = Math.max(1, DataStore.settings.trackerSessionIdleMins) * 60_000L;
        List<Session> out = new ArrayList<>();
        List<Run> cur = null;
        long start = 0, last = 0;
        for (Run r : data.runs) {
            if (cur == null || r.at - last > gap) {
                if (cur != null) out.add(new Session(start, last, cur));
                cur = new ArrayList<>();
                start = r.at - r.secs * 1000;
            }
            cur.add(r);
            last = r.at;
        }
        if (cur != null) out.add(new Session(start, last, cur));
        sessions = out;
        return out;
    }
}
