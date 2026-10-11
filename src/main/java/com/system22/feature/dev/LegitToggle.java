package com.system22.feature.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public final class LegitToggle {

    private LegitToggle() {}

    public static boolean on() { return DataStore.settings.legitSaved != null; }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("togglelegit").requires(src -> DevMode.isActive()).executes(ctx -> {
            ErrorReport.run("E507", "Toggle Legit", LegitToggle::toggle);
            return 1;
        }));
    }

    private static void toggle() {
        Settings s = DataStore.settings;
        if (s.legitSaved == null) {
            s.legitSaved = new Settings.LegitSaved();
            s.legitOff = false;
            enforce(s);
            ChatUtil.msg("Legit Mode §aOn");
        } else {
            s.legitSaved = null;
            s.legitOff = true;
            ChatUtil.msg("Legit Mode §cOff");
        }
        DataStore.saveSettings();
    }

    public static void enforce(Settings s) {
        if (s.legitSaved == null) return;
        s.mapLegitMode = true;
        s.mapInsightLegit = true;
        s.mapDoorEsp = 3;
        s.mimicEspThroughWalls = false;
        s.trapperEsp = false;
        s.pestEsp = false;
        s.composterAutoDeposit = false;
        s.dungeonBreakerBlacklist = false;
        s.mapRoomAdditionsMimic = false;
        s.mapMimicOnInsight = false;
    }
}
