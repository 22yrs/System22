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
            s.legitPrev = copy(s);
            s.legitSaved = new Settings.LegitSaved();
            s.legitOff = false;
            enforce(s);
            ChatUtil.msg("Legit Mode §aon");
        } else {
            s.legitSaved = null;
            s.legitOff = true;
            restore(s);
            ChatUtil.msg("Legit Mode §coff");
        }
        DataStore.saveSettings();
    }

    private static Settings.LegitPrev copy(Settings s) {
        Settings.LegitPrev p = new Settings.LegitPrev();
        p.mapLegitMode = s.mapLegitMode;
        p.mapInsightLegit = s.mapInsightLegit;
        p.mapDoorEsp = s.mapDoorEsp;
        p.mimicEspThroughWalls = s.mimicEspThroughWalls;
        p.trapperEsp = s.trapperEsp;
        p.shinySafariEsp = s.shinySafariEsp;
        p.pestEsp = s.pestEsp;
        p.customEsp = s.customEsp;
        p.dungeonBreakerBlacklist = s.dungeonBreakerBlacklist;
        p.mapRoomAdditionsMimic = s.mapRoomAdditionsMimic;
        p.mapMimicOnInsight = s.mapMimicOnInsight;
        p.bloodRushLegit = s.bloodRushLegit;
        p.stormPad = s.stormPad;
        p.seeThroughDoors = s.seeThroughDoors;
        return p;
    }

    private static void restore(Settings s) {
        Settings.LegitPrev p = s.legitPrev;
        if (p == null) return;
        s.legitPrev = null;
        s.mapLegitMode = p.mapLegitMode;
        s.mapInsightLegit = p.mapInsightLegit;
        if (p.mapDoorEsp >= 1 && p.mapDoorEsp <= 3) s.mapDoorEsp = p.mapDoorEsp;
        else ErrorReport.alert("E1710", "Toggle Legit", "Saved door ESP mode " + p.mapDoorEsp + " is not 1 to 3, kept " + s.mapDoorEsp);
        s.mimicEspThroughWalls = p.mimicEspThroughWalls;
        s.trapperEsp = p.trapperEsp;
        s.shinySafariEsp = p.shinySafariEsp;
        s.pestEsp = p.pestEsp;
        s.customEsp = p.customEsp;
        s.dungeonBreakerBlacklist = p.dungeonBreakerBlacklist;
        s.mapRoomAdditionsMimic = p.mapRoomAdditionsMimic;
        s.mapMimicOnInsight = p.mapMimicOnInsight;
        s.bloodRushLegit = p.bloodRushLegit;
        s.stormPad = p.stormPad;
        if (p.seeThroughDoors != null) s.seeThroughDoors = p.seeThroughDoors;
    }

    public static void keepDefaults(Settings s) {
        if (s.legitSaved != null) s.legitPrev = copy(s);
    }

    public static void enforce(Settings s) {
        if (s.legitSaved == null) return;
        s.mapLegitMode = true;
        s.mapInsightLegit = true;
        s.mapDoorEsp = 3;
        s.mimicEspThroughWalls = false;
        s.trapperEsp = false;
        s.shinySafariEsp = false;
        s.pestEsp = false;
        s.customEsp = false;
        s.dungeonBreakerBlacklist = false;
        s.mapRoomAdditionsMimic = false;
        s.mapMimicOnInsight = false;
        s.bloodRushLegit = true;
        s.stormPad = false;
        s.seeThroughDoors = false;
    }
}
