package com.system22.feature.misc.partycommands;

import com.system22.feature.general.ClientStatsTracker;

import java.util.regex.Pattern;

public class FPS {

    private static final Pattern FPS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)fps$");

    public static boolean tryHandle(String text, String replyTarget) {
        if (!FPS_CMD.matcher(text).matches()) return false;
        int cur = ClientStatsTracker.getCurrentFps();
        int avg = ClientStatsTracker.getAvgFps();
        PartyUtil.sendDelayed("pc FPS: " + cur + ", Avg: " + avg, replyTarget);
        return true;
    }
}
