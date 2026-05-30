package com.system22.feature.misc.partycommands;

import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

        String target;
        if (arg != null && !arg.isBlank()) {
            List<String> matches = PartyTracker.findMembers(arg);
            if (matches.isEmpty()) {
                target = arg;
            } else {
                String leader = PartyTracker.getLeader();
                matches.removeIf(n -> (self   != null && n.equalsIgnoreCase(self))
                                   || (leader != null && n.equalsIgnoreCase(leader)));
                if (matches.isEmpty()) return true;
                target = matches.get(0);
            }
        } else {
            target = sender;
        }

        if (target == null || target.isBlank()) return true;
        if (self != null && target.equalsIgnoreCase(self)) return true;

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
