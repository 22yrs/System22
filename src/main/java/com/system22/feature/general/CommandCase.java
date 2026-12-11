package com.system22.feature.general;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

import java.util.Locale;

public final class CommandCase {

    private CommandCase() {}

    public static String fix(String msg) {
        if (msg == null || !msg.startsWith("/")) return msg;
        var d = ClientCommands.getActiveDispatcher();
        if (d == null) return msg;
        CommandNode<?> node = d.getRoot();
        char[] out = msg.toCharArray();
        int i = 1;
        while (i < out.length) {
            int end = msg.indexOf(' ', i);
            if (end < 0) end = out.length;
            String low = msg.substring(i, end).toLowerCase(Locale.ROOT);
            node = node.getChild(low);
            if (!(node instanceof LiteralCommandNode) || low.length() != end - i) break;
            low.getChars(0, low.length(), out, i);
            i = end + 1;
        }
        return new String(out);
    }
}
