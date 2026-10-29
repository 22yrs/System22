package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.splits.ThornSplits;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ThornHitMixin {

    @Inject(method = "handleHurtAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER), require = 0)
    private void system22$onHurtAnimation(ClientboundHurtAnimationPacket packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !ThornSplits.isActive()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        try {
            ThornSplits.onHurt(level.getEntity(packet.id()), false);
        } catch (Throwable t) {
            ErrorReport.send("E920", "Thorn Bow Splits", t);
        }
    }

    @Inject(method = "handleDamageEvent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER), require = 0)
    private void system22$onDamageEvent(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !ThornSplits.isActive()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        try {
            ThornSplits.onHurt(level.getEntity(packet.entityId()), true);
        } catch (Throwable t) {
            ErrorReport.send("E921", "Thorn Bow Splits", t);
        }
    }
}
