package com.system22.feature.misc.partycommands.dungeons;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RunsTilClassAverage {

    private static final Pattern RTCA_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)rtca(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");

    public static boolean tryHandle(String text) {
        Matcher rt = RTCA_CMD.matcher(text);
        if (!rt.matches()) return false;

        String sender = rt.group(1);
        String arg2   = rt.group(2);
        String arg3   = rt.group(3);

        String ign; int targetCa;
        if (arg2 == null) {
            ign = sender; targetCa = 50;
        } else if (arg3 != null) {
            // Accept either order: !rtca <ign> <#> or !rtca <#> <ign>
            Integer n2 = tryParseInt(arg2), n3 = tryParseInt(arg3);
            if      (n2 == null && n3 != null) { ign = arg2; targetCa = n3; }
            else if (n2 != null && n3 == null) { ign = arg3; targetCa = n2; }
            else return true;
        } else {
            try { targetCa = Integer.parseInt(arg2); ign = sender; }
            catch (NumberFormatException e) { ign = arg2; targetCa = 50; }
        }

        if (targetCa > 1000) return true;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        handleRtca(ign, targetCa, apiKey);
        return true;
    }

    private static Integer tryParseInt(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }

    private static void handleRtca(String ign, int targetCa, String apiKey) {
        final int ca = Math.max(0, targetCa);
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            double targetXp = PartyUtil.classLevelToXp(ca);

            double[] deficits = new double[PartyUtil.CLASS_KEYS.length];
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                double classXp = 0;
                try {
                    classXp = member.getAsJsonObject("dungeons")
                        .getAsJsonObject("player_classes")
                        .getAsJsonObject(PartyUtil.CLASS_KEYS[i])
                        .get("experience").getAsDouble();
                } catch (Exception ignored) {}
                deficits[i] = Math.max(0, targetXp - classXp);
            }

            boolean[] active = new boolean[PartyUtil.CLASS_KEYS.length];
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) active[i] = deficits[i] > 0;

            double T = 0;
            for (;;) {
                double sumDef = 0; int k = 0;
                for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) if (active[i]) { sumDef += deficits[i]; k++; }
                if (k == 0) { T = 0; break; }
                T = sumDef / (PartyUtil.CLASS_XP_DIFF + k * (double) PartyUtil.PASSIVE_CLASS_XP);
                boolean changed = false;
                for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                    if (active[i] && deficits[i] <= PartyUtil.PASSIVE_CLASS_XP * T) {
                        active[i] = false; changed = true;
                    }
                }
                if (!changed) break;
            }

            long totalRuns = 0;
            StringBuilder parts = new StringBuilder();
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                if (!active[i]) continue;
                long n = (long) Math.ceil((deficits[i] - PartyUtil.PASSIVE_CLASS_XP * T) / PartyUtil.CLASS_XP_DIFF);
                totalRuns += n;
                if (parts.length() > 0) parts.append(" | ");
                parts.append(PartyUtil.CLASS_NAMES[i]).append(' ').append(n);
            }

            if (totalRuns == 0) {
                PartyUtil.sendDelayed("pc " + ign + " has Class Average " + ca);
                return;
            }
            PartyUtil.sendDelayed("pc " + ign + " is " + totalRuns + " M7 away from CA " + ca
                + " (" + parts + ")");
        });
    }
}
