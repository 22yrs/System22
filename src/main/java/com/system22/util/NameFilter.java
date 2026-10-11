package com.system22.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class NameFilter {

    private static final Logger LOG = LoggerFactory.getLogger("System22/NameFilter");

    private static final String LIST = "/assets/system22/namefilter.txt";
    private static final char SECTION = (char) 0xA7;
    private static final int CACHE_MAX = 512;

    private static final String[][] SHAPES = {
        {"\\/\\/", "w"}, {"|-|", "h"}, {"|_|", "u"}, {"/\\/", "n"}, {"|\\|", "n"},
        {"|<", "k"}, {"|>", "p"}, {"|)", "d"}, {"|3", "b"}, {"|=", "f"}, {"/\\", "a"},
        {"\\/", "v"}, {"><", "x"}, {"()", "o"}, {"[]", "o"}, {"vv", "w"}, {"ph", "f"},
    };

    private record Needle(String collapsed, int[] runs) {}

    private static volatile List<Needle> blocked = List.of();
    private static volatile List<String> allowed = List.of();
    private static volatile boolean loaded = false;
    private static boolean loadFailed = false;
    private static final Map<String, Boolean> CACHE = new ConcurrentHashMap<>();

    private NameFilter() {}

    public static boolean isClean(String raw) {
        if (raw == null || raw.isEmpty()) return true;
        Boolean hit = CACHE.get(raw);
        if (hit != null) return hit;
        boolean ok = check(raw);
        if (CACHE.size() >= CACHE_MAX) CACHE.clear();
        CACHE.put(raw, ok);
        return ok;
    }

    private static boolean check(String raw) {
        ensureLoaded();
        String dec = decolor(raw);
        String plain = strip(fold(dec, false));
        if (!scan(plain)) return false;
        String alt = strip(fold(dec, true));
        return alt.equals(plain) || scan(alt);
    }

    private static boolean scan(String letters) {
        for (String allow : allowed) letters = letters.replace(allow, ".");
        if (letters.isEmpty()) return true;

        StringBuilder collapsed = new StringBuilder(letters.length());
        int[] runs = new int[letters.length()];
        int n = 0;
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            if (n > 0 && collapsed.charAt(n - 1) == c && c != '.') {
                runs[n - 1]++;
            } else {
                collapsed.append(c);
                runs[n++] = 1;
            }
        }
        String hay = collapsed.toString();

        for (Needle needle : blocked) {
            int from = 0;
            while (true) {
                int at = hay.indexOf(needle.collapsed, from);
                if (at < 0) break;
                if (runsFit(runs, at, needle.runs)) return false;
                from = at + 1;
            }
        }
        return true;
    }

    private static boolean runsFit(int[] hayRuns, int at, int[] needRuns) {
        for (int i = 0; i < needRuns.length; i++) {
            if (hayRuns[at + i] < needRuns[i]) return false;
        }
        return true;
    }

    private static String decolor(String s) {
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if ((c == '&' || c == SECTION) && i + 1 < s.length()) {
                i += (c == '&' && s.charAt(i + 1) == '#' && CosmeticTextReplacer.isHex6(s, i + 2)) ? 8 : 2;
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static String fold(String s, boolean alt) {
        String d = Normalizer.normalize(s, Normalizer.Form.NFKD);
        StringBuilder b = new StringBuilder(d.length());
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) continue;
            b.append(Character.toLowerCase(c));
        }
        String t = b.toString();
        for (String[] shape : SHAPES) t = t.replace(shape[0], shape[1]);

        StringBuilder out = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) out.append(homoglyph(t.charAt(i), alt));
        return out.toString();
    }

    private static char homoglyph(char c, boolean alt) {
        if (alt) {
            switch (c) {
                case 0x043D: return 'n';
                case 0x0438: return 'n';
                case 0x04BB: return 'n';
                case 0x0433: return 'r';
                case 0x043F: return 'n';
                default: break;
            }
        }
        switch (c) {
            case 0x0430: return 'a'; case 0x0432: return 'b'; case 0x0435: return 'e';
            case 0x043A: return 'k'; case 0x043C: return 'm'; case 0x043D: return 'h';
            case 0x043E: return 'o'; case 0x0440: return 'p'; case 0x0441: return 'c';
            case 0x0442: return 't'; case 0x0443: return 'y'; case 0x0445: return 'x';
            case 0x0456: return 'i'; case 0x0458: return 'j'; case 0x0455: return 's';
            case 0x0501: return 'd'; case 0x0261: return 'g'; case 0x04BB: return 'h';
            case 0x0578: return 'n'; case 0x0576: return 'n'; case 0x0585: return 'o';
            case 0x0561: return 'a';
            case 0x057D: return 's'; case 0x0563: return 'g';
            case 0x03B1: return 'a'; case 0x03B2: return 'b'; case 0x03B5: return 'e';
            case 0x03B9: return 'i'; case 0x03BA: return 'k'; case 0x03BD: return 'v';
            case 0x03BF: return 'o'; case 0x03C1: return 'p'; case 0x03C4: return 't';
            case 0x03C5: return 'u'; case 0x03C7: return 'x'; case 0x03B3: return 'y';
            case 0x03B7: return 'n'; case 0x03B6: return 'z'; case 0x03C3: return 'o';
            case '0': return 'o'; case '1': return 'i'; case '3': return 'e'; case '4': return 'a';
            case '5': return 's'; case '6': return 'g'; case '7': return 't'; case '8': return 'b';
            case '9': return 'g'; case '@': return 'a'; case '$': return 's'; case '!': return 'i';
            case '|': return 'i'; case '+': return 't';
            case 0x00A3: return 'l'; case 0x00A2: return 'c'; case 0x20AC: return 'e';
            default: return c;
        }
    }

    private static String strip(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c)) b.append(c);
        }
        return b.toString();
    }

    private static synchronized void ensureLoaded() {
        if (loaded || loadFailed) return;
        List<Needle> block = new ArrayList<>();
        List<String> allow = new ArrayList<>();
        InputStream stream = NameFilter.class.getResourceAsStream(LIST);
        if (stream == null) {
            loadFailed = true;
            LOG.warn("name filter list unavailable: missing {}", LIST);
            ErrorReport.alert("E1811", "Cosmetic Name Filter", "missing " + LIST + " in the jar, names are not filtered");
            return;
        }
        try (InputStream in = stream;
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {

            boolean allowSection = false;
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (line.equals("#block")) { allowSection = false; continue; }
                if (line.equals("#allow")) { allowSection = true;  continue; }
                if (line.startsWith("#")) continue;

                String word;
                try {
                    word = new String(Base64.getDecoder().decode(line), StandardCharsets.UTF_8);
                } catch (IllegalArgumentException bad) {
                    continue;
                }
                String norm = strip(fold(word, false));
                if (norm.isEmpty()) continue;
                if (allowSection) allow.add(norm);
                else block.add(toNeedle(norm));
            }
        } catch (Throwable t) {
            loadFailed = true;
            LOG.warn("name filter list unavailable: {}", t.toString());
            ErrorReport.send("E1812", "Cosmetic Name Filter", t);
            return;
        }
        allow.sort((a, b) -> b.length() - a.length());
        blocked = List.copyOf(block);
        allowed = List.copyOf(allow);
        loaded = true;
        CACHE.clear();
    }

    private static Needle toNeedle(String norm) {
        StringBuilder c = new StringBuilder();
        List<Integer> runs = new ArrayList<>();
        for (int i = 0; i < norm.length(); i++) {
            char ch = norm.charAt(i);
            if (c.length() > 0 && c.charAt(c.length() - 1) == ch) {
                runs.set(runs.size() - 1, runs.get(runs.size() - 1) + 1);
            } else {
                c.append(ch);
                runs.add(1);
            }
        }
        int[] r = new int[runs.size()];
        for (int i = 0; i < r.length; i++) r[i] = runs.get(i);
        return new Needle(c.toString(), r);
    }
}
