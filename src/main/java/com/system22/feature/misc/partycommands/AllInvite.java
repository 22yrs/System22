package com.system22.feature.misc.partycommands;

import java.util.regex.Pattern;

public class AllInvite {

    private static final Pattern ALL_INV_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)(ai|allinv)$");

    public static boolean tryHandle(String text, String replyTarget) {
        if (!ALL_INV_CMD.matcher(text).matches()) return false;
        PartyUtil.sendDelayed("p setting allinvite", replyTarget);
        return true;
    }
}
