// Rules and numbers from ADM by undonecoffee (github.com/undonecoffee/adm, c2831a8, src/mappred), used with the author's OK.
package com.system22.feature.dungeon.map.predict;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.system22.feature.dungeon.map.predict.MapSnapshot.N;
import static com.system22.feature.dungeon.map.predict.MapSnapshot.W;

final class Floor {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    private static final int[][] SHAPES_1 = {
        {1, 1, 0, 1, 1, 116}, {1, 1, 1, 0, 1, 82}, {1, 0, 1, 1, 1, 16}, {1, 1, 1, 1, 0, 7}, {0, 1, 1, 1, 1, 1}};
    private static final double[] RATE_1 = {
        0.02222, 0.02273, 0.01250, 0.01637, 0.006403};
    private static final int[][] SHAPES_2 = {
        {1, 1, 1, 1, 1, 70}};
    private static final double[] RATE_2 = {
        0.004391};
    private static final int[][] SHAPES_3_4 = {
        {2, 2, 0, 0, 2, 26}, {1, 1, 0, 1, 2, 26}, {1, 2, 0, 1, 1, 25}, {1, 1, 1, 0, 2, 17}, {2, 0, 0, 2, 1, 16},
        {1, 2, 1, 0, 1, 16}, {2, 0, 1, 1, 1, 14}, {2, 1, 1, 1, 0, 11}, {2, 1, 0, 2, 0, 9}, {1, 1, 1, 1, 1, 6},
        {2, 1, 2, 0, 0, 5}, {1, 1, 0, 2, 1, 4}, {1, 0, 2, 0, 2, 3}, {2, 0, 2, 0, 1, 3}, {1, 2, 2, 0, 0, 2},
        {1, 2, 1, 1, 0, 2}, {1, 0, 1, 2, 1, 1}, {0, 2, 1, 0, 2, 1}, {1, 0, 1, 1, 2, 1}, {1, 1, 2, 0, 1, 1}};
    private static final double[] RATE_3_4 = {
        0.002283, 0.007668, 0.008564, 0.006750, 0.009645, 0.008012, 0.008557, 0.01059,
        0.01139, 0.004351, 0.009962, 0.004957, 0.003651, 0.008358, 0.006028, 0.005727,
        0.002205, 0.003488, 0.003606, 0.004369};
    private static final int[][] SHAPES_5_6 = {
        {1, 2, 0, 1, 2, 141}, {2, 1, 1, 1, 1, 124}, {1, 2, 1, 0, 2, 102}, {2, 1, 0, 2, 1, 43}, {2, 0, 1, 1, 2, 42},
        {2, 2, 0, 2, 0, 38}, {2, 0, 2, 0, 2, 30}, {2, 1, 2, 0, 1, 27}, {2, 2, 1, 1, 0, 25}, {1, 2, 0, 2, 1, 22},
        {1, 1, 1, 1, 2, 20}, {1, 2, 1, 1, 1, 18}, {2, 0, 0, 2, 2, 18}, {1, 1, 2, 0, 2, 9}, {2, 2, 2, 0, 0, 8},
        {1, 1, 0, 2, 2, 8}, {2, 0, 2, 1, 1, 7}, {2, 0, 1, 2, 1, 7}, {2, 1, 2, 1, 0, 7}, {2, 1, 1, 2, 0, 6},
        {1, 2, 2, 0, 1, 5}, {0, 1, 2, 1, 1, 5}, {0, 2, 0, 2, 2, 3}, {0, 0, 1, 2, 2, 2}, {0, 2, 1, 2, 0, 2},
        {0, 1, 1, 2, 1, 2}, {0, 2, 1, 1, 2, 2}, {1, 0, 2, 2, 0, 1}, {1, 2, 1, 2, 0, 1}, {0, 0, 2, 2, 1, 1},
        {1, 0, 1, 2, 2, 1}, {1, 1, 2, 1, 1, 1}};
    private static final double[] RATE_5_6 = {
        0.003073, 0.003505, 0.002780, 0.003935, 0.003168, 0.004527, 0.002868, 0.003297,
        0.004152, 0.002067, 0.001469, 0.001780, 0.003363, 0.001476, 0.004097, 0.001740,
        0.001893, 0.001979, 0.002332, 0.002471, 0.001734, 0.005462, 0.0007840, 0.004960,
        0.006891, 0.005595, 0.0007600, 0.007365, 0.001230, 0.003287, 0.0008250, 0.0009620};

    static final Floor F1 = new Floor(4, 5, 0, false, 3, 0, SHAPES_1, RATE_1);
    static final Floor F2 = new Floor(5, 5, 0, false, 3, 0, SHAPES_2, RATE_2);
    static final Floor F3 = new Floor(5, 5, 0, true, 3, 0, SHAPES_3_4, RATE_3_4);
    static final Floor F4 = new Floor(5, 5, 6, true, 3, 0, SHAPES_3_4, RATE_3_4);
    static final Floor F5 = new Floor(5, 6, 5, true, 4, 0, SHAPES_5_6, RATE_5_6);
    static final Floor F6 = new Floor(5, 6, 5, true, 4, 0, SHAPES_5_6, RATE_5_6);
    static final Floor F7 = new Floor(6, 6, 0, true, 4, 3, Sampler.MIXES, Sampler.MIX_RATE);

    final int w, h, columnDeadEnds, back, walk, maxRares;
    final boolean trap;
    final int[][] mixes;
    final double[] rates;
    final boolean[] main = new boolean[N];
    final int[][] nb = new int[N][], sideSlot = new int[N][];
    final int[][][] spots = new int[5][][];

    private Floor(int w, int h, int columnDeadEnds, boolean trap, int back, int maxRares, int[][] mixes, double[] rates) {
        this.w = w;
        this.h = h;
        this.columnDeadEnds = columnDeadEnds;
        this.trap = trap;
        this.back = back;
        this.walk = back * 2 + 1;
        this.maxRares = maxRares;
        this.mixes = mixes;
        this.rates = rates;
        for (int t = 0; t < N; t++) main[t] = t % W < w && t / W < h;
        for (int t = 0; t < N; t++) {
            int n = 0;
            int[] tmp = new int[4];
            if (main[t]) for (int y : MapSnapshot.NB[t]) if (main[y]) tmp[n++] = y;
            nb[t] = Arrays.copyOf(tmp, n);
        }
        for (int t = 0; t < N; t++) {
            sideSlot[t] = new int[nb[t].length];
            for (int i = 0; i < nb[t].length; i++) {
                int y = nb[t][i];
                int j = 0;
                while (nb[y][j] != t) j++;
                sideSlot[t][i] = y * 4 + j;
            }
        }
        for (int s = 0; s < 5; s++) {
            List<int[]> in = new ArrayList<>();
            for (int[] spot : Sampler.SPOTS[s]) {
                boolean ok = true;
                for (int t : spot) ok &= main[t];
                if (ok) in.add(spot);
            }
            spots[s] = in.toArray(new int[0][]);
        }
    }

    static Floor of(int floor) {
        return switch (floor) {
            case 1 -> F1;
            case 2 -> F2;
            case 3 -> F3;
            case 4 -> F4;
            case 5 -> F5;
            case 6 -> F6;
            case 7 -> F7;
            default -> null;
        };
    }
}
