package com.system22;

import com.system22.client.ModKeybinds;
import com.system22.command.ComposterCommand;
import com.system22.command.OpenGuiCommand;
import com.system22.data.DataStore;
import com.system22.feature.general.ClientStatsTracker;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.ComposterTracker;
import com.system22.gui.SettingsScreen;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.CoreTimes;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.puzzles.PracticeSimonSays;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dungeon.render.M7BlockOverlay;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.misc.partycommands.PartyCommands;
import com.system22.feature.test.WaypointTest;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

@SuppressWarnings("unused") // referenced as Fabric client entrypoint in fabric.mod.json
public class System22 implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        DataStore.load();
        DungeonSplits.seedDefaults();

        AutoKick.migrateKickList();
        AutoKick.scheduleDailySync();
        WaypointTest.register();
        ModKeybinds.register();
        ClientStatsTracker.register();
        PingTracker.register();
        ComposterTracker.register();
        PuzzleOverlay.register();
        ClockOverlay.register();
        DungeonSplits.register();
        TerminalTracker.register();
        ExplosiveShot.register();
        TerminalSplits.register();
        PracticeSimonSays.register();
        M7BlockOverlay.register();
        SimonSaysTracker.register();
        SimonSaysProgressDisplay.register();
        CoreTimes.register();

        OpenGuiCommand.registerOutgoingCommandIntercept();
        OpenGuiCommand.registerTickHandler();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            OpenGuiCommand.register(dispatcher);
            ComposterCommand.register(dispatcher);

            // /ssmsg <1|2|3|4|5|break> <text> — dev only, sets SS chat announce message text
            dispatcher.register(
                ClientCommandManager.literal("ssmsg")
                    .then(ClientCommandManager.argument("round", StringArgumentType.word())
                        .then(ClientCommandManager.argument("text", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                String round = StringArgumentType.getString(ctx, "round");
                                String text  = StringArgumentType.getString(ctx, "text");
                                switch (round) {
                                    case "1"     -> DataStore.settings.simon1Message     = text;
                                    case "2"     -> DataStore.settings.simon2Message     = text;
                                    case "3"     -> DataStore.settings.simon3Message     = text;
                                    case "4"     -> DataStore.settings.simon4Message     = text;
                                    case "5"     -> DataStore.settings.simon5Message     = text;
                                    case "break" -> DataStore.settings.simonBreakMessage = text;
                                    default      -> { com.system22.util.ChatUtil.msg("§cUnknown round. Use 1–5 or break."); return 0; }
                                }
                                DataStore.saveSettings();
                                com.system22.util.ChatUtil.msg("§aSS " + round + " message set to: §f" + text);
                                return 1;
                            }))));

            // /ak <ign>            — add to auto-kick list
            // /ak remove <ign>     — remove from list
            // /ak list             — show list
            // /autokick ...        — alias (case handled via outgoing intercept)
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
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            String msg = message.getString();
            // Phase detection runs for all messages (including overlay) so boss dialogue is never missed
            ExplosiveShot.onChatMessage(msg);
            if (!overlay) {
                PuzzleOverlay.onChatMessage(msg);
                DungeonSplits.onChatMessage(msg);
                PartyCommands.onChatMessage(msg);
                AutoKick.onChatMessage(msg);
                TerminalTracker.onChatMessage(msg);
                TerminalSplits.onChatMessage(msg);
                SimonSaysTracker.onChatMessage(msg);
                CoreTimes.onChatMessage(msg);
            }
        });

        // Some messages get cancelled by other mods (e.g. Blade Addons, Odin) before our
        // GAME listener fires — GAME_CANCELED catches those so we don't miss anything.
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            String msg = message.getString();
            ExplosiveShot.onChatMessage(msg);
            if (!overlay) {
                PuzzleOverlay.onChatMessage(msg);
                DungeonSplits.onChatMessage(msg);
                PartyCommands.onChatMessage(msg);
                TerminalTracker.onChatMessage(msg);
                TerminalSplits.onChatMessage(msg);
                SimonSaysTracker.onChatMessage(msg);
                CoreTimes.onChatMessage(msg);
            }
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            PuzzleOverlay.onWorldLoad();
            DungeonSplits.onWorldLoad();
            ComposterTracker.onWorldLoad();
            TerminalTracker.onWorldLoad();
            ExplosiveShot.onWorldLoad();
            TerminalSplits.onWorldLoad();
            SimonSaysTracker.onWorldLoad();
            CoreTimes.onWorldLoad();
            M7BlockOverlay.onWorldLoad();
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PuzzleOverlay.onWorldLoad();
            DungeonSplits.onWorldLoad();
            ComposterTracker.onWorldLoad();
            TerminalTracker.onWorldLoad();
            ExplosiveShot.onWorldLoad();
            TerminalSplits.onWorldLoad();
            SimonSaysTracker.onWorldLoad();
            CoreTimes.onWorldLoad();
            M7BlockOverlay.onWorldLoad();
            if (Minecraft.getInstance().screen instanceof SettingsScreen) {
                Minecraft.getInstance().setScreen(null);
            }
        });
    }
}
