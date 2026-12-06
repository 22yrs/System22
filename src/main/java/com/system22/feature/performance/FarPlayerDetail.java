package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.dungeon.map.DungeonPlayers;
import com.system22.feature.misc.partycommands.PartyTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class FarPlayerDetail {

    private FarPlayerDetail() {}

    public static void apply(Avatar avatar, AvatarRenderState st) {
        Settings s = DataStore.settings;
        if (!s.farPlayerDetail || !(avatar instanceof Player p) || p.getUUID().version() != 4) return;
        double d = s.farPlayerDistance;
        if (st.distanceToCameraSq <= d * d) return;
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player || mc.shouldEntityAppearGlowing(p)) return;
        if (s.farPlayerKeepParty && (DungeonPlayers.isTeammate(p) || PartyTracker.isMember(p.getGameProfile().name()))) return;
        st.headEquipment = ItemStack.EMPTY;
        st.chestEquipment = ItemStack.EMPTY;
        st.legsEquipment = ItemStack.EMPTY;
        st.feetEquipment = ItemStack.EMPTY;
        st.headItem.clear();
        st.wornHeadType = null;
        st.wornHeadProfile = null;
        st.heldOnHead.clear();
        st.rightHandItemState.clear();
        st.leftHandItemState.clear();
        st.rightHandItemStack = ItemStack.EMPTY;
        st.leftHandItemStack = ItemStack.EMPTY;
        st.showCape = false;
        st.parrotOnLeftShoulder = null;
        st.parrotOnRightShoulder = null;
        st.arrowCount = 0;
        st.stingerCount = 0;
        st.scoreText = null;
        if (PerfReadout.on) PerfReadout.counters[PerfReadout.PLAYERS_REDUCED]++;
    }
}
