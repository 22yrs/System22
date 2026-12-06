package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.dungeon.map.DungeonPlayers;
import com.system22.util.Location;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

public final class TeammateArrows {

    private TeammateArrows() {}

    public static boolean hide(Entity e) {
        int mode = DataStore.settings.teammateArrows;
        if (mode == 0 || !(e instanceof AbstractArrow arrow) || !Location.inDungeon()) return false;
        Entity owner = arrow.getOwner();
        if (owner == Minecraft.getInstance().player) return false;
        if (mode == 1 && !(owner instanceof Player)) return false;
        if (owner instanceof Player p && shown(DungeonPlayers.classOf(p.getGameProfile().name()))) return false;
        PerfReadout.counters[PerfReadout.ARROWS_HIDDEN]++;
        return true;
    }

    private static boolean shown(String clazz) {
        if (clazz == null) return false;
        Settings s = DataStore.settings;
        return switch (clazz) {
            case "Archer" -> s.arrowsArcher;
            case "Berserk" -> s.arrowsBerserk;
            case "Healer" -> s.arrowsHealer;
            case "Mage" -> s.arrowsMage;
            case "Tank" -> s.arrowsTank;
            default -> false;
        };
    }
}
