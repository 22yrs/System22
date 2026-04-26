package com.system22.feature.misc.partycommands.dungeons;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RunsTilCata {

    private static final Pattern RTC_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)rtc(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");

    public static boolean tryHandle(String text) {
        Matcher rc = RTC_CMD.matcher(text);
        if (!rc.matches()) return false;

        String sender = rc.group(1);
        String arg2   = rc.group(2);
        String arg3   = rc.group(3);

        if (arg2 == null) return true; // level required

        String ign; int targetLevel;
        if (arg3 != null) {
            ign = arg2;
            try { targetLevel = Integer.parseInt(arg3); } catch (NumberFormatException e) { return true; }
        } else {
            try { targetLevel = Integer.parseInt(arg2); ign = sender; }
            catch (NumberFormatException e) { return true; }
        }

        if (targetLevel >= 1001) return true;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        handleRtc(ign, targetLevel, apiKey);
        return true;
    }

    private static void handleRtc(String ign, int targetLevel, String apiKey) {
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            try {
                double xp = member.getAsJsonObject("dungeons")
                    .getAsJsonObject("dungeon_types")
                    .getAsJsonObject("catacombs")
                    .get("experience").getAsDouble();
                double targetXp = PartyUtil.cataLevelToXp(targetLevel);
                if (xp >= targetXp) {
                    PartyUtil.sendDelayed("pc " + ign + " is already Cata " + targetLevel);
                    return;
                }
                long runs = (long) Math.ceil((targetXp - xp) / PartyUtil.CATA_XP_PER_RUN);
                PartyUtil.sendDelayed("pc " + runs + " runs until Cata " + targetLevel);
            } catch (Exception ignored) {
                PartyUtil.mc(() -> ChatUtil.msg("§c" + ign + " has no catacombs data"));
            }
        });
    }
}
