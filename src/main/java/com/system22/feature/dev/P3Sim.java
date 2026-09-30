package com.system22.feature.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.Locale;

public class P3Sim {

    private static final String SIM_HOST = "hypixelp3sim.zapto.org";

    public static boolean isActive() {
        return DataStore.settings.p3SimEnabled && DevMode.isActive() && onSimServer();
    }

    private static boolean onSimServer() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return server != null
                && server.ip != null
                && server.ip.toLowerCase(Locale.ROOT).startsWith(SIM_HOST);
    }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E509", "P3 Sim Command", dispatcher.register(
                ClientCommands.literal("p3sim")
                        .requires(src -> DevMode.isActive())
                        .executes(ctx -> {
                            DataStore.settings.p3SimEnabled = !DataStore.settings.p3SimEnabled;
                            DataStore.saveSettings();
                            if (!DataStore.settings.p3SimEnabled) {
                                ChatUtil.msg("§cP3 sim off.");
                            } else if (onSimServer()) {
                                ChatUtil.msg("§aP3 sim on. Goldor line starts F7 terminals.");
                            } else {
                                ChatUtil.msg("§aP3 sim armed. §7Idle until you join " + SIM_HOST + ".");
                            }
                            return 1;
                        })
        ));
    }
}
