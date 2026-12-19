package com.system22.feature;

import com.system22.client.ModKeybinds;
import com.system22.command.OpenGuiCommand;
import com.system22.command.SplitsPBCommand;
import com.system22.command.TimerCommand;
import com.system22.command.TrackerCommand;
import com.system22.data.DataStore;
import com.system22.data.TrackerStore;
import com.system22.feature.dev.ComposterCommand;
import com.system22.feature.dev.CustomEsp;
import com.system22.feature.dev.LegitToggle;
import com.system22.feature.dev.ComposterTracker;
import com.system22.feature.dev.P3Sim;
import com.system22.feature.dev.PestEsp;
import com.system22.feature.dev.ShinySafariEsp;
import com.system22.feature.dev.TrapperEsp;
import com.system22.feature.dev.WaypointTest;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.feature.dev.streamchat.StreamChatCommand;
import com.system22.feature.dev.streamchat.StreamChatConfig;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.BossDialogue;
import com.system22.feature.dungeon.ClassMessage;
import com.system22.feature.dungeon.CoreHighlight;
import com.system22.feature.dungeon.CoreTimes;
import com.system22.feature.dungeon.DeathMessage;
import com.system22.feature.dungeon.M7BlockOverlay;
import com.system22.feature.dungeon.PositionalAlerts;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.StormDeathTime;
import com.system22.feature.dungeon.StormPadPredictor;
import com.system22.feature.dungeon.combat.DungeonBreaker;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.combat.VenomousStacks;
import com.system22.feature.dungeon.croesus.CroesusTracker;
import com.system22.feature.kuudra.KuudraTracker;
import com.system22.feature.dungeon.map.BloodRushSplits;
import com.system22.feature.dungeon.map.DoorEsp;
import com.system22.feature.dungeon.map.SeeThroughDoors;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.InstaClear;
import com.system22.feature.dungeon.map.KeyBroken;
import com.system22.feature.dungeon.map.DungeonScore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.feature.dungeon.map.MapInfoHud;
import com.system22.feature.dungeon.map.Mimic;
import com.system22.feature.dungeon.map.MimicEsp;
import com.system22.feature.dungeon.map.RoomScan;
import com.system22.feature.dungeon.map.PartialSecrets;
import com.system22.feature.dungeon.map.RoomSecretCounts;
import com.system22.feature.dungeon.map.RoomSecretsTracker;
import com.system22.feature.dungeon.map.Scan;
import com.system22.feature.dungeon.map.SeenRooms;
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
import com.system22.feature.general.BestiaryHud;
import com.system22.feature.general.ClientStatsTracker;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.DailyReminders;
import com.system22.feature.general.InventoryButtons;
import com.system22.feature.general.InventorySearch;
import com.system22.feature.general.TpsTracker;
import com.system22.feature.general.EasierWarps;
import com.system22.feature.general.MouseLock;
import com.system22.feature.general.OldGemstones;
import com.system22.feature.general.PartyFinderJoinSound;
import com.system22.feature.general.PestTimer;
import com.system22.feature.general.PotionTracker;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.Timer;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.feature.general.tablist.CompactTabList;
import com.system22.feature.misc.ChatFilters;
import com.system22.feature.misc.IrcChat;
import com.system22.feature.misc.TreeChat;
import com.system22.feature.misc.AdminInbox;
import com.system22.feature.misc.Updater;
import com.system22.feature.performance.PerfReadout;
import com.system22.feature.misc.CosmeticNameRegistry;
import com.system22.feature.misc.FirstInstallMessage;
import com.system22.feature.misc.InstallReporter;
import com.system22.feature.misc.LiveSocket;
import com.system22.feature.misc.NowPlaying;
import com.system22.feature.misc.Notch;
import com.system22.feature.misc.ScreenOverlay;
import com.system22.feature.misc.FluidColors;
import com.system22.feature.misc.partycommands.PartyCommands;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.gui.HudEditScreen;
import com.system22.gui.SettingsScreen;
import com.system22.gui.ui.Theme;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class CoreBootstrap {

    private CoreBootstrap() {}

    public static void init() {
        Location.register();
        DataStore.load();
        TrackerStore.load();
        KuudraTracker.load();
        ChatFilters.load();
        DungeonSplits.seedDefaults();

        AutoKick.scheduleDailySync();
        WaypointTest.register();
        ModKeybinds.register();
        ClassMessage.register();
        ClientStatsTracker.register();
        PingTracker.register();
        ComposterTracker.register();
        TrapperEsp.register();
        PestEsp.register();
        ShinySafariEsp.register();
        CustomEsp.register();
        M7BlockOverlay.register();
        StreamChatConfig.load();
        StreamChat.register();
        PuzzleOverlay.register();
        ClockOverlay.register();
        BestiaryHud.register();
        BloodRushSplits.register();
        InstaClear.register();
        KeyBroken.register();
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
        VenomousStacks.register();
        MapHud.register();
        MapInfoHud.register();
        Scan.register();
        SeenRooms.register();
        DungeonScore.register();
        ScoreMessages.register();
        Mimic.register();
        MimicEsp.register();
        DoorEsp.register();
        SeeThroughDoors.register();
        MapImageLoader.init();
        DungeonBreaker.register();
        SimonSaysProgressDisplay.register();
        SecretsDisplay.register();
        RoomSecretsTracker.register();
        PartialSecrets.register();
        RoomSecretCounts.register();
        CroesusTracker.register();
        KuudraTracker.register();
        CoreTimes.register();
        CoreHighlight.register();
        PositionalAlerts.register();
        StormDeathTime.register();
        StormPadPredictor.register();
        PetSwapTitle.register();
        Timer.register();
        PestTimer.register();
        DailyReminders.register();
        InventorySearch.register();
        InventoryButtons.register();
        MouseLock.register();
        NowPlaying.register();
        Notch.register();
        ScreenOverlay.register();
        FluidColors.register();
        ActionbarParser.register();
        FirstInstallMessage.register();
        InstallReporter.register();
        CosmeticNameRegistry.register();
        AdminInbox.register();
        LiveSocket.register();
        Updater.register();
        PerfReadout.register();

        OpenGuiCommand.registerTickHandler();

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
            .register(ErrorReport.endTick("E742", "Dungeon Tracker Tick", c -> TrackerHooks.onClientTick()));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            OpenGuiCommand.register(dispatcher);
            ComposterCommand.register(dispatcher);
            P3Sim.register(dispatcher);
            StreamChatCommand.register(dispatcher);

            SplitsPBCommand.register(dispatcher);
            TimerCommand.register(dispatcher);
            TrackerCommand.register(dispatcher);
            EasierWarps.register(dispatcher);
            MouseLock.registerCommand(dispatcher);
            LegitToggle.register(dispatcher);
            IrcChat.registerCommand(dispatcher);
            RoomScan.register(dispatcher);
        });

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay) return true;
            try {
                return !TreeChat.shouldHide(message, plainOf(message));
            } catch (Throwable t) {
                ErrorReport.send("E629", "Compact Tree Messages", t);
                return true;
            }
        });
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            try {
                String msg = plainOf(message);
                return !BossDialogue.shouldHide(msg)
                        && (overlay || !ChatFilters.shouldHide(msg));
            } catch (Throwable t) {
                ErrorReport.send("E627", "Chat Filters and Hide Boss Dialogue", t);
                return true;
            }
        });
        ClientReceiveMessageEvents.GAME.register(CoreBootstrap::onGameMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(CoreBootstrap::onGameMessage);
        ClientSendMessageEvents.ALLOW_COMMAND.register(IrcChat::allowCommand);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ErrorReport.run("E801", "Puzzle Overlay World Load", PuzzleOverlay::onWorldLoad);
            ErrorReport.run("E802", "Dungeon Splits World Load", DungeonSplits::onWorldLoad);
            ErrorReport.run("E803", "Composter Tracker World Load", ComposterTracker::onWorldLoad);
            ErrorReport.run("E804", "Terminal Tracker World Load", TerminalTracker::onWorldLoad);
            ErrorReport.run("E805", "Explosive Shot World Load", ExplosiveShot::onWorldLoad);
            ErrorReport.run("E806", "Terminal Splits World Load", TerminalSplits::onWorldLoad);
            ErrorReport.run("E807", "Simon Says Tracker World Load", SimonSaysTracker::onWorldLoad);
            ErrorReport.run("E808", "Core Times World Load", CoreTimes::onWorldLoad);
            ErrorReport.run("E809", "Storm Death Time World Load", StormDeathTime::onWorldLoad);
            ErrorReport.run("E1420", "Storm Pad Predictor World Load", StormPadPredictor::reset);
            ErrorReport.run("E810", "Gyro Wand Overlay World Load", GyroWandOverlay::onWorldLoad);
            ErrorReport.run("E811", "Tactical Insertion Timer World Load", TacticalInsertionTimer::onWorldLoad);
            ErrorReport.run("E812", "Secrets Display World Load", SecretsDisplay::onWorldLoad);
            ErrorReport.run("E813", "Room Secrets Tracker World Load", RoomSecretsTracker::onWorldLoad);
            ErrorReport.run("E814", "Croesus Loot Tracker World Load", CroesusTracker::onWorldLoad);
            ErrorReport.run("E815", "Party Tracker World Load", PartyTracker::onWorldLoad);
            ErrorReport.run("E816", "Dungeon Tracker World Load", TrackerHooks::onWorldLoad);
            ErrorReport.run("E1114", "HUD Auto Spot", HudEditScreen::autoSpot);
        });

        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            ErrorReport.run("E817", "Dungeon Map Reset", DungeonMap::reset);
            ErrorReport.run("E818", "Positional Alerts Reset", PositionalAlerts::reset);
            ErrorReport.run("E1431", "Venomous Stacks World Change", VenomousStacks::reset);
            ErrorReport.run("E1437", "Core Highlight World Change", CoreHighlight::reset);
            ErrorReport.run("E837", "Auto Appearance", Theme::refreshAuto);
        });

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(c ->
            ErrorReport.run("E853", "Dungeon Tracker Save on Close", com.system22.data.TrackerStore::flushNow));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ErrorReport.run("E819", "Dungeon Map Reset", DungeonMap::reset);
            ErrorReport.run("E820", "Puzzle Overlay Disconnect", PuzzleOverlay::onDisconnect);
            ErrorReport.run("E821", "Dungeon Splits Disconnect", DungeonSplits::onDisconnect);
            ErrorReport.run("E822", "Composter Tracker Disconnect", ComposterTracker::onDisconnect);
            ErrorReport.run("E823", "Terminal Tracker Disconnect", TerminalTracker::onDisconnect);
            ErrorReport.run("E824", "Explosive Shot Disconnect", ExplosiveShot::onDisconnect);
            ErrorReport.run("E825", "Terminal Splits Disconnect", TerminalSplits::onDisconnect);
            ErrorReport.run("E826", "Simon Says Tracker Disconnect", SimonSaysTracker::onDisconnect);
            ErrorReport.run("E827", "Core Times Disconnect", CoreTimes::onDisconnect);
            ErrorReport.run("E828", "Positional Alerts Reset", PositionalAlerts::reset);
            ErrorReport.run("E829", "Storm Death Time Disconnect", StormDeathTime::onDisconnect);
            ErrorReport.run("E1421", "Storm Pad Predictor Disconnect", StormPadPredictor::reset);
            ErrorReport.run("E830", "Gyro Wand Overlay Disconnect", GyroWandOverlay::onDisconnect);
            ErrorReport.run("E831", "Tactical Insertion Timer Disconnect", TacticalInsertionTimer::onDisconnect);
            ErrorReport.run("E1432", "Venomous Stacks Disconnect", VenomousStacks::reset);
            ErrorReport.run("E1438", "Core Highlight Disconnect", CoreHighlight::reset);
            ErrorReport.run("E832", "Room Secrets Tracker Disconnect", RoomSecretsTracker::onDisconnect);
            ErrorReport.run("E833", "Party Tracker Disconnect", PartyTracker::onDisconnect);
            ErrorReport.run("E834", "Compact Tab List Reset", CompactTabList::reset);
            ErrorReport.run("E835", "Dungeon Tracker Disconnect", TrackerHooks::onDisconnect);
            ErrorReport.run("E836", "Chat Filters Save", ChatFilters::flushDeleted);
            ErrorReport.run("E851", "TPS Reset", TpsTracker::reset);
            ErrorReport.run("E852", "Compact Tree Messages Reset", TreeChat::reset);
            if (Minecraft.getInstance().gui.screen() instanceof SettingsScreen) {
                Minecraft.getInstance().gui.setScreen(null);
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
        ErrorReport.run("E626", "Pet Swap Title", () -> PetSwapTitle.onChatMessage(message));
        dispatch(plainOf(message), overlay);
    }

    private static void dispatch(String msg, boolean overlay) {
        if (!overlay) ErrorReport.chat("E601", "Explosive Shot", ExplosiveShot::onChatMessage, msg);
        ErrorReport.chat("E602", "Gyro Wand Overlay", GyroWandOverlay::onChatMessage, msg);
        if (!overlay) {
            boolean game = !ChatUtil.isPlayerChat(msg);
            if (game) ErrorReport.chat("E603", "Puzzle Overlay", PuzzleOverlay::onChatMessage, msg);
            if (game) ErrorReport.chat("E604", "Dungeon Splits", DungeonSplits::onChatMessage, msg);
            ErrorReport.chat("E605", "Party Commands", PartyCommands::onChatMessage, msg);
            ErrorReport.chat("E606", "Party Tracker", PartyTracker::onChatMessage, msg);
            ErrorReport.chat("E607", "Party Finder Join Sound", PartyFinderJoinSound::onChatMessage, msg);
            ErrorReport.chat("E608", "Auto Kick", AutoKick::onChatMessage, msg);
            if (game) ErrorReport.chat("E609", "Terminal Tracker", TerminalTracker::onChatMessage, msg);
            if (game) ErrorReport.chat("E610", "Terminal Splits", TerminalSplits::onChatMessage, msg);
            if (game) ErrorReport.chat("E611", "Simon Says Tracker", SimonSaysTracker::onChatMessage, msg);
            if (game) ErrorReport.chat("E612", "Core Times", CoreTimes::onChatMessage, msg);
            if (game) ErrorReport.chat("E613", "Positional Alerts", PositionalAlerts::onChatMessage, msg);
            if (game) ErrorReport.chat("E614", "Death Message", DeathMessage::onChatMessage, msg);
            if (game) ErrorReport.chat("E615", "Storm Death Time", StormDeathTime::onChatMessage, msg);
            if (game) ErrorReport.chat("E1422", "Storm Pad Predictor", StormPadPredictor::onChatMessage, msg);
            if (game) ErrorReport.chat("E1429", "Venomous Stacks", VenomousStacks::onChatMessage, msg);
            if (game) ErrorReport.chat("E1436", "Core Highlight", CoreHighlight::onChatMessage, msg);
            ErrorReport.chat("E616", "Dungeon Score", DungeonScore::onChatMessage, msg);
            if (game) ErrorReport.chat("E617", "Score Messages", ScoreMessages::onChatMessage, msg);
            if (game) ErrorReport.chat("E618", "Door ESP", DoorEsp::onChatMessage, msg);
            if (game) ErrorReport.chat("E619", "Dungeon Detection", DungeonState::onChatMessage, msg);
            if (game) ErrorReport.chat("E620", "Dungeon Tracker", TrackerHooks::onChatMessage, msg);
            if (game) ErrorReport.chat("E621", "Croesus Loot Tracker", CroesusTracker::onChatMessage, msg);
            ErrorReport.chat("E622", "Pest Timer", PestTimer::onChatMessage, msg);
            if (game) ErrorReport.chat("E623", "Potion Tracker", PotionTracker::onChatMessage, msg);
            ErrorReport.chat("E624", "Mouse Lock", MouseLock::onChatMessage, msg);
            ErrorReport.chat("E625", "Trapper ESP", TrapperEsp::onChatMessage, msg);
            if (game) ErrorReport.chat("E628", "Blood Rush Splits", BloodRushSplits::onChatMessage, msg);
            ErrorReport.chat("E1237", "Key Broken Alert", KeyBroken::onChatMessage, msg);
            if (game) ErrorReport.chat("E630", "Blaze Solver", Blaze::onChatMessage, msg);
            if (game) ErrorReport.chat("E631", "Daily Reminders", DailyReminders::onChatMessage, msg);
            if (game) ErrorReport.chat("E633", "Kuudra Tracker", KuudraTracker::onChatMessage, msg);
        }
    }
}
