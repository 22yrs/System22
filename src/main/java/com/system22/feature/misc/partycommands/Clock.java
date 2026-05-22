package com.system22.feature.misc.partycommands;

import java.time.LocalTime;
import java.util.regex.Pattern;

public class Clock {

    private static final Pattern TIME_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)(time|clock)$");

    public static boolean tryHandle(String text, String replyTarget) {
        if (!TIME_CMD.matcher(text).matches()) return false;
        LocalTime t = LocalTime.now();
        int h = t.getHour(), m = t.getMinute(), s = t.getSecond();
        String ampm = h >= 12 ? "PM" : "AM";
        h = h % 12; if (h == 0) h = 12;
        PartyUtil.sendDelayed(String.format("pc %d:%02d:%02d %s", h, m, s, ampm), replyTarget);
        return true;
    }
}
