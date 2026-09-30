package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.croesus.CroesusTracker;
import com.system22.util.ErrorReport;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ContainerPacketMixin {

    @Inject(method = "handleContainerContent", at = @At("TAIL"), require = 0)
    private void system22$onContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            CroesusTracker.onSlots(packet.containerId(), -1);
        } catch (Throwable t) {
            ErrorReport.send("E402", "Croesus Loot Tracker", t);
        }
    }

    @Inject(method = "handleContainerSetSlot", at = @At("TAIL"), require = 0)
    private void system22$onSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            CroesusTracker.onSlots(packet.getContainerId(), packet.getSlot());
        } catch (Throwable t) {
            ErrorReport.send("E403", "Croesus Loot Tracker", t);
        }
    }
}
