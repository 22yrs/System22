package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Ghast;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;

public class ThornSplits {

    private static final Logger LOG = LoggerFactory.getLogger("System22/Splits");

    private static final int    TICK_MS       = 50;
    private static final long   HIT_GAP_MS    = 3000;
    private static final String BOW_DROP_LINE = "The Spirit Bow has dropped!";
    private static final String HURT_ANIMATION = "HurtAnimation";
    private static final String DAMAGE_EVENT   = "DamageEvent";
    private static final String[] BOWS = {"First Bow", "Second Bow", "Third Bow", "Fourth Bow", "Fifth Bow", "Sixth Bow"};

    public static final String       TOP = "Thorn Kill";
    public static final List<String> ALL = List.of(BOWS);

    private static String  floor        = null;
    private static int     count        = 0;
    private static boolean active       = false;
    private static long    startMs      = 0;
    private static int     current      = -1;
    private static int     hits         = 0;
    private static long    lastHitMs    = 0;
    private static int     drops        = 0;
    private static boolean dropSinceHit = false;
    private static int     hurtPackets   = 0;
    private static int     damagePackets = 0;
    private static final StringBuilder counted = new StringBuilder();
    private static final StringBuilder ignored = new StringBuilder();

    private static final long[]    bowStartMs   = new long[BOWS.length];
    private static final long[]    bowEndMs     = new long[BOWS.length];
    private static final int[]     bowStartTick = new int[BOWS.length];
    private static final int[]     bowEndTick   = new int[BOWS.length];
    private static final boolean[] bowStarted   = new boolean[BOWS.length];
    private static final boolean[] bowDone      = new boolean[BOWS.length];

    public static int bowsFor(String floor) {
        if ("F4".equals(floor)) return 4;
        if ("M4".equals(floor)) return 6;
        return 0;
    }

    public static List<String> names(String floor) { return ALL.subList(0, bowsFor(floor)); }

    public static String name(int idx) { return BOWS[idx]; }

    public static boolean isActive() { return active; }

    public static int currentBow() { return current; }

    public static boolean isBowStarted(int idx) { return idx >= 0 && idx < count && bowStarted[idx]; }
    public static boolean isBowDone(int idx)    { return idx >= 0 && idx < count && bowDone[idx]; }

    public static long getBowElapsedMs(int idx) {
        if (!isBowStarted(idx)) return -1;
        return (bowDone[idx] ? bowEndMs[idx] : PacketClock.ms()) - bowStartMs[idx];
    }

    public static long getBowTickMs(int idx) {
        if (!isBowStarted(idx)) return -1;
        int ticks = (bowDone[idx] ? bowEndTick[idx] : PacketClock.ticks()) - bowStartTick[idx];
        return Math.max(0, ticks) * (long) TICK_MS;
    }

    static void reset() {
        floor        = null;
        count        = 0;
        active       = false;
        startMs      = 0;
        current      = -1;
        hits         = 0;
        lastHitMs    = 0;
        drops        = 0;
        dropSinceHit = false;
        hurtPackets   = 0;
        damagePackets = 0;
        counted.setLength(0);
        ignored.setLength(0);
        Arrays.fill(bowStarted, false);
        Arrays.fill(bowDone, false);
    }

    static void begin(String f, long atMs, int atTick) {
        reset();
        count = bowsFor(f);
        if (count == 0) return;
        floor     = f;
        active    = true;
        startMs   = atMs;
        lastHitMs = atMs;
        startBow(0, atMs, atTick);
        LOG.info("[DungeonSplits] Thorn bows started: floor={} bows={}", f, count);
    }

    static void onChat(String msg) {
        if (!active || !msg.startsWith(BOW_DROP_LINE)) return;
        drops++;
        dropSinceHit = true;
        LOG.info("[DungeonSplits] Spirit Bow drop {} at {}ms", drops, PacketClock.ms() - startMs);
    }

    public static void onHurt(Entity entity, boolean damageEvent) {
        if (!active || !(entity instanceof Ghast)) return;
        String packet = damageEvent ? DAMAGE_EVENT : HURT_ANIMATION;
        if (damageEvent) damagePackets++;
        else hurtPackets++;
        long now = PacketClock.ms();
        long at  = now - startMs;
        String why = now - lastHitMs < HIT_GAP_MS ? (hits == 0 ? "under 3 s after Thorn Kill started" : "under 3 s after the last counted hit")
                : drops > 0 && !dropSinceHit ? "no Spirit Bow drop since the last counted hit"
                : null;
        if (why != null) {
            LOG.info("[DungeonSplits] Thorn hit at {}ms from {} ignored: {}", at, packet, why);
            ignored.append(ignored.length() > 0 ? "," : "").append(at);
            return;
        }
        hits++;
        lastHitMs    = now;
        dropSinceHit = false;
        counted.append(counted.length() > 0 ? "," : "").append(at);
        if (hits < count) {
            LOG.info("[DungeonSplits] Thorn hit {} at {}ms from {} counted", hits, at, packet);
            int tick = PacketClock.ticks();
            endBow(current, now, tick, true);
            startBow(current + 1, now, tick);
        } else if (hits == count) {
            LOG.info("[DungeonSplits] Thorn hit {} at {}ms from {} counted, the expected final hit, {} ends at the run end", hits, at, packet, BOWS[count - 1]);
        } else {
            ErrorReport.check("E1334", "Dungeon Splits", "unexpected Thorn hit " + hits + " at " + at + "ms from " + packet + " floor=" + floor
                    + ", Thorn takes " + count + " hits, counted hits at " + counted + "ms since Thorn Kill started, bow rows unchanged");
        }
    }

    static long[] onRunEnd(long atMs, int atTick) {
        if (!active) return null;
        active = false;
        int cur = current;
        boolean full = hits >= count - 1;
        endBow(cur, atMs, atTick, full);
        LOG.info("[DungeonSplits] Thorn bows at run end: floor={} counted={} expected={} drops={} hurtAnimation={} damageEvent={} hitMs={} ignoredMs={}",
                floor, hits, count, drops, hurtPackets, damagePackets, counted, ignored);
        if (DungeonState.noSave()) {
            StringBuilder done = new StringBuilder();
            for (int i = 0; i < count; i++)
                if (bowDone[i]) done.append(done.length() > 0 ? ", " : "").append(BOWS[i]).append(' ').append(bowEndMs[i] - bowStartMs[i]).append("ms");
            ErrorReport.alpha("E1037", "Dungeon Splits", "Thorn bow personal bests and averages not saved: floor=" + floor + " " + done);
        } else if (!full && DataStore.settings.dungeonSplits) {
            ErrorReport.alert("E1333", "Dungeon Splits", "Thorn bow hits missed floor=" + floor + " counted=" + hits + " expected=" + count
                    + " drops=" + drops + " hurtAnimation=" + hurtPackets + " damageEvent=" + damagePackets
                    + " hitMs=" + counted + " ignoredMs=" + ignored + " (ms since Thorn Kill started), "
                    + BOWS[cur] + " to " + BOWS[count - 1] + " not saved");
        }
        if (!full) return null;
        long[] times = new long[count];
        for (int i = 0; i < count; i++) times[i] = bowEndMs[i] - bowStartMs[i];
        return times;
    }

    private static void startBow(int idx, long atMs, int atTick) {
        current           = idx;
        bowStartMs[idx]   = atMs;
        bowStartTick[idx] = atTick;
        bowStarted[idx]   = true;
        bowDone[idx]      = false;
    }

    private static void endBow(int idx, long atMs, int atTick, boolean save) {
        bowEndMs[idx]   = atMs;
        bowEndTick[idx] = atTick;
        bowDone[idx]    = true;
        long real = atMs - bowStartMs[idx];
        long tick = Math.max(0, atTick - bowStartTick[idx]) * (long) TICK_MS;
        if (atMs < bowStartMs[idx] || atTick < bowStartTick[idx])
            ErrorReport.alert("E1335", "Dungeon Splits", "bow=" + BOWS[idx] + " clock went backwards startMs=" + bowStartMs[idx]
                    + " endMs=" + atMs + " startTick=" + bowStartTick[idx] + " endTick=" + atTick);
        LOG.info("[DungeonSplits] Sub-split: {}/{} in {}ms{}", TOP, BOWS[idx], real, save ? "" : " (hits missed, not saved)");
        var s = DataStore.settings;
        if (!save || !s.dungeonSplits) return;
        DungeonSplits.announce(floor, BOWS[idx], real, tick, s.splitsThornBowAnnounce, s.splitsThornBowAnnouncePb);
        if (DungeonState.noSave()) return;
        if (DataStore.updateSplitPB(floor, BOWS[idx], real, tick)) DataStore.saveSplitPBs();
    }
}
