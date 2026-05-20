package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.util.DevMode;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.puzzles.PracticeSimonSays;
import com.system22.feature.test.WaypointTest;
import com.system22.gui.AutoKickScreen;
import com.system22.gui.SettingsScreen;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;

public class OpenGuiCommand {

    /** Deferred open — avoids race with the chat screen calling setScreen(null). */
    private static volatile boolean pending         = false;
    private static volatile boolean pendingAutoKick = false;

    public static void openAutoKick() { pendingAutoKick = true; }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String alias : new String[]{"s22", "system22"})
            dispatcher.register(ClientCommandManager.literal(alias).executes(ctx -> { pending = true; return 1; }));
    }

    /**
     * Intercepts outgoing commands so that {@code /22}, {@code /s22}, and {@code /system22}
     * all open the settings screen. Needed because Brigadier can't register a numeric-only literal.
     */
    public static void registerOutgoingCommandIntercept() {
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            String cmd   = command.strip();
            int    space = cmd.indexOf(' ');
            String root  = space >= 0 ? cmd.substring(0, space) : cmd;
            String rootL = root.toLowerCase();

            // ── /ak / /autokick — case-insensitive alias routing ──────────
            if (rootL.equals("ak") || rootL.equals("autokick")) {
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
                    pendingAutoKick = true;
                } else {
                    // treat the whole rest as an IGN (single word)
                    AutoKick.addPlayer(rest.split("\\s+")[0]);
                }
                return false; // never send to server
            }

            // ── /sscustomsound /sspitch /ssvolume (dev only) ─────────────
            if (rootL.equals("sscustomsound") || rootL.equals("sspitch") || rootL.equals("ssvolume")) {
                if (!DevMode.isActive()) return false;
                String arg = space >= 0 ? cmd.substring(space + 1).strip() : "";
                if (rootL.equals("sscustomsound")) {
                    if (arg.isEmpty()) {
                        ChatUtil.msg("§eSS sound: §f" + PracticeSimonSays.getCustomSoundId());
                    } else if (PracticeSimonSays.setCustomSound(arg)) {
                        ChatUtil.msg("§aSS sound set to §f" + arg);
                    } else {
                        ChatUtil.msg("§cInvalid sound id.");
                    }
                } else if (rootL.equals("sspitch")) {
                    if (arg.isEmpty()) {
                        ChatUtil.msg("§eSS pitch: §f" + PracticeSimonSays.getCustomPitch());
                    } else {
                        try { PracticeSimonSays.setCustomPitch(Float.parseFloat(arg)); ChatUtil.msg("§aSS pitch set to §f" + arg); }
                        catch (NumberFormatException e) { ChatUtil.msg("§cInvalid pitch."); }
                    }
                } else {
                    if (arg.isEmpty()) {
                        ChatUtil.msg("§eSS volume: §f" + PracticeSimonSays.getCustomVolume());
                    } else {
                        try { PracticeSimonSays.setCustomVolume(Float.parseFloat(arg)); ChatUtil.msg("§aSS volume set to §f" + arg); }
                        catch (NumberFormatException e) { ChatUtil.msg("§cInvalid volume."); }
                    }
                }
                return false;
            }

            // ── /wptoggle (dev only, invisible) ──────────────────────────
            if (rootL.equals("wptoggle")) {
                if (DevMode.isActive()) {
                    WaypointTest.enabled    = !WaypointTest.enabled;
                    WaypointTest.espEnabled = WaypointTest.enabled;
                    ChatUtil.msg("Waypoint test: " + (WaypointTest.enabled ? "§aON" : "§cOFF"));
                }
                return false;
            }

            // ── /22 / /s22 / /system22 ────────────────────────────────────
            if (!root.equals("22") && !rootL.equals("s22") && !rootL.equals("system22"))
                return true; // not our command

            // /22 key <value>  —  save Hypixel API key
            if (space >= 0) {
                String rest  = cmd.substring(space + 1).strip();
                String restL = rest.toLowerCase();

                if (restL.startsWith("key ")) {
                    String key = rest.substring(4).strip();
                    DataStore.settings.hypixelApiKey = key;
                    DataStore.saveSettings();
                    ChatUtil.msg(key.isEmpty() ? "§cAPI key cleared." : "§aAPI key saved.");
                    return false;
                }

                if (restL.equals("dev")) {
                    DevMode.toggle();
                    return false;
                }
            }

            pending = true;
            return false;
        });
    }

    /** Opens the screen on the next tick, safely after the chat screen has closed. */
    public static void registerTickHandler() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            if (pendingAutoKick) {
                pendingAutoKick = false;
                client.setScreen(new AutoKickScreen(client.screen));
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
