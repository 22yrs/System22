package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import com.system22.util.PacketClock;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.regex.Matcher;

public class DungeonSplits {

    private static final Logger LOG = LoggerFactory.getLogger("System22/Splits");

    private static final int   HUD_W  = 150;
    private static final int   LINE_H = 10;
    private static final long  TICK_MS = 50L;

    private record Split(String name, boolean exact, String... keys) {
        Split(String name, String... keys) { this(name, false, keys); }

        boolean matches(String msg) {
            if (keys == null) return false;
            for (String k : keys) if (k != null && (exact ? msg.equals(k) : msg.contains(k))) return true;
            return false;
        }
    }

    private static final String[] MAXOR_SUBS   = {"crystals", "maxorEnd"};
    private static final String[] STORM_SUBS   = {"preEnrage", "postEnrage"};
    private static final String[] DRAGONS_SUBS = {"dragon1", "dragon2", "dragon3", "dragon4", "p5end"};
    private static final String[] TERM_SECS    = {"S1", "S2", "S3", "S4"};

    private static String[] subsFor(String topSplitName) {
        return switch (topSplitName) {
            case "Maxor"   -> MAXOR_SUBS;
            case "Storm"   -> STORM_SUBS;
            case "Dragons" -> DRAGONS_SUBS;
            default        -> null;
        };
    }

    private static final String[] DRAGON_KILL_KEYS = {
            "Oh, this one hurts!",
            "I have more of those.",
            "My soul is disposable."
    };

    private static final String  WATCHER_CLEAR_KEY = "You have proven yourself";
    private static final String  ENTRANCE_OPEN_KEY = "you made it through the Entrance";

    private static final Map<String, String> BLOOD_OPEN_KEY = Map.of(
            "1", "Ah, you've finally arrived",
            "2", "Ah, we meet again",
            "3", "So you made it this far... interesting",
            "4", "You've managed to scratch and claw your way here",
            "5", "I'm starting to get tired of seeing you",
            "6", "Oh.. hello?",
            "7", "Things feel a little more roomy now, eh?"
    );

    private static final Map<String, Split[]> BOSS_PIECES = Map.of(
            "1", new Split[]{
                    new Split("First Kill",     true, "[BOSS] Bonzo: Oh noes, you got me.. what ever will I do?!"),
                    new Split("Second Kill",    (String[]) null) },
            "2", new Split[]{
                    new Split("Undeads",        true, "[BOSS] Scarf: Those toys are not strong enough I see."),
                    new Split("Scarf",          (String[]) null) },
            "3", new Split[]{
                    new Split("Guardians",      true, "[BOSS] The Professor: Oh? You found my Guardians' one weakness?"),
                    new Split("Phase 1",        true, "[BOSS] The Professor: I see. You have forced me to use my ultimate technique."),
                    new Split("Phase 2",        (String[]) null) },
            "4", new Split[]{
                    new Split("Dialogue",       true, "[BOSS] Thorn: Dance! Dance with my Spirit animals! And may you perish in a delightful way!"),
                    new Split("Thorn Kill",     (String[]) null) },
            "5", new Split[]{
                    new Split("Dialogue",       true, "[BOSS] Livid: I respect you for making it to here, but I'll be your undoing."),
                    new Split("Livid Kill",     (String[]) null) }
    );

    private static final String TERRACOTTAS_KEY = "ENOUGH!";
    private static final String GIANTS_KEY      = "you have earned my respect";

    private static final String STORM_KEY       = "Pathetic Maxor";
    private static final String GOLDOR_KEY      = "Who dares trespass";
    private static final String CORE_KEY        = "Core entrance is opening";
    private static final String NECRON_KEY      = "You went further than any human";
    private static final String NECRON_DONE_KEY = "Wither King: You... again?";
    private static final String WITHER_KING_LINE = "Wither King: ";
    private static boolean witherKingMissLogged = false;
    private static final long NECRON_MIN_MS = 8_000L, NECRON_MAX_MS = 60_000L;

    public static final String SCORE_300 = "300 Score";
    public static final String CLEAR     = "Clear";
    public static final String BOSS      = "Boss";

    public static boolean inBestSplits(String name) {
        return !name.equals("Boss Entry") && !name.equals(SCORE_300) && !name.equals(CLEAR) && !name.equals(BOSS);
    }

    public static List<String> pbRows(String floor) {
        List<String> out = splitNames(floor);
        int p = out.indexOf("Portal") + 1;
        if (p == 0) out.add(SCORE_300);
        else out.addAll(p, List.of(SCORE_300, "Boss Entry"));
        return out;
    }

    public static void addSumRows(List<String> rows) {
        int e = rows.indexOf("Boss Entry");
        if (e < 0) return;
        rows.add(e, CLEAR);
        rows.add(BOSS);
    }

    private static final Map<String, List<String>> PB_PARTS = new HashMap<>();

    public static long[] splitPb(String floor, String name) {
        boolean clear = CLEAR.equals(name);
        if (!clear && !BOSS.equals(name)) return DataStore.getSplitPB(floor, name);
        List<String> parts = PB_PARTS.computeIfAbsent(floor, DungeonSplits::splitNames);
        int p = parts.indexOf("Portal") + 1;
        long real = 0, tick = 0;
        for (String n : clear ? parts.subList(0, p) : parts.subList(p, parts.size())) {
            long[] pb = DataStore.getSplitPB(floor, n);
            real = real < 0 || pb == null || pb[0] <= 0 ? -1 : real + pb[0];
            tick = tick < 0 || pb == null || pb[1] <= 0 ? -1 : tick + pb[1];
        }
        long[] be = clear ? DataStore.getSplitPB(floor, "Boss Entry") : null;
        if (be != null && be[0] > 0 && real > be[0])
            ErrorReport.alert("E1321", "Dungeon Splits", floor + " Clear " + real + "ms (Blood Open + Blood Clear + Portal personal bests) is slower than the Boss Entry personal best "
                    + be[0] + "ms, one of those three bests is missing a faster time");
        return new long[]{ Math.max(0, real), Math.max(0, tick) };
    }

    public static List<String> splitNames(String floor) {
        List<String> out = new ArrayList<>();
        for (Split sp : buildSplits(floor)) out.add(sp.name());
        return out;
    }

    private static List<Split> buildSplits(String floor) {
        List<Split> s = new ArrayList<>();
        if (DungeonState.ENTRANCE.equals(floor)) {
            s.add(new Split("Blood Open",  ENTRANCE_OPEN_KEY, DungeonState.ALPHA_BLOOD_OPEN));
            s.add(new Split("Blood Clear", WATCHER_CLEAR_KEY));
            return s;
        }
        String n = floor.substring(1);
        s.add(new Split("Blood Open",  BLOOD_OPEN_KEY.get(n), DungeonState.ALPHA_BLOOD_OPEN));
        s.add(new Split("Blood Clear", WATCHER_CLEAR_KEY));
        s.add(new Split("Portal",      DungeonState.BOSS_ENTRY_SNIPPET.get(n)));
        switch (n) {
            case "6" -> {
                s.add(new Split("Terracottas", TERRACOTTAS_KEY));
                s.add(new Split("Giants",      GIANTS_KEY));
                s.add(new Split("Sadan",       (String[]) null));
            }
            case "7" -> {
                s.add(new Split("Maxor",     STORM_KEY));
                s.add(new Split("Storm",     GOLDOR_KEY));
                s.add(new Split("Terminals", CORE_KEY));
                s.add(new Split("Goldor",    NECRON_KEY));
                s.add(floor.equals("M7") ? new Split("Necron", NECRON_DONE_KEY) : new Split("Necron", (String[]) null));
                if (floor.equals("M7")) s.add(new Split("Dragons", (String[]) null));
            }
            default -> Collections.addAll(s, BOSS_PIECES.get(n));
        }
        return s;
    }

    public static void seedDefaults() {
        seedFloor("1", 55000, 13000, 12000);
        seedFloor("2", 60000, 23000, 15000);
        seedFloor("3", 65000, 18000, 12000, 21000);
        seedFloor("4", 65000, 11000, 55000);
        seedFloor("5", 65000, 13000,  6000);

        for (String f : new String[]{"F6", "M6"}) {
            seed(f, "Blood Open",  25000); seed(f, "Blood Clear",  65000);
            seed(f, "Portal",       4000); seed(f, "Terracottas",  40000);
            seed(f, "Giants",      12000); seed(f, "Sadan",        13000);
        }

        for (String f : new String[]{"F7", "M7"}) {
            seed(f, "Blood Open",  25000); seed(f, "Blood Clear",  57000);
            seed(f, "Portal",       4000); seed(f, "Maxor",        26000);
            seed(f, "Storm",       48000); seed(f, "Terminals",    46500);
            seed(f, "Goldor",       9000); seed(f, "Necron",       33000);
        }
        seed("M7", "Dragons", 57000);

        for (String f : new String[]{"F1", "M1"}) seed(f, "Lag", 2511);
        for (String f : new String[]{"F2", "M2"}) seed(f, "Lag", 3044);
        for (String f : new String[]{"F3", "M3"}) seed(f, "Lag", 3267);
        for (String f : new String[]{"F4", "M4"}) seed(f, "Lag", 3867);
        for (String f : new String[]{"F5", "M5"}) seed(f, "Lag", 2867);
        for (String f : new String[]{"F6", "M6"}) seed(f, "Lag", 3533);
        seed("F7", "Lag", 5522);
        seed("M7", "Lag", 6789);

        for (String f : new String[]{"F7", "M7"}) {
            seedSub(f, "Maxor", "crystals",  16000);
            seedSub(f, "Maxor", "maxorEnd",  10000);
            seedSub(f, "Storm", "preEnrage", 30000);
            seedSub(f, "Storm", "postEnrage",18000);
        }
        seedSub("M7", "Dragons", "dragon1", 9830);
        seedSub("M7", "Dragons", "dragon2", 3070);
        seedSub("M7", "Dragons", "dragon3", 8000);
        seedSub("M7", "Dragons", "dragon4", 6430);
        seedSub("M7", "Dragons", "p5end",   4430);
        for (String bow : ThornSplits.names("F4")) seedSub("F4", ThornSplits.TOP, bow, 12250);
        for (String bow : ThornSplits.names("M4")) seedSub("M4", ThornSplits.TOP, bow, 10170);
    }

    private static void seedSub(String floor, String topSplit, String sub, long ms) {
        DataStore.subSplitAverages
                .computeIfAbsent(floor, k -> new HashMap<>())
                .computeIfAbsent(topSplit, k -> new HashMap<>())
                .computeIfAbsent(sub, k -> new double[]{ms / 1000.0, 1});
    }

    private static void seedFloor(String num, long bc, long... pieces) {
        Split[] boss = BOSS_PIECES.get(num);
        for (String prefix : new String[]{"F", "M"}) {
            String f = prefix + num;
            seed(f, "Blood Open",  25000);
            seed(f, "Blood Clear", bc);
            seed(f, "Portal",       4000);
            for (int i = 0; i < pieces.length; i++) seed(f, boss[i].name(), pieces[i]);
        }
    }

    private static void seed(String floor, String split, long ms) {
        DataStore.splitAverages.computeIfAbsent(floor, k -> new HashMap<>())
                .computeIfAbsent(split, k -> new double[]{ms / 1000.0, 1});
    }

    private static String      currentFloor   = null;
    private static String      pendingFloor   = null;
    private static List<Split> activeSplits   = null;
    private static int         splitIdx       = -1;
    private static long        splitStartMs   = 0;
    private static long[]      completedTimes = null;
    private static long[]      completedTickMs = null;
    private static boolean[]   beatPb         = null;
    private static boolean[]   beatPbTick     = null;
    private static volatile boolean runActive = false;
    private static boolean     runFinished    = false;
    private static LastRun     lastRun        = null;

    public record LastRun(long real, long tick, String[] names, long[] reals, long[] ticks, long score300Real, long score300Tick) {}

    private static int         splitStartTick = 0;
    private static long        runStartMs     = 0;
    private static int         runStartTick   = 0;
    private static long        score300Real   = 0;
    private static long        score300Tick   = 0;

    private record SubRun(String top, String[] names, long[] times) {}

    private static String   currentSubTop     = null;
    private static String[] currentSubs       = null;
    private static int      subIdx            = -1;
    private static long     subStartMs        = 0;
    private static long[]   completedSubTimes = null;
    private static final List<SubRun> pendingSubs = new ArrayList<>();
    private static int         maxorCrystalCount = 0;
    private static int         dragonKillCount   = 0;

    private static final long   TOTAL_ANNOUNCE_DELAY_MS = 1000;
    private static long         pendingTotalAt   = 0;
    private static final List<String> pendingEndLines = new ArrayList<>();

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "dungeon_splits"), ErrorReport.hud("E760", "Dungeon Splits HUD", (g, delta) -> {
            if (!DataStore.settings.dungeonSplits) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            render(g, mc, DataStore.dungeonSplitsHud.x, DataStore.dungeonSplitsHud.y, DataStore.dungeonSplitsHud.scale, false);
        }));

        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E730", "Dungeon Splits", client -> {
            if (pendingTotalAt == 0 || System.currentTimeMillis() < pendingTotalAt) return;
            pendingTotalAt = 0;
            for (String line : pendingEndLines) ChatUtil.msg(line);
            pendingEndLines.clear();
        }));
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.dungeonSplits && !DataStore.settings.tracker) return;
        String msg = raw.trim();

        if (msg.contains("The Catacombs, Floor") || msg.contains("The Catacombs, Entrance")) {
            pendingFloor = DungeonState.parseFloorKey(msg);
            if (pendingFloor == null && msg.indexOf(": ") < 0 && !DungeonState.onAlpha())
                ErrorReport.alert("E1301", "Dungeon Splits", "floor not read from line=" + msg);
            LOG.info("[DungeonSplits] Floor entrance → pendingFloor={}", pendingFloor);
            return;
        }

        if (msg.contains(DungeonState.MORT_KEY)) {
            if (runActive) LOG.info("[DungeonSplits] Ignored a second Mort line mid-run");
            else startRun();
            return;
        }

        if (!runActive) return;

        Matcher rem = msg.contains("Defeated ") ? DungeonState.RUN_END.matcher(msg) : null;
        if (rem != null && rem.find()) {
            LOG.info("[DungeonSplits] Run end: {}", msg);
            closeSubSplits();
            endSplit();
            long[] bows = ThornSplits.onRunEnd(PacketClock.ms(), PacketClock.ticks());
            if (bows != null) pendingSubs.add(new SubRun(ThornSplits.TOP, ThornSplits.names(currentFloor).toArray(String[]::new), bows));
            long hypixelSecs = DataStore.timeToSeconds(rem.group(1).trim());
            if (hypixelSecs <= 0 && msg.indexOf(": ") < 0 && !DungeonState.onAlpha())
                ErrorReport.alert("E1302", "Dungeon Splits", "run end time not read time=" + rem.group(1) + " line=" + msg);
            endRun(hypixelSecs);
            return;
        }

        if (msg.startsWith("[BOSS]"))
            LOG.info("[DungeonSplits] Boss line during {}: {}", splitIdx < activeSplits.size() ? activeSplits.get(splitIdx).name() : "end", msg);

        if (splitIdx < activeSplits.size()) {
            Split cur = activeSplits.get(splitIdx);

            handleSubSplitChat(cur.name(), msg);
            ThornSplits.onChat(msg);

            if (!witherKingMissLogged && "Necron".equals(cur.name()) && msg.startsWith("[BOSS]")
                    && msg.contains(WITHER_KING_LINE) && !msg.contains(NECRON_DONE_KEY)) {
                witherKingMissLogged = true;
                ErrorReport.textMissed("E1025", "Dungeon Splits", "floor=" + currentFloor
                        + " Wither King spoke during Necron without \"You... again?\", Necron didn't end on: " + msg);
            }

            int hit = splitIdx;
            while (hit < activeSplits.size() && !activeSplits.get(hit).matches(msg)) hit++;
            if (hit < activeSplits.size()) {
                boolean caughtUp = hit > splitIdx;
                if (caughtUp) {
                    StringBuilder missed = new StringBuilder();
                    for (int i = splitIdx; i < hit; i++) missed.append(i > splitIdx ? ", " : "").append(activeSplits.get(i).name());
                    ErrorReport.textMissed("E1001", "Dungeon Splits", "floor=" + currentFloor + " missed=" + missed
                            + " caught up at=" + activeSplits.get(hit).name() + " on: " + msg + "\n(the boss lines above in this log show the new text)");
                    closeSubSplits();
                    splitIdx = hit;
                }
                completeSplit(!caughtUp, PacketClock.ms(), PacketClock.ticks());
            }
        }
    }

    private static void completeSplit(boolean announce, long atMs, int atTick) {
        Split cur = activeSplits.get(splitIdx);
        long took = atMs - splitStartMs;
        LOG.info("[DungeonSplits] Split: {} in {}ms", cur.name(), took);
        if ("M7".equals(currentFloor) && "Necron".equals(cur.name()) && (took < NECRON_MIN_MS || took > NECRON_MAX_MS))
            ErrorReport.textMissed("E1026", "Dungeon Splits", "M7 Necron took " + took + "ms, expected "
                    + NECRON_MIN_MS / 1000 + " to " + NECRON_MAX_MS / 1000 + " s (the boss lines above show which Wither King line ended it)");
        closeSubSplits();
        endSplit(atMs, atTick);
        if (announce) {
            announceSplit(cur.name(), splitIdx);
            holdPb(cur.name(), completedTimes[splitIdx], Math.max(0, completedTickMs[splitIdx]), beatPb[splitIdx]);
            if (splitIdx == 2) holdBossEntryPb();
        }
        splitIdx++;
        splitStartMs   = atMs;
        splitStartTick = atTick;
        beginSubSplits(splitIdx < activeSplits.size() ? activeSplits.get(splitIdx).name() : null);
        if (currentSubs != null) subStartMs = atMs;
        if (splitIdx < activeSplits.size() && ThornSplits.TOP.equals(activeSplits.get(splitIdx).name()))
            ThornSplits.begin(currentFloor, atMs, atTick);
    }

    private static void holdPb(String name, long real, long tick, boolean shownAsPb) {
        if (DungeonState.noSave() || !DataStore.settings.dungeonSplits) return;
        if (DataStore.updateSplitPB(currentFloor, name, real, tick)) DataStore.saveSplitPBs();
        else if (shownAsPb)
            ErrorReport.alert("E1318", "Dungeon Splits", "personal best shown but not saved floor=" + currentFloor
                    + " split=" + name + " real=" + real + "ms tick=" + tick + "ms");
    }

    public static void onScore(int score) {
        if (!runActive || score < 300 || score300Real > 0) return;
        score300Real = PacketClock.ms() - runStartMs;
        score300Tick = (long) Math.max(0, PacketClock.ticks() - runStartTick) * TICK_MS;
        LOG.info("[DungeonSplits] Split: {} in {}ms", SCORE_300, score300Real);
        if (score300Real < DataStore.splitMinMs(SCORE_300) && !DungeonState.onAlpha())
            ErrorReport.alert("E1320", "Dungeon Splits", "300 Score reached " + score300Real + "ms after the run started floor="
                    + currentFloor + ", under the minimum, personal best not saved");
        holdPb(SCORE_300, score300Real, score300Tick, false);
    }

    private static void holdBossEntryPb() {
        long real = 0, tick = 0;
        for (int i = 0; i < 3; i++) {
            if (completedTimes[i] <= 0) return;
            real += completedTimes[i];
            tick += Math.max(0, completedTickMs[i]);
        }
        holdPb("Boss Entry", real, tick, false);
    }

    private static void announceSplit(String name, int idx) {
        if (!DataStore.settings.dungeonSplits || completedTimes == null || idx < 0 || idx >= completedTimes.length) return;
        announce(currentFloor, name, completedTimes[idx], completedTickMs != null ? completedTickMs[idx] : 0,
                DataStore.settings.splitsAnnounceChat, DataStore.settings.splitsAnnouncePb);
    }

    static void announce(String floor, String name, long realMs, long tickMs, boolean announce, boolean pbOnly) {
        if (!announce && !pbOnly) return;
        long[] pb     = floor != null ? DataStore.getSplitPB(floor, name) : null;
        long   pbMs   = pb != null ? pb[0] : 0;
        long   pbTick = pb != null ? pb[1] : 0;
        long minMs = DataStore.splitMinMs(name);
        boolean isPb = realMs >= minMs && realMs > 0 && pbMs > 0 && realMs < pbMs;

        if (!announce && !(pbOnly && isPb)) return;

        long tickCand = (realMs > 0 && tickMs > realMs + 1000) ? 0 : tickMs;
        boolean isPbTick = tickCand >= minMs && tickCand > 0 && pbTick > 0 && tickCand < pbTick;

        StringBuilder sb = new StringBuilder(chatColorFor(name) + name + (isPb ? " §d" : " §a") + TrackerSplits.fmtTime(realMs));
        if (DataStore.settings.splitsShowSecond) {
            boolean secPb = isPbTick && DataStore.settings.splitsTickType == 0;
            sb.append(secPb ? " §d" : " §7").append(TrackerSplits.secondStr(realMs, tickMs));
        }
        if (pbOnly && isPb) sb.append(" §d§lPB!");

        long bestReal = (pbMs   <= 0 || (realMs   > 0 && realMs   < pbMs))   ? realMs   : pbMs;
        long bestTick = (pbTick <= 0 || (tickCand > 0 && tickCand < pbTick)) ? tickCand : pbTick;

        StringBuilder h = new StringBuilder();
        if (bestReal > 0) {
            h.append("§bPersonal Best §a").append(TrackerSplits.fmtTime(bestReal));
            if (bestTick > 0) h.append(" §7").append(TrackerSplits.fmtTime(bestTick));
        } else {
            h.append("§7No PB yet");
        }
        if (isPb) {
            h.append("\n§7Previous §c").append(TrackerSplits.fmtTime(pbMs));
            if (pbTick > 0) h.append(" §8").append(TrackerSplits.fmtTime(pbTick));
            h.append(" §8(").append(TrackerSplits.fmtDiff(realMs - pbMs)).append(")");
        }
        ChatUtil.msgHover(sb.toString(), h.toString());
    }

    private static String currentSubName() {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return null;
        return currentSubs[subIdx];
    }

    private static void beginSubSplits(String topSplitName) {
        currentSubTop     = null;
        currentSubs       = null;
        completedSubTimes = null;
        subIdx            = -1;
        subStartMs        = 0;
        maxorCrystalCount = 0;
        dragonKillCount   = 0;
        if (topSplitName == null) return;
        if (currentFloor == null || (!currentFloor.equals("F7") && !currentFloor.equals("M7"))) return;
        if (topSplitName.equals("Dragons") && !currentFloor.equals("M7")) return;

        String[] subs = subsFor(topSplitName);
        if (subs == null) return;
        currentSubTop     = topSplitName;
        currentSubs       = subs;
        completedSubTimes = new long[subs.length];
        Arrays.fill(completedSubTimes, -1);
        subIdx            = 0;
        subStartMs        = PacketClock.ms();
    }

    private static void handleSubSplitChat(String topSplitName, String msg) {
        if (currentSubName() == null) return;

        switch (topSplitName) {
            case "Maxor" -> {
                if (msg.contains("The Energy Laser is charging up!") && ++maxorCrystalCount >= 2)
                    endSub(0, PacketClock.ms());
            }
            case "Storm" -> {
                if (msg.contains("⚠ Storm is enraged! ⚠")) endSub(0, PacketClock.ms());
            }
            case "Dragons" -> {
                for (String key : DRAGON_KILL_KEYS) {
                    if (msg.contains(key)) {
                        if (++dragonKillCount <= 4) endSub(dragonKillCount - 1, PacketClock.ms());
                        return;
                    }
                }
            }
        }
    }

    private static void endSub(int endIdx, long now) {
        if (currentSubName() == null || endIdx < subIdx) return;
        if (endIdx == subIdx) {
            completedSubTimes[subIdx] = now - subStartMs;
            LOG.info("[DungeonSplits] Sub-split: {}/{} in {}ms", currentSubTop, currentSubs[subIdx], completedSubTimes[subIdx]);
        } else {
            LOG.info("[DungeonSplits] Sub-split skipped: {}/{}..{} (missed boundary)", currentSubTop, currentSubs[subIdx], currentSubs[endIdx]);
            ErrorReport.textMissed("E1033", "Dungeon Splits", "floor=" + currentFloor + " sub-splits " + currentSubTop + "/" + currentSubs[subIdx]
                    + ".." + currentSubs[endIdx] + " skipped (missed boundary), this split's pieces aren't saved for the run");
        }
        subIdx     = endIdx + 1;
        subStartMs = now;
    }

    private static void closeSubSplits() {
        if (currentSubs == null) return;
        endSub(currentSubs.length - 1, PacketClock.ms());
        boolean clean = true;
        for (long t : completedSubTimes) if (t <= 0) { clean = false; break; }
        if (clean) pendingSubs.add(new SubRun(currentSubTop, currentSubs, completedSubTimes));
        currentSubs = null;
    }

    private static void startRun() {
        witherKingMissLogged = false;
        if (pendingFloor != null) {
            currentFloor = pendingFloor;
            pendingFloor = null;
        } else {
            String sidebar = DungeonState.sidebarFloorKey();
            currentFloor = sidebar != null ? sidebar : "F1";
            if (sidebar == null && !DungeonState.onAlpha())
                ErrorReport.alert("E1304", "Dungeon Splits", "floor unknown at run start entryLine=none sidebar=none fallback=F1");
        }
        activeSplits    = buildSplits(currentFloor);
        completedTimes  = new long[activeSplits.size()];
        completedTickMs = new long[activeSplits.size()];
        Arrays.fill(completedTimes, -1);
        Arrays.fill(completedTickMs, -1);
        beatPb          = new boolean[activeSplits.size()];
        beatPbTick      = new boolean[activeSplits.size()];
        splitIdx       = 0;
        splitStartMs   = PacketClock.ms();
        splitStartTick = PacketClock.ticks();
        runStartMs     = splitStartMs;
        runStartTick   = splitStartTick;
        score300Real   = 0;
        score300Tick   = 0;
        runActive      = true;
        runFinished    = false;
        pendingTotalAt = 0;
        pendingEndLines.clear();
        lastRun        = null;
        pendingSubs.clear();
        ThornSplits.reset();
        beginSubSplits(activeSplits.get(0).name());
        LOG.info("[DungeonSplits] Run started: floor={} splits={}", currentFloor, activeSplits.size());
    }

    private static void endSplit() {
        endSplit(PacketClock.ms(), PacketClock.ticks());
    }

    private static void endSplit(long atMs, int atTick) {
        if (splitIdx >= 0 && splitIdx < completedTimes.length) {
            completedTimes[splitIdx]  = atMs - splitStartMs;
            completedTickMs[splitIdx] = (long) Math.max(0, atTick - splitStartTick) * TICK_MS;
            long   real = completedTimes[splitIdx];
            long   tick = completedTickMs[splitIdx];
            long[] pb   = DataStore.getSplitPB(currentFloor, activeSplits.get(splitIdx).name());
            long   min  = DataStore.splitMinMs(activeSplits.get(splitIdx).name());
            beatPb[splitIdx]     = real >= min && real > 0 && pb != null && pb[0] > 0 && real < pb[0];
            beatPbTick[splitIdx] = tick >= min && tick > 0 && tick <= real + 1000 && pb != null && pb[1] > 0 && tick < pb[1];
            if (atMs < splitStartMs || atTick < splitStartTick)
                ErrorReport.alert("E1303", "Dungeon Splits", "split=" + activeSplits.get(splitIdx).name() + " clock went backwards startMs=" + splitStartMs
                        + " endMs=" + atMs + " startTick=" + splitStartTick + " endTick=" + atTick);
        }
    }

    private static void queueTotalAnnounce(long totalReal, long totalTick) {
        var s = DataStore.settings;
        if (totalReal <= 0 || (!s.splitsAnnounceTotal && !s.splitsAnnounceAllEnd)) return;
        pendingEndLines.clear();
        if (s.splitsAnnounceAllEnd) ErrorReport.run("E743", "Dungeon Splits End List", () -> {
            long beReal = 0, beTick = 0;
            for (int i = 0; i < activeSplits.size(); i++) {
                long real = completedTimes[i];
                long tick = Math.max(0, completedTickMs[i]);
                pendingEndLines.add(endLine(activeSplits.get(i).name(), real, tick, beatPb[i], beatPbTick[i]));
                if (i > 2) continue;
                beReal = real <= 0 || beReal < 0 ? -1 : beReal + real;
                beTick += tick;
                if (i == 2) pendingEndLines.add(endLine("Boss Entry", beReal, beTick,
                        beatsPb(currentFloor, "Boss Entry", beReal), beatsPbTick(currentFloor, "Boss Entry", beReal, beTick)));
            }
        });
        if (s.splitsAnnounceTotal) {
            pendingEndLines.add("§bRun Time §a" + TrackerSplits.fmtTime(totalReal) + " §7" + TrackerSplits.fmtTime(totalTick));
            pendingEndLines.add("§bLag §c" + TrackerSplits.fmtTime(Math.max(0, totalReal - totalTick)));
        }
        pendingTotalAt = System.currentTimeMillis() + TOTAL_ANNOUNCE_DELAY_MS;
    }

    private static String endLine(String name, long real, long tick, boolean isPb, boolean isPbTick) {
        var s = DataStore.settings;
        StringBuilder sb = new StringBuilder(chatColorFor(name) + name);
        if (real <= 0) return sb.append(" §7-").toString();
        sb.append(isPb ? " §d" : " §a").append(TrackerSplits.fmtTime(real));
        if (s.splitsShowSecond) sb.append(s.splitsTickType == 0 && isPbTick ? " §d" : " §7").append(TrackerSplits.secondStr(real, tick));
        return sb.toString();
    }

    private static final long RUN_SHORTFALL_MS = 60_000L;
    private static final long RUN_OVERRUN_MS   = 5_000L;

    private static boolean runIsSane(long totalReal, long hypixelSecs) {
        for (int i = 0; i < completedTimes.length; i++) {
            if (completedTimes[i] <= 0) {
                if (hypixelSecs > 0) ErrorReport.textMissed("E1002", "Dungeon Splits", "floor=" + currentFloor + " run ended but split '"
                        + activeSplits.get(i).name() + "' never completed, run not saved");
                return false;
            }
        }
        if (hypixelSecs <= 0) return true;

        long hypixelMs = hypixelSecs * 1000L;
        long floorMs   = Math.max(hypixelMs / 2, hypixelMs - RUN_SHORTFALL_MS);
        if (totalReal > hypixelMs + RUN_OVERRUN_MS || totalReal < floorMs) {
            LOG.warn("[DungeonSplits] Discarding run: splits total {}ms vs Hypixel's {}ms",
                    totalReal, hypixelMs);
            if (!DungeonState.onAlpha()) ErrorReport.alert("E1312", "Dungeon Splits Run Check", "run not saved floor=" + currentFloor
                    + " splits total=" + totalReal + "ms Hypixel=" + hypixelMs + "ms");
            return false;
        }
        return true;
    }

    public static LastRun takeLastRun() {
        LastRun r = lastRun;
        lastRun = null;
        return r;
    }

    private static void endRun(long hypixelSecs) {
        if (currentFloor != null && activeSplits != null) {
            long totalReal = 0, totalTick = 0;
            for (int i = 0; i < activeSplits.size(); i++) {
                totalReal += completedTimes[i]  > 0 ? completedTimes[i]  : 0;
                totalTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            }
            long lagMs = Math.max(0, totalReal - totalTick);
            if (hypixelSecs > 0 && DataStore.settings.dungeonSplits) queueTotalAnnounce(totalReal, totalTick);

            boolean noSave = DungeonState.noSave();
            if (noSave) {
                StringBuilder beat = new StringBuilder();
                var pbs = DataStore.splitPBs.get(currentFloor);
                for (int i = 0; i < activeSplits.size(); i++) {
                    long[] pb = pbs == null ? null : pbs.get(activeSplits.get(i).name());
                    if (completedTimes[i] > 0 && (pb == null || pb[0] <= 0 || completedTimes[i] < pb[0]))
                        beat.append(beat.length() > 0 ? ", " : "").append(activeSplits.get(i).name()).append(' ').append(completedTimes[i]).append("ms");
                }
                ErrorReport.alpha("E1008", "Dungeon Splits", "run not saved (splits, averages, lag, tracker, floor XP): floor="
                        + currentFloor + " total=" + totalReal + "ms tick=" + totalTick + "ms hypixel=" + hypixelSecs + "s");
                if (beat.length() > 0) ErrorReport.alpha("E1009", "Dungeon Splits", "personal bests shown but not saved: " + beat);
            }
            boolean sane = !noSave && runIsSane(totalReal, hypixelSecs);
            if (sane && totalReal > 0) {
                String[] names = new String[activeSplits.size()];
                for (int i = 0; i < names.length; i++) names[i] = activeSplits.get(i).name();
                lastRun = new LastRun(totalReal, totalTick, names, completedTimes.clone(), completedTickMs.clone(), score300Real, score300Tick);
            }
            boolean keep = sane && DataStore.settings.dungeonSplits;
            if (keep) {
                for (int i = 0; i < activeSplits.size(); i++) {
                    String name = activeSplits.get(i).name();
                    long real = completedTimes[i]  > 0 ? completedTimes[i]  : 0;
                    long tick = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
                    if (real > 0) {
                        DataStore.addSplitAverage(currentFloor, name, real);
                        if (!"Terminals".equals(name))
                            DataStore.addSplitLagAverage(currentFloor, name, Math.max(0, real - tick), real);
                    }
                    if (real > 0 || tick > 0)
                        DataStore.updateSplitPB(currentFloor, name, real, tick);
                }
                for (SubRun r : pendingSubs)
                    for (int i = 0; i < r.names().length; i++)
                        DataStore.addSubSplitAverage(currentFloor, r.top(), r.names()[i], r.times()[i]);
                DataStore.addLagAverage(currentFloor, lagMs, totalReal);
                LOG.info("[DungeonSplits] Lag computed: {}ms floor={}", lagMs, currentFloor);
            }
            long beReal = 0, beTick = 0;
            boolean beComplete = keep && activeSplits.size() >= 3;
            for (int i = 0; i < 3 && i < activeSplits.size(); i++) {
                if (completedTimes[i] <= 0) { beComplete = false; break; }
                beReal += completedTimes[i];
                beTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            }
            if (beComplete && beReal > 0) {
                DataStore.addSplitAverage(currentFloor, "Boss Entry", beReal);
                DataStore.updateSplitPB(currentFloor, "Boss Entry", beReal, beTick);
            }
            if (keep) {
                DataStore.saveSplits();
                DataStore.saveSplitPBs();
                DataStore.saveSplitLag();
                if (!pendingSubs.isEmpty()) DataStore.saveSubSplits();
            }
            pendingSubs.clear();
            if (!noSave) {
                DataStore.lastRunFloor = currentFloor;
                DataStore.saveData();
            }
        }
        LOG.info("[DungeonSplits] Run ended: floor={}", currentFloor);
        runActive   = false;
        runFinished = true;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        render(g, mc, DataStore.dungeonSplitsHud.x, DataStore.dungeonSplitsHud.y, DataStore.dungeonSplitsHud.scale, true);
    }

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() {
        int rows = DataStore.settings.splitsShowTermSections ? 13 : 9;
        if (DataStore.settings.splitsShowTotal) rows++;
        if (DataStore.settings.splitsShowEst)   rows++;
        return rows * LINE_H;
    }

    private static int rowState(boolean completed, boolean ongoing) {
        return completed ? 0 : ongoing ? 1 : 2;
    }

    private static void render(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale, boolean edit) {
        boolean showRun = (runActive || runFinished) && activeSplits != null;
        if (!edit && !showRun) return;

        float sc = GuiUtil.clampScale(scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(sc, sc);

        int[] row = {0};
        if (edit) {
            renderSample(g, mc, row);
        } else {
            renderLive(g, mc, row);
        }

        pose.popMatrix();
    }

    private static void renderLive(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        long totalReal = 0, totalTick = 0;

        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            boolean completed = completedTimes[i] >= 0;
            boolean ongoing   = runActive && i == splitIdx && !completed;

            long realMs, tickMs;
            if (completed) {
                realMs = completedTimes[i];
                tickMs = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            } else if (ongoing) {
                realMs = PacketClock.ms() - splitStartMs;
                tickMs = (long) Math.max(0, PacketClock.ticks() - splitStartTick) * TICK_MS;
            } else {
                realMs = 0; tickMs = 0;
            }
            totalReal += realMs;
            totalTick += tickMs;

            int state = rowState(completed, ongoing);
            if (!(s.splitsOnlyActive && state == 2)) {
                boolean pb     = completed && beatsPb(currentFloor, name, realMs);
                boolean pbTick = completed && beatsPbTick(currentFloor, name, realMs, tickMs);
                drawRow(g, mc, row, name, realMs, tickMs, state, pb, pbTick);
            }

            if (i == 2) renderBossEntryLive(g, mc, row);

            if ("Terminals".equals(name)) renderTerminalSubsLive(g, mc, row);

            if (ThornSplits.TOP.equals(name)) renderThornBowsLive(g, mc, row);
        }

        if (s.splitsShowTotal)
            drawRow(g, mc, row, "Run Time", totalReal, totalTick, 0);
        if (s.splitsShowEst && runActive) {
            ensureEstimates(mc);
            drawRow(g, mc, row, "Pace", Math.max(0, estCachedReal), estCachedTick, 0);
        }
    }

    private static void renderBossEntryLive(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        long beReal = 0, beTick = 0;
        for (int i = 0; i < 3 && i < activeSplits.size(); i++) {
            if (completedTimes[i] >= 0) {
                beReal += completedTimes[i];
                beTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            } else if (runActive && i == splitIdx) {
                beReal += PacketClock.ms() - splitStartMs;
                beTick += (long) Math.max(0, PacketClock.ticks() - splitStartTick) * TICK_MS;
            }
        }
        boolean done = completedTimes.length > 2 && completedTimes[2] >= 0;
        boolean pb     = done && beatsPb(currentFloor, "Boss Entry", beReal);
        boolean pbTick = done && beatsPbTick(currentFloor, "Boss Entry", beReal, beTick);
        drawRow(g, mc, row, "Boss Entry", beReal, beTick, done ? 0 : 1, pb, pbTick);
    }

    private static void renderTerminalSubsLive(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        if (!s.splitsShowTermSections) return;
        int cur = TerminalSplits.getCurrentSection();
        for (int i = 0; i < 4; i++) {
            boolean started = TerminalSplits.isSectionStarted(i);
            boolean done    = TerminalSplits.isSectionDone(i);
            boolean ongoing = runActive && started && !done && cur == i;

            if (s.splitsTerminalMode == 0 && !started) continue;
            if (s.splitsOnlyActive && !started) continue;

            boolean timed = started && (done || runActive);
            long realMs = timed ? Math.max(0, TerminalSplits.getSectionElapsedMs(i)) : 0;
            long tickMs = timed ? Math.max(0, TerminalSplits.getSectionTickMs(i))    : 0;
            int state = rowState(done, ongoing);
            drawRow(g, mc, row, TERM_SECS[i], realMs, tickMs, state);
        }
    }

    private static void renderThornBowsLive(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        if (!s.splitsShowThornBows) return;
        int cur = ThornSplits.currentBow();
        int bows = ThornSplits.bowsFor(currentFloor);
        for (int i = 0; i < bows; i++) {
            boolean started = ThornSplits.isBowStarted(i);
            boolean done    = ThornSplits.isBowDone(i);
            boolean ongoing = runActive && started && !done && cur == i;

            if (s.splitsThornBowMode == 0 && !started) continue;
            if (s.splitsOnlyActive && !started) continue;

            boolean timed = started && (done || runActive);
            long realMs = timed ? Math.max(0, ThornSplits.getBowElapsedMs(i)) : 0;
            long tickMs = timed ? Math.max(0, ThornSplits.getBowTickMs(i))    : 0;
            int state = rowState(done, ongoing);
            drawRow(g, mc, row, ThornSplits.name(i), realMs, tickMs, state);
        }
    }

    private static void renderSample(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        drawRow(g, mc, row, "Blood Open", 24810,  24000, 0);
        drawRow(g, mc, row, "Blood Clear", 57300,  56100, 0);
        drawRow(g, mc, row, "Portal", 3940,   3900, 0);
        drawRow(g, mc, row, "Boss Entry", 86050,  84000, 0);
        drawRow(g, mc, row, "Maxor", 26100,  25400, 0);
        drawRow(g, mc, row, "Storm", 48550,  47100, 0);
        drawRow(g, mc, row, "Terminals", 32500,  31300, 1);
        if (s.splitsShowTermSections) {
            drawRow(g, mc, row, "S1", 12500, 11900, 0);
            drawRow(g, mc, row, "S2",  9800,  9400, 0, true, false);
            drawRow(g, mc, row, "S3", 10200, 10000, 1);
            drawRow(g, mc, row, "S4",     0,     0, 2);
        }
        drawRow(g, mc, row, "Goldor", 0,     0, 2);
        drawRow(g, mc, row, "Necron", 0,     0, 2);
        if (s.splitsShowTotal) drawRow(g, mc, row, "Run Time", 215400, 209200, 0);
        if (s.splitsShowEst)   drawRow(g, mc, row, "Pace", 323600, 312100, 0);
    }

    private static void drawRow(GuiGraphicsExtractor g, Minecraft mc, int[] row, String name,
                                long realMs, long tickMs, int state) {
        drawRow(g, mc, row, name, realMs, tickMs, state, false, false);
    }

    private static final int ROW_CACHE = 32;
    private static final long[]   rcReal    = new long[ROW_CACHE];
    private static final long[]   rcTick    = new long[ROW_CACHE];
    private static final int[]    rcFlags   = new int[ROW_CACHE];
    private static final String[] rcRealStr = new String[ROW_CACHE];
    private static final String[] rcSecStr  = new String[ROW_CACHE];
    private static final int[]    rcRealW   = new int[ROW_CACHE];
    private static final int[]    rcSecW    = new int[ROW_CACHE];

    private static void drawRow(GuiGraphicsExtractor g, Minecraft mc, int[] row, String name,
                                long realMs, long tickMs, int state, boolean pb, boolean pbTick) {
        var s = DataStore.settings;
        int idx = row[0];
        int y = idx * LINE_H;
        row[0]++;

        boolean inactive = state == 2;
        g.text(mc.font, name, 0, y, splitNameColor("Pace".equals(name) ? "Estimated Run Time" : name), true);

        boolean showSecond = s.splitsShowSecond;
        int flags = (inactive ? 1 : 0) | (showSecond ? 2 : 0) | (s.splitsTickType << 2);

        String realStr;
        String secStr = null;
        int realW;
        int secW = 0;

        if (idx < ROW_CACHE) {
            long realKey = (realMs + 5) / 10;
            long secKey  = s.splitsTickType == 1 ? realMs - tickMs : (tickMs + 5) / 10;
            if (rcRealStr[idx] == null || rcReal[idx] != realKey || rcTick[idx] != secKey || rcFlags[idx] != flags) {
                rcReal[idx]  = realKey;
                rcTick[idx]  = secKey;
                rcFlags[idx] = flags;
                rcRealStr[idx] = inactive ? "0.00" : TrackerSplits.fmtTime(realMs);
                rcRealW[idx]   = mc.font.width(rcRealStr[idx]);
                if (showSecond) {
                    rcSecStr[idx] = inactive ? "0.00" : TrackerSplits.secondStr(realMs, tickMs);
                    rcSecW[idx]   = mc.font.width(rcSecStr[idx]);
                }
            }
            realStr = rcRealStr[idx];
            realW   = rcRealW[idx];
            if (showSecond) {
                secStr = rcSecStr[idx];
                secW   = rcSecW[idx];
            }
        } else {
            realStr = inactive ? "0.00" : TrackerSplits.fmtTime(realMs);
            realW   = mc.font.width(realStr);
            if (showSecond) {
                secStr = inactive ? "0.00" : TrackerSplits.secondStr(realMs, tickMs);
                secW   = mc.font.width(secStr);
            }
        }

        int realColor  = pb ? s.splitsPbColor
                : state == 0 ? s.splitsRealCompleted
                : state == 1 ? s.splitsRealOngoing
                : s.splitsRealInactive;

        if (showSecond) {
            int secColor  = (pbTick && s.splitsTickType == 0) ? s.splitsPbColor
                    : state == 0 ? s.splitsTickCompleted
                    : state == 1 ? s.splitsTickOngoing
                    : s.splitsTickInactive;
            int secX = HUD_W - secW;
            g.text(mc.font, secStr, secX, y, secColor, true);
            int realRight = secX - 6;
            g.text(mc.font, realStr, realRight - realW, y, realColor, true);
        } else {
            g.text(mc.font, realStr, HUD_W - realW, y, realColor, true);
        }
    }

    public static String chatColorFor(String name) {
        return switch (name) {
            case "Blood Open", "Dragons"    -> "§4";
            case "Blood Clear", "Necron"    -> "§c";
            case "Boss Entry"               -> "§9";
            case "Portal"                   -> "§d";
            case "Terracottas", "Terminals" -> "§e";
            case "First Kill", "Undeads", "Guardians", "Dialogue" -> "§e";
            case "Giants", "Goldor", "Phase 1" -> "§6";
            case "Maxor"                    -> "§5";
            case "S1", "S2", "S3", "S4"     -> "§2";
            case "First Bow", "Second Bow", "Third Bow", "Fourth Bow", "Fifth Bow", "Sixth Bow" -> "§2";
            default                         -> "§3";
        };
    }

    public static int splitNameColor(String name) {
        Integer custom = DataStore.settings.splitsNameColors.get(name);
        if (custom != null) return custom;
        return defaultNameColor(name);
    }

    private static final Map<String, Integer> DEFAULT_NAME_COLORS = new HashMap<>();

    public static int defaultNameColor(String name) {
        return DEFAULT_NAME_COLORS.computeIfAbsent(name, DungeonSplits::legacyNameColor);
    }

    private static int legacyNameColor(String name) {
        if (name.endsWith("Time")) return 0xFF55FFFF;
        TextColor rgb = TextColor.fromLegacyFormat(ChatFormatting.getByCode(chatColorFor(name).charAt(1)));
        return 0xFF000000 | (rgb == null ? 0 : rgb.getValue());
    }

    private static boolean beatsPbTick(String floor, String name, long realMs, long tickMs) {
        if (tickMs <= 0 || tickMs < DataStore.splitMinMs(name)) return false;
        if (realMs > 0 && tickMs > realMs + 1000) return false;
        long[] pb = DataStore.getSplitPB(floor, name);
        return pb != null && pb[1] > 0 && tickMs <= pb[1];
    }

    private static boolean beatsPb(String floor, String name, long realMs) {
        if (realMs <= 0 || realMs < DataStore.splitMinMs(name)) return false;
        long[] pb = DataStore.getSplitPB(floor, name);
        return pb != null && pb[0] > 0 && realMs <= pb[0];
    }

    private static int  estTick = Integer.MIN_VALUE;
    private static long estCachedReal = 0;
    private static long estCachedTick = 0;

    private static void ensureEstimates(Minecraft mc) {
        int tick = mc.gui == null ? 0 : mc.gui.hud.getGuiTicks();
        if (tick == estTick) return;
        estTick = tick;
        estCachedReal = estimateTotal();
        estCachedTick = estimateTickTotal(estCachedReal);
    }

    private static long estimateTotal() {
        if (activeSplits == null || currentFloor == null) return -1;
        long total = 0;
        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            long t;
            if (completedTimes[i] >= 0) {
                t = completedTimes[i];
            } else if (i == splitIdx) {
                t = estimateActiveSplit(name);
            } else {
                t = estimateFutureSplit(name);
            }
            if (t > 0) total += t;
        }
        return total;
    }

    private static long estimateTickTotal(long estReal) {
        if (activeSplits == null || currentFloor == null) return Math.max(0, estReal);

        long total = 0;
        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            if (completedTimes[i] >= 0) {
                total += Math.max(0, completedTickMs[i]);
                continue;
            }
            long real = (i == splitIdx) ? estimateActiveSplit(name) : estimateFutureSplit(name);
            if (real > 0) total += Math.max(0, real - estimateSplitLag(name, real));
        }
        return total;
    }

    private static long estimateSplitLag(String name, long realEstimate) {
        long avg;
        if ("Terminals".equals(name)) {
            avg = 0;
            for (String sec : TERM_SECS) avg += Math.max(0, DataStore.getTerminalAverageLagMs(currentFloor, sec));
        } else {
            avg = DataStore.getSplitLagAverageMs(currentFloor, name);
            if (avg < 0) avg = fallbackSplitLag(name);
        }
        return (avg > 0 && avg <= realEstimate * DataStore.MAX_LAG_FRACTION) ? avg : 0;
    }

    private static long fallbackSplitLag(String name) {
        long floorLagAvg = DataStore.getSplitAverage(currentFloor, "Lag");
        long splitAvg     = DataStore.getSplitAverage(currentFloor, name);
        if (floorLagAvg <= 0 || splitAvg <= 0) return 0;

        long floorRealAvg = 0;
        for (Split sp : activeSplits) {
            long a = DataStore.getSplitAverage(currentFloor, sp.name());
            if (a > 0) floorRealAvg += a;
        }
        if (floorRealAvg <= 0) return 0;
        return Math.round(floorLagAvg * (splitAvg / (double) floorRealAvg));
    }

    private static long estimateActiveSplit(String name) {
        long elapsed = Math.max(0, PacketClock.ms() - splitStartMs);
        long topAvg  = DataStore.getSplitAverage(currentFloor, name);

        if ("Terminals".equals(name)) {
            long[] avgs = new long[TERM_SECS.length];
            int cur = TERM_SECS.length;
            for (int i = 0; i < avgs.length; i++) {
                avgs[i] = DataStore.getTerminalAverageRealMs(currentFloor, TERM_SECS[i]);
                if (cur == TERM_SECS.length && !TerminalSplits.isSectionDone(i)) cur = i;
            }
            long curElapsed = cur < avgs.length ? Math.max(0, TerminalSplits.getSectionElapsedMs(cur)) : 0;
            return estimateFromParts(avgs, cur, curElapsed, elapsed, topAvg);
        }

        if (ThornSplits.TOP.equals(name) && ThornSplits.isActive()) {
            List<String> bows = ThornSplits.names(currentFloor);
            long[] avgs = new long[bows.size()];
            for (int i = 0; i < avgs.length; i++) avgs[i] = DataStore.getSubSplitAverage(currentFloor, name, bows.get(i));
            int bow = ThornSplits.currentBow();
            return estimateFromParts(avgs, bow, Math.max(0, ThornSplits.getBowElapsedMs(bow)), elapsed, topAvg);
        }

        String cur = currentSubName();
        if (cur == null) return Math.max(topAvg, elapsed);
        long[] avgs = new long[currentSubs.length];
        for (int i = 0; i < avgs.length; i++) avgs[i] = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[i]);
        return estimateFromParts(avgs, subIdx, Math.max(0, PacketClock.ms() - subStartMs), elapsed, topAvg);
    }

    private static long estimateFromParts(long[] avgs, int cur, long curElapsed, long elapsed, long topAvg) {
        long total = 0;
        for (long a : avgs) {
            if (a <= 0) return Math.max(topAvg, elapsed);
            total += a;
        }
        double k = topAvg > 0 ? topAvg / (double) total : 1;
        long rest = 0;
        for (int i = cur; i < avgs.length; i++) rest += Math.round(avgs[i] * k);
        if (cur < avgs.length) rest -= Math.min(curElapsed, Math.round(avgs[cur] * k));
        return elapsed + rest;
    }

    private static long estimateFutureSplit(String name) {
        return DataStore.getSplitAverage(currentFloor, name);
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        if (runActive) endRun(0);
        runActive    = false;
        runFinished  = false;
        currentFloor = null;
        activeSplits = null;
        splitIdx     = -1;
        splitStartTick = 0;
        currentSubTop     = null;
        currentSubs       = null;
        completedSubTimes = null;
        subIdx            = -1;
        pendingSubs.clear();
        ThornSplits.reset();
        maxorCrystalCount = 0;
        dragonKillCount   = 0;
    }
}
