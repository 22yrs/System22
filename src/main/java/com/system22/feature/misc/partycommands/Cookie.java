package com.system22.feature.misc.partycommands;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Cookie {

    private static final Pattern COOKIE_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)cookie$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher m = COOKIE_CMD.matcher(text);
        if (!m.matches()) return false;
        String ign = m.group(1);
        PartyUtil.sendDelayed("pc " + ign + " gets a cookie", replyTarget);
        return true;
    }
}
