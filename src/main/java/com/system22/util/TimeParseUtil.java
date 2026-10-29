package com.system22.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TimeParseUtil {

    private static final Pattern TOKEN = Pattern.compile(
            "(\\d+)\\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)");
    private static final Pattern BARE_NUMBER = Pattern.compile("\\d+");

    public static long parseToMs(String input) {
        return parseToMs(input, 60_000L);
    }

    public static long parseToMs(String input, long bareUnitMs) {
        if (input == null) return -1;
        String s = input.toLowerCase(Locale.ROOT).trim();
        if (s.isEmpty()) return -1;

        if (BARE_NUMBER.matcher(s).matches()) {
            if (s.length() > 9) return -1;
            long n = Long.parseLong(s);
            return n > 0 ? n * bareUnitMs : -1;
        }

        Matcher m = TOKEN.matcher(s);
        long total = 0;
        int end = 0;
        boolean found = false;
        while (m.find()) {
            if (m.start() != end) return -1;
            end = m.end();
            if (m.group(1).length() > 9) return -1;
            long n = Long.parseLong(m.group(1));
            String unit = m.group(2);
            long mult;
            if (unit.startsWith("h"))      mult = 3_600_000L;
            else if (unit.startsWith("m")) mult = 60_000L;
            else                            mult = 1_000L;
            total += n * mult;
            found = true;
            while (end < s.length() && s.charAt(end) == ' ') end++;
            m.region(end, s.length());
        }
        if (!found || end != s.length()) return -1;
        return total > 0 ? total : -1;
    }

    public static String formatShort(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, mi = (s % 3600) / 60, se = s % 60;
        if (h >= 1) return h + "h " + mi + "m";
        if (mi >= 1) return mi + "m " + se + "s";
        return se + "s";
    }

    public static String formatLong(long ms) {
        if (ms <= 0) return "0 seconds";
        long s = ms / 1000;
        long h = s / 3600;
        long mi = (s % 3600) / 60;
        long se = s % 60;
        StringBuilder sb = new StringBuilder();
        if (h  > 0) sb.append(h).append(h  == 1 ? " hour"   : " hours");
        if (mi > 0) { if (sb.length() > 0) sb.append(' '); sb.append(mi).append(mi == 1 ? " minute" : " minutes"); }
        if (se > 0) { if (sb.length() > 0) sb.append(' '); sb.append(se).append(se == 1 ? " second" : " seconds"); }
        return sb.toString();
    }
}
