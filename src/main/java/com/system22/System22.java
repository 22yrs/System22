package com.system22;

import com.system22.client.ModKeybinds;
import com.system22.command.AutoKickCommand;
import com.system22.command.SplitsPBCommand;
import com.system22.command.OpenGuiCommand;
import com.system22.data.DataStore;
import com.system22.feature.dev.ComposterCommand;
import com.system22.feature.dev.ComposterTracker;
import com.system22.feature.general.ClientStatsTracker;
import com.system22.feature.general.OldGemstones;
import com.system22.feature.general.PingTracker;
import com.system22.gui.SettingsScreen;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.CoreTimes;
import com.system22.feature.dungeon.DeathMessage;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.puzzles.PracticeSimonSays;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dev.M7BlockOverlay;
import com.system22.feature.dungeon.render.GyroWandOverlay;
import com.system22.feature.dungeon.render.OldMasterStar;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.misc.FirstInstallMessage;
import com.system22.feature.misc.partycommands.PartyCommands;
import com.system22.feature.dev.WaypointTest;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

@SuppressWarnings("unused")
public class System22 implements ClientModInitializer {

    public static final String VERSION = "v0.0.1";

    @Override
    public void onInitializeClient() {
        com.system22.auth.Whitelist.ensureChecked();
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
        PracticeSimonSays.register();
        GyroWandOverlay.register();
        OldMasterStar.register();
        OldGemstones.register();
        TacticalInsertionTimer.register();
        MapHud.register();
        com.system22.feature.dungeon.map.MapInfoHud.register();
        com.system22.feature.dungeon.map.Scan.register();
        com.system22.feature.dungeon.map.DungeonScore.register();
        com.system22.feature.dungeon.map.ScoreMessages.register();
        com.system22.feature.dungeon.map.Mimic.register();
        com.system22.feature.dungeon.map.DoorEsp.register();
        com.system22.feature.dungeon.map.MapImageLoader.init();
        com.system22.feature.dungeon.combat.DungeonBreaker.register();
        SimonSaysProgressDisplay.register();
        com.system22.feature.dungeon.SecretsDisplay.register();
        CoreTimes.register();
        PetSwapTitle.register();
        com.system22.feature.general.actionbar.ActionbarParser.register();
        FirstInstallMessage.register();

        OpenGuiCommand.registerOutgoingCommandIntercept();
        OpenGuiCommand.registerTickHandler();
        AutoKickCommand.registerOutgoingIntercept();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            OpenGuiCommand.register(dispatcher);
            ComposterCommand.register(dispatcher);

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

            AutoKickCommand.register(dispatcher);
            SplitsPBCommand.register(dispatcher);
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            String msg = message.getString();
            ExplosiveShot.onChatMessage(msg);
            GyroWandOverlay.onChatMessage(msg);
            PetSwapTitle.onChatMessage(message);
            if (!overlay) {
                PuzzleOverlay.onChatMessage(msg);
                DungeonSplits.onChatMessage(msg);
                PartyCommands.onChatMessage(msg);
                com.system22.feature.misc.partycommands.PartyTracker.onChatMessage(msg);
                com.system22.feature.general.PartyFinderJoinSound.onChatMessage(msg);
                AutoKick.onChatMessage(msg);
                TerminalTracker.onChatMessage(msg);
                TerminalSplits.onChatMessage(msg);
                SimonSaysTracker.onChatMessage(msg);
                CoreTimes.onChatMessage(msg);
                DeathMessage.onChatMessage(msg);
                com.system22.feature.dungeon.map.DungeonScore.onChatMessage(msg);
                com.system22.feature.dungeon.map.DoorEsp.onChatMessage(msg);
                com.system22.feature.dungeon.map.DungeonState.onChatMessage(msg);
            }
        });

        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            String msg = message.getString();
            ExplosiveShot.onChatMessage(msg);
            GyroWandOverlay.onChatMessage(msg);
            PetSwapTitle.onChatMessage(message);
            if (!overlay) {
                PuzzleOverlay.onChatMessage(msg);
                DungeonSplits.onChatMessage(msg);
                PartyCommands.onChatMessage(msg);
                com.system22.feature.misc.partycommands.PartyTracker.onChatMessage(msg);
                com.system22.feature.general.PartyFinderJoinSound.onChatMessage(msg);
                AutoKick.onChatMessage(msg);
                TerminalTracker.onChatMessage(msg);
                TerminalSplits.onChatMessage(msg);
                SimonSaysTracker.onChatMessage(msg);
                CoreTimes.onChatMessage(msg);
                DeathMessage.onChatMessage(msg);
                com.system22.feature.dungeon.map.DungeonScore.onChatMessage(msg);
                com.system22.feature.dungeon.map.DoorEsp.onChatMessage(msg);
                com.system22.feature.dungeon.map.DungeonState.onChatMessage(msg);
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
            GyroWandOverlay.onWorldLoad();
            TacticalInsertionTimer.onWorldLoad();
            com.system22.feature.dungeon.SecretsDisplay.onWorldChange();
            com.system22.feature.misc.partycommands.PartyTracker.onWorldLoad();
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            com.system22.feature.dungeon.map.DungeonMap.reset();
            com.system22.feature.dungeon.map.DungeonScore.reset();
            com.system22.feature.dungeon.map.DoorEsp.reset();
            com.system22.feature.dungeon.map.DungeonState.reset();
            PuzzleOverlay.onDisconnect();
            DungeonSplits.onDisconnect();
            ComposterTracker.onDisconnect();
            TerminalTracker.onDisconnect();
            ExplosiveShot.onDisconnect();
            TerminalSplits.onDisconnect();
            SimonSaysTracker.onDisconnect();
            CoreTimes.onDisconnect();
            GyroWandOverlay.onDisconnect();
            TacticalInsertionTimer.onDisconnect();
            com.system22.feature.misc.partycommands.PartyTracker.onDisconnect();
            if (Minecraft.getInstance().screen instanceof SettingsScreen) {
                Minecraft.getInstance().setScreen(null);
            }
        });
    }
}
