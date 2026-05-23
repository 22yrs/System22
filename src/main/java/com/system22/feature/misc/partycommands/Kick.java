package com.system22.feature.misc.partycommands;

import net.minecraft.client.Minecraft;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * !kick / !k / .kick / .k — kicks a party member.
 * Partial-name match against the tracked member list (Odin-style):
 *   "!kick 22" → kicks "22yrs" if they're in the party.
 * Falls back to the sender if no name argument is given.
 */
public class Kick {

    private static final Pattern KICK_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "(\\w+): " + PartyUtil.CMD + "(?i)(?:kick|k)(?:\\s+(\\S+))?\\s*$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher m = KICK_CMD.matcher(text);
        if (!m.matches()) return false;

        if (!PartyTracker.isLeader()) return true;

        String sender = m.group(1);
        String arg    = m.group(2);
        String self   = selfName();

        String target = (arg != null && !arg.isBlank())
            ? PartyTracker.findMember(arg)
            : sender;

        if (target == null || target.isBlank()) return true;
        if (self != null && target.equalsIgnoreCase(self)) return true; // never kick self

        PartyUtil.sendDelayed("p kick " + target, replyTarget);
        return true;
    }

    private static String selfName() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) return mc.player.getName().getString();
        if (mc.getUser() != null) return mc.getUser().getName();
        return null;
    }
}
