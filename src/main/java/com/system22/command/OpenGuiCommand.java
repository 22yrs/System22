package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.util.DevMode;
import com.system22.data.DataStore;
import com.system22.feature.dev.WaypointTest;
import com.system22.gui.AutoKickScreen;
import com.system22.gui.HudEditScreen;
import com.system22.gui.SettingsScreen;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;

public class OpenGuiCommand {

    private static volatile boolean pending         = false;
    private static volatile boolean pendingAutoKick = false;
    private static volatile boolean pendingHud      = false;

    public static void openAutoKick() { pendingAutoKick = true; }
    public static void openSettings() { pending = true; }
    public static void openHud()      { pendingHud = true; }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String alias : new String[]{"s22", "system22"})
            dispatcher.register(ClientCommandManager.literal(alias).executes(ctx -> { pending = true; return 1; }));
    }

    public static void registerOutgoingCommandIntercept() {
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            String cmd   = command.strip();
            int    space = cmd.indexOf(' ');
            String root  = space >= 0 ? cmd.substring(0, space) : cmd;
            String rootL = root.toLowerCase();

            if (rootL.equals("wptoggle")) {
                if (DevMode.isActive()) {
                    WaypointTest.enabled    = !WaypointTest.enabled;
                    WaypointTest.espEnabled = WaypointTest.enabled;
                    ChatUtil.msg("Waypoint test: " + (WaypointTest.enabled ? "§aON" : "§cOFF"));
                }
                return false;
            }

            if (!root.equals("22") && !rootL.equals("s22") && !rootL.equals("system22"))
                return true;

            if (space >= 0) {
                String rest  = cmd.substring(space + 1).strip();
                String restL = rest.toLowerCase();

                if (restL.equals("dev")) {
                    DevMode.toggle();
                    return false;
                }

                if (restL.equals("hud")) {
                    pendingHud = true;
                    return false;
                }
            }

            pending = true;
            return false;
        });
    }

    public static void registerTickHandler() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            if (pendingAutoKick) {
                pendingAutoKick = false;
                client.setScreen(new AutoKickScreen(client.screen));
                return;
            }
            if (pendingHud) {
                pendingHud = false;
                client.setScreen(new HudEditScreen(client.screen));
                return;
            }
            if (!pending) return;
            pending = false;
            if (client.screen instanceof SettingsScreen) {
                client.setScreen(null);
            } else {
                client.setScreen(new SettingsScreen());
            }
        });
    }
}
