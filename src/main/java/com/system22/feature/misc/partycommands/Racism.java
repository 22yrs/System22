package com.system22.feature.misc.partycommands;

import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Racism {

    private static final Pattern RACISM_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)racism$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher m = RACISM_CMD.matcher(text);
        if (!m.matches()) return false;
        String ign = m.group(1);
        int pct = ThreadLocalRandom.current().nextInt(1, 101);
        PartyUtil.sendDelayed("pc " + ign + " is " + pct + "% racist. Racism is not allowed!", replyTarget);
        return true;
    }
}
