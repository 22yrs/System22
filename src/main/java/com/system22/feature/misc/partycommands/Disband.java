package com.system22.feature.misc.partycommands;

import java.util.regex.Pattern;

public class Disband {

    private static final Pattern DISBAND_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)(disband|d|dis)$");

    public static boolean tryHandle(String text, String replyTarget) {
        if (!DISBAND_CMD.matcher(text).matches()) return false;
        PartyUtil.sendDelayed("p disband", replyTarget);
        return true;
    }
}
