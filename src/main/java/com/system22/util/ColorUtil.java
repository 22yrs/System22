package com.system22.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ColorUtil {

    private static final Pattern COLOR_CODE    = Pattern.compile("§[0-9a-fklmnorA-FKLMNOR]");
    // Accepts any max cap (e.g. "531,750/790k", "123,456/850k", "0/40k")
    private static final Pattern ORGANIC_MATTER = Pattern.compile("([\\d,]+\\.?\\d*)/(\\d+)k");
    // Fuel lore: "531,175/850k" or "531.2k/850k" — handles both full and abbreviated formats
    private static final Pattern FUEL_LEVEL    = Pattern.compile("([\\d,.]+k?)/(\\d+)k");
    private static final Pattern UPGRADE_TIER  = Pattern.compile("Tier[:\\s]+(\\d+)");

    public static String stripColors(String input) {
        if (input == null) return "";
        return COLOR_CODE.matcher(input).replaceAll("").trim();
    }

    /**
     * Parses organic matter from composter lore (e.g. "531,750/790k").
     * @return float[]{current, max} or null if not found
     */
    public static float[] parseOrganicMatter(String loreText) {
        Matcher m = ORGANIC_MATTER.matcher(loreText);
        if (!m.find()) return null;
        try {
            float current = Float.parseFloat(m.group(1).replace(",", ""));
            float max     = Float.parseFloat(m.group(2)) * 1000f;
            return new float[]{current, max};
        } catch (NumberFormatException e) {
            return null;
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
            String raw = m.group(1).replace(",", "");
            float current = raw.endsWith("k")
                ? Float.parseFloat(raw.substring(0, raw.length() - 1)) * 1000f
                : Float.parseFloat(raw);
            float max = Float.parseFloat(m.group(2)) * 1000f;
            return new float[]{current, max};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parses a composter upgrade tier from lore text (e.g. "Tier 15").
     * Returns 0 if not found (unupgraded or item not recognised).
     */
    public static int parseUpgradeTier(String loreText) {
        if (loreText == null) return 0;
        Matcher m = UPGRADE_TIER.matcher(loreText);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
}
