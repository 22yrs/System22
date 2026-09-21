package com.system22.feature;

import com.system22.client.ModKeybinds;
import com.system22.command.AutoKickCommand;
import com.system22.command.OpenGuiCommand;
import com.system22.command.SplitsPBCommand;
import com.system22.command.TimerCommand;
import com.system22.command.TrackerCommand;
import com.system22.data.DataStore;
import com.system22.data.TrackerStore;
import com.system22.feature.dev.ComposterCommand;
import com.system22.feature.dev.ComposterTracker;
import com.system22.feature.dev.P3Sim;
import com.system22.feature.dev.TrapperEsp;
import com.system22.feature.dev.WaypointTest;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.feature.dev.streamchat.StreamChatCommand;
import com.system22.feature.dev.streamchat.StreamChatConfig;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.BossDialogue;
import com.system22.feature.dungeon.ClassMessage;
import com.system22.feature.dungeon.CoreTimes;
import com.system22.feature.dungeon.DeathMessage;
import com.system22.feature.dungeon.M7BlockOverlay;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.StormDeathTime;
import com.system22.feature.dungeon.combat.DungeonBreaker;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.croesus.CroesusTracker;
import com.system22.feature.dungeon.map.DoorEsp;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.DungeonScore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.feature.dungeon.map.MapInfoHud;
import com.system22.feature.dungeon.map.Mimic;
import com.system22.feature.dungeon.map.MimicEsp;
import com.system22.feature.dungeon.map.RoomSecretsTracker;
import com.system22.feature.dungeon.map.Scan;
import com.system22.feature.dungeon.map.ScoreMessages;
import com.system22.feature.dungeon.puzzles.Blaze;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.puzzles.SimonSaysPractice;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dungeon.puzzles.TicTacToe;
import com.system22.feature.dungeon.render.GyroWandOverlay;
import com.system22.feature.dungeon.render.OldMasterStar;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.dungeon.tracker.TrackerHooks;
import com.system22.feature.general.ClientStatsTracker;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.EasierWarps;
import com.system22.feature.general.MouseLock;
import com.system22.feature.general.OldGemstones;
import com.system22.feature.general.PartyFinderJoinSound;
import com.system22.feature.general.PestTimer;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.Timer;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.feature.general.tablist.CompactTabList;
import com.system22.feature.misc.ChatFilters;
import com.system22.feature.misc.CosmeticNameRegistry;
import com.system22.feature.misc.FirstInstallMessage;
import com.system22.feature.misc.InstallReporter;
import com.system22.feature.misc.partycommands.PartyCommands;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.gui.SettingsScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class CoreBootstrap {

    private CoreBootstrap() {}

    public static void init() {
        DataStore.load();
        TrackerStore.load();
        ChatFilters.load();
        DungeonSplits.seedDefaults();

        AutoKick.migrateKickList();
        AutoKick.scheduleDailySync();
        WaypointTest.register();
        ModKeybinds.register();
        ClassMessage.register();
        ClientStatsTracker.register();
        PingTracker.register();
        ComposterTracker.register();
        TrapperEsp.register();
        M7BlockOverlay.register();
        StreamChatConfig.load();
        StreamChat.register();
        PuzzleOverlay.register();
        ClockOverlay.register();
        DungeonSplits.register();
        TerminalTracker.register();
        TerminalSplits.register();
        ExplosiveShot.register();
        SimonSaysPractice.register();
        Blaze.register();
        TicTacToe.register();
        GyroWandOverlay.register();
        OldMasterStar.register();
        OldGemstones.register();
        TacticalInsertionTimer.register();
        MapHud.register();
        MapInfoHud.register();
        Scan.register();
        DungeonScore.register();
        ScoreMessages.register();
        Mimic.register();
        MimicEsp.register();
        DoorEsp.register();
        MapImageLoader.init();
        DungeonBreaker.register();
        SimonSaysProgressDisplay.register();
        SecretsDisplay.register();
        RoomSecretsTracker.register();
        CroesusTracker.register();
        CoreTimes.register();
        StormDeathTime.register();
        PetSwapTitle.register();
        Timer.register();
        PestTimer.register();
        MouseLock.register();
        ActionbarParser.register();
        FirstInstallMessage.register();
        InstallReporter.register();
        CosmeticNameRegistry.register();

        OpenGuiCommand.registerTickHandler();

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
            .register(c -> TrackerHooks.onClientTick());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            OpenGuiCommand.register(dispatcher);
            ComposterCommand.register(dispatcher);
            P3Sim.register(dispatcher);
            StreamChatCommand.register(dispatcher);

            AutoKickCommand.register(dispatcher);
            SplitsPBCommand.register(dispatcher);
            TimerCommand.register(dispatcher);
            TrackerCommand.register(dispatcher);
            EasierWarps.register(dispatcher);
            MouseLock.registerCommand(dispatcher);
        });

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String msg = plainOf(message);
            return !BossDialogue.shouldHide(msg)
                    && (overlay || !ChatFilters.shouldHide(msg));
        });
        ClientReceiveMessageEvents.GAME.register(CoreBootstrap::onGameMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(CoreBootstrap::onGameMessage);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            PuzzleOverlay.onWorldLoad();
            DungeonSplits.onWorldLoad();
            ComposterTracker.onWorldLoad();
            TerminalTracker.onWorldLoad();
            ExplosiveShot.onWorldLoad();
            TerminalSplits.onWorldLoad();
            SimonSaysTracker.onWorldLoad();
            CoreTimes.onWorldLoad();
            StormDeathTime.onWorldLoad();
            GyroWandOverlay.onWorldLoad();
            TacticalInsertionTimer.onWorldLoad();
            SecretsDisplay.onWorldLoad();
            RoomSecretsTracker.onWorldLoad();
            CroesusTracker.onWorldLoad();
            PartyTracker.onWorldLoad();
            TrackerHooks.onWorldLoad();
        });

        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> DungeonMap.reset());

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            DungeonMap.reset();
            PuzzleOverlay.onDisconnect();
            DungeonSplits.onDisconnect();
            ComposterTracker.onDisconnect();
            TerminalTracker.onDisconnect();
            ExplosiveShot.onDisconnect();
            TerminalSplits.onDisconnect();
            SimonSaysTracker.onDisconnect();
            CoreTimes.onDisconnect();
            StormDeathTime.onDisconnect();
            GyroWandOverlay.onDisconnect();
            TacticalInsertionTimer.onDisconnect();
            RoomSecretsTracker.onDisconnect();
            PartyTracker.onDisconnect();
            CompactTabList.reset();
            TrackerHooks.onDisconnect();
            ChatFilters.flushDeleted();
            if (Minecraft.getInstance().screen instanceof SettingsScreen) {
                Minecraft.getInstance().setScreen(null);
            }
        });
    }

    private static Component lastPlainSource;
    private static String lastPlain = "";

    private static String plainOf(Component message) {
        if (message != lastPlainSource) {
            lastPlainSource = message;
            lastPlain = message.getString();
        }
        return lastPlain;
    }

    private static void onGameMessage(Component message, boolean overlay) {
        PetSwapTitle.onChatMessage(message);
        dispatch(plainOf(message), overlay);
    }

    private static void dispatch(String msg, boolean overlay) {
        ExplosiveShot.onChatMessage(msg);
        GyroWandOverlay.onChatMessage(msg);
        if (!overlay) {
            PuzzleOverlay.onChatMessage(msg);
            DungeonSplits.onChatMessage(msg);
            PartyCommands.onChatMessage(msg);
            PartyTracker.onChatMessage(msg);
            PartyFinderJoinSound.onChatMessage(msg);
            AutoKick.onChatMessage(msg);
            TerminalTracker.onChatMessage(msg);
            TerminalSplits.onChatMessage(msg);
            SimonSaysTracker.onChatMessage(msg);
            CoreTimes.onChatMessage(msg);
            DeathMessage.onChatMessage(msg);
            StormDeathTime.onChatMessage(msg);
            DungeonScore.onChatMessage(msg);
            ScoreMessages.onChatMessage(msg);
            DoorEsp.onChatMessage(msg);
            DungeonState.onChatMessage(msg);
            TrackerHooks.onChatMessage(msg);
            CroesusTracker.onChatMessage(msg);
            PestTimer.onChatMessage(msg);
            MouseLock.onChatMessage(msg);
            TrapperEsp.onChatMessage(msg);
        }
    }
}
