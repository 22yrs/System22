package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.feature.dungeon.AutoKick;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

public class AutoKickCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String alias : new String[]{"ak", "autokick"}) {
            dispatcher.register(
                ClientCommandManager.literal(alias)
                    .then(ClientCommandManager.literal("add")
                        .then(ClientCommandManager.argument("ign", StringArgumentType.word())
                            .executes(ctx -> {
                                AutoKick.addPlayer(StringArgumentType.getString(ctx, "ign"));
                                return 1;
                            })))
                    .then(ClientCommandManager.literal("remove")
                        .then(ClientCommandManager.argument("ign", StringArgumentType.word())
                            .executes(ctx -> {
                                AutoKick.removePlayer(StringArgumentType.getString(ctx, "ign"));
                                return 1;
                            })))
                    .then(ClientCommandManager.literal("list")
                        .executes(ctx -> { AutoKick.listPlayers(); return 1; }))
                    .then(ClientCommandManager.argument("ign", StringArgumentType.word())
                        .executes(ctx -> {
                            AutoKick.addPlayer(StringArgumentType.getString(ctx, "ign"));
                            return 1;
                        }))
            );
        }
    }

    public static void registerOutgoingIntercept() {
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            String cmd   = command.strip();
            int    space = cmd.indexOf(' ');
            String root  = space >= 0 ? cmd.substring(0, space) : cmd;
            String rootL = root.toLowerCase();
            if (!rootL.equals("ak") && !rootL.equals("autokick")) return true;
            if (space < 0) return true; // no args — let Brigadier show usage
            String rest  = cmd.substring(space + 1).strip();
            String restL = rest.toLowerCase();
            if (restL.startsWith("remove ")) {
                AutoKick.removePlayer(rest.substring(7).strip());
            } else if (restL.startsWith("add ")) {
                AutoKick.addPlayer(rest.substring(4).strip().split("\\s+")[0]);
            } else if (restL.equals("list")) {
                AutoKick.listPlayers();
            } else if (restL.equals("gui")) {
                OpenGuiCommand.openAutoKick();
            } else {
                AutoKick.addPlayer(rest.split("\\s+")[0]);
            }
            return false;
        });
    }
}
