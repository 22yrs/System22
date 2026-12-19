package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.predict.Guess;
import com.system22.feature.dungeon.map.predict.MapGuess;
import com.system22.feature.dungeon.map.predict.MapSnapshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class GuessColors {

    static final double SHOW = 0.15, STICK = 0.10;
    static final int HOLD = 2, OTHER = 15;
    private static final int BLOOD = MapSnapshot.N, FAIRY = BLOOD + 1, DOOR = BLOOD + 2, SLOTS = BLOOD + 3;
    private static final int[] DASH = { 0, 3, 7, 11, 14 };
    private static final int[] KINDS = { Guess.PUZZLE, Guess.TRAP, Guess.YELLOW, Guess.RARE };

    private static final boolean[] drawn = new boolean[MapSnapshot.N];
    private static final int[] shown = new int[SLOTS], cand = new int[SLOTS], count = new int[SLOTS];
    private static Guess last;
    private static int lastEpoch, lastFrom;

    private GuessColors() {}

    static int pick(Guess g, int tile) {
        int[] k = new int[4];
        double[] c = new double[4];
        int n = 0;
        double floor = Math.min(SHOW, DataStore.settings.mapGuessSpecialFrom / 100.0);
        for (int kind : KINDS) {
            double ch = g.chance(tile, kind);
            if (ch >= floor && ch > 0) { k[n] = kind; c[n] = ch; n++; }
        }
        if (n == 0) return 0;
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) if (c[j] > c[i]) {
            int tk = k[i]; k[i] = k[j]; k[j] = tk;
            double tc = c[i]; c[i] = c[j]; c[j] = tc;
        }
        if (c[0] >= DataStore.settings.mapGuessSpecialFrom / 100.0) return k[0] + 1;
        n = Math.min(n, 3);
        double sum = 0;
        for (int i = 0; i < n; i++) sum += c[i];
        if (sum < DataStore.settings.mapGuessSpecialFrom / 100.0) return 0;
        int code = 0;
        for (int i = n - 1; i >= 0; i--) code = code * 16 + k[i] + 1;
        return code;
    }

    private static void hold(int slot, int p, boolean first) {
        if (first || shown[slot] == 0 || p == shown[slot]) { shown[slot] = p; count[slot] = 0; return; }
        if (p == cand[slot]) count[slot]++;
        else { cand[slot] = p; count[slot] = 1; }
        if (count[slot] >= HOLD) { shown[slot] = p; count[slot] = 0; }
    }

    private static Guess update() {
        Guess g = MapGuess.latest();
        if (g == null) { last = null; return null; }
        var s = DataStore.settings;
        int from = ((s.mapGuessSpecialFrom * 128 + s.mapGuessBloodFrom) * 128 + s.mapGuessFairyFrom) * 128 + s.mapGuessDoorFrom;
        if (g != last || from != lastFrom) {
            boolean first = last == null || MapGuess.epoch() != lastEpoch || from != lastFrom;
            last = g;
            lastEpoch = MapGuess.epoch();
            lastFrom = from;
            for (int t = 0; t < MapSnapshot.N; t++) hold(t, g.guessed(t) ? pick(g, t) : 0, first);
            if (first) shown[BLOOD] = shown[FAIRY] = shown[DOOR] = 0;
            if (!g.done()) return g;
            stick(BLOOD, room(g, Guess.BLOOD, s.mapGuessBloodFrom), shown[BLOOD] > 0 ? g.chance(shown[BLOOD] - 1, Guess.BLOOD) : 0, s.mapGuessBloodFrom);
            stick(FAIRY, room(g, Guess.FAIRY, s.mapGuessFairyFrom), shown[FAIRY] > 0 ? g.chance(shown[FAIRY] - 1, Guess.FAIRY) : 0, s.mapGuessFairyFrom);
            stick(DOOR, door(g, s.mapGuessDoorFrom), doorChance(g, shown[DOOR] - 1), s.mapGuessDoorFrom);
        }
        return g;
    }

    private static void stick(int slot, int p, double old, int from) {
        if (shown[slot] == 0 || old <= 0 || old < from / 100.0 - STICK) shown[slot] = p;
    }

    private static double doorChance(Guess g, int code) {
        if (code < 0) return 0;
        int from = code / MapSnapshot.EDGES, to = code % MapSnapshot.EDGES;
        if (shownDoor(to)) return 0;
        for (Door d : Scan.doors) if (closedWither(d) && MapGuess.edgeOf(d) == from) return g.nextAfter(from)[to];
        return 0;
    }

    static int held(int tile) {
        Guess g = update();
        return g != null && g.guessed(tile) ? shown[tile] : -1;
    }

    private static int room(Guess g, int kind, int from) {
        int best = -1;
        for (int t = 0; t < MapSnapshot.N; t++) if (g.guessed(t) && (best < 0 || g.chance(t, kind) > g.chance(best, kind))) best = t;
        return best >= 0 && g.chance(best, kind) >= from / 100.0 ? best + 1 : 0;
    }

    private static int door(Guess g, int from) {
        double best = 0;
        int code = 0;
        for (Door d : Scan.doors) {
            if (!closedWither(d)) continue;
            int e = MapGuess.edgeOf(d);
            if (e < 0) continue;
            double[] next = g.nextAfter(e);
            int top = 0;
            for (int i = 1; i < next.length; i++) if (next[i] > next[top]) top = i;
            if (next[top] <= best || shownDoor(top)) continue;
            best = next[top];
            code = e * MapSnapshot.EDGES + top + 1;
        }
        return best >= from / 100.0 ? code : 0;
    }

    private static boolean closedWither(Door d) {
        return d.getType() == Door.Type.WITHER && d.getLocked() && d.legitShown();
    }

    private static boolean shownDoor(int edge) {
        for (Door d : Scan.doors) if (MapGuess.edgeOf(d) == edge && d.legitShown()) return true;
        return false;
    }

    static void marks(GuiGraphicsExtractor g) {
        var s = DataStore.settings;
        if (!(s.mapGuessSpecial || s.mapGuessBlood || s.mapGuessFairy || s.mapGuessDoor)) { java.util.Arrays.fill(drawn, false); return; }
        Guess guess = update();
        if (guess == null) { java.util.Arrays.fill(drawn, false); return; }
        if (s.mapGuessSpecial) unknownSpecials(g, guess);
        java.util.Arrays.fill(drawn, false);
        if (s.mapGuessBlood) {
            Room beyond = bloodBeyond();
            if (beyond != null) knownBlood(g, beyond);
            else tile(g, guess, shown[BLOOD] - 1, Guess.BLOOD, Room.Type.BLOOD, s.mapBloodRoomColor, false);
        }
        if (s.mapGuessFairy) tile(g, guess, shown[FAIRY] - 1, Guess.FAIRY, Room.Type.FAIRY, s.mapFairyRoomColor, fairyKnown(guess, shown[FAIRY] - 1));
        if (s.mapGuessDoor) nextDoor(g, guess, shown[DOOR] - 1);
    }

    private static void unknownSpecials(GuiGraphicsExtractor g, Guess guess) {
        var pose = g.pose();
        for (int t = 0; t < MapSnapshot.N; t++) {
            if (drawn[t] || !guess.guessed(t) || shown[t] <= 0) continue;
            Room at = Scan.roomsList[t % MapSnapshot.W * 6 + t / MapSnapshot.W].getOwner();
            if (at != null && (at.shownOpened() || at.known())) continue;
            pose.pushMatrix();
            pose.translate(t % MapSnapshot.W * 20f, t / MapSnapshot.W * 20f);
            special(g, t, shown[t]);
            pose.popMatrix();
        }
    }

    private static int dash(int full) {
        int opacity = Math.max(0, Math.min(100, DataStore.settings.mapGuessDashOpacity));
        if (opacity == 100) return full;
        float lo = Math.min(1f, DataStore.settings.mapDarkenMultiplier + 0.10f);
        return MapColors.darker(full, lo + (1f - lo) * opacity / 100f);
    }

    private static Room bloodBeyond() {
        for (Door d : Scan.doors) {
            if (d.getType() != Door.Type.BLOOD || !d.legitShown()) continue;
            for (Room.Tile t : d.getRooms()) {
                Room r = t.getOwner();
                if (r != null && r.getType() == Room.Type.BLOOD) return r;
            }
        }
        return null;
    }

    private static void knownBlood(GuiGraphicsExtractor g, Room r) {
        if (r.shownOpened() || r.known() || r.getEntryTile() != null || r.getTiles().isEmpty()) return;
        MapVec2i at = r.getTiles().get(0).getPlacement();
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(at.getX(), at.getZ());
        g.fill(0, 0, 16, 16, MapColors.darker(DataStore.settings.mapBloodRoomColor, DataStore.settings.mapDarkenMultiplier));
        pose.popMatrix();
    }

    static boolean knownFairy(MapVec2i placement) {
        Guess guess = MapGuess.latest();
        if (guess == null || !DataStore.settings.mapGuessFairy) return false;
        int t = placement.getZ() / 20 * MapSnapshot.W + placement.getX() / 20;
        return t == shown[FAIRY] - 1 && fairyKnown(guess, t);
    }

    private static boolean fairyKnown(Guess guess, int t) {
        if (t < 0 || Math.round(guess.chance(t, Guess.FAIRY) * 100) < 100) return false;
        int x = t % MapSnapshot.W, z = t / MapSnapshot.W;
        for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
            int nx = x + d[0], nz = z + d[1];
            if (nx < 0 || nz < 0 || nx >= MapSnapshot.W || nz >= 6) continue;
            Room owner = Scan.roomsList[nx * 6 + nz].getOwner();
            if (owner != null && owner.shownOpened()) return true;
        }
        return false;
    }

    private static void tile(GuiGraphicsExtractor g, Guess guess, int t, int kind, Room.Type type, int color, boolean plain) {
        if (t < 0) return;
        for (Room r : Scan.rooms) if (r.getType() == type && (r.shownOpened() || r.known())) return;
        Room at = Scan.roomsList[t % MapSnapshot.W * 6 + t / MapSnapshot.W].getOwner();
        if (at != null && (at.shownOpened() || at.known())) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(t % MapSnapshot.W * 20f, t / MapSnapshot.W * 20f);
        g.fill(0, 0, 16, 16, MapColors.darker(color, DataStore.settings.mapDarkenMultiplier));
        if (plain) { pose.popMatrix(); return; }
        if (DataStore.settings.mapGuessDashes) {
            int dash = dash(color);
            for (int i : DASH) {
                g.fill(i, 0, i + 2, 1, dash);
                g.fill(i, 15, i + 2, 16, dash);
                g.fill(0, i, 1, i + 2, dash);
                g.fill(15, i, 16, i + 2, dash);
            }
        }
        if (DataStore.settings.mapGuessChances) Room.renderChance(g, (int) Math.round(guess.chance(t, kind) * 100));
        pose.popMatrix();
    }

    private static void nextDoor(GuiGraphicsExtractor g, Guess guess, int code) {
        if (code < 0) return;
        double chance = doorChance(guess, code);
        if (chance <= 0) return;
        int to = code % MapSnapshot.EDGES;
        int a = MapSnapshot.edgeA(to), thick = Math.max(4, (int) DataStore.settings.mapDoorThickness);
        boolean across = MapSnapshot.edgeB(to) == a + 1;
        int x = a % MapSnapshot.W * 20 + (across ? 16 : (16 - thick) / 2);
        int z = a / MapSnapshot.W * 20 + (across ? (16 - thick) / 2 : 16);
        int w = across ? 4 : thick, h = across ? thick : 4;
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(0.5f, 0.5f);
        int x0 = 2 * x - 1, z0 = 2 * z - 1, x1 = 2 * (x + w) + 1, z1 = 2 * (z + h) + 1;
        for (int i = x0; i <= x1; i += 2) {
            g.fill(i, z0, i + 1, z0 + 1, 0xFFFFFFFF);
            g.fill(i, z1, i + 1, z1 + 1, 0xFFFFFFFF);
        }
        for (int i = z0 + 2; i < z1; i += 2) {
            g.fill(x0, i, x0 + 1, i + 1, 0xFFFFFFFF);
            g.fill(x1, i, x1 + 1, i + 1, 0xFFFFFFFF);
        }
        pose.popMatrix();
        if (DataStore.settings.mapGuessChances) {
            pose.pushMatrix();
            pose.translate(across ? x + w / 2f - 8f : x + w + 2f, across ? z + h - 2f : z + h / 2f - 8f);
            Room.renderChance(g, (int) Math.round(chance * 100));
            pose.popMatrix();
        }
    }

    static int[] colors(int code) {
        var s = DataStore.settings;
        float dm = s.mapDarkenMultiplier;
        int n = code >= 256 ? 3 : code >= 16 ? 2 : 1;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            int digit = code % 16;
            code /= 16;
            if (digit == OTHER) { out[i] = s.mapUnopenedRoomColor; continue; }
            out[i] = MapColors.darker(base(digit - 1), dm);
        }
        return out;
    }

    private static int base(int kind) {
        var s = DataStore.settings;
        return switch (kind) {
            case Guess.PUZZLE -> s.mapPuzzleRoomColor;
            case Guess.TRAP -> s.mapTrapRoomColor;
            case Guess.YELLOW -> s.mapChampionRoomColor;
            default -> s.mapRareRoomColor;
        };
    }

    static void special(GuiGraphicsExtractor g, int tile, int code) { special(g, tile, code, false); }

    static void special(GuiGraphicsExtractor g, int tile, int code, boolean even) {
        var s = DataStore.settings;
        drawn[tile] = true;
        Guess guess = even ? null : MapGuess.latest();
        int[] kinds = new int[3];
        int n = 0;
        for (; code > 0; code /= 16) if (code % 16 != OTHER) kinds[n++] = code % 16 - 1;
        java.util.Arrays.sort(kinds, 0, n);
        int[] full = new int[n], fill = new int[n], h = new int[n], pct = new int[n];
        double[] ch = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            full[i] = base(kinds[i]);
            fill[i] = MapColors.darker(full[i], s.mapDarkenMultiplier);
            ch[i] = guess == null ? 0 : guess.chance(tile, kinds[i]);
            pct[i] = guess == null ? -1 : (int) Math.round(ch[i] * 100);
            sum += Math.max(ch[i], 0);
        }
        int total = 0, big = 0;
        for (int i = 0; i < n; i++) {
            h[i] = Math.max(3, (int) Math.round(sum > 0 ? 16 * Math.max(ch[i], 0) / sum : 16.0 / n));
            total += h[i];
            if (h[i] > h[big]) big = i;
        }
        h[big] += 16 - total;
        int[] band = new int[16];
        for (int i = 0, y = 0; i < n; y += h[i], i++) {
            g.fill(0, y, 16, y + h[i], fill[i]);
            for (int p = y; p < y + h[i]; p++) band[p] = i;
        }
        if (s.mapGuessDashes) for (int d : DASH) {
            g.fill(d, 0, d + 2, 1, dash(full[0]));
            g.fill(d, 15, d + 2, 16, dash(full[n - 1]));
            for (int p = d; p < d + 2; p++) {
                g.fill(0, p, 1, p + 1, dash(full[band[p]]));
                g.fill(15, p, 16, p + 1, dash(full[band[p]]));
            }
        }
        if (!s.mapGuessChances) return;
        var pose = g.pose();
        for (int i = 0, y = 0; i < n; y += h[i], i++) {
            if (h[i] < 5 || pct[i] < 0) continue;
            pose.pushMatrix();
            pose.translate(0f, y + h[i] / 2f - 8f);
            Room.renderChance(g, pct[i]);
            pose.popMatrix();
        }
    }
}
