package com.system22.feature.misc.partycommands;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Invite {

    private static final Pattern INVITE_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)inv (.+)$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher inv = INVITE_CMD.matcher(text);
        if (!inv.matches()) return false;
        PartyUtil.sendDelayed("p " + inv.group(2), replyTarget);
        return true;
    }
}
