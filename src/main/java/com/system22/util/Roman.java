package com.system22.util;

public final class Roman {

    private Roman() {}

    public static int toInt(String s) {
        if (s == null || s.isEmpty()) return 0;
        int total = 0, prev = 0;
        for (int i = s.length() - 1; i >= 0; i--) {
            int v = switch (Character.toUpperCase(s.charAt(i))) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                case 'C' -> 100;
                case 'D' -> 500;
                case 'M' -> 1000;
                default  -> 0;
            };
            if (v == 0) return 0;
            if (v < prev) total -= v; else total += v;
            prev = v;
        }
        return total;
    }
}
