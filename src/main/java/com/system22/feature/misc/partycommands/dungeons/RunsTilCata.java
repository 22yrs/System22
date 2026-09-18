package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RunsTilCata {

    private static final Pattern RTC_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD +
        "(?i)rtc(?:\\s+(\\S+)(?:\\s+(\\S+)(?:\\s+(\\S+))?)?)?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher rc = RTC_CMD.matcher(text);
        if (!rc.matches()) return false;

        PartyUtil.TargetArgs a = PartyUtil.parseTargetArgs(rc.group(1), rc.group(2), rc.group(3), rc.group(4));
        if (a.level() == null || a.level() >= 1001) return true;

        int floorIdx = a.floorIdx() < 0 ? PartyUtil.M7_IDX : a.floorIdx();
        if (!PartyUtil.hasTrackedXp(floorIdx, "Catacombs")) return true;

        handleRtc(a.ign(), a.level(), floorIdx, replyTarget);
        return true;
    }

    private static void handleRtc(String ign, int targetLevel, int floorIdx, String replyTarget) {
        final double xpPerRun = PartyUtil.cataXpPerRun(floorIdx);
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            try {
                double xp = PartyUtil.cataXp(member);
                double targetXp = PartyUtil.cataLevelToXp(targetLevel);
                if (xp >= targetXp) {
                    PartyUtil.sendDelayed("pc " + ign + " is already Cata " + targetLevel, replyTarget);
                    return;
                }
                long runs = (long) Math.ceil((targetXp - xp) / xpPerRun);
                PartyUtil.sendDelayed("pc " + ign + " has " + String.format(Locale.US, "%,d", runs)
                    + " " + PartyUtil.floorLabel(floorIdx) + " runs until Cata " + targetLevel, replyTarget);
            } catch (Exception ignored) {
                PartyUtil.mc(() -> ChatUtil.msg("§c" + ign + " has no catacombs data"));
            }
        });
    }
}
