package com.system22.feature.general;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

import java.util.Locale;

public final class CommandCase {

    private CommandCase() {}

    public static String fix(String msg) {
        if (msg == null || !msg.startsWith("/")) return msg;
        int sp = msg.indexOf(' ');
        String root = sp < 0 ? msg.substring(1) : msg.substring(1, sp);
        String low = root.toLowerCase(Locale.ROOT);
        if (low.equals(root)) return msg;
        var d = ClientCommands.getActiveDispatcher();
        if (d == null || d.getRoot().getChild(low) == null) return msg;
        return "/" + low + (sp < 0 ? "" : msg.substring(sp));
    }
}
