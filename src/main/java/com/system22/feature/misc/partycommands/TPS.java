package com.system22.feature.misc.partycommands;

import com.system22.feature.general.TpsTracker;

import java.util.regex.Pattern;

public class TPS {

    private static final Pattern TPS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)tps$");

    public static boolean tryHandle(String text, String replyTarget) {
        if (!TPS_CMD.matcher(text).matches()) return false;

        double cur = TpsTracker.getCurrentTps();
        double avg = TpsTracker.getAvgTps();
        String msg = String.format("TPS: %.1f, Avg: %.1f", cur, avg);
        PartyUtil.sendDelayed("pc " + msg, replyTarget);
        return true;
    }
}
