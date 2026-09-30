package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.system22.util.ErrorReport;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import java.util.Locale;

public class TrackerCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E425", "Tracker Command", dispatcher.register(
            ClientCommands.literal("tracker")
                .executes(ctx -> { OpenGuiCommand.openTracker(); return 1; })
                .then(ign())
        ));

        ErrorReport.command("E426", "Track Command", dispatcher.register(
            ClientCommands.literal("track")
                .executes(ctx -> { OpenGuiCommand.openTracker(); return 1; })
                .then(ign())
        ));
    }

    private static RequiredArgumentBuilder<FabricClientCommandSource, String> ign() {
        return ClientCommands.argument("ign", StringArgumentType.word())
            .suggests((ctx, builder) -> {
                String input = builder.getRemaining().toLowerCase(Locale.ROOT);
                for (TrackerPlayer p : TrackerStore.players.values()) {
                    if (p.name != null && p.name.startsWith(input)) builder.suggest(p.shown());
                }
                return builder.buildFuture();
            })
            .executes(ctx -> {
                track(StringArgumentType.getString(ctx, "ign"));
                return 1;
            });
    }

    private static void track(String ign) {
        if (ign == null || ign.isBlank()) { OpenGuiCommand.openTracker(); return; }
        OpenGuiCommand.openTracker(ign.trim().toLowerCase(Locale.ROOT));
    }
}
