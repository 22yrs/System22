package com.system22.feature.misc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SwearFilter {

    private static final int MAX_SPELLED = 24;

    private static final String[][] WORDS = {
        {"fuck", "", "s", "er", "ers", "ed", "ing", "in", "face", "faces", "head", "heads", "wit", "wits", "tard", "tards", "off", "boy", "boys"},
        {"motherfuck", "", "s", "er", "ers", "ing", "in"},
        {"fuk", "", "s", "er", "ers", "ed", "ing", "in"},
        {"fck", "", "s", "er", "ers", "ed", "ing", "in"},
        {"shit", "", "s", "ty", "ter", "ters", "ting", "ted", "head", "heads", "hole", "holes", "face", "faces", "post", "posts", "show", "shows"},
        {"bullshit", "", "s", "ting", "ted", "ter", "ters"},
        {"bitch", "", "es", "y", "ing", "ed"},
        {"cunt", "", "s"},
        {"dick", "", "s", "head", "heads"},
        {"cock", "", "s", "sucker", "suckers"},
        {"pussy", ""},
        {"pussies", ""},
        {"ass", "", "es", "hole", "holes", "hat", "hats", "wipe", "wipes"},
        {"jackass", "", "es"},
        {"dumbass", "", "es"},
        {"bastard", "", "s"},
        {"slut", "", "s", "ty"},
        {"whore", "", "s"},
        {"fag", "", "s", "got", "gots"},
        {"nigger", "", "s"},
        {"nigga", "", "s", "z"},
        {"retard", "", "s", "ed"},
        {"twat", "", "s"},
        {"wank", "", "er", "ers", "ing", "ed"},
        {"bollocks", ""},
        {"dildo", "", "s"},
        {"piss", "", "ed", "ing"},
    };

    private static final List<int[]> FORMS = new ArrayList<>();

    static {
        for (String[] w : WORDS) for (int i = 1; i < w.length; i++) FORMS.add(runs(w[0] + w[i]));
    }

    private SwearFilter() {}

    public static String mask(String text) {
        if (text == null || text.isEmpty()) return text;
        char[] out = text.toCharArray();
        boolean changed = false;
        List<int[]> singles = new ArrayList<>();
        int i = 0, n = text.length();
        while (i < n) {
            if (!wordChar(text.charAt(i))) {
                i++;
                continue;
            }
            int start = i;
            while (i < n && wordChar(text.charAt(i))) i++;
            changed |= token(text, start, i, out);
            if (i - start == 1 && Character.isLetterOrDigit(text.charAt(start)) && (singles.isEmpty() || gapOk(text, singles.getLast()[0] + 1, start))) {
                singles.add(new int[] {start});
            } else {
                changed |= spelled(text, singles, out);
                singles.clear();
                if (i - start == 1 && Character.isLetterOrDigit(text.charAt(start))) singles.add(new int[] {start});
            }
        }
        changed |= spelled(text, singles, out);
        return changed ? new String(out) : text;
    }

    private static boolean token(String text, int start, int end, char[] out) {
        if (hit(text, start, end)) return star(out, start, end);
        int a = start, b = end;
        while (a < b && !Character.isLetter(text.charAt(a))) a++;
        while (b > a && !Character.isLetter(text.charAt(b - 1))) b--;
        if ((a != start || b != end) && b - a > 1 && hit(text, a, b)) return star(out, a, b);
        return false;
    }

    private static boolean spelled(String text, List<int[]> singles, char[] out) {
        int n = Math.min(singles.size(), MAX_SPELLED);
        if (n < 3) return false;
        StringBuilder sb = new StringBuilder(n);
        for (int k = 0; k < n; k++) sb.append(text.charAt(singles.get(k)[0]));
        String letters = sb.toString();
        boolean changed = false;
        for (int a = 0; a < n; a++) {
            for (int b = n; b >= a + 3; b--) {
                if (!hit(letters, a, b)) continue;
                for (int k = a + 1; k < b; k++) {
                    int p = singles.get(k)[0];
                    if (out[p] != '*') {
                        out[p] = '*';
                        changed = true;
                    }
                }
                a = b - 1;
                break;
            }
        }
        return changed;
    }

    private static boolean gapOk(String text, int from, int to) {
        if (to - from < 1 || to - from > 2) return false;
        for (int k = from; k < to; k++) {
            char c = text.charAt(k);
            if (c != ' ' && c != '.' && c != '-' && c != '_' && c != '*' && c != ',') return false;
        }
        return true;
    }

    private static boolean star(char[] out, int start, int end) {
        boolean changed = false;
        for (int k = start + 1; k < end; k++) {
            if (out[k] != '*') {
                out[k] = '*';
                changed = true;
            }
        }
        return changed;
    }

    private static boolean hit(String text, int start, int end) {
        StringBuilder sb = new StringBuilder(end - start);
        boolean letter = false;
        for (int k = start; k < end; k++) {
            char raw = Character.toLowerCase(text.charAt(k));
            if (raw >= 'a' && raw <= 'z') letter = true;
            char c = leet(raw);
            if (c < 'a' || c > 'z') return false;
            sb.append(c);
        }
        if (!letter) return false;
        int[] r = runs(sb.toString());
        for (int[] f : FORMS) if (covers(r, f)) return true;
        return false;
    }

    private static boolean covers(int[] token, int[] form) {
        if (token.length != form.length) return false;
        for (int k = 0; k < form.length; k += 2) {
            if (token[k] != form[k] || token[k + 1] < form[k + 1]) return false;
        }
        return true;
    }

    private static int[] runs(String s) {
        String w = s.toLowerCase(Locale.ROOT);
        int[] tmp = new int[w.length() * 2];
        int len = 0;
        for (int k = 0; k < w.length(); k++) {
            char c = w.charAt(k);
            if (len > 0 && tmp[len - 2] == c) tmp[len - 1]++;
            else {
                tmp[len++] = c;
                tmp[len++] = 1;
            }
        }
        int[] out = new int[len];
        System.arraycopy(tmp, 0, out, 0, len);
        return out;
    }

    private static char leet(char c) {
        return switch (c) {
            case '0' -> 'o';
            case '1', '!', '|' -> 'i';
            case '3' -> 'e';
            case '4', '@' -> 'a';
            case '5', '$' -> 's';
            case '7', '+' -> 't';
            case '8' -> 'b';
            case '9' -> 'g';
            default -> c;
        };
    }

    private static boolean wordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '@' || c == '$' || c == '!' || c == '|' || c == '+';
    }
}
