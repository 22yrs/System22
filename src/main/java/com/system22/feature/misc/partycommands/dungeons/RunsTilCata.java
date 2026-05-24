package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RunsTilCata {

    private static final Pattern RTC_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)rtc(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher rc = RTC_CMD.matcher(text);
        if (!rc.matches()) return false;

        String sender = rc.group(1);
        String arg2   = rc.group(2);
        String arg3   = rc.group(3);

        if (arg2 == null) return true; // level required

        String ign; int targetLevel;
        if (arg3 != null) {
            // Accept either order: !rtc <ign> <#> or !rtc <#> <ign>
            Integer n2 = tryParseInt(arg2), n3 = tryParseInt(arg3);
            if      (n2 == null && n3 != null) { ign = arg2; targetLevel = n3; }
            else if (n2 != null && n3 == null) { ign = arg3; targetLevel = n2; }
            else return true; // both or neither are numbers — invalid
        } else {
            try { targetLevel = Integer.parseInt(arg2); ign = sender; }
            catch (NumberFormatException e) { return true; }
        }

        if (targetLevel >= 1001) return true;

        handleRtc(ign, targetLevel, replyTarget);
        return true;
    }

    private static Integer tryParseInt(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }

    private static void handleRtc(String ign, int targetLevel, String replyTarget) {
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            try {
                double xp = member.getAsJsonObject("dungeons")
                    .getAsJsonObject("dungeon_types")
                    .getAsJsonObject("catacombs")
                    .get("experience").getAsDouble();
                double targetXp = PartyUtil.cataLevelToXp(targetLevel);
                if (xp >= targetXp) {
                    PartyUtil.sendDelayed("pc " + ign + " is already Cata " + targetLevel, replyTarget);
                    return;
                }
                long runs = (long) Math.ceil((targetXp - xp) / PartyUtil.CATA_XP_PER_RUN);
                PartyUtil.sendDelayed("pc " + ign + " has " + String.format("%,d", runs) + " runs until Cata " + targetLevel, replyTarget);
            } catch (Exception ignored) {
                PartyUtil.mc(() -> ChatUtil.msg("§c" + ign + " has no catacombs data"));
            }
        });
    }
}
