package com.system22.feature.misc.partycommands;

import com.system22.feature.general.ClientStatsTracker;

import java.util.regex.Pattern;

public class Ping {

    private static final Pattern PING_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)ping$");

    public static boolean tryHandle(String text) {
        if (!PING_CMD.matcher(text).matches()) return false;
        int cur = ClientStatsTracker.getCurrentPing();
        int avg = ClientStatsTracker.getAvgPing();
        if (cur < 0) {
            PartyUtil.sendDelayed("pc Ping: N/A");
        } else {
            PartyUtil.sendDelayed("pc Ping: " + cur + "ms, Avg: " + avg + "ms");
        }
        return true;
    }
}
