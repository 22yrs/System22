package com.system22.feature.misc.partycommands;

import net.minecraft.client.Minecraft;

import java.util.regex.Pattern;

public class FPS {

    private static final Pattern FPS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "\\S+: " + PartyUtil.CMD + "(?i)fps$");

    public static boolean tryHandle(String text) {
        if (!FPS_CMD.matcher(text).matches()) return false;
        PartyUtil.sendDelayed("pc FPS: " + Minecraft.getInstance().getFps());
        return true;
    }
}
