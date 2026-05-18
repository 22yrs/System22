package com.system22.feature.misc.partycommands.dungeons;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ClassAverage {

    private static final Pattern CA_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD +
        "(?i)(?:class|classaverage|ca|cl)(?:\\s+(\\S+))?$");

    private static final String[] SHORT_NAMES = {"Healer", "Mage", "Bers", "Archer", "Tank"};

    public static boolean tryHandle(String text) {
        Matcher m = CA_CMD.matcher(text);
        if (!m.matches()) return false;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        String ign = m.group(2) != null ? m.group(2) : m.group(1);
        handle(ign, apiKey);
        return true;
    }

    private static void handle(String ign, String apiKey) {
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            double[] levels = new double[PartyUtil.CLASS_KEYS.length];
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                double xp = 0;
                try {
                    xp = member.getAsJsonObject("dungeons")
                        .getAsJsonObject("player_classes")
                        .getAsJsonObject(PartyUtil.CLASS_KEYS[i])
                        .get("experience").getAsDouble();
                } catch (Exception ignored) {}
                levels[i] = PartyUtil.classLevel(xp);
            }

            double avg = 0;
            for (double l : levels) avg += l;
            avg /= levels.length;

            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < SHORT_NAMES.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(SHORT_NAMES[i]).append(' ').append(String.format("%.2f", levels[i]));
            }

            PartyUtil.sendDelayed("pc " + ign + " is Class Average "
                + String.format("%.2f", avg) + ": " + sb);
        });
    }
}
