// Rules and numbers from ADM by undonecoffee (github.com/undonecoffee/adm, c2831a8, src/mappred), used with the author's OK.
package com.system22.feature.dungeon.map.predict;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.Door;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.MapVec2i;
import com.system22.feature.dungeon.map.DungeonScore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.Scan;
import com.system22.feature.general.tablist.TabListParser;
import com.system22.util.ColorUtil;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MapGuess {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    private static final int TARGET = 1500, FRESH_MIN = 150;
    private static final long MAX_TRIES = 400_000, PUBLISH_MS = 150;
    private static final Pattern PUZZLES = Pattern.compile("^ ?Puzzles: \\((\\d+)\\)");
    private static final Pattern PUZZLE_NAME = Pattern.compile("^ ?(.+?): \\[");

    private static final AtomicReference<Guess> latest = new AtomicReference<>();
    private static final AtomicReference<MapSnapshot> pending = new AtomicReference<>();
    private static volatile int epoch;
    private static volatile Thread worker;
    private static MapSnapshot lastSent;
    private static long revision;

    private MapGuess() {}

    public static Guess latest() { return DungeonState.isInBoss() ? null : latest.get(); }

    public static int epoch() { return epoch; }

    public static boolean wanted() {
        var s = DataStore.settings;
        return s.mapGuessSpecial || s.mapGuessBlood || s.mapGuessFairy || s.mapGuessDoor;
    }

    public static int edgeOf(Door d) {
        int dx = d.getPos().getX() - Scan.topLeftRoom.getX(), dz = d.getPos().getZ() - Scan.topLeftRoom.getZ();
        if (dx < 0 || dz < 0) return -1;
        int a = MapSnapshot.tile(dx / 32, dz / 32);
        if (dx % 32 == 16) return dx / 32 >= 5 || dz / 32 > 5 ? -1 : MapSnapshot.edge(a, a + 1);
        if (dz % 32 == 16) return dz / 32 >= 5 || dx / 32 > 5 ? -1 : MapSnapshot.edge(a, a + MapSnapshot.W);
        return -1;
    }

    public static void onMap() {
        try {
            var s = DataStore.settings;
            if (!s.mapEnabled || !s.mapLegitMode || !wanted() || !DungeonState.isInDungeon() || DungeonState.isInBoss()
                    || Floor.of(DungeonState.floorNumber()) == null) {
                reset();
                return;
            }
            MapSnapshot snap = build(revision + 1);
            if (snap == null || !snap.usable() || snap.sameAs(lastSent)) return;
            revision++;
            lastSent = snap;
            submit(snap);
        } catch (Throwable t) {
            ErrorReport.send("E1242", "Map Guesser", t);
        }
    }

    public static void submit(MapSnapshot snap) {
        pending.set(snap);
        Thread w = worker;
        if (w == null) {
            synchronized (MapGuess.class) {
                if (worker == null) {
                    w = new Thread(MapGuess::loop, "System22-MapGuess");
                    w.setDaemon(true);
                    w.setPriority(Thread.MIN_PRIORITY);
                    worker = w;
                    w.start();
                }
                w = worker;
            }
        }
        LockSupport.unpark(w);
    }

    public static void reset() {
        if (lastSent == null && pending.get() == null && latest.get() == null) return;
        lastSent = null;
        pending.set(null);
        epoch++;
        latest.set(null);
        Thread w = worker;
        if (w != null) LockSupport.unpark(w);
    }

    private static MapSnapshot build(long rev) {
        Map<Room, Integer> ids = new IdentityHashMap<>();
        List<int[]> tiles = new ArrayList<>();
        List<Room> order = new ArrayList<>();
        int[] roomAt = new int[MapSnapshot.N];
        Arrays.fill(roomAt, -1);
        for (int x = 0; x < MapSnapshot.W; x++) {
            for (int z = 0; z < MapSnapshot.W; z++) {
                Room r = Scan.roomsList[x * 6 + z].getOwner();
                if (r == null || !(r.shownOpened() || r.known())) continue;
                Integer id = ids.get(r);
                if (id == null) { id = order.size(); ids.put(r, id); order.add(r); tiles.add(new int[0]); }
                int[] old = tiles.get(id);
                int[] grown = Arrays.copyOf(old, old.length + 1);
                grown[old.length] = MapSnapshot.tile(x, z);
                tiles.set(id, grown);
                roomAt[MapSnapshot.tile(x, z)] = id;
            }
        }
        int[][] rooms = tiles.toArray(new int[0][]);
        byte[] types = new byte[rooms.length];
        boolean[] doorsKnown = new boolean[rooms.length];
        for (int i = 0; i < rooms.length; i++) {
            Arrays.sort(rooms[i]);
            doorsKnown[i] = order.get(i).shownOpened();
            types[i] = switch (order.get(i).getType()) {
                case ENTRANCE -> MapSnapshot.ENTRANCE;
                case PUZZLE -> MapSnapshot.PUZZLE;
                case TRAP -> MapSnapshot.TRAP;
                case CHAMPION -> MapSnapshot.YELLOW;
                case BLOOD -> MapSnapshot.BLOOD;
                case FAIRY -> MapSnapshot.FAIRY;
                default -> MapSnapshot.NORMAL;
            };
        }
        byte[] doors = new byte[MapSnapshot.EDGES];
        for (Door d : Scan.doors) {
            int e = edgeOf(d);
            if (e < 0 || (roomAt[MapSnapshot.edgeA(e)] < 0 && roomAt[MapSnapshot.edgeB(e)] < 0)) continue;
            if (!d.legitShown()) continue;
            doors[e] = switch (d.getType()) {
                case WITHER -> MapSnapshot.DOOR_WITHER;
                case BLOOD -> MapSnapshot.DOOR_BLOOD;
                default -> MapSnapshot.DOOR_NORMAL;
            };
        }
        int puzzles = DungeonScore.puzzleCount;
        List<String> names = puzzles > 0 ? tabPuzzles(puzzles) : List.of();
        int[] pinSlot = new int[names.size()], pinTile = new int[names.size()];
        int n = 0;
        for (int i = 0; i < names.size(); i++) {
            String nm = names.get(i);
            if (nm.equals("???")) continue;
            for (int j = 0; j < rooms.length; j++) {
                Room r = order.get(j);
                if (types[j] != MapSnapshot.PUZZLE || r.getData() == null) continue;
                String rn = r.getData().getName();
                if (rn.equals("Lower Blaze") || rn.equals("Higher Blaze")) rn = "Higher Or Lower";
                if (!rn.equals(nm)) continue;
                pinSlot[n] = i;
                pinTile[n] = rooms[j][0];
                n++;
                break;
            }
        }
        MapVec2i size = DungeonMap.getMapSize();
        return new MapSnapshot(rev, rooms, types, doors, puzzles, Arrays.copyOf(pinSlot, n), Arrays.copyOf(pinTile, n),
                DungeonState.floorNumber(), size == null ? 0 : size.getX(), doorsKnown);
    }

    private static List<String> tabPuzzles(int count) {
        ClientPacketListener conn = Minecraft.getInstance().getConnection();
        if (conn == null) return List.of();
        List<PlayerInfo> infos = new ArrayList<>(conn.getOnlinePlayers());
        infos.sort(TabListParser.PLAYER_ORDER);
        List<String> out = new ArrayList<>();
        boolean in = false;
        for (PlayerInfo info : infos) {
            Component disp = info.getTabListDisplayName();
            if (disp == null) continue;
            String line = ColorUtil.stripColors(disp.getString());
            if (!in) { in = PUZZLES.matcher(line).find(); continue; }
            if (out.size() >= count) break;
            Matcher m = PUZZLE_NAME.matcher(line);
            if (m.find()) out.add(m.group(1));
        }
        return out;
    }

    private static void loop() {
        MapSnapshot cur = null;
        Sampler fresh = null, old = null;
        int myEpoch = epoch;
        long lastPub = 0, seed = System.nanoTime();
        boolean published = false;
        while (true) {
            try {
                if (epoch != myEpoch) { myEpoch = epoch; cur = null; fresh = null; old = null; }
                MapSnapshot next = pending.getAndSet(null);
                if (next != null) {
                    boolean keep = cur != null && fresh != null && next.extends_(cur);
                    Sampler prevFresh = fresh, prevOld = old;
                    fresh = new Sampler(next, seed++);
                    old = null;
                    if (keep) {
                        old = new Sampler(next, seed++);
                        for (Sampler.P p : prevFresh.finished) old.rescore(p);
                        if (prevOld != null && prevFresh.kept < FRESH_MIN) for (Sampler.P p : prevOld.finished) old.rescore(p);
                        if (old.kept == 0) old = null;
                    }
                    cur = next;
                    published = false;
                    if (old != null) { publish(Guess.of(cur.revision, false, old), myEpoch); published = true; lastPub = System.nanoTime(); }
                }
                if (fresh == null || fresh.kept >= TARGET || fresh.tries >= MAX_TRIES || DungeonState.isInBoss()) {
                    if (fresh != null && DungeonState.isInBoss()) { cur = null; fresh = null; old = null; }
                    if (pending.get() == null && epoch == myEpoch) LockSupport.park();
                    continue;
                }
                fresh.batch();
                if (fresh.kept >= FRESH_MIN) old = null;
                long now = System.nanoTime();
                boolean last = fresh.kept >= TARGET || fresh.tries >= MAX_TRIES;
                if ((fresh.kept > 0 || old != null) && (!published || last || now - lastPub >= PUBLISH_MS * 1_000_000L)) {
                    Guess g = old != null ? Guess.of(cur.revision, false, old, fresh) : Guess.of(cur.revision, true, fresh);
                    if (g != null) { g.done = last; publish(g, myEpoch); published = true; lastPub = now; }
                } else if (last) {
                    Guess g = latest.get();
                    if (g != null && !g.done) publish(g.finished(cur.revision), myEpoch);
                }
            } catch (Throwable t) {
                cur = null;
                fresh = null;
                old = null;
                ErrorReport.send("E1243", "Map Guesser", t);
            }
        }
    }

    private static void publish(Guess g, int forEpoch) {
        if (g == null || epoch != forEpoch) return;
        latest.set(g);
        if (epoch != forEpoch) latest.compareAndSet(g, null);
    }
}
