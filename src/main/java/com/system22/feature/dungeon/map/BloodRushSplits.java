package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.feature.general.BestiaryHud;
import com.system22.gui.ui.Theme;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.PacketClock;
import com.system22.util.SmoothShapes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BloodRushSplits {

    private BloodRushSplits() {}

    private static final float MIN_W = 100, X = 5, TOP = 2, ROW = 26, BAR = 1.5f, GAP = 2;
    private static final int CHAT_GAP = 12;
    private static final String[] PHASES = {"Clear", "Key", "Door"};

    private static final class Rush {
        final Room room;
        final long start;
        long clear, key, door;
        Rush(Room room, long start) { this.room = room; this.start = start; }
    }

    private record Row(String name, String total, String[] times, long[] ms, long totalMs, boolean running, boolean slowest, boolean ahead) {}

    private record Card(List<Row> rows, String total) {}

    private static final String[] DASHES = {"-", "-", "-"};
    private static final long[] NONE = {-1, -1, -1};

    private static final Card EXAMPLE = new Card(List.of(
            new Row("Mines", "8.42", new String[]{"6.10", "1.20", "1.12"}, new long[]{6100, 1200, 1120}, 8420, false, false, false),
            new Row("Layers", "14.75", new String[]{"11.90", "0.00", "2.85"}, new long[]{11900, 0, 2850}, 14750, false, true, false),
            new Row("Pedestal", "3.06", new String[]{"3.06", "-", "-"}, new long[]{3060, -1, -1}, 3060, true, false, false)),
            "26.23");

    private static final long CARD_REBUILD_MS = 33L;
    private static final List<Rush> rooms = new ArrayList<>();
    private static Rush current;
    private static long mortAt;
    private static boolean done;
    private static boolean chatQueued;
    private static Card card;
    private static long cardAt;
    private static List<Room> path;
    private static boolean pathDone;
    private static int pathTick;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "blood_rush_splits"), ErrorReport.hud("E780", "Blood Rush Splits", (g, delta) -> {
            if (!DataStore.settings.bloodRushSplits || (rooms.isEmpty() && (path == null || path.isEmpty() || !showPath()))) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden() || !DungeonState.isInDungeon() || DungeonState.isInBoss()) return;
            if ((done && DataStore.settings.bloodRushHideAt == 0) || !classOn(mc)) return;
            card = fresh();
            draw(g, mc, card);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E783", "Blood Rush Splits Chat", mc -> {
            if (!chatQueued) return;
            chatQueued = false;
            if (!rooms.isEmpty()) postChat();
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E784", "Blood Rush Splits Path", mc -> {
            if (done || !DataStore.settings.bloodRushSplits || ++pathTick % 10 != 0) return;
            if (!showPath() || !DungeonState.isInDungeon()) return;
            List<Room> p = findPath();
            if (p != null) path = p;
            if (!pathDone) Scan.requestScan();
        }));
    }

    private static Card fresh() {
        long now = PacketClock.nowMs();
        if (card == null || (!done && now - cardAt >= CARD_REBUILD_MS)) {
            card = build(now);
            cardAt = now;
        }
        return card;
    }

    private static boolean showPath() {
        return !DataStore.settings.bloodRushLegit;
    }

    private static List<Room> findPath() {
        Room start = entrance();
        if (start == null) return null;
        Map<Room, Room> from = new HashMap<>();
        Map<Room, Integer> depth = new HashMap<>();
        ArrayDeque<Room> queue = new ArrayDeque<>();
        from.put(start, start);
        depth.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            Room cur = queue.poll();
            for (Door d : Scan.doors) {
                List<Room.Tile> ts = d.getRooms();
                if (ts.size() != 2) continue;
                Room a = ts.get(0).getOwner(), b = ts.get(1).getOwner();
                Room next = a == cur ? b : b == cur ? a : null;
                if (next == null || from.containsKey(next)) continue;
                from.put(next, cur);
                depth.put(next, depth.get(cur) + 1);
                queue.add(next);
            }
        }
        Room goal = null;
        for (Room r : from.keySet()) if (r.getType() == Room.Type.BLOOD) goal = r;
        pathDone = goal != null;
        if (goal == null) {
            int best = 0;
            for (Door d : Scan.doors) {
                if (d.getType() == Door.Type.NORMAL || d.getRooms().size() != 2) continue;
                Room a = d.getRooms().get(0).getOwner(), b = d.getRooms().get(1).getOwner();
                if (a == null || b == null || a.getType() == Room.Type.FAIRY || b.getType() == Room.Type.FAIRY) continue;
                Integer da = depth.get(a), db = depth.get(b);
                if (da != null && da > best) { best = da; goal = a; }
                if (db != null && db > best) { best = db; goal = b; }
            }
        }
        List<Room> out = new ArrayList<>();
        for (Room r = goal; r != null && r != start; r = from.get(r))
            if (r.getType() != Room.Type.FAIRY && r.getType() != Room.Type.BLOOD) out.add(0, r);
        return out;
    }

    private static String name(Room r) {
        RoomData data = r.getData();
        return data != null ? data.getName() : "Unknown Room";
    }

    private static boolean classOn(Minecraft mc) {
        var s = DataStore.settings;
        String c = mc.player == null ? null : DungeonPlayers.classOf(mc.player.getGameProfile().name());
        return switch (c == null ? "" : c) {
            case "Archer" -> s.bloodRushArcher;
            case "Berserk" -> s.bloodRushBerserk;
            case "Healer" -> s.bloodRushHealer;
            case "Mage" -> s.bloodRushMage;
            case "Tank" -> s.bloodRushTank;
            default -> true;
        };
    }

    private static void postChat() {
        Card c = build(PacketClock.nowMs());
        String[] heads = {"Clear", "Key", "Door", "Total"};
        String[] headCol = {"§b", "§6", "§d", "§a"};
        long[] sum = {-1, -1, -1};
        for (Row r : c.rows)
            for (int i = 0; i < 3; i++) if (r.ms[i] >= 0) sum[i] = Math.max(0, sum[i]) + r.ms[i];
        String[] sums = {fmt(sum[0]), fmt(sum[1]), fmt(sum[2])};
        int nameW = Math.max(ChatUtil.width("Blood Rush"), ChatUtil.width("Total"));
        int[] w = new int[4];
        for (int i = 0; i < 4; i++) w[i] = ChatUtil.width(heads[i]);
        for (int i = 0; i < 3; i++) w[i] = Math.max(w[i], ChatUtil.width(sums[i]));
        w[3] = Math.max(w[3], ChatUtil.width(c.total));
        for (Row r : c.rows) {
            nameW = Math.max(nameW, ChatUtil.width(r.name));
            for (int i = 0; i < 3; i++) w[i] = Math.max(w[i], ChatUtil.width(r.times[i]));
            w[3] = Math.max(w[3], ChatUtil.width(r.total));
        }
        nameW += CHAT_GAP;
        for (int i = 0; i < 4; i++) w[i] += CHAT_GAP;

        StringBuilder head = new StringBuilder(cellLeft("§b", "Blood Rush", nameW));
        for (int i = 0; i < 4; i++) head.append(cellRight(headCol[i], heads[i], w[i]));
        ChatUtil.msg(head.toString());

        String indent = ChatUtil.filler(ChatUtil.width(ChatUtil.prefix()));
        for (Row r : c.rows) {
            if (r.ahead) continue;
            StringBuilder line = new StringBuilder(indent).append(cellLeft(r.slowest ? "§c" : "§f", r.name, nameW));
            for (int i = 0; i < 3; i++) line.append(cellRight("§7", r.times[i], w[i]));
            ChatUtil.raw(line.append(cellRight(r.slowest ? "§c" : "§a", r.total, w[3])).toString());
        }
        StringBuilder total = new StringBuilder(indent).append(cellLeft("§b", "Total", nameW));
        for (int i = 0; i < 3; i++) total.append(cellRight(headCol[i], sums[i], w[i]));
        ChatUtil.raw(total.append(cellRight("§a", c.total, w[3])).toString());
    }

    private static String cellLeft(String color, String text, int px) {
        return color + text + ChatUtil.filler(px - ChatUtil.width(text));
    }

    private static String cellRight(String color, String text, int px) {
        return ChatUtil.filler(px - ChatUtil.width(text)) + color + text;
    }

    static void reset() {
        clearRun();
        path = null;
        pathDone = false;
        pathTick = 0;
    }

    private static void clearRun() {
        rooms.clear();
        current = null;
        mortAt = 0;
        done = false;
        chatQueued = false;
        card = null;
    }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.bloodRushSplits || msg == null) return;
        if (msg.indexOf("Key") < 0 && msg.indexOf("door") < 0 && msg.indexOf("DOOR") < 0 && msg.indexOf(DungeonState.MORT_KEY) < 0) return;
        if (!DungeonState.isInDungeon()) return;
        String s = ColorUtil.stripColors(msg);
        long t = PacketClock.ms();
        if (s.contains(DungeonState.MORT_KEY)) {
            clearRun();
            mortAt = t;
        } else if (DoorEsp.WITHER_KEY_CLAIM.matcher(s).matches() || DoorEsp.BLOOD_KEY_CLAIM.matcher(s).matches()
                || s.equals("A Wither Key was picked up!") || s.equals("A Blood Key was picked up!")) {
            if (current == null || current.key > 0) return;
            if (current.clear == 0) current.clear = t;
            current.key = t;
        } else {
            boolean blood = s.equals("The BLOOD DOOR has been opened!");
            if (!blood && !DoorEsp.WITHER_DOOR_OPEN.matcher(s).matches()) return;
            if (current != null) current.door = t;
            current = null;
            if (blood && !done) {
                done = true;
                if (mortAt > 0 && rooms.isEmpty())
                    ErrorReport.alert("E1323", "Blood Rush Splits", "blood door opened with no rush room timed | rooms " + Scan.rooms.size() + " | doors " + Scan.doors.size());
                if (mortAt > 0 && !pathDone && showPath())
                    ErrorReport.alert("E1325", "Blood Rush Splits", "no path from the entrance to the blood room through the scanned doors by blood open | path rooms " + (path == null ? 0 : path.size()) + " | rooms " + Scan.rooms.size() + " | doors " + Scan.doors.size() + " | all rooms loaded " + Scan.loadedAllRooms);
                Minecraft mc = Minecraft.getInstance();
                String cls = mc.player == null ? null : DungeonPlayers.classOf(mc.player.getGameProfile().name());
                if (mortAt > 0 && (cls == null || "Unknown".equals(cls)))
                    ErrorReport.alert("E1324", "Blood Rush Splits", "your class was not read from the tab list by blood open | class " + cls);
                chatQueued = DataStore.settings.bloodRushChat && classOn(mc);
            }
        }
        card = null;
    }

    static void onMap() {
        if (!DataStore.settings.bloodRushSplits || mortAt == 0) return;
        long t = PacketClock.ms();
        if (current != null) {
            if (current.clear == 0 && cleared(current.room)) { current.clear = t; card = null; }
            return;
        }
        if (done) return;
        Rush last = rooms.isEmpty() ? null : rooms.get(rooms.size() - 1);
        Room prev = last != null ? last.room : entrance();
        if (prev == null) return;
        for (Room r : Scan.rooms) {
            if (r == prev || !r.getRushRoom() || r.getType() == Room.Type.BLOOD || r.getType() == Room.Type.ENTRANCE || r.getType() == Room.Type.FAIRY) continue;
            if (r.getState() == Room.State.UNOPENED || r.getState() == Room.State.UNDISCOVERED || timed(r) || !follows(r, prev)) continue;
            current = new Rush(r, last == null ? mortAt : last.door > 0 ? last.door : t);
            if (cleared(r)) current.clear = t;
            rooms.add(current);
            card = null;
            return;
        }
    }

    private static boolean cleared(Room r) {
        return r.getState() == Room.State.CLEARED || r.getState() == Room.State.GREEN;
    }

    private static Room entrance() {
        for (Room r : Scan.rooms) if (r.getType() == Room.Type.ENTRANCE) return r;
        return null;
    }

    private static boolean timed(Room r) {
        for (Rush x : rooms) if (x.room == r) return true;
        return false;
    }

    private static boolean follows(Room r, Room prev) {
        if (touches(r, prev)) return true;
        for (Room f : Scan.rooms) if (f.getType() == Room.Type.FAIRY && touches(f, prev) && touches(f, r)) return true;
        return false;
    }

    private static boolean touches(Room a, Room b) {
        for (Room.Tile ta : a.getTiles())
            for (Room.Tile tb : b.getTiles())
                if (Math.abs(ta.getPos().getX() - tb.getPos().getX()) + Math.abs(ta.getPos().getZ() - tb.getPos().getZ()) == 32) return true;
        return false;
    }

    private static long end(Rush r, long now) {
        if (r == current) return now;
        return r.door > 0 ? r.door : Math.max(r.start, Math.max(r.clear, r.key));
    }

    private static Card build(long now) {
        int slow = -1, finished = 0;
        long slowMs = -1;
        for (int i = 0; i < rooms.size(); i++) {
            Rush r = rooms.get(i);
            if (r == current) continue;
            finished++;
            long ms = end(r, now) - r.start;
            if (ms > slowMs) { slowMs = ms; slow = i; }
        }
        if (finished < 2) slow = -1;
        List<Row> out = new ArrayList<>(rooms.size());
        for (int i = 0; i < rooms.size(); i++) {
            Rush r = rooms.get(i);
            boolean run = r == current;
            long c = r.clear > 0 ? r.clear - r.start : run ? now - r.start : -1;
            long k = r.key > 0 ? r.key - r.clear : run && r.clear > 0 ? now - r.clear : -1;
            long d = r.door > 0 && r.key > 0 ? r.door - r.key : run && r.key > 0 ? now - r.key : -1;
            long tot = end(r, now) - r.start;
            out.add(new Row(name(r.room), TrackerSplits.fmtTime(tot),
                    new String[]{fmt(c), fmt(k), fmt(d)}, new long[]{c, k, d}, tot, run, i == slow, false));
        }
        if (path != null && showPath()) {
            int next = 0;
            for (int i = 0; i < path.size(); i++) if (timed(path.get(i))) next = i + 1;
            for (int i = next; i < path.size(); i++)
                out.add(new Row(name(path.get(i)), "-", DASHES, NONE, 0, false, false, true));
        }
        if (rooms.isEmpty()) return new Card(out, "-");
        Rush last = rooms.get(rooms.size() - 1);
        long totalEnd = done ? end(last, now) : now;
        return new Card(out, TrackerSplits.fmtTime(totalEnd - rooms.get(0).start));
    }

    private static String fmt(long ms) {
        return ms < 0 ? "-" : TrackerSplits.fmtTime(ms);
    }

    private static float detailWidth(Font font, Row r) {
        float w = (GAP * 2 + font.width("|")) * 2, t = 0;
        for (int i = 0; i < 3; i++) {
            w += font.width(PHASES[i]) + GAP;
            t += font.width(r.times[i]);
        }
        return w + Math.max(t, font.width("00.00") + font.width("0.00") * 2);
    }

    private static float timeWidth(Font font, String t) {
        return Math.max(font.width(t), font.width("00.00"));
    }

    private static float width(Font font, Card c) {
        float w = MIN_W;
        for (Row r : c.rows) {
            float line = Math.max(font.width(r.name) + 8 + timeWidth(font, r.total), detailWidth(font, r));
            w = Math.max(w, X + line + X);
        }
        return (float) Math.ceil(w);
    }

    private static float height(int n) {
        return TOP + n * ROW + TOP;
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, Card c) {
        Theme T = Theme.current();
        Font font = mc.font;
        boolean liquid = T.glass == Theme.GLASS_LIQUID;
        boolean shadow = liquid && !T.light;
        int[] phase = {T.accents[1], T.accents[2], T.accents[3]};
        long max = 1;
        for (Row r : c.rows) max = Math.max(max, r.totalMs);
        float w = width(font, c), h = height(c.rows.size());
        float s = GuiUtil.clampScale(DataStore.bloodRushHud.scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(DataStore.bloodRushHud.x, DataStore.bloodRushHud.y);
        pose.scale(s, s);
        BestiaryHud.glass(g, T, liquid, w, h);
        for (int i = 0; i < c.rows.size(); i++) row(g, font, T, c.rows.get(i), w, TOP + i * ROW, phase, max, shadow);
        pose.popMatrix();
    }

    private static void row(GuiGraphicsExtractor g, Font font, Theme T, Row r, float w, float y, int[] phase, long max, boolean shadow) {
        float right = w - X;
        float a =r.ahead ? 0.45f : 1f;
        int track = Theme.alpha(T.light ? 0x1F000000 : 0x24FFFFFF, a), text = Theme.alpha(T.text, a), muted = Theme.alpha(T.muted, a);

        float ty = y + 3;
        BestiaryHud.text(g, font, r.name, X, ty, r.slowest ? T.red : text, shadow);
        BestiaryHud.text(g, font, r.total, right - font.width(r.total), ty, r.slowest ? T.red : r.running ? phase[0] : text, shadow);
        float x = X;
        for (int p = 0; p < 3; p++) {
            if (p > 0) {
                BestiaryHud.text(g, font, "|", x + GAP, ty + 10, muted, shadow);
                x += GAP * 2 + font.width("|");
            }
            BestiaryHud.text(g, font, PHASES[p], x, ty + 10, Theme.alpha(phase[p], a), shadow);
            x += font.width(PHASES[p]) + GAP;
            BestiaryHud.text(g, font, r.times[p], x, ty + 10, muted, shadow);
            x += font.width(r.times[p]);
        }
        if (x > right) ErrorReport.alert("E787", "Blood Rush Splits", "time line drawn past the card edge | line end " + x + " | card right " + right + " | room " + r.name);

        float by = y + ROW - 3, bw = right - X, bx = X;
        SmoothShapes.rect(g, X, by, right, by + BAR, BAR / 2, track);
        for (int p = 0; p < 3; p++) {
            if (r.ms[p] <= 0) continue;
            float sw = bw * r.ms[p] / max;
            SmoothShapes.rect(g, bx, by, Math.min(right, bx + sw), by + BAR, BAR / 2, phase[p]);
            bx += sw;
        }
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        ErrorReport.run("E782", "Blood Rush Splits", () -> draw(g, mc, preview()));
    }

    private static Card preview() {
        if (rooms.isEmpty()) return EXAMPLE;
        return fresh();
    }

    public static int previewWidth(Minecraft mc) {
        return (int) width(mc.font, preview());
    }

    public static int previewHeight() {
        return (int) height(preview().rows.size());
    }
}
