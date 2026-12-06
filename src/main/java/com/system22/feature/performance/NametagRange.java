package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.dev.CustomEsp;
import com.system22.feature.dungeon.map.DungeonPlayers;
import com.system22.feature.misc.partycommands.PartyTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class NametagRange {

    private NametagRange() {}

    public static boolean hide(Entity e, double distSq) {
        Settings s = DataStore.settings;
        double r = e instanceof Player ? s.nametagRangePlayers : s.nametagRangeBlocks;
        if (distSq <= r * r || Minecraft.getInstance().shouldEntityAppearGlowing(e) || CustomEsp.marked(e)) return false;
        if (e instanceof Player p && (DungeonPlayers.isTeammate(p) || PartyTracker.isMember(p.getGameProfile().name()))) return false;
        if (PerfReadout.on) PerfReadout.counters[PerfReadout.NAMES_HIDDEN]++;
        return true;
    }
}
