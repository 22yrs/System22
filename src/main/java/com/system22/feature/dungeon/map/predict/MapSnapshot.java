// Rules and numbers from ADM by undonecoffee (github.com/undonecoffee/adm, c2831a8, src/mappred), used with the author's OK.
package com.system22.feature.dungeon.map.predict;

import java.util.Arrays;

public final class MapSnapshot {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    public static final int W = 6, N = 36, EDGES = 60;
    public static final byte NORMAL = 0, ENTRANCE = 1, PUZZLE = 2, TRAP = 3, YELLOW = 4, BLOOD = 5, FAIRY = 6;
    public static final byte DOOR_NONE = 0, DOOR_NORMAL = 1, DOOR_WITHER = 2, DOOR_BLOOD = 3;

    static final int[][] NB = new int[N][];

    static {
        for (int t = 0; t < N; t++) {
            int x = t % W, z = t / W;
            int[] tmp = new int[4];
            int n = 0;
            if (x + 1 < W) tmp[n++] = t + 1;
            if (x > 0) tmp[n++] = t - 1;
            if (z + 1 < W) tmp[n++] = t + W;
            if (z > 0) tmp[n++] = t - W;
            NB[t] = Arrays.copyOf(tmp, n);
        }
    }

    public static int tile(int x, int z) { return z * W + x; }

    public static int edge(int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        if (hi - lo == 1) return (lo / W) * 5 + lo % W;
        return 30 + lo;
    }

    public static int edgeA(int e) { return e < 30 ? (e / 5) * W + e % 5 : e - 30; }

    public static int edgeB(int e) { return e < 30 ? edgeA(e) + 1 : edgeA(e) + W; }

    final long revision;
    final int[][] rooms;
    final byte[] types;
    final byte[] doorKind;
    final int puzzles;
    final Floor floor;
    final boolean column;
    final int[] pinSlot;
    final int[] pinTile;

    final int K;
    final int[] roomAt = new int[N];
    final boolean[] wall = new boolean[EDGES];
    final boolean[] doorIn = new boolean[N];
    final int[] knownBig = new int[5];
    final int[] doorEdges;
    final int ent, entCell, inward;
    final int bloodKnown, fairyKnown;

    public MapSnapshot(long revision, int[][] rooms, byte[] types, byte[] doorKind, int puzzles, int[] pinSlot, int[] pinTile) {
        this(revision, rooms, types, doorKind, puzzles, pinSlot, pinTile, 7, W);
    }

    public MapSnapshot(long revision, int[][] rooms, byte[] types, byte[] doorKind, int puzzles, int[] pinSlot, int[] pinTile,
                       int floorNumber, int mapWidth) {
        this(revision, rooms, types, doorKind, puzzles, pinSlot, pinTile, floorNumber, mapWidth, null);
    }

    public MapSnapshot(long revision, int[][] rooms, byte[] types, byte[] doorKind, int puzzles, int[] pinSlot, int[] pinTile,
                       int floorNumber, int mapWidth, boolean[] doorsKnown) {
        floor = Floor.of(floorNumber);
        column = floor.columnDeadEnds > 0 && mapWidth > floor.w;
        this.revision = revision;
        this.rooms = new int[rooms.length][];
        for (int i = 0; i < rooms.length; i++) this.rooms[i] = rooms[i].clone();
        this.types = types.clone();
        this.doorKind = doorKind.clone();
        this.puzzles = puzzles;
        this.pinSlot = pinSlot.clone();
        this.pinTile = pinTile.clone();
        K = rooms.length;
        Arrays.fill(roomAt, -1);
        int e = -1, blood = -1, fairy = -1;
        for (int i = 0; i < K; i++) {
            for (int t : this.rooms[i]) roomAt[t] = i;
            if (types[i] == ENTRANCE && e < 0) e = i;
            if (types[i] == BLOOD && blood < 0) blood = i;
            if (types[i] == FAIRY && fairy < 0) fairy = i;
            int s = Sampler.shapeOf(this.rooms[i]);
            if (s < 5) knownBig[s]++;
        }
        ent = e;
        bloodKnown = blood;
        fairyKnown = fairy;
        entCell = e >= 0 ? this.rooms[e][0] : -1;
        int n = 0, in = -1;
        for (int d = 0; d < EDGES; d++) if (this.doorKind[d] != DOOR_NONE) n++;
        doorEdges = new int[n];
        n = 0;
        for (int d = 0; d < EDGES; d++) {
            if (this.doorKind[d] == DOOR_NONE) continue;
            doorEdges[n++] = d;
            int a = edgeA(d), b = edgeB(d);
            if (roomAt[a] < 0) doorIn[a] = true;
            if (roomAt[b] < 0) doorIn[b] = true;
            if (in < 0 && entCell >= 0 && (a == entCell || b == entCell)) in = a == entCell ? b : a;
        }
        inward = in;
        for (int t = 0; t < N; t++) {
            for (int u : NB[t]) {
                if (u < t) continue;
                int ra = roomAt[t], rb = roomAt[u];
                boolean wa = ra >= 0 && (doorsKnown == null || doorsKnown[ra]), wb = rb >= 0 && (doorsKnown == null || doorsKnown[rb]);
                if ((wa || wb) && ra != rb && this.doorKind[edge(t, u)] == DOOR_NONE) wall[edge(t, u)] = true;
            }
        }
    }

    public boolean usable() { return ent >= 0 && inward >= 0 && puzzles > 0 && rooms[ent].length == 1; }

    public long revision() { return revision; }

    boolean extends_(MapSnapshot old) {
        if (old == null || old.puzzles != puzzles || old.floor != floor || old.column != column) return false;
        for (int i = 0; i < old.K; i++) {
            int[] ts = old.rooms[i];
            int j = roomAt[ts[0]];
            if (j < 0 || rooms[j].length != ts.length || types[j] != old.types[i]) return false;
            for (int t : ts) if (roomAt[t] != j) return false;
        }
        for (int d = 0; d < EDGES; d++) if (old.doorKind[d] != DOOR_NONE && old.doorKind[d] != doorKind[d]) return false;
        outer:
        for (int i = 0; i < old.pinSlot.length; i++) {
            for (int j = 0; j < pinSlot.length; j++) if (pinSlot[j] == old.pinSlot[i] && pinTile[j] == old.pinTile[i]) continue outer;
            return false;
        }
        return true;
    }

    boolean sameAs(MapSnapshot o) {
        if (o == null || o.floor != floor || o.column != column || o.puzzles != puzzles || o.K != K || !Arrays.equals(o.doorKind, doorKind) || !Arrays.equals(o.wall, wall) || !Arrays.equals(o.types, types)
                || !Arrays.equals(o.roomAt, roomAt) || !Arrays.equals(o.pinSlot, pinSlot) || !Arrays.equals(o.pinTile, pinTile)) return false;
        return true;
    }
}
