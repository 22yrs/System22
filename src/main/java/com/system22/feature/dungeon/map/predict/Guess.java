// Rules and numbers from ADM by undonecoffee (github.com/undonecoffee/adm, c2831a8, src/mappred), used with the author's OK.
package com.system22.feature.dungeon.map.predict;

import static com.system22.feature.dungeon.map.predict.MapSnapshot.EDGES;
import static com.system22.feature.dungeon.map.predict.MapSnapshot.N;

public final class Guess {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    public static final int BIG = 0, NORMAL = 1, PUZZLE = 2, TRAP = 3, YELLOW = 4, BLOOD = 5, FAIRY = 6, RARE = 7;

    private final long revision;
    private final int kept;
    private final boolean fresh;
    boolean done;
    private final double[][] tiles = new double[N][];
    private final double[] onPath = new double[EDGES];
    private final double[] pairs = new double[EDGES * EDGES];

    private Guess(long revision, int kept, boolean fresh) {
        this.revision = revision;
        this.kept = kept;
        this.fresh = fresh;
    }

    static Guess of(long revision, boolean fresh, Sampler... parts) {
        double weight = 0;
        int kept = 0;
        for (Sampler s : parts) if (s != null) { weight += s.weight; kept += s.kept; }
        if (weight <= 0) return null;
        Guess g = new Guess(revision, kept, fresh);
        Sampler any = null;
        for (Sampler s : parts) if (s != null) { any = s; break; }
        for (int t = 0; t < N; t++) {
            if (any.v.roomAt[t] >= 0) continue;
            double[] row = new double[Sampler.CLASSES];
            for (Sampler s : parts) if (s != null) for (int c = 0; c < row.length; c++) row[c] += s.tally[t][c];
            for (int c = 0; c < row.length; c++) row[c] /= weight;
            g.tiles[t] = row;
        }
        for (Sampler s : parts) {
            if (s == null) continue;
            for (int e = 0; e < EDGES; e++) g.onPath[e] += s.onPath[e] / weight;
            for (int i = 0; i < g.pairs.length; i++) g.pairs[i] += s.pairs[i] / weight;
        }
        return g;
    }

    Guess finished(long forRevision) {
        Guess g = new Guess(forRevision, kept, fresh);
        System.arraycopy(tiles, 0, g.tiles, 0, N);
        System.arraycopy(onPath, 0, g.onPath, 0, EDGES);
        System.arraycopy(pairs, 0, g.pairs, 0, pairs.length);
        g.done = true;
        return g;
    }

    public long revision() { return revision; }

    public int kept() { return kept; }

    public boolean fresh() { return fresh; }
    public boolean done() { return done; }

    public double chance(int tile, int kind) {
        double[] row = tiles[tile];
        return row == null ? 0 : row[kind];
    }

    public boolean guessed(int tile) { return tiles[tile] != null; }

    public double onPath(int edge) { return onPath[edge]; }

    public double[] nextAfter(int edge) {
        double[] out = new double[EDGES];
        double tot = 0;
        for (int e = 0; e < EDGES; e++) tot += pairs[edge * EDGES + e];
        if (tot <= 0) return out;
        for (int e = 0; e < EDGES; e++) out[e] = pairs[edge * EDGES + e] / tot;
        return out;
    }
}
