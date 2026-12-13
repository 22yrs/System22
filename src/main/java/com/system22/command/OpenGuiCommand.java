package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.auth.Whitelist;
import com.system22.feature.dev.WaypointTest;
import com.system22.gui.HudEditScreen;
import com.system22.gui.SettingsScreen;
import com.system22.gui.dungeon.TrackerScreen;
import com.system22.gui.misc.InventoryButtonsScreen;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public class OpenGuiCommand {

    private static int testErrors;
    private static boolean pending         = false;
    private static boolean pendingHud      = false;
    private static boolean pendingButtons  = false;
    private static boolean pendingTracker  = false;
    private static String  trackerTarget   = null;
    private static boolean pendingCroesus  = false;
    private static String  pendingPage     = null;

    public static void openSettings() { pending = true; }
    public static void openTracker()  { pendingTracker = true; }
    public static void openTracker(String ign) { trackerTarget = ign; pendingTracker = true; }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String alias : new String[]{"22", "s22", "system22"}) {
            ErrorReport.command("E429", "Settings Command", dispatcher.register(ClientCommands.literal(alias)
                .executes(ctx -> { pending = true; return 1; })
                .then(ClientCommands.literal("dev").requires(src -> Whitelist.isDev()).executes(ctx -> { DevMode.toggle(); return 1; }))
                .then(ClientCommands.literal("hud").executes(ctx -> { pendingHud = true; return 1; }))
                .then(ClientCommands.literal("update").executes(ctx -> { pendingPage = "update"; return 1; }))
                .then(ClientCommands.literal("changelog").executes(ctx -> { pendingPage = "changelog"; return 1; }))
                .then(ClientCommands.literal("testerror").requires(src -> Minecraft.getInstance().hasSingleplayerServer())
                    .executes(ctx -> { ErrorReport.send("E999", "Test Error " + (++testErrors), new RuntimeException("test error")); return 1; }))
                .then(ClientCommands.literal("copyreport").then(ClientCommands.argument("id", IntegerArgumentType.integer())
                    .executes(ctx -> ErrorReport.copy(IntegerArgumentType.getInteger(ctx, "id")))))
                .then(ClientCommands.argument("args", StringArgumentType.greedyString())
                    .executes(ctx -> { pending = true; return 1; }))));
        }
        ErrorReport.command("E1540", "Inventory Buttons Command", dispatcher.register(ClientCommands.literal("22buttons").executes(ctx -> { pendingButtons = true; return 1; })));
        ErrorReport.command("E430", "Loot Command", dispatcher.register(ClientCommands.literal("loot").requires(src -> !Minecraft.getInstance().hasSingleplayerServer()).executes(ctx -> { pendingCroesus = true; return 1; })));
        ErrorReport.command("E511", "Waypoint Test Command", dispatcher.register(ClientCommands.literal("wptoggle").requires(src -> DevMode.isActive()).executes(ctx -> {
            WaypointTest.enabled = !WaypointTest.enabled;
            ChatUtil.msg("Waypoint test " + (WaypointTest.enabled ? "§aon" : "§coff"));
            return 1;
        })));
    }

    public static void registerTickHandler() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E702", "Open Settings Command", client -> {
            if (client.player == null) return;
            if (pendingHud) {
                pendingHud = false;
                client.gui.setScreen(new HudEditScreen(client.gui.screen()));
                return;
            }
            if (pendingButtons) {
                pendingButtons = false;
                client.gui.setScreen(new InventoryButtonsScreen(client.gui.screen()));
                return;
            }
            if (pendingTracker) {
                pendingTracker = false;
                String target = trackerTarget;
                trackerTarget = null;
                client.gui.setScreen(new TrackerScreen(client.gui.screen(), target, target == null ? -1 : TrackerScreen.TAB_PLAYERS));
                return;
            }
            if (pendingCroesus) {
                pendingCroesus = false;
                client.gui.setScreen(new TrackerScreen(client.gui.screen(), null, TrackerScreen.TAB_LOOT));
                return;
            }
            if (pendingPage != null) {
                String p = pendingPage;
                pendingPage = null;
                SettingsScreen s = new SettingsScreen();
                client.gui.setScreen(s);
                s.openPage(p);
                return;
            }
            if (!pending) return;
            pending = false;
            if (client.gui.screen() instanceof SettingsScreen) {
                client.gui.setScreen(null);
            } else {
                client.gui.setScreen(new SettingsScreen());
            }
        }));
    }
}
