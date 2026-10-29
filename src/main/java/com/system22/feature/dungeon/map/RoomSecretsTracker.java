package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RoomSecretsTracker {

    private RoomSecretsTracker() {}

    private static final long SETTLE_MS = 1000L;
    private static final long ACTION_SLACK_MS = 1500L;
    private static final long ABSENCE_GRACE_MS = 1500L;
    private static final long CLAIM_GRACE_MS = 1000L;
    private static final long TEAMMATE_LAG_MS = 1000L;
    private static final int  MATCH_BUDGET = 20_000;
    private static final long TICK_MS = 50L;
    private static final BlockPos[] NO_SPOTS = new BlockPos[0];
    private static final SecretAttribution.Kind[] NO_KINDS = new SecretAttribution.Kind[0];

    private record Increment(long since, long readAt, int readTick, boolean alone) {}

    private static final class Attempt {
        boolean done;
        boolean read;
        long lastReadingMs;
        long graceUntil = -1;
        long teammateMs = Long.MIN_VALUE / 2;
        final List<Increment> increments = new ArrayList<>();
        final List<long[]> visits = new ArrayList<>();
        SecretAttribution.Action[] paid;
        BlockPos[] spots;
        SecretAttribution.Kind[] spotKinds;
    }

    private static final Map<Room, Attempt> attempts = new HashMap<>();
    private static final List<Room> waiting = new ArrayList<>(2);
    private static Room lastRoom = null;
    private static Room prevRoom = null;
    private static long enteredMs = 0L;
    private static long prevLeftMs = 0L;
    private static long lastReadingAt = 0L;
    private static int  tickCounter = 0;
    private static int  budget;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E719", "Room Secrets Tracker", client -> onClientTick()));
    }

    public static void onWorldLoad()  { reset(); }
    public static void onDisconnect() { reset(); }

    static int ticks() { return tickCounter; }

    private static void reset() {
        attempts.clear();
        waiting.clear();
        SecretAttribution.reset();
        lastRoom = null;
        prevRoom = null;
        enteredMs = 0L;
        prevLeftMs = 0L;
        lastReadingAt = 0L;
    }

    private static void onClientTick() {
        tickCounter++;
        if (!DataStore.settings.roomSecretsTimer || !DungeonState.isInDungeon()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        long now = System.currentTimeMillis();

        for (int i = waiting.size() - 1; i >= 0; i--) {
            Room room = waiting.get(i);
            settle(room, attempts.get(room), now);
        }

        Room.Tile tile = DungeonMap.roomPlayerIn();
        Room current = tile != null ? tile.getOwner() : null;
        if (current != lastRoom) {
            if (lastRoom != null) {
                long[] v = lastVisit(attempt(lastRoom));
                v[1] = now;
                v[3] = tickCounter;
                prevRoom = lastRoom;
                prevLeftMs = now;
            }
            if (current != null) enter(attempt(current), now);
            lastRoom = current;
            enteredMs = now;
        }
        if (current != null) {
            Attempt a = attempts.get(current);
            if (!a.done && DungeonPlayers.anyOtherIn(current, mc.player.getGameProfile().name())) a.teammateMs = now;
        }

        long at = SecretsDisplay.lastSeenMs();
        if (at == lastReadingAt) return;
        lastReadingAt = at;
        Room r = roomForReading(current, at);
        if (r != null) onReading(r, SecretsDisplay.getFoundThisRoom(r), at);
    }

    private static Attempt attempt(Room room) {
        return attempts.computeIfAbsent(room, k -> new Attempt());
    }

    private static long[] lastVisit(Attempt a) {
        return a.visits.get(a.visits.size() - 1);
    }

    private static void enter(Attempt a, long now) {
        if (!a.visits.isEmpty()) {
            long[] v = lastVisit(a);
            if (now - v[1] <= ABSENCE_GRACE_MS) {
                v[1] = -1;
                v[3] = -1;
                return;
            }
        }
        a.visits.add(new long[]{ now, -1, tickCounter, -1 });
    }

    private static Room roomForReading(Room current, long at) {
        boolean cur = reads(current);
        if (current != null && at - enteredMs >= SETTLE_MS) return cur ? current : null;
        boolean prev = prevRoom != current && at - prevLeftMs < SETTLE_MS && reads(prevRoom);
        if (cur == prev) return null;
        return cur ? current : prevRoom;
    }

    private static boolean reads(Room room) {
        if (room == null || room.getType() == Room.Type.PUZZLE) return false;
        RoomData d = room.getData();
        return d != null && d.getType() != Room.Type.PUZZLE && d.getSecrets() > 0
                && SecretsDisplay.getFoundThisRoom(room) >= 0;
    }

    private static void onReading(Room room, int found, long at) {
        Attempt a = attempt(room);
        if (a.done) return;
        long[] v = lastVisit(a);
        long windowStart = a.read ? a.lastReadingMs : v[0];
        boolean alone = a.read && v[1] < 0 && v[0] <= windowStart && a.teammateMs < windowStart - TEAMMATE_LAG_MS;
        a.read = true;
        a.lastReadingMs = at;
        if (found <= a.increments.size()) return;
        for (int i = a.increments.size(); i < found; i++) {
            a.increments.add(new Increment(windowStart - ACTION_SLACK_MS, at, tickCounter, alone));
        }
        settle(room, a, at);
    }

    private static void settle(Room room, Attempt a, long now) {
        RoomData data = room.getData();
        boolean finished = a.increments.size() >= data.getFindableSecrets();
        if (!solve(room, data, a, finished)) {
            if (a.graceUntil < 0) {
                a.graceUntil = now + CLAIM_GRACE_MS;
                waiting.add(room);
            } else if (now >= a.graceUntil) {
                a.done = true;
                waiting.remove(room);
            }
            return;
        }
        if (a.graceUntil >= 0) {
            a.graceUntil = -1;
            waiting.remove(room);
        }
        if (finished) {
            a.done = true;
            complete(room, a);
        }
    }

    private static boolean solve(Room room, RoomData data, Attempt a, boolean timing) {
        List<Increment> incs = a.increments;
        int n = incs.size();
        int[] req = new int[n];
        int r = 0;
        for (int i = 0; i < n; i++) if (!incs.get(i).alone()) req[r++] = i;
        if (r == 0 && !timing) return true;

        resolveSpots(room, data, a);
        BlockPos[] spots = a.spots != null ? a.spots : NO_SPOTS;
        SecretAttribution.Kind[] kinds = a.spots != null ? a.spotKinds : NO_KINDS;
        List<SecretAttribution.Action> acts = new ArrayList<>();
        SecretAttribution.collect(room, incs.get(0).since(), acts);
        int m = acts.size();
        int[][] fits = new int[m][];
        for (int k = 0; k < m; k++) fits[k] = fits(acts.get(k), k, spots, kinds);

        int[] choice = new int[n];
        Arrays.fill(choice, -1);
        boolean[] actUsed = new boolean[m];
        boolean[] spotUsed = new boolean[spots.length + m];
        budget = MATCH_BUDGET;
        if (!match(0, req, r, incs, acts, fits, actUsed, spotUsed, choice)) {
            if (budget < 0) ErrorReport.alert("E1217", "Room Secrets", "gave up matching " + n + " secrets to " + m + " actions in " + data.getName() + ", room time may not be recorded");
            return false;
        }
        if (!timing) return true;

        for (int i = 0; i < n; i++) {
            Increment inc = incs.get(i);
            if (!inc.alone()) continue;
            pick:
            for (int k = 0; k < m; k++) {
                if (actUsed[k] || !covers(inc, acts.get(k))) continue;
                for (int s : fits[k]) {
                    if (spotUsed[s]) continue;
                    actUsed[k] = spotUsed[s] = true;
                    choice[i] = k;
                    break pick;
                }
            }
        }
        SecretAttribution.Action[] paid = new SecretAttribution.Action[n];
        for (int i = 0; i < n; i++) if (choice[i] >= 0) paid[i] = acts.get(choice[i]);
        a.paid = paid;
        return true;
    }

    private static boolean match(int i, int[] req, int r, List<Increment> incs, List<SecretAttribution.Action> acts,
                                 int[][] fits, boolean[] actUsed, boolean[] spotUsed, int[] choice) {
        if (i == r) return true;
        Increment inc = incs.get(req[i]);
        for (int k = 0, m = acts.size(); k < m; k++) {
            if (actUsed[k] || !covers(inc, acts.get(k))) continue;
            actUsed[k] = true;
            for (int s : fits[k]) {
                if (spotUsed[s]) continue;
                if (--budget < 0) break;
                spotUsed[s] = true;
                choice[req[i]] = k;
                if (match(i + 1, req, r, incs, acts, fits, actUsed, spotUsed, choice)) return true;
                spotUsed[s] = false;
            }
            actUsed[k] = false;
            if (budget < 0) break;
        }
        choice[req[i]] = -1;
        return false;
    }

    private static boolean covers(Increment inc, SecretAttribution.Action act) {
        return act.at() >= inc.since() && act.at() <= inc.readAt() + CLAIM_GRACE_MS;
    }

    private static int[] fits(SecretAttribution.Action act, int k, BlockPos[] spots, SecretAttribution.Kind[] kinds) {
        int[] out = new int[spots.length];
        int count = 0;
        for (int s = 0; s < spots.length; s++) {
            if (kinds[s] == act.kind() && spots[s].distSqr(act.pos()) <= act.kind().radiusSq) out[count++] = s;
        }
        if (count == 0 && act.kind() == SecretAttribution.Kind.KEY) return new int[]{ spots.length + k };
        return Arrays.copyOf(out, count);
    }

    private static void resolveSpots(Room room, RoomData data, Attempt a) {
        if (a.spots != null || room.getRotation() == Room.Rotation.NONE || data.getSecretDetails() == null) return;
        List<BlockPos> spots = new ArrayList<>();
        List<SecretAttribution.Kind> kinds = new ArrayList<>();
        for (SecretAttribution.Kind kind : SecretAttribution.Kind.values()) {
            List<BlockPos> locals = data.getSecretDetails().get(kind.category);
            if (locals == null) continue;
            for (BlockPos local : locals) {
                BlockPos world = room.offset(local);
                if (world == null) continue;
                spots.add(world);
                kinds.add(kind);
            }
        }
        a.spots = spots.toArray(NO_SPOTS);
        a.spotKinds = kinds.toArray(NO_KINDS);
    }

    private static long[] visitAt(Attempt a, long ms) {
        long[] best = a.visits.get(0);
        for (long[] v : a.visits) if (v[0] <= ms) best = v;
        return best;
    }

    private static void complete(Room room, Attempt a) {
        long firstMs = Long.MAX_VALUE;
        long endMs = Long.MIN_VALUE;
        long endTick = 0;
        for (int i = 0, n = a.increments.size(); i < n; i++) {
            SecretAttribution.Action act = a.paid[i];
            Increment inc = a.increments.get(i);
            long ms = act != null ? act.at() : inc.readAt();
            firstMs = Math.min(firstMs, ms);
            if (ms >= endMs) {
                endMs = ms;
                endTick = act != null ? act.tick() : inc.readTick();
            }
        }
        long[] v = visitAt(a, firstMs);
        endMs = Math.max(endMs, v[0]);
        endTick = Math.max(endTick, v[2]);
        long realMs = timeInside(a.visits, 0, v[0], endMs, System.currentTimeMillis());
        long ticks  = timeInside(a.visits, 2, v[2], endTick, tickCounter);
        if (realMs > 0) onCompleted(room.getData().getName(), realMs, ticks * TICK_MS);
    }

    private static long timeInside(List<long[]> visits, int base, long from, long to, long openEnd) {
        long total = 0;
        for (long[] v : visits) {
            long s = Math.max(v[base], from);
            long e = Math.min(v[base + 1] < 0 ? openEnd : v[base + 1], to);
            if (e > s) total += e - s;
        }
        return total;
    }

    private static void onCompleted(String roomName, long realMs, long tickMs) {
        long[] existing = DataStore.getRoomSecretPB(roomName);
        long prevReal = existing != null ? existing[0] : 0;
        boolean noSave = DungeonState.noSave();
        boolean wasPb = prevReal <= 0 || realMs < prevReal;

        if (noSave) ErrorReport.alpha("E1014", "Room Secrets", roomName + " " + realMs + "ms not saved"
                + (wasPb ? " (personal best shown, saved: " + prevReal + "ms)" : ""));
        if (!noSave) {
            DataStore.updateRoomSecretPB(roomName, realMs, tickMs);
            DataStore.saveRoomSecretPBs();
        }

        if (wasPb || !DataStore.settings.roomSecretsAnnouncePbOnly) {
            announce(roomName, realMs, wasPb, prevReal);
        }
    }

    private static void announce(String roomName, long realMs, boolean wasPb, long prevReal) {
        String line = "§b" + roomName + " §a" + TrackerSplits.fmtTime(realMs) + (wasPb ? " §d§lPB!" : "");
        String hover;
        if (wasPb && prevReal > 0) {
            hover = "§7Previous §c" + TrackerSplits.fmtTime(prevReal) + " §8(" + fmtDiff(realMs - prevReal) + ")";
        } else if (wasPb) {
            hover = "§bFirst clear of this room's secrets!";
        } else {
            hover = "§bPersonal Best §a" + TrackerSplits.fmtTime(prevReal);
        }
        ChatUtil.msgHover(line, hover);
    }

    private static String fmtDiff(long ms) {
        return String.format(Locale.US, "%+.2f", ms / 1000.0);
    }
}
