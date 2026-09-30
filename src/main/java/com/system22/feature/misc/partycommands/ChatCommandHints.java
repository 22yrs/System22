package com.system22.feature.misc.partycommands;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatCommandHints {

    public record Hint(String ghost, Suggestions suggestions) {}

    private static final String NUM = "<number>", IGN = "<ign>", FLOOR = "<floor>";
    private static final String[] NUM_IGN_FLOOR = { NUM, IGN, FLOOR };
    private static final String[] IGN_FLOOR     = { IGN, FLOOR };
    private static final String[] IGN_ONLY      = { IGN };

    private static final Map<String, String[]> ARGS = Map.ofEntries(
        Map.entry("rtc", NUM_IGN_FLOOR), Map.entry("rtca", NUM_IGN_FLOOR),
        Map.entry("pb", IGN_FLOOR), Map.entry("runs", IGN_FLOOR),
        Map.entry("cata", IGN_ONLY), Map.entry("c", IGN_ONLY), Map.entry("stats", IGN_ONLY),
        Map.entry("mp", IGN_ONLY), Map.entry("secrets", IGN_ONLY), Map.entry("s", IGN_ONLY),
        Map.entry("class", IGN_ONLY), Map.entry("classaverage", IGN_ONLY), Map.entry("ca", IGN_ONLY),
        Map.entry("cl", IGN_ONLY), Map.entry("kick", IGN_ONLY), Map.entry("k", IGN_ONLY),
        Map.entry("inv", IGN_ONLY));

    private static final List<String> FLOORS = List.of(
        "e", "f1", "f2", "f3", "f4", "f5", "f6", "f7", "m1", "m2", "m3", "m4", "m5", "m6", "m7");
    private static final List<String> KUUDRA = List.of("t1", "t2", "t3", "t4", "t5");

    private static final Pattern LINE = Pattern.compile("^(?:/pc )?[!.](\\w+)( .*)?$", Pattern.CASE_INSENSITIVE);

    private ChatCommandHints() {}

    public static Hint of(String text) {
        if (text.isEmpty() || "!./".indexOf(text.charAt(0)) < 0) return null;
        Matcher m = LINE.matcher(text);
        if (!m.matches()) return null;
        String cmd = m.group(1).toLowerCase(Locale.ROOT);
        String[] args = ARGS.get(cmd);
        if (args == null) return null;

        if (m.group(2) == null) return new Hint(" " + String.join(" ", args), empty(text.length()));

        String[] tokens = m.group(2).substring(1).split(" ", -1);
        int idx = tokens.length - 1;
        if (idx >= args.length) return null;
        String partial = tokens[idx];
        String ghost = partial.isEmpty() ? join(args, idx, "") : join(args, idx + 1, " ");

        int start = text.length() - partial.length();
        List<String> pool = switch (args[idx]) {
            case IGN   -> players();
            case FLOOR -> cmd.equals("runs") ? concat(FLOORS, KUUDRA) : FLOORS;
            default    -> List.of();
        };
        String low = partial.toLowerCase(Locale.ROOT);
        StringRange range = StringRange.between(start, text.length());
        List<Suggestion> list = new ArrayList<>();
        for (String s : pool) if (s.toLowerCase(Locale.ROOT).startsWith(low)) list.add(new Suggestion(range, s));
        return new Hint(ghost.isEmpty() ? null : ghost, list.isEmpty() ? empty(text.length()) : new Suggestions(range, list));
    }

    private static Suggestions empty(int at) {
        return new Suggestions(StringRange.at(at), List.of());
    }

    private static String join(String[] args, int from, String lead) {
        return from >= args.length ? "" : lead + String.join(" ", List.of(args).subList(from, args.length));
    }

    private static List<String> concat(List<String> a, List<String> b) {
        List<String> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    private static List<String> players() {
        List<TrackerPlayer> ps = new ArrayList<>();
        for (TrackerPlayer p : TrackerStore.players.values()) if (p.runs > 0) ps.add(p);
        ps.sort(Comparator.comparingInt((TrackerPlayer p) -> p.runs).reversed());
        List<String> out = new ArrayList<>(ps.size());
        for (TrackerPlayer p : ps) out.add(p.shown());
        return out;
    }
}
