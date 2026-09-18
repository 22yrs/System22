package com.system22.feature.dev.streamchat;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class ChatFilter {

    private ChatFilter() {}

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final Set<String> SLURS = setOf(
        "nigger", "nigga", "niger", "negro", "coon", "spic", "wetback", "beaner",
        "chink", "gook", "jap", "zipperhead", "paki", "raghead", "towelhead", "sandnigger",
        "kike", "yid", "heeb", "shylock",
        "faggot", "fag", "fags", "faggy", "dyke", "tranny", "trannie", "shemale", "ladyboy",
        "retard", "retarded", "tard", "mongoloid", "spastic", "cripple",
        "gypsy", "gyppo", "abo", "boong", "kaffir", "gringo", "wop", "dago", "polack",
        "jigaboo", "porchmonkey", "tarbaby", "groid", "muzzie"
    );

    private static final Set<String> SLURS_ANYWHERE = setOf(
        "nigger", "nigga", "faggot", "tranny", "kike", "chink", "wetback", "sandnigger",
        "jigaboo", "kaffir", "spastic", "retard"
    );

    private static final Set<String> PROFANITY = setOf(
        "fuck", "fucking", "fucked", "fucker", "fucks", "motherfucker", "mofo",
        "shit", "shitting", "shitty", "bullshit", "shite",
        "bitch", "bitches", "bitching", "cunt", "twat", "whore", "slut", "hoe",
        "ass", "asshole", "arse", "arsehole", "jackass", "dumbass", "badass",
        "dick", "dickhead", "cock", "prick", "pussy", "wanker", "wank", "bollocks",
        "bastard", "damn", "goddamn", "piss", "pissed", "crap", "douche", "douchebag",
        "nutsack", "jerkoff", "blowjob", "cum", "dildo", "boner"
    );

    public static boolean blocks(String text) {
        if (text == null || text.isEmpty()) return false;

        Set<String> custom = extra(true);
        for (String token : SPACES.split(text)) {
            String plain = normalise(token, false);
            if (plain.isEmpty()) continue;
            if (SLURS.contains(plain) || custom.contains(plain)) return true;
            String squashed = normalise(token, true);
            if (squashed.length() >= 5 && (SLURS.contains(squashed) || custom.contains(squashed))) {
                return true;
            }
        }

        String joined = normalise(text, false);
        for (String s : SLURS_ANYWHERE) {
            if (joined.contains(s)) return true;
        }
        return false;
    }

    public static String mask(String text) {
        if (text == null || text.isEmpty()) return text;
        if (!StreamChatConfig.get().filterProfanity) return text;

        Set<String> custom = extra(false);
        StringBuilder out = null;
        int i = 0, len = text.length();
        while (i < len) {
            if (Character.isWhitespace(text.charAt(i))) {
                if (out != null) out.append(text.charAt(i));
                i++;
                continue;
            }
            int start = i;
            while (i < len && !Character.isWhitespace(text.charAt(i))) i++;

            if (!isProfane(text, start, i, custom)) {
                if (out != null) out.append(text, start, i);
                continue;
            }
            if (out == null) out = new StringBuilder(len).append(text, 0, start);
            out.append("*".repeat(i - start));
        }
        return out == null ? text : out.toString();
    }

    private static boolean isProfane(String text, int from, int to, Set<String> custom) {
        String plain = normalise(text, from, to, false);
        if (plain.isEmpty()) return false;
        if (PROFANITY.contains(plain) || custom.contains(plain)) return true;
        String squashed = normalise(text, from, to, true);
        return squashed.length() >= 5 && (PROFANITY.contains(squashed) || custom.contains(squashed));
    }

    private static List<String> blockedSrc, filteredSrc;
    private static Set<String> blockedCache = Set.of(), filteredCache = Set.of();

    private static synchronized Set<String> extra(boolean blocked) {
        StreamChatConfig cfg = StreamChatConfig.get();
        var src = blocked ? cfg.extraBlockedWords : cfg.extraFilteredWords;
        if (src == null) return Set.of();

        if (blocked ? src == blockedSrc : src == filteredSrc) {
            return blocked ? blockedCache : filteredCache;
        }

        Set<String> out = new HashSet<>();
        for (String w : src) {
            if (w == null) continue;
            String n = normalise(w, false);
            if (!n.isEmpty()) out.add(n);
        }
        out = Set.copyOf(out);
        if (blocked) { blockedSrc = src;  blockedCache = out;  }
        else         { filteredSrc = src; filteredCache = out; }
        return out;
    }

    private static String normalise(String s, boolean collapseRepeats) {
        return normalise(s, 0, s.length(), collapseRepeats);
    }

    private static String normalise(String s, int from, int to, boolean collapseRepeats) {
        StringBuilder sb = new StringBuilder(to - from);
        char prev = 0;
        for (int i = from; i < to; i++) {
            char c = deleet(Character.toLowerCase(s.charAt(i)));
            if (c < 'a' || c > 'z') continue;
            if (collapseRepeats && c == prev) continue;
            sb.append(c);
            prev = c;
        }
        return sb.toString();
    }

    private static char deleet(char c) {
        return switch (c) {
            case '4', '@' -> 'a';
            case '8'      -> 'b';
            case '3', '€' -> 'e';
            case '6'      -> 'g';
            case '1', '!', '|' -> 'i';
            case '0'      -> 'o';
            case '5', '$' -> 's';
            case '7', '+' -> 't';
            case '9'      -> 'q';
            default       -> c;
        };
    }

    private static Set<String> setOf(String... words) {
        Set<String> s = new HashSet<>();
        for (String w : words) s.add(w.toLowerCase(Locale.ROOT));
        return s;
    }
}
