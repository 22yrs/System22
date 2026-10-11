package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PartyFinderJoinMessage {

    private PartyFinderJoinMessage() {}

    private static final Pattern JOIN = Pattern.compile("^Party Finder > (\\w{1,16}) joined the dungeon group! \\((\\w+) Level (\\d+)\\)");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");
    private static final Pattern AMP = Pattern.compile("&([0-9a-fk-orA-FK-OR])");

    public static final String[] CLASSES = { "Archer", "Berserk", "Healer", "Mage", "Tank" };
    public static final String[] STATS   = { "Blood Rush", "Camp", "300 score", "Storm Kill", "SS", "i4", "Terms", "Run", "DPR", "Last run" };
    public static final String[] CHIPS   = { "Blood Rush", "Camp", "300 score", "Storm Kill", "SS", "i4 %", "Terms", "Run", "Deaths/run", "Last run" };
    private static final String[] LABELS = { "Blood Rush", "Camp", "300 score", "Storm Kill", "SS", "i4", "Terms", "Run", "Deaths/run", "Last run" };
    public static final String[] PLACEHOLDERS = { "name", "class", "level", "runs", "floor", "last" };
    public static final String DEFAULT_TEXT  = "&b{name} &8| &f{runs} {class} {floor} Runs";
    public static final String DEFAULT_FRESH = "&fNo runs tracked with &b{name}";

    private static final Map<String, List<String>> DEFAULTS = Map.of(
            "Mage",    List.of("Blood Rush", "Camp", "Terms", "Run"),
            "Archer",  List.of("Blood Rush", "300 score", "Terms", "Run"),
            "Healer",  List.of("300 score", "SS", "Terms", "Run"),
            "Berserk", List.of("300 score", "i4", "Terms", "Run"),
            "Tank",    List.of("300 score", "Terms", "Run"));

    public static void onUnlistedJoin(String plain) {
        if (!DataStore.settings.partyFinderJoinMessage) return;
        Matcher m = JOIN.matcher(plain.trim());
        if (!m.find()) {
            ErrorReport.alert("E1503", "Party Finder Join Message", "join line not understood: " + plain);
            return;
        }
        String name = m.group(1), cls = m.group(2), level = m.group(3);
        if (!DEFAULTS.containsKey(cls)) ErrorReport.alert("E1502", "Party Finder Join Message", "class not known: " + cls);
        Minecraft.getInstance().schedule(() -> post(name, cls, level));
    }

    private static void post(String name, String cls, String level) {
        TrackerPlayer p = TrackerStore.get(name);
        for (Component c : components(lines(p, name, cls, level), p, name, true)) ChatUtil.send(c);
    }

    public static List<Component> components(List<String> lines, TrackerPlayer p, String name, boolean click) {
        Component tip = p != null && p.runs > 0 ? Component.literal(tooltip(p)) : null;
        List<Component> out = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            MutableComponent c = Component.literal(lines.get(i));
            if (tip != null && i < 2) c = c.withStyle(st -> {
                Style h = st.withHoverEvent(new HoverEvent.ShowText(tip));
                return click ? h.withClickEvent(new ClickEvent.RunCommand("/track " + name)) : h;
            });
            out.add(c);
        }
        return out;
    }

    public static List<String> lines(TrackerPlayer p, String name, String cls, String level) {
        var s = DataStore.settings;
        List<String> out = new ArrayList<>(3);
        String floor = floorFor(p);
        if (floor == null) {
            String t = s.partyFinderJoinMessageFreshText;
            if (s.partyFinderJoinMessageFresh && t != null && !t.isBlank()) {
                out.add(ChatUtil.prefix() + fill(t.trim(), name, cls, level, null, null));
            }
            return out;
        }
        String t = s.partyFinderJoinMessageText;
        if (t != null && !t.isBlank()) out.add(ChatUtil.prefix() + fill(t.trim(), name, cls, level, p, floor));
        List<String> chosen = stats(cls);
        StringBuilder sb = new StringBuilder();
        for (String id : STATS) {
            if (!chosen.contains(id)) continue;
            String part = stat(id, p, floor);
            if (part == null) continue;
            if (!sb.isEmpty()) sb.append(" §8| ");
            sb.append(part);
        }
        if (!sb.isEmpty()) out.add(ChatUtil.prefix() + sb);
        if (s.partyFinderJoinMessageNote && p.note != null && !p.note.isBlank()) {
            out.add(ChatUtil.prefix() + "§7Note: §d" + p.note.trim());
        }
        return out;
    }

    public static String floorFor(TrackerPlayer p) {
        if (p == null || p.runs <= 0) return null;
        if (p.runsOn("M7") > 0) return "M7";
        String best = null;
        int most = 0;
        for (Map.Entry<String, Integer> e : p.runsByFloor.entrySet()) {
            if (e.getValue() > most) { most = e.getValue(); best = e.getKey(); }
        }
        return best;
    }

    public static List<String> stats(String cls) {
        Map<String, List<String>> map = DataStore.settings.partyFinderJoinMessageStats;
        List<String> l = map == null ? null : map.get(cls);
        if (l != null) return l;
        List<String> d = DEFAULTS.get(cls);
        return d != null ? d : List.of("Run");
    }

    public static boolean isDefault(String cls) {
        List<String> d = DEFAULTS.get(cls);
        return d == null || new HashSet<>(stats(cls)).equals(new HashSet<>(d));
    }

    public static void toggle(String cls, String id) {
        var s = DataStore.settings;
        if (s.partyFinderJoinMessageStats == null) s.partyFinderJoinMessageStats = new LinkedHashMap<>();
        List<String> cur = new ArrayList<>(stats(cls));
        if (!cur.remove(id)) cur.add(id);
        s.partyFinderJoinMessageStats.put(cls, cur);
    }

    public static void reset(String cls) {
        var map = DataStore.settings.partyFinderJoinMessageStats;
        if (map != null) map.remove(cls);
    }

    private static String stat(String id, TrackerPlayer p, String floor) {
        String label = LABELS[indexOf(id)];
        switch (id) {
            case "i4" -> {
                if (p.pre4Total <= 0) return null;
                double r = (double) p.pre4Hit / p.pre4Total;
                return "§f" + label + " " + rateCode(r, 0.75, 0.5, false) + Math.round(r * 100) + "%";
            }
            case "DPR" -> {
                double d = (double) p.deaths / p.runs;
                return "§f" + label + " " + rateCode(d, 0.25, 0.5, true) + String.format(Locale.US, "%.2f", d);
            }
            case "Last run" -> {
                return "§f" + label + " §f" + TrackerSplits.ago(p.lastRun);
            }
            default -> {
                long v = splitValue(p, floor, id, false);
                if (v <= 0) return null;
                return "§f" + label + " " + bandCode(v, TrackerSplits.bands(floor, id), 0) + TrackerSplits.fmt(v);
            }
        }
    }

    private static long splitValue(TrackerPlayer p, String floor, String split, boolean best) {
        TrackerPlayer.Agg a = p.agg(floor, split);
        if (a == null) return 0;
        boolean tick = DataStore.settings.partyFinderJoinMessageTick || TrackerSplits.isTickOnly(split);
        if (best) return tick ? a.tickPb() : a.pb();
        return tick ? a.tickMedian() : a.median();
    }

    private static int indexOf(String id) {
        for (int i = 0; i < STATS.length; i++) if (STATS[i].equals(id)) return i;
        return 0;
    }

    private static String bandCode(long v, long[] b, int off) {
        if (b == null || b[off] <= 0) return "§f";
        return v < b[off] ? "§a" : v < b[off + 1] ? "§6" : "§c";
    }

    private static String rateCode(double v, double good, double ok, boolean lowerBetter) {
        if (lowerBetter) return v < good ? "§a" : v < ok ? "§6" : "§c";
        return v > good ? "§a" : v > ok ? "§6" : "§c";
    }

    private static String fill(String t, String name, String cls, String level, TrackerPlayer p, String floor) {
        Matcher m = PLACEHOLDER.matcher(t);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v = switch (m.group(1)) {
                case "name"  -> name;
                case "class" -> cls;
                case "level" -> level;
                case "runs"  -> String.valueOf(p == null ? 0 : p.runsOn(floor));
                case "floor" -> floor == null ? "-" : floor;
                case "last"  -> p == null ? "never" : TrackerSplits.ago(p.lastRun);
                default      -> m.group();
            };
            m.appendReplacement(sb, Matcher.quoteReplacement(v));
        }
        m.appendTail(sb);
        return AMP.matcher(sb).replaceAll(r -> "§" + r.group(1).toLowerCase(Locale.ROOT));
    }

    public static String tooltip(TrackerPlayer p) {
        String f = null;
        int most = 0;
        for (Map.Entry<String, Integer> e : p.runsByFloor.entrySet()) {
            if (e.getValue() > most) { most = e.getValue(); f = e.getKey(); }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("§b").append(p.shown());
        if (p.clazz != null) sb.append("  ").append(classCode(p.clazz)).append(p.clazz);
        if (f == null) return sb.toString();
        sb.append("\n§f").append(p.runsOn(f)).append(p.runsOn(f) == 1 ? " §7run together on " : " §7runs together on ")
          .append(f).append("\n");
        String[] rows = TrackerSplits.splitsFor(f);
        int nameW = ChatUtil.width("Split");
        for (String r : rows) nameW = Math.max(nameW, ChatUtil.width(r));
        nameW += 10;
        int colW = ChatUtil.width("0:00.00") + 10;
        sb.append("\n§8Split").append(ChatUtil.filler(nameW - ChatUtil.width("Split")))
          .append(ChatUtil.filler(colW - ChatUtil.width("Avg"))).append("§8Avg")
          .append(ChatUtil.filler(colW - ChatUtil.width("Best"))).append("§8Best");
        for (String r : rows) {
            long avg = splitValue(p, f, r, false), best = splitValue(p, f, r, true);
            long[] b = TrackerSplits.bands(f, r);
            String a = avg > 0 ? TrackerSplits.fmt(avg) : "-", bs = best > 0 ? TrackerSplits.fmt(best) : "-";
            sb.append("\n§7").append(r).append(ChatUtil.filler(nameW - ChatUtil.width(r)))
              .append(ChatUtil.filler(colW - ChatUtil.width(a))).append(avg > 0 ? bandCode(avg, b, 0) : "§8").append(a)
              .append(ChatUtil.filler(colW - ChatUtil.width(bs)))
              .append(best > 0 ? bandCode(best, b, TrackerSplits.isTickOnly(r) ? 0 : 2) : "§8").append(bs);
        }
        sb.append("\n");
        if (p.pre4Total > 0) {
            double r = (double) p.pre4Hit / p.pre4Total;
            sb.append("\n§7i4 ").append(rateCode(r, 0.75, 0.5, false)).append(Math.round(r * 100)).append("% §8(")
              .append(p.pre4Hit).append("/").append(p.pre4Total).append(")");
        }
        double d = (double) p.deaths / p.runs;
        sb.append("\n§7Deaths/run ").append(rateCode(d, 0.25, 0.5, true)).append(String.format(Locale.US, "%.2f", d));
        if (p.note != null && !p.note.isBlank()) sb.append("\n§7Note §d").append(p.note.trim());
        sb.append("\n\n§eClick to open in /tracker");
        return sb.toString();
    }

    private static String classCode(String cls) {
        return switch (cls) {
            case "Archer"  -> "§6";
            case "Berserk" -> "§c";
            case "Healer"  -> "§d";
            case "Mage"    -> "§b";
            case "Tank"    -> "§a";
            default        -> "§7";
        };
    }
}
