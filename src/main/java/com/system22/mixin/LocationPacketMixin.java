package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.system22.util.Location;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.EnumSet;

@Mixin(ClientPacketListener.class)
public class LocationPacketMixin {

    @Inject(method = "handlePlayerInfoUpdate", at = @At("RETURN"))
    private void system22$tabUpdate(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo ci) {
        try {
            EnumSet<ClientboundPlayerInfoUpdatePacket.Action> a = packet.actions();
            if (a.contains(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME)
                    || a.contains(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER)
                    || a.contains(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED)) Location.onTabChanged();
        } catch (Throwable t) {
            ErrorReport.send("E922", "Location Tab Hook", t);
        }
    }

    @Inject(method = "handlePlayerInfoRemove", at = @At("RETURN"))
    private void system22$tabRemove(CallbackInfo ci) {
        Location.onTabChanged();
    }

    @Inject(method = {"handleSetPlayerTeamPacket", "handleSetScore", "handleResetScore", "handleSetDisplayObjective", "handleAddObjective"}, at = @At("RETURN"))
    private void system22$sidebar(CallbackInfo ci) {
        Location.onSidebarChanged();
    }
}
