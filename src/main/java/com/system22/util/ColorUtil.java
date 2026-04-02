package com.system22.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ColorUtil {

    private static final Pattern COLOR_CODE    = Pattern.compile("§[0-9a-fklmnorA-FKLMNOR]");
    private static final Pattern ORGANIC_MATTER = Pattern.compile("([\\d,]+\\.?\\d*)/790k");
    // Fuel lore: "531,175/850k" or "531.2k/850k" — handles both full and abbreviated formats
    private static final Pattern FUEL_LEVEL    = Pattern.compile("([\\d,.]+k?)/(\\d+)k");

    public static String stripColors(String input) {
        if (input == null) return "";
        return COLOR_CODE.matcher(input).replaceAll("").trim();
    }

    public static float parseOrganicMatter(String loreText) {
        Matcher m = ORGANIC_MATTER.matcher(loreText);
        if (!m.find()) return -1;
        try {
            return Float.parseFloat(m.group(1).replace(",", ""));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Parses fuel level from composter lore (e.g. "150,000/200k").
     * @return float[]{current, max} or null if not found
     */
    public static float[] parseFuelLevel(String loreText) {
        Matcher m = FUEL_LEVEL.matcher(loreText);
        if (!m.find()) return null;
        try {
            float current = Float.parseFloat(m.group(1).replace(",", ""));
            float max     = Float.parseFloat(m.group(2)) * 1000f;
            return new float[]{current, max};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}