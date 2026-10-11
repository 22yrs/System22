package com.system22.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ColorUtil {

    private static final Pattern ORGANIC_MATTER = Pattern.compile("([\\d,]+\\.?\\d*)/(\\d+)k");
    private static final Pattern FUEL_LEVEL    = Pattern.compile("([\\d,.]+k?)/(\\d+)k");

    public static String stripColors(String input) {
        if (input == null) return "";
        return ChatUtil.stripColor(input).trim();
    }

    public static float[] parseOrganicMatter(String loreText) {
        Matcher m = ORGANIC_MATTER.matcher(loreText);
        if (!m.find()) return null;
        try {
            float current = Float.parseFloat(m.group(1).replace(",", ""));
            float max     = Float.parseFloat(m.group(2)) * 1000f;
            return new float[]{current, max};
        } catch (NumberFormatException e) {
            ErrorReport.alert("E1813", "Composter Organic Matter", "unreadable number in: " + loreText);
            return null;
        }
    }

    public static float[] parseFuelLevel(String loreText) {
        Matcher m = FUEL_LEVEL.matcher(loreText);
        if (!m.find()) return null;
        try {
            String raw = m.group(1).replace(",", "");
            float current = raw.endsWith("k")
                ? Float.parseFloat(raw.substring(0, raw.length() - 1)) * 1000f
                : Float.parseFloat(raw);
            float max = Float.parseFloat(m.group(2)) * 1000f;
            return new float[]{current, max};
        } catch (NumberFormatException e) {
            ErrorReport.alert("E1814", "Composter Fuel", "unreadable number in: " + loreText);
            return null;
        }
    }
}
