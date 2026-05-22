package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MagicPower {

    private static final Pattern MP_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)mp(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher mp = MP_CMD.matcher(text);
        if (!mp.matches()) return false;

        String ign = mp.group(2) != null ? mp.group(2) : mp.group(1);
        handleMp(ign, replyTarget);
        return true;
    }

    private static void handleMp(String ign, String replyTarget) {
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            String mp = PartyUtil.formatMagicPower(member);
            PartyUtil.sendDelayed("pc " + ign + " has " + mp + " highest mp", replyTarget);
        });
    }
}
