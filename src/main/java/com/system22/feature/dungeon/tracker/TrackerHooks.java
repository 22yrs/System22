package com.system22.feature.dungeon.tracker;

import com.system22.util.WallClock;
import com.system22.data.DataStore;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import com.system22.feature.dungeon.map.DungeonScore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.CosmeticName;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TrackerHooks {

    private TrackerHooks() {}

    private static final int MIN_RUN_SECS = 30;

    private static final char SKULL = '☠';

    private static final long PRE4_WINDOW_MS = 17_000L;

    private static final Pattern DEVICE_DONE   = Pattern.compile("^(\\w{1,16}) completed a device!");
    private static final Pattern DEATH         = Pattern.compile("\\u2620\\s+(\\w{1,16}|You)\\s+.*");
    private static final Pattern TEAM_SCORE    = Pattern.compile("Team Score: (\\d+)");
    private static final Pattern XP_GAIN       =
            Pattern.compile("\\+([\\d,]+(?:\\.\\d+)?) (Catacombs|Healer|Archer|Mage|Tank|Berserk) Experience");

    private static final String WATCHER_CLEAR = "You have proven yourself";
    private static final String WATCHER_TAG   = "[BOSS] The Watcher:";
    private static final String GOLDOR_KEY    = "Who dares trespass";
    private static final String CORE_KEY      = "Core entrance is opening";
    private static final String TERRACOTTA_KEY = "ENOUGH!";
    private static final String GIANTS_KEY    = "you have earned my respect";
    private static final String STORM_START   = "Pathetic Maxor";
    private static final String STORM_ENRAGE  = "Storm is enraged!";
    private static final int    SCORE_300     = 300;
    private static final long   TICK_MS       = 50L;

    public static TrackerSession session = null;

    private static volatile boolean runActive = false;
    private static String  floor     = null;
    private static String  pendingFloor = null;
    private static long    runStartMs   = 0;
    private static long    runClockMs   = 0;
    private static int     teamScore    = 0;
    private static boolean ssDone       = false;
    private static boolean pre4Done     = false;
    private static boolean score300Done = false;

    private static int     runStartTick = 0;

    private static long lastRosterTry = 0;
    private static final long ROSTER_RETRY_MS = 1000L;

    private static Map<String, String> lateParty = null;
    private static String lateFloor = null;
    private static int    lateSize  = 1;
    private static long   lateUntil = 0;

    private static String xpFloor = null;
    private static long   xpUntil = 0;
    private static long   savedNoXpAt = 0;
    private static long   xpCata  = 0;
    private static final Map<String, Long> xpClass = new LinkedHashMap<>();
    private static final long XP_WINDOW_MS = 15_000L;

    private static final List<Runnable> pending = new ArrayList<>();
    private static boolean awaitingXp = false;
    private static long    endSecs    = 0;
    private static DungeonSplits.LastRun lastSplits = null;
    private static boolean lateBest   = false;

    private static final Map<String, String>  party      = new LinkedHashMap<>();
    private static final Map<String, String>  partyNames = new LinkedHashMap<>();
    private static final Map<String, Long>    splitStart = new LinkedHashMap<>();
    private static final Map<String, Integer> splitTick  = new LinkedHashMap<>();
    private static final Map<String, Long>    splitDone  = new LinkedHashMap<>();

    public static void onWorldLoad() { resetRun(); }

    public static void onDisconnect() {
        if (awaitingXp) resetRun();
        if (!runActive) flushFloorXp();
        if (session != null) {
            if (session.runs > 0) session.save();
            session = null;
        }
        resetRun();
        TrackerStore.flushNow();
    }

    private static void resetRun() {
        if (awaitingXp) {
            if (!DungeonState.onAlpha())
                ErrorReport.check("E1416", "Dungeon Tracker", "run on " + floor + " ended but no +Catacombs Experience line came before you left, run saved without XP");
            savedNoXpAt = WallClock.ms();
            commitRun();
            return;
        }
        runActive = false;
        floor     = null;
        runStartMs = 0;
        teamScore  = 0;
        ssDone       = false;
        pre4Done     = false;
        score300Done = false;
        awaitingXp   = false;
        lastSplits   = null;
        pending.clear();
        party.clear();
        partyNames.clear();
        splitStart.clear();
        splitTick.clear();
        splitDone.clear();
    }

    private static long lastIdleCheck = 0;
    private static final long IDLE_CHECK_MS = 5_000L;

    private static void checkIdle() {
        if (session == null) return;
        long now = WallClock.ms();
        if (now - lastIdleCheck < IDLE_CHECK_MS) return;
        lastIdleCheck = now;
        int mins = DataStore.settings.trackerSessionIdleMins;
        if (mins <= 0 || now - Math.max(session.lastRunAt, runStartMs) < mins * 60_000L) return;
        endSession();
    }

    public static void onClientTick() {
        if (!DataStore.settings.tracker) return;
        checkIdle();
        if (!runActive) {
            if (xpFloor != null && WallClock.ms() > xpUntil) flushFloorXp();
            return;
        }

        if (party.isEmpty()) {
            long now = WallClock.ms();
            if (now - lastRosterTry >= ROSTER_RETRY_MS) {
                lastRosterTry = now;
                scanRoster();
            }
        }

        if (score300Done) return;
        if (DungeonScore.score < SCORE_300) return;
        score300Done = true;
        long ms   = PacketClock.ms() - runClockMs;
        long tkMs = (long) (PacketClock.ticks() - runStartTick) * TICK_MS;
        splitDone.put(TrackerSplits.SCORE_300, ms);
        attribute(TrackerSplits.SCORE_300, ms, tkMs);
    }

    public static void startSession() {
        if (session != null && session.runs > 0) session.save();
        session = new TrackerSession();
    }

    public static String endSession() {
        if (session == null) return null;
        String f = session.save();
        session = null;
        return f;
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.tracker || raw == null) return;

        if (!runActive
                && !raw.contains("Catacombs")
                && !raw.contains(DungeonState.MORT_KEY)
                && !((awaitingXp || lateParty != null) && raw.contains("Team Score"))
                && !(xpFloor != null && raw.contains("Experience"))) {
            return;
        }

        String msg = ChatUtil.stripColor(raw).trim();

        if (msg.contains("The Catacombs, Floor") || msg.contains("Master Mode The Catacombs")
                || msg.contains("The Catacombs, Entrance")) {
            String f = DungeonState.parseFloorKey(msg);
            if (f != null) pendingFloor = f;
            return;
        }

        if (msg.contains(DungeonState.MORT_KEY)) {
            if (!runActive) startRun();
            return;
        }

        Matcher tsm = found(TEAM_SCORE, "Team Score: ", msg);
        if (tsm != null) {
            int sc;
            try { sc = Integer.parseInt(tsm.group(1)); } catch (NumberFormatException e) {
                ErrorReport.alert("E1405", "Dungeon Tracker", "team score not read from line=" + msg);
                return;
            }
            if (runActive || awaitingXp) teamScore = sc;
            else           applyLateScore(sc);
            return;
        }

        Matcher xm = found(XP_GAIN, " Experience", msg);
        if (xm != null) {
            long amount;
            try { amount = Math.round(Double.parseDouble(xm.group(1).replace(",", ""))); }
            catch (NumberFormatException e) {
                ErrorReport.alert("E1406", "Dungeon Tracker XP", "XP amount not read from line=" + msg);
                return;
            }
            if (awaitingXp && "Catacombs".equals(xm.group(2))) commitRun();
            if (xpFloor == null) return;
            if (savedNoXpAt > 0 && "Catacombs".equals(xm.group(2))) {
                ErrorReport.check("E1416", "Dungeon Tracker", "the +" + amount + " Catacombs Experience line came "
                        + (WallClock.ms() - savedNoXpAt) + "ms after the run on " + xpFloor + " was saved without it, XP added");
                savedNoXpAt = 0;
            }
            if (session != null) session.addXp(xpFloor, xm.group(2), amount);
            if ("Catacombs".equals(xm.group(2))) xpCata += amount;
            else xpClass.merge(xm.group(2), amount, Long::sum);
            return;
        }

        if (!runActive) return;

        Matcher rm = found(DungeonState.RUN_END, "Defeated ", msg);
        if (rm != null) {
            endRun(DataStore.timeToSeconds(rm.group(1).trim()));
            return;
        }

        if (handleBoundary(msg)) return;

        Matcher dm = found(DEVICE_DONE, " completed a device!", msg);
        if (dm != null) { handleDevice(dm.group(1).toLowerCase(Locale.ROOT)); return; }

        if (msg.indexOf(SKULL) >= 0 && !msg.contains("Defeated")
                && !msg.contains("reconnected") && !msg.contains("disconnected")) {
            handleDeath(msg);
        }
    }

    private static Matcher found(Pattern p, String literal, String msg) {
        if (!msg.contains(literal)) return null;
        Matcher m = p.matcher(msg);
        return m.find() ? m : null;
    }

    private static boolean handleBoundary(String msg) {
        char n = floor != null && floor.length() >= 2 ? floor.charAt(1) : '7';
        boolean sevens = n == '7';
        boolean rush = !DungeonState.ENTRANCE.equals(floor);

        if (msg.contains(WATCHER_CLEAR)) {
            if (rush) {
                if (splitStart.containsKey(TrackerSplits.CAMP)) finish(TrackerSplits.CAMP);
                else if (splitStart.remove(TrackerSplits.BLOOD_RUSH) != null)
                    ErrorReport.textMissed("E1036", "Dungeon Tracker", "floor=" + floor + " \"" + WATCHER_CLEAR + "\" came with no \""
                            + WATCHER_TAG + "\" line before it, Blood Rush and Camp not timed on: " + msg);
            }
            if (!sevens) {
                finish(TrackerSplits.BLOOD_CLEAR);
                if (n != '6' && rush) begin(TrackerSplits.PORTAL);
            }
            return true;
        }

        if (rush && msg.startsWith(WATCHER_TAG)) {
            if (!splitStart.containsKey(TrackerSplits.CAMP)) {
                finish(TrackerSplits.BLOOD_RUSH);
                begin(TrackerSplits.CAMP);
            }
            return true;
        }

        String entry = DungeonState.BOSS_ENTRY_SNIPPET.get(String.valueOf(n));
        if (entry != null && msg.contains(entry)) {
            if (n == '6') {
                begin(TrackerSplits.TERRACOTTAS);
            } else if (!sevens) {
                finish(TrackerSplits.PORTAL);
                begin(TrackerSplits.bossRow(floor));
            }
            return true;
        }

        if (sevens) {
            if (msg.contains(STORM_START))  { begin(TrackerSplits.STORM_KILL); return true; }
            if (msg.contains(STORM_ENRAGE)) { finishStormKill(); return true; }
            if (msg.contains(GOLDOR_KEY)) { begin(TrackerSplits.TERMS); return true; }
            if (msg.contains(CORE_KEY))   { finish(TrackerSplits.TERMS); return true; }
            return false;
        }

        if (n == '6') {
            if (msg.contains(TERRACOTTA_KEY)) {
                finish(TrackerSplits.TERRACOTTAS);
                begin(TrackerSplits.GIANTS);
                return true;
            }
            if (msg.contains(GIANTS_KEY)) {
                finish(TrackerSplits.GIANTS);
                begin(TrackerSplits.SADAN);
                return true;
            }
        }
        return false;
    }

    private static void startRun() {
        flushFloorXp();
        resetRun();
        floor = pendingFloor != null ? pendingFloor : DungeonState.sidebarFloorKey();
        pendingFloor = null;
        if (floor == null) {
            if (!DungeonState.onAlpha()) ErrorReport.alert("E1407", "Dungeon Tracker Floor", "floor unknown at run start entryLine=none sidebar=none, run counted as F1");
            floor = "F1";
        }

        runStartMs    = WallClock.ms();
        runClockMs    = PacketClock.ms();
        lastRosterTry = 0;
        runStartTick  = PacketClock.ticks();
        runActive     = true;
        scanRoster();

        char n = floor.charAt(1);
        if (!DungeonState.ENTRANCE.equals(floor)) begin(TrackerSplits.BLOOD_RUSH);
        if (n != '7') begin(TrackerSplits.BLOOD_CLEAR);

        if (DataStore.settings.trackerAutoSession && session == null) session = new TrackerSession();
    }

    private static void flushFloorXp() {
        if (xpFloor == null) return;
        long max = 0, sum = 0;
        for (long v : xpClass.values()) { max = Math.max(max, v); sum += v; }
        if (xpCata > 0) DataStore.addFloorXp(xpFloor, "Catacombs", xpCata);
        if (max > 0)    DataStore.addFloorXp(xpFloor, "Active", max);
        if (xpClass.size() > 1) DataStore.addFloorXp(xpFloor, "Passive", (double) (sum - max) / (xpClass.size() - 1));
        if (xpCata > 0 || max > 0) {
            DataStore.saveFloorXp();
            if (session != null) session.saveAsync();
        }
        xpFloor = null;
        savedNoXpAt = 0;
        xpCata  = 0;
        xpClass.clear();
    }

    private static void endRun(long hypixelSecs) {
        if (!runActive) return;
        runActive = false;

        long wallMs = PacketClock.ms() - runClockMs;
        long secs   = hypixelSecs > 0 ? hypixelSecs : wallMs / 1000L;

        DungeonSplits.LastRun split = DungeonSplits.takeLastRun();
        if (secs < MIN_RUN_SECS || split == null) {
            if (split == null && secs >= MIN_RUN_SECS && !DungeonState.noSave())
                ErrorReport.alert("E1415", "Dungeon Tracker", "run on " + floor + " (" + secs + "s) not saved: Dungeon Splits threw the run out (a split missed its chat line, see E1002 or E1312 in the log)");
            resetRun();
            return;
        }

        scanRoster();

        char n = floor.charAt(1);
        String boss = TrackerSplits.bossRow(floor);
        if (n == '6')          finish(TrackerSplits.SADAN);
        else if (boss != null) finish(boss);

        long runMs   = split.real();
        long runTick = split.tick();
        splitDone.put(TrackerSplits.RUN, runMs);
        if (runTick > 0) splitDone.put(TrackerSplits.LAG, Math.max(0, runMs - runTick));
        attribute(TrackerSplits.RUN, runMs, runTick);

        endSecs    = secs;
        lastSplits = split;
        awaitingXp = true;
    }

    private static void commitRun() {
        awaitingXp = false;
        if (teamScore <= 0) {
            int live = DungeonScore.score;
            if (live > 0) teamScore = live;
        }
        long secs = endSecs;

        for (Runnable r : pending) r.run();

        for (Map.Entry<String, String> e : party.entrySet()) {
            TrackerPlayer p = TrackerStore.getOrCreate(e.getKey());
            if (p == null) continue;
            p.clazz = e.getValue();
            String shown = partyNames.get(e.getKey());
            if (shown != null) p.display = shown;
            p.countRun(floor);
        }

        int size = Math.min(5, Math.max(1, party.size()));
        TrackerStore.recordFloorRun(floor, size, secs, teamScore);
        DungeonSplits.LastRun ls = lastSplits;
        boolean best = ls != null && TrackerStore.offerBestRun(floor, size, ls.real(), ls.tick(),
                ls.names(), ls.reals(), ls.ticks(), ls.score300Real(), ls.score300Tick(), party, teamScore);
        if (session != null) {
            session.endRun(secs, teamScore, floor, party, splitDone);
            session.saveAsync();
        }

        if (teamScore <= 0) {
            lateParty = new LinkedHashMap<>(party);
            lateFloor = floor;
            lateSize  = size;
            lateUntil = WallClock.ms() + 15_000L;
            lateBest  = best;
        } else {
            lateParty = null;
        }

        xpFloor = floor;
        xpUntil = WallClock.ms() + XP_WINDOW_MS;
        TrackerStore.markPlayersDirty();
        resetRun();
    }

    private static void applyLateScore(int score) {
        if (lateParty == null || score <= 0 || WallClock.ms() > lateUntil) return;
        TrackerStore.recordFloorScore(lateFloor, lateSize, score);
        if (session != null) {
            session.applyScore(lateFloor, score);
            session.saveAsync();
        }
        if (lateBest) TrackerStore.setBestRunScore(lateFloor, lateSize, score);
        lateParty = null;
        lateBest  = false;
    }

    private static void begin(String split) {
        splitStart.put(split, PacketClock.ms());
        splitTick.put(split, PacketClock.ticks());
    }

    private static void finish(String split) {
        Long start = splitStart.remove(split);
        Integer st = splitTick.remove(split);
        if (start == null || splitDone.containsKey(split)) return;
        long ms   = PacketClock.ms() - start;
        long tkMs = st == null ? 0 : (long) (PacketClock.ticks() - st) * TICK_MS;
        if (!TrackerSplits.plausible(split, ms)) return;
        splitDone.put(split, ms);
        attribute(split, ms, tkMs);
    }

    private static void finishStormKill() {
        if (party.isEmpty()) scanRoster();
        Integer st = splitTick.remove(TrackerSplits.STORM_KILL);
        splitStart.remove(TrackerSplits.STORM_KILL);
        if (st == null || splitDone.containsKey(TrackerSplits.STORM_KILL)) return;
        long tkMs = (long) (PacketClock.ticks() - st) * TICK_MS;
        if (!TrackerSplits.plausible(TrackerSplits.STORM_KILL, tkMs)) return;
        splitDone.put(TrackerSplits.STORM_KILL, tkMs);
        String f = floor;
        for (Map.Entry<String, String> e : party.entrySet()) {
            if (!solo() && !"Archer".equals(e.getValue())) continue;
            String name = e.getKey();
            pending.add(() -> {
                TrackerPlayer p = TrackerStore.getOrCreate(name);
                if (p != null) p.addSplit(f, TrackerSplits.STORM_KILL, 0, tkMs);
            });
        }
    }

    private static void attribute(String split, long ms, long tickMs) {
        if (!TrackerSplits.plausible(split, ms)) return;
        long tk = tickMs > 0 && tickMs < TrackerSplits.minMs(split) ? 0 : tickMs;
        if (party.isEmpty()) scanRoster();
        if (party.isEmpty()) {
            if (!DungeonState.onAlpha()) ErrorReport.alert("E1408", "Dungeon Tracker Party", "no party found in the tab list, split=" + split + " time=" + ms + "ms floor=" + floor + " not credited");
            return;
        }
        String f = floor;
        for (Map.Entry<String, String> e : party.entrySet()) {
            String cls = e.getValue();
            boolean take;
            if (solo() || TrackerSplits.isPartyWide(split))  take = true;
            else if (TrackerSplits.CAMP.equals(split))        take = "Mage".equals(cls);
            else if (TrackerSplits.BLOOD_CLEAR.equals(split))  take = "Mage".equals(cls);
            else if (TrackerSplits.BLOOD_RUSH.equals(split))   take = "Mage".equals(cls) || "Archer".equals(cls);
            else                                             take = false;
            if (!take) continue;
            String name = e.getKey();
            pending.add(() -> {
                TrackerPlayer p = TrackerStore.getOrCreate(name);
                if (p != null) p.addSplit(f, split, ms, tk);
            });
        }
    }

    private static void handleDevice(String name) {
        if (party.isEmpty()) scanRoster();
        String cls = party.get(name);
        if (cls == null) return;
        Long termsStart = splitStart.get(TrackerSplits.TERMS);

        if (!ssDone && (solo() || "Healer".equals(cls)) && termsStart != null
                && TerminalSplits.lastMessageSection() == 0) {
            ssDone = true;
            long ms = PacketClock.ms() - termsStart;
            if (!TrackerSplits.plausible(TrackerSplits.SS, ms)) return;
            Integer ts = splitTick.get(TrackerSplits.TERMS);
            long raw = ts == null ? 0 : (long) (PacketClock.ticks() - ts) * TICK_MS;
            long tkMs = raw > 0 && raw < TrackerSplits.minMs(TrackerSplits.SS) ? 0 : raw;
            String f = floor;
            splitDone.put(TrackerSplits.SS, ms);
            pending.add(() -> {
                TrackerPlayer p = TrackerStore.getOrCreate(name);
                if (p != null) p.addSplit(f, TrackerSplits.SS, ms, tkMs);
            });
            return;
        }

        if (pre4Done || termsStart == null) return;
        long since = PacketClock.ms() - termsStart;

        if ("Berserk".equals(cls)) {
            recordPre4(name, since < PRE4_WINDOW_MS);
        } else if (since > PRE4_WINDOW_MS) {
            for (Map.Entry<String, String> e : party.entrySet()) {
                if ("Berserk".equals(e.getValue())) { recordPre4(e.getKey(), false); break; }
            }
        }
    }

    private static void recordPre4(String name, boolean hit) {
        pre4Done = true;
        pending.add(() -> {
            TrackerPlayer p = TrackerStore.getOrCreate(name);
            if (p == null) return;
            p.pre4Total++;
            if (hit) p.pre4Hit++;
        });
    }

    private static void handleDeath(String msg) {
        Matcher m = DEATH.matcher(msg);
        if (!m.find()) return;
        String rawName = m.group(1);
        String name;
        if ("You".equals(rawName)) {
            Minecraft mc = Minecraft.getInstance();
            name = mc.player != null ? mc.player.getName().getString().toLowerCase(Locale.ROOT) : null;
        } else {
            name = rawName.toLowerCase(Locale.ROOT);
        }
        if (name == null || !party.containsKey(name)) return;

        pending.add(() -> {
            TrackerPlayer p = TrackerStore.getOrCreate(name);
            if (p != null) p.deaths++;
        });

        if (!pre4Done && splitStart.containsKey(TrackerSplits.TERMS)
                && "Berserk".equals(party.get(name))) {
            recordPre4(name, false);
        }
    }

    private static boolean solo() { return party.size() == 1; }

    private static void scanRoster() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            var display = CosmeticName.rawTabName(info);
            if (display == null) continue;
            String line = ColorUtil.stripColors(display.getString());
            Matcher m = DungeonState.TABLIST.matcher(line);
            if (!m.matches()) continue;
            String name = m.group(2).toLowerCase(Locale.ROOT);
            String cls  = m.group(3);
            if ("EMPTY".equals(cls)) continue;
            partyNames.put(name, m.group(2));
            if ("DEAD".equals(cls)) { party.putIfAbsent(name, "Unknown"); continue; }
            party.put(name, cls);
        }
    }
}
