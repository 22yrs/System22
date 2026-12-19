// Rules and numbers from ADM by undonecoffee (github.com/undonecoffee/adm, c2831a8, src/mappred), used with the author's OK.
package com.system22.feature.dungeon.map.predict;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import static com.system22.feature.dungeon.map.predict.MapSnapshot.*;

public final class Sampler {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    static final int[][] MIXES = {
        {1, 2, 1, 1, 2, 496}, {2, 1, 1, 2, 1, 375}, {1, 2, 0, 2, 2, 366}, {2, 1, 2, 1, 1, 299}, {1, 2, 2, 0, 2, 212},
        {2, 2, 1, 2, 0, 135}, {2, 0, 2, 1, 2, 115}, {2, 0, 1, 2, 2, 114}, {1, 2, 1, 2, 1, 71}, {2, 2, 2, 1, 0, 63},
        {1, 1, 2, 1, 2, 57}, {1, 1, 1, 2, 2, 49}, {1, 2, 2, 1, 1, 42}, {2, 1, 2, 2, 0, 25}, {2, 0, 2, 2, 1, 23},
        {0, 1, 2, 2, 1, 14}, {1, 1, 2, 2, 1, 10}, {0, 0, 2, 2, 2, 7}, {0, 2, 1, 2, 2, 5}, {0, 2, 2, 2, 0, 4},
        {0, 2, 2, 1, 2, 3}, {1, 2, 2, 2, 0, 1}};
    static final double[] MIX_RATE = {
        0.000146641, 0.000183419, 0.000168415, 0.000169566, 0.000142038, 0.000217853, 0.000134868, 0.000171964,
        0.0000880279, 0.000201344, 0.0000642913, 0.0000680194, 0.0000720673, 0.0000896165, 0.0000747073,
        0.000270991, 0.0000309437, 0.000240711, 0.0000265031, 0.000294645, 0.0000245930, 0.0000390623};
    static final double BETA = 0.5, MU = 0.2;
    static final int BATCH = 200;
    static final int BIG = 0, NORM = 1, PUZ = 2, TRP = 3, YEL = 4, BLD = 5, FRY = 6, RARE = 7, CLASSES = 8;
    static final double[] SIDE_BETA = new double[5];
    static final int[][][] SPOTS = new int[5][][];
    static final double[] FACT = new double[40];

    static {
        for (int i = 0; i < 5; i++) SIDE_BETA[i] = Math.exp(-BETA * i);
        FACT[0] = 1;
        for (int i = 1; i < FACT.length; i++) FACT[i] = FACT[i - 1] * i;
        List<List<int[]>> out = new ArrayList<>();
        for (int i = 0; i < 5; i++) out.add(new ArrayList<>());
        for (int z = 0; z < W; z++) {
            for (int x = 0; x < W; x++) {
                for (int k = 0; k < 3; k++) {
                    int len = k + 2;
                    if (x + len <= W) { int[] s = new int[len]; for (int i = 0; i < len; i++) s[i] = z * W + x + i; out.get(k).add(s); }
                    if (z + len <= W) { int[] s = new int[len]; for (int i = 0; i < len; i++) s[i] = (z + i) * W + x; out.get(k).add(s); }
                }
                if (x + 1 < W && z + 1 < W) {
                    int[] sq = {z * W + x, z * W + x + 1, (z + 1) * W + x, (z + 1) * W + x + 1};
                    out.get(3).add(sq);
                    for (int drop = 1; drop < 4; drop++) {
                        int[] l = new int[3];
                        int n = 0;
                        for (int i = 0; i < 4; i++) if (i != drop) l[n++] = sq[i];
                        out.get(4).add(l);
                    }
                }
            }
        }
        for (int i = 0; i < 5; i++) SPOTS[i] = out.get(i).toArray(new int[0][]);
    }

    static int shapeOf(int[] tiles) {
        int n = tiles.length;
        if (n == 1) return 5;
        boolean sameX = true, sameZ = true;
        for (int t : tiles) {
            if (t % W != tiles[0] % W) sameX = false;
            if (t / W != tiles[0] / W) sameZ = false;
        }
        boolean line = sameX || sameZ;
        return switch (n) { case 2 -> 0; case 3 -> line ? 1 : 4; default -> line ? 2 : 3; };
    }

    static final class P {
        int[] owner;
        int[][] rooms;
        int[] shape;
        boolean[] shownRoom;
        int mix;
        boolean[] inT;
        int[] parent, depth, rdist, rentry;
        boolean[] entered;
        double[] side;
        int sideCount;
        double w;
        boolean done;

        static P pooled() {
            P p = new P();
            p.inT = new boolean[N]; p.parent = new int[N]; p.depth = new int[N]; p.rdist = new int[N];
            p.rentry = new int[N]; p.entered = new boolean[N]; p.side = new double[N * 4];
            return p;
        }

        void copyInto(P p, double nw) {
            p.owner = owner; p.rooms = rooms; p.shape = shape; p.shownRoom = shownRoom; p.mix = mix;
            System.arraycopy(inT, 0, p.inT, 0, N); System.arraycopy(parent, 0, p.parent, 0, N);
            System.arraycopy(depth, 0, p.depth, 0, N); System.arraycopy(rdist, 0, p.rdist, 0, N);
            System.arraycopy(rentry, 0, p.rentry, 0, N); System.arraycopy(entered, 0, p.entered, 0, N);
            System.arraycopy(side, 0, p.side, 0, N * 4);
            p.sideCount = sideCount; p.w = nw; p.done = done;
        }

        P keep() {
            P p = new P();
            p.owner = owner; p.rooms = rooms; p.shape = shape; p.mix = mix; p.w = w;
            p.parent = parent.clone(); p.depth = depth.clone(); p.rentry = Arrays.copyOf(rentry, rooms.length);
            return p;
        }
    }

    private static final int[][] ONE = new int[N][];

    static {
        for (int t = 0; t < N; t++) ONE[t] = new int[]{t};
    }

    final MapSnapshot v;
    private final Floor f;
    private final SplittableRandom rnd;
    private final double[] mixW;
    private double mixTotal;
    private final double[] sideMu = new double[N];
    private final int[] keyOfKnownPuzzles;
    private final int[] pinSlot, pinTile;
    private final int[] colTiles, colSide;

    final double[][] tally = new double[N][CLASSES];
    final double[] pairs = new double[EDGES * EDGES];
    final double[] onPath = new double[EDGES];
    double weight;
    int kept;
    long tries;
    final List<P> finished = new ArrayList<>();
    boolean keepFinished = true;

    private final double[] per = new double[N];
    private final double[] optQ = new double[N * 4];
    private final int[] optU = new int[N * 4], optY = new int[N * 4];
    private final int[] queue = new int[N];

    public Sampler(MapSnapshot view, long seed) {
        this.v = view;
        this.f = view.floor;
        this.rnd = new SplittableRandom(seed);
        mixW = new double[f.mixes.length];
        for (int i = 0; i < mixW.length; i++) {
            double m = 1.0;
            for (int s = 0; s < 5; s++) for (int j = 0; j < v.knownBig[s]; j++) m *= (f.mixes[i][s] - j);
            mixW[i] = m > 0 ? f.mixes[i][5] / f.rates[i] * m : 0.0;
            mixTotal += mixW[i];
        }
        colTiles = new int[v.column ? f.h : 0];
        colSide = new int[colTiles.length];
        for (int k = 0; k < colTiles.length; k++) {
            int c = k * W + f.w;
            colTiles[k] = c;
            int e = edge(c - 1, c);
            colSide[k] = v.roomAt[c] >= 0 || v.doorKind[e] != DOOR_NONE ? 1 : v.wall[e] ? 0 : -1;
        }
        int[] slot = new int[v.pinSlot.length], tile = new int[v.pinSlot.length];
        int pins = 0;
        for (int i = 0; i < v.pinSlot.length; i++) {
            if (!f.main[v.pinTile[i]]) continue;
            slot[pins] = v.pinSlot[i];
            tile[pins++] = v.pinTile[i];
        }
        pinSlot = Arrays.copyOf(slot, pins);
        pinTile = Arrays.copyOf(tile, pins);
        int ex = v.entCell % W, ez = v.entCell / W;
        for (int t = 0; t < N; t++) sideMu[t] = Math.exp(-MU * (Math.abs(t % W - ex) + Math.abs(t / W - ez)));
        int n = 0;
        for (int i = 0; i < v.K; i++) if (v.types[i] == PUZZLE) n++;
        keyOfKnownPuzzles = new int[n];
        n = 0;
        for (int i = 0; i < v.K; i++) if (v.types[i] == PUZZLE) keyOfKnownPuzzles[n++] = key(v.rooms[i][0]);
    }

    static int key(int t) { return (t % W) * W + t / W; }

    public int kept() { return kept; }

    public long tries() { return tries; }

    public void run(int keep, long maxTries) {
        while (kept < keep && tries < maxTries) batch();
    }

    private final int[] todo = new int[8], fit = new int[80], sOwner = new int[N], sShape = new int[N];
    private final int[][] sRooms = new int[N][];
    private final boolean[] sShown = new boolean[N];
    private P[] poolA, poolB;
    private final int[] posIdx = new int[BATCH];

    private boolean fresh(P p) {
        double r0 = rnd.nextDouble() * mixTotal;
        int mi = 0;
        while (r0 > mixW[mi] && mi < mixW.length - 1) { r0 -= mixW[mi]; mi++; }
        int nt = 0;
        for (int s = 0; s < 5; s++) for (int j = v.knownBig[s]; j < f.mixes[mi][s]; j++) todo[nt++] = s;
        for (int i = nt - 1; i > 0; i--) { int j = rnd.nextInt(i + 1); int x = todo[i]; todo[i] = todo[j]; todo[j] = x; }
        int[] owner = sOwner, shape = sShape;
        int[][] rooms = sRooms;
        System.arraycopy(v.roomAt, 0, owner, 0, N);
        int nr = v.K;
        for (int i = 0; i < v.K; i++) { rooms[i] = v.rooms[i]; shape[i] = shapeOf(v.rooms[i]); }
        double wt = 1.0;
        for (int k = 0; k < nt; k++) {
            int s = todo[k];
            int[][] spots = f.spots[s];
            int nf = 0;
            for (int i = 0; i < spots.length; i++) {
                int[] sp = spots[i];
                boolean ok = true;
                int di = 0;
                for (int t : sp) {
                    if (owner[t] >= 0) { ok = false; break; }
                    if (v.doorIn[t]) di++;
                }
                if (ok && di <= 1) fit[nf++] = i;
            }
            if (nf == 0) return false;
            wt *= (double) nf / spots.length;
            int[] sp = spots[fit[rnd.nextInt(nf)]];
            for (int t : sp) owner[t] = nr;
            rooms[nr] = sp;
            shape[nr] = s;
            nr++;
        }
        for (int t = 0; t < N; t++) {
            if (owner[t] < 0 && f.main[t]) { owner[t] = nr; rooms[nr] = ONE[t]; shape[nr] = 5; nr++; }
        }
        Arrays.fill(sShown, 0, nr, false);
        for (int r = 0; r < nr; r++) for (int t : rooms[r]) if (v.doorIn[t] || v.roomAt[t] >= 0) { sShown[r] = true; break; }
        int e = v.entCell;
        Arrays.fill(p.entered, false);
        p.entered[owner[e]] = true;
        p.owner = owner; p.rooms = rooms; p.shownRoom = sShown;
        if (!allowed(p, e, v.inward)) return false;
        p.owner = owner.clone();
        p.rooms = Arrays.copyOf(rooms, nr);
        p.shape = Arrays.copyOf(shape, nr);
        p.shownRoom = Arrays.copyOf(sShown, nr);
        p.mix = mi;
        Arrays.fill(p.inT, false); Arrays.fill(p.parent, -1); Arrays.fill(p.depth, 0); Arrays.fill(p.rdist, 0);
        Arrays.fill(p.rentry, -1); Arrays.fill(p.side, 0.0);
        p.sideCount = 0;
        p.done = false;
        p.w = wt;
        p.inT[e] = true; p.rentry[p.owner[e]] = e;
        add(p, e, v.inward);
        return true;
    }

    private boolean allowed(P p, int u, int y) {
        if (v.wall[edge(u, y)]) return false;
        int s = p.owner[y];
        if (s == p.owner[u] || !p.shownRoom[s]) return true;
        for (int c : p.rooms[s]) {
            for (int x : f.nb[c]) {
                int rx = p.owner[x];
                if (rx == s || !p.entered[rx] || (c == y && x == u)) continue;
                if (v.doorKind[edge(c, x)] != DOOR_NONE) return false;
            }
        }
        return true;
    }

    private void add(P p, int u, int y) {
        int r = p.owner[y];
        p.inT[y] = true; p.parent[y] = u; p.depth[y] = p.depth[u] + 1; p.entered[r] = true; p.rentry[r] = y; p.rdist[y] = 0;
        int n = 0;
        queue[n++] = y;
        for (int i = 0; i < n; i++) {
            int a = queue[i];
            for (int b : f.nb[a]) {
                if (p.owner[b] == r && !p.inT[b]) {
                    p.inT[b] = true; p.parent[b] = a; p.depth[b] = p.depth[a] + 1; p.rdist[b] = p.rdist[a] + 1; queue[n++] = b;
                }
            }
        }
        double[] side = p.side;
        for (int i = 0; i < n; i++) {
            for (int slot : f.sideSlot[queue[i]]) if (side[slot] > 0) { side[slot] = 0; p.sideCount--; }
        }
        int e = v.entCell;
        for (int i = 0; i < n; i++) {
            int t = queue[i];
            if (t == e) continue;
            int[] nb = f.nb[t];
            for (int j = 0; j < nb.length; j++) {
                int yy = nb[j];
                if (p.inT[yy]) continue;
                if (side[t * 4 + j] <= 0) p.sideCount++;
                side[t * 4 + j] = SIDE_BETA[Math.min(p.rdist[t], 4)] * sideMu[yy];
            }
        }
    }

    private void grow(P p) {
        if (p.sideCount == 0) { p.done = true; return; }
        double[] side = p.side;
        int nr = p.rooms.length;
        Arrays.fill(per, 0, nr, 0.0);
        for (int t = 0; t < N; t++) {
            int base = t * 4;
            for (int j = 0; j < f.nb[t].length; j++) if (side[base + j] > 0) per[p.owner[t]] += side[base + j];
        }
        double z = 0;
        for (int r = 0; r < nr; r++) if (per[r] > 0) z += Math.sqrt(per[r]);
        int no = 0;
        double c = 0;
        for (int t = 0; t < N; t++) {
            int base = t * 4;
            int[] nb = f.nb[t];
            for (int j = 0; j < nb.length; j++) {
                double x = side[base + j];
                if (x <= 0 || !allowed(p, t, nb[j])) continue;
                double s = per[p.owner[t]];
                double q = x / Math.sqrt(s) / z;
                optQ[no] = q; optU[no] = t; optY[no] = nb[j]; no++;
                c += q;
            }
        }
        if (c <= 0) { p.w = 0.0; return; }
        p.w *= c;
        double r = rnd.nextDouble() * c;
        int k = 0;
        for (; k < no - 1; k++) {
            if (r < optQ[k]) break;
            r -= optQ[k];
        }
        add(p, optU[k], optY[k]);
    }

    public void batch() {
        if (poolA == null) {
            poolA = new P[BATCH];
            poolB = new P[BATCH];
            for (int i = 0; i < BATCH; i++) { poolA[i] = P.pooled(); poolB[i] = P.pooled(); }
        }
        P[] ps = poolA;
        int got = 0;
        for (int i = 0; i < BATCH; i++) {
            tries++;
            if (fresh(ps[got])) got++;
        }
        if (got == 0) return;
        for (int i = got; i < BATCH; i++) ps[rnd.nextInt(got)].copyInto(ps[i], 0.0);
        for (int it = 0; it < N; it++) {
            if (resample(ps, poolB)) { P[] x = poolA; poolA = poolB; poolB = x; ps = poolA; }
            boolean alive = false;
            for (P p : ps) {
                if (p.w > 0 && !p.done) { grow(p); alive = true; }
            }
            if (!alive) break;
        }
        for (P p : ps) {
            if (p.w <= 0) continue;
            boolean all = true;
            for (int t = 0; t < N; t++) if (f.main[t] && !p.inT[t]) { all = false; break; }
            if (all && finish(p, p.w) && keepFinished) finished.add(p.keep());
        }
    }

    private boolean resample(P[] ps, P[] out) {
        int m = ps.length;
        double a = 0, b = 0;
        for (P p : ps) { a += p.w; b += p.w * p.w; }
        if (b <= 0 || a * a / b >= m / 2.0) return false;
        int np = 0;
        for (int i = 0; i < m; i++) if (ps[i].w > 0) posIdx[np++] = i;
        double step = a / m, u = rnd.nextDouble() * step, acc = 0;
        int i = 0;
        for (int k = 0; k < m; k++) {
            double target = u + k * step;
            while (acc + ps[posIdx[i]].w < target && i < np - 1) { acc += ps[posIdx[i]].w; i++; }
            ps[posIdx[i]].copyInto(out[k], step);
        }
        return true;
    }

    boolean finish(P p, double pw) {
        int[] owner = p.owner, par = p.parent;
        int nr = p.rooms.length;
        for (int d : v.doorEdges) {
            int a = edgeA(d), b = edgeB(d);
            if (f.main[a] && f.main[b] && par[a] != b && par[b] != a) return false;
        }
        int[] deg = new int[nr], rpar = new int[nr], rent = new int[nr];
        Arrays.fill(rpar, -1);
        Arrays.fill(rent, -1);
        for (int t = 0; t < N; t++) {
            if (!f.main[t]) continue;
            int u = par[t];
            if (u < 0) { rent[owner[t]] = t; continue; }
            if (owner[u] != owner[t]) { deg[owner[u]]++; deg[owner[t]]++; rpar[owner[t]] = owner[u]; rent[owner[t]] = t; }
        }
        int entR = owner[v.entCell];
        boolean[] dead = new boolean[nr];
        int nDead = 0;
        for (int r = 0; r < nr; r++) if (r != entR && p.shape[r] == 5 && deg[r] == 1) { dead[r] = true; nDead++; }
        int[] known = new int[4];
        int inColumn = 0;
        for (int i = 0; i < v.K; i++) {
            byte ty = v.types[i];
            if (!f.main[v.rooms[i][0]]) {
                if (ty != PUZZLE) return false;
                inColumn++;
                continue;
            }
            boolean isDead = dead[i];
            boolean special = ty == PUZZLE || ty == TRAP || ty == YELLOW;
            if ((special || ty == BLOOD) && !isDead) return false;
            if (ty == FAIRY && isDead) return false;
            if (isDead && ty == NORMAL) {
                if (v.puzzles < 5) return false;
                known[3]++;
            }
            if (isDead && special) known[ty == TRAP ? 0 : ty == YELLOW ? 1 : 2]++;
        }
        int P = v.puzzles, d = nDead - 1, trap = f.trap ? 1 : 0, specials = P + trap + 1;
        int c = v.column && specials <= f.columnDeadEnds ? Math.max(0, specials - d) : 0;
        int rares = d + c - specials;
        if (rares < 0 || rares > f.maxRares || (rares > 0 && P < 5) || inColumn > c) return false;
        int[] need = {trap, 1, P - c, rares};
        int[] left = new int[4];
        int m = 0;
        for (int i = 0; i < 4; i++) { left[i] = need[i] - known[i]; if (left[i] < 0) return false; m += left[i]; }
        int nU = 0;
        for (int r = v.K; r < nr; r++) if (dead[r]) nU++;
        int[] deadU = new int[nU];
        nU = 0;
        for (int r = v.K; r < nr; r++) if (dead[r]) deadU[nU++] = r;
        if (nU - (v.bloodKnown >= 0 ? 0 : 1) != m) return false;

        List<double[]> opts = new ArrayList<>();
        List<int[]> optPaths = new ArrayList<>();
        List<double[]> optColumns = new ArrayList<>();
        int[][] parSets = insides(p);
        for (int si = 0; si < parSets.length; si += 2) {
            int[] parv = parSets[si], dep = parSets[si + 1];
            double q = insideQ[si / 2];
            int nall = 0, first = opts.size();
            for (int b = 0; b < nr; b++) {
                if (!dead[b]) continue;
                int t = p.rooms[b][0];
                if (dep[t] != f.walk && dep[t] != f.walk + 1) continue;
                int back = t;
                for (int i = 0; i < f.back; i++) back = parv[back];
                int fr = owner[back];
                if (fr == entR || p.shape[fr] != 5) continue;
                nall++;
                if (b < v.K && v.types[b] != BLOOD) continue;
                if (fr < v.K && v.types[fr] != FAIRY) continue;
                if (v.bloodKnown >= 0 && b != v.bloodKnown) continue;
                if (v.fairyKnown >= 0 && fr != v.fairyKnown) continue;
                int[] path = pathDoors(p, b, rpar, rent);
                if (path == null) continue;
                double[] column = null;
                double fit = 1;
                if (v.column) {
                    column = new double[colTiles.length];
                    fit = column(p, deg, entR, fr, c, column);
                    if (fit <= 0) continue;
                }
                opts.add(new double[]{b, fr, q * fit});
                optPaths.add(path);
                optColumns.add(column);
            }
            for (int i = first; i < opts.size(); i++) opts.get(i)[2] /= nall;
        }
        if (opts.isEmpty()) return false;
        double slotsAll = FACT[d] / (FACT[need[0]] * FACT[need[1]] * FACT[need[2]] * FACT[need[3]]);
        double total = 0;
        int no = opts.size();
        double[] wq = new double[no];
        double[][][] dists = new double[no][][];
        int[][] slotsOf = new int[no][];
        for (int i = 0; i < no; i++) {
            int b = (int) opts.get(i)[0];
            int[] slots = new int[m];
            int n = 0;
            for (int r : deadU) if (r != b && n < m) slots[n++] = r;
            if (n != m) continue;
            double[][] dist = new double[m][4];
            double cnt = assign(p, slots, left, dist);
            if (cnt == 0) continue;
            wq[i] = pw * opts.get(i)[2] * cnt / slotsAll;
            dists[i] = dist;
            slotsOf[i] = slots;
            total += wq[i];
        }
        if (total <= 0) return false;
        kept++;
        weight += total;
        for (int i = 0; i < no; i++) {
            if (wq[i] <= 0) continue;
            double q = wq[i];
            int b = (int) opts.get(i)[0], fr = (int) opts.get(i)[1];
            int[] path = optPaths.get(i);
            for (int k = 0; k < path.length; k++) {
                onPath[path[k]] += q;
                if (k + 1 < path.length) pairs[path[k] * EDGES + path[k + 1]] += q;
            }
            int[] slots = slotsOf[i];
            double[][] dist = dists[i];
            double[] column = optColumns.get(i);
            for (int k = 0; k < colTiles.length; k++) tally[colTiles[k]][PUZ] += q * column[k];
            for (int t = 0; t < N; t++) {
                if (v.roomAt[t] >= 0 || !f.main[t]) continue;
                int r = owner[t];
                double[] row = tally[t];
                if (p.shape[r] != 5) { row[BIG] += q; continue; }
                if (r == b) { row[BLD] += q; continue; }
                if (r == fr) { row[FRY] += q; continue; }
                int si = -1;
                for (int k = 0; k < slots.length; k++) if (slots[k] == r) { si = k; break; }
                if (si < 0) { row[NORM] += q; continue; }
                row[TRP] += q * dist[si][0];
                row[YEL] += q * dist[si][1];
                row[PUZ] += q * dist[si][2];
                row[RARE] += q * dist[si][3];
            }
        }
        return true;
    }

    private double column(P p, int[] deg, int entR, int fr, int rooms, double[] chance) {
        boolean[] ok = new boolean[colTiles.length];
        int eligible = 0, forced = 0, free = 0;
        for (int k = 0; k < colTiles.length; k++) {
            int r = p.owner[colTiles[k] - 1];
            ok[k] = r != entR && r != fr && (r >= v.K || v.types[r] == NORMAL) && (p.shape[r] != 5 || deg[r] >= 2);
            if (ok[k]) eligible++;
            if (colSide[k] == 1) {
                if (!ok[k]) return 0;
                forced++;
            } else if (colSide[k] == -1 && ok[k]) free++;
        }
        if (rooms > eligible || forced > rooms || rooms - forced > free) return 0;
        for (int k = 0; k < colTiles.length; k++) {
            if (v.roomAt[colTiles[k]] >= 0) continue;
            if (colSide[k] == 1) chance[k] = 1;
            else if (colSide[k] == -1 && ok[k]) chance[k] = (double) (rooms - forced) / free;
        }
        return choose(free, rooms - forced) / choose(eligible, rooms);
    }

    private static double choose(int n, int k) { return FACT[n] / (FACT[k] * FACT[n - k]); }

    private double[] insideQ = new double[1];

    private int[][] insides(P p) {
        int n2 = 0;
        for (int s : p.shape) if (s == 3) n2++;
        if (n2 == 0) {
            insideQ = new double[]{1.0};
            return new int[][]{p.parent, p.depth};
        }
        int sets = 1;
        for (int i = 0; i < n2; i++) sets *= 4;
        int[][] out = new int[sets * 2][];
        insideQ = new double[sets];
        int[][] opt = new int[n2 * 4][];
        double[] oq = {3 / 8.0, 3 / 8.0, 1 / 8.0, 1 / 8.0};
        int k = 0;
        for (int r = 0; r < p.shape.length; r++) {
            if (p.shape[r] != 3) continue;
            int vv = p.rentry[r];
            int a = -1, b = -1;
            for (int t : f.nb[vv]) if (p.owner[t] == r) { if (a < 0) a = t; else b = t; }
            int dd = -1;
            for (int t : p.rooms[r]) if (t != vv && t != a && t != b) dd = t;
            opt[k * 4] = new int[]{a, vv, b, vv, dd, a};
            opt[k * 4 + 1] = new int[]{a, vv, b, vv, dd, b};
            opt[k * 4 + 2] = new int[]{a, vv, dd, a, b, dd};
            opt[k * 4 + 3] = new int[]{b, vv, dd, b, a, dd};
            k++;
        }
        for (int s = 0; s < sets; s++) {
            int[] par = p.parent.clone();
            double q = 1.0;
            int code = s;
            for (int j = 0; j < n2; j++) {
                int o = code % 4;
                code /= 4;
                q *= oq[o];
                int[] st = opt[j * 4 + o];
                for (int i = 0; i < st.length; i += 2) par[st[i]] = st[i + 1];
            }
            int[] dep = new int[N];
            Arrays.fill(dep, -1);
            dep[v.entCell] = 0;
            for (int c = 0; c < N; c++) if (f.main[c]) depthOf(par, dep, c);
            out[s * 2] = par;
            out[s * 2 + 1] = dep;
            insideQ[s] = q;
        }
        return out;
    }

    private static int depthOf(int[] par, int[] dep, int c) {
        int n = 0, x = c;
        while (dep[x] < 0) { n++; x = par[x]; }
        int base = dep[x];
        x = c;
        for (int i = n; i > 0; i--) { dep[x] = base + i; x = par[x]; }
        return dep[c];
    }

    private int[] pathDoors(P p, int b, int[] rpar, int[] rent) {
        int[] rs = new int[N];
        int n = 0;
        for (int r = b; r >= 0; r = rpar[r]) rs[n++] = r;
        int[] edges = new int[n - 1];
        for (int i = n - 2, k = 0; i >= 0; i--, k++) {
            int t = rent[rs[i]];
            edges[k] = edge(t, p.parent[t]);
        }
        for (int dIdx : v.doorEdges) {
            byte kind = v.doorKind[dIdx];
            int at = -1;
            for (int k = 0; k < edges.length; k++) if (edges[k] == dIdx) { at = k; break; }
            byte want = at < 0 ? DOOR_NORMAL : at == 0 ? DOOR_NORMAL : at == edges.length - 1 ? DOOR_BLOOD : DOOR_WITHER;
            if (kind != want) return null;
        }
        return edges;
    }

    private double assign(P p, int[] slots, int[] left, double[][] dist) {
        int m = slots.length;
        if (pinSlot.length == 0) {
            if (m == 0) return 1;
            double cnt = FACT[m] / (FACT[left[0]] * FACT[left[1]] * FACT[left[2]] * FACT[left[3]]);
            for (int i = 0; i < m; i++) for (int c = 0; c < 4; c++) dist[i][c] = (double) left[c] / m;
            return cnt;
        }
        int np = left[2], rest = m - np;
        double ways = FACT[rest] / (FACT[left[0]] * FACT[left[1]] * FACT[left[3]]);
        int[] keys = new int[m];
        for (int i = 0; i < m; i++) keys[i] = key(p.rooms[slots[i]][0]);
        int[] pinKey = new int[pinSlot.length];
        for (int i = 0; i < pinKey.length; i++) pinKey[i] = key(pinTile[i]);
        int[] inPuzzle = new int[m];
        int valid = 0;
        for (int mask = 0; mask < (1 << m); mask++) {
            if (Integer.bitCount(mask) != np) continue;
            boolean ok = true;
            for (int i = 0; i < pinKey.length && ok; i++) {
                int below = 0;
                for (int k : keyOfKnownPuzzles) if (k < pinKey[i]) below++;
                for (int j = 0; j < m; j++) if ((mask >> j & 1) != 0 && keys[j] < pinKey[i]) below++;
                ok = below == pinSlot[i];
            }
            if (!ok) continue;
            valid++;
            for (int j = 0; j < m; j++) if ((mask >> j & 1) != 0) inPuzzle[j]++;
        }
        if (valid == 0) return 0;
        for (int j = 0; j < m; j++) {
            double pz = (double) inPuzzle[j] / valid;
            dist[j][2] = pz;
            double other = 1 - pz;
            for (int c : new int[]{0, 1, 3}) dist[j][c] = rest > 0 ? other * left[c] / rest : 0;
        }
        return valid * ways;
    }

    public Guess result() {
        return Guess.of(v.revision, true, this);
    }

    boolean rescore(P old) {
        int nr = old.rooms.length;
        int[] newId = new int[nr];
        Arrays.fill(newId, -1);
        int added = 0;
        for (int j = 0; j < v.K; j++) {
            int[] ts = v.rooms[j];
            int r = old.owner[ts[0]];
            if (r < 0) {
                if (f.main[ts[0]]) return false;
                added++;
                continue;
            }
            if (old.rooms[r].length != ts.length || newId[r] >= 0) return false;
            for (int t : ts) if (old.owner[t] != r) return false;
            newId[r] = j;
        }
        int next = v.K;
        for (int r = 0; r < nr; r++) if (newId[r] < 0) newId[r] = next++;
        P p = new P();
        p.owner = new int[N];
        p.rooms = new int[nr + added][];
        p.shape = new int[nr + added];
        p.rentry = new int[nr + added];
        for (int t = 0; t < N; t++) p.owner[t] = old.owner[t] < 0 ? -1 : newId[old.owner[t]];
        for (int r = 0; r < nr; r++) {
            int n = newId[r];
            p.rooms[n] = old.rooms[r];
            p.shape[n] = old.shape[r];
            p.rentry[n] = old.rentry[r];
            if (n >= v.K && old.shape[r] != 5) {
                int di = 0;
                for (int t : old.rooms[r]) if (v.doorIn[t]) di++;
                if (di > 1) return false;
            }
        }
        for (int j = 0; j < v.K; j++) {
            if (p.rooms[j] != null) continue;
            p.rooms[j] = v.rooms[j];
            p.shape[j] = 5;
            p.rentry[j] = -1;
            p.owner[v.rooms[j][0]] = j;
        }
        for (int t = 0; t < N; t++) {
            int u = old.parent[t];
            if (u >= 0 && p.owner[u] != p.owner[t] && v.wall[edge(t, u)]) return false;
        }
        p.parent = old.parent;
        p.depth = old.depth;
        p.mix = old.mix;
        p.w = old.w;
        if (!finish(p, old.w)) return false;
        if (keepFinished) finished.add(p);
        return true;
    }
}
