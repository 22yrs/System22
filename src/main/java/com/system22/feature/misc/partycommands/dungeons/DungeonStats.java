package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DungeonStats {

    private static final Pattern STATS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)stats(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher st = STATS_CMD.matcher(text);
        if (!st.matches()) return false;

        String target = st.group(2) != null ? st.group(2) : st.group(1);
        handleStats(target, replyTarget);
        return true;
    }

    private static void handleStats(String ign, String replyTarget) {
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            String cata  = PartyUtil.formatCataLevel(member);
            String spr   = PartyUtil.formatSecretsPerRun(member);
            String mp    = PartyUtil.formatMagicPower(member);
            long[] pb    = PartyUtil.extractPb(member, "master_catacombs", "7");
            String pbStr = pb[0] < 0 ? "no M7 PB" : "a PB of " + PartyUtil.formatTime(pb[0]) + PartyUtil.tierSuffix(pb[1]);
            PartyUtil.sendDelayed("pc " + ign + " is " + cata + " with " + spr + " S/R, " + mp + " MP, with " + pbStr, replyTarget);
        });
    }
}
