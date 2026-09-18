package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CatacombsLevel {

    private static final Pattern CATA_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)(?:cata|c)(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher ct = CATA_CMD.matcher(text);
        if (!ct.matches()) return false;

        String ign = ct.group(2) != null ? ct.group(2) : ct.group(1);
        handleCata(ign, replyTarget);
        return true;
    }

    private static void handleCata(String ign, String replyTarget) {
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            try {
                double xp = PartyUtil.cataXp(member);
                double level = PartyUtil.cataLevel(xp);
                if (level >= 1000) return;
                PartyUtil.sendDelayed("pc " + ign + " is " + String.format(Locale.US, "C%.2f", level) + " " + PartyUtil.formatXp(xp) + " XP", replyTarget);
            } catch (Exception ignored) {
                PartyUtil.mc(() -> ChatUtil.msg("§c" + ign + " has no catacombs data"));
            }
        });
    }
}
