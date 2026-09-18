package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.feature.dungeon.AutoKick;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public class AutoKickCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String alias : new String[]{"ak", "autokick"}) {
            dispatcher.register(
                ClientCommands.literal(alias)
                    .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("ign", StringArgumentType.word())
                            .executes(ctx -> {
                                AutoKick.addPlayer(StringArgumentType.getString(ctx, "ign"));
                                return 1;
                            })))
                    .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("ign", StringArgumentType.word())
                            .executes(ctx -> {
                                AutoKick.removePlayer(StringArgumentType.getString(ctx, "ign"));
                                return 1;
                            })))
                    .then(ClientCommands.literal("list")
                        .executes(ctx -> { OpenGuiCommand.openAutoKick(); return 1; }))
                    .then(ClientCommands.literal("gui")
                        .executes(ctx -> { OpenGuiCommand.openAutoKick(); return 1; }))
                    .then(ClientCommands.argument("ign", StringArgumentType.word())
                        .executes(ctx -> {
                            AutoKick.addPlayer(StringArgumentType.getString(ctx, "ign"));
                            return 1;
                        }))
            );
        }
    }
}
