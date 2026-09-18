package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.map.SecretAttribution;
import com.system22.util.Warn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class SecretPacketMixin {

    private static boolean system22$onClientThread() {
        return CoreLoader.isLoaded() && Minecraft.getInstance().isSameThread();
    }

    @Inject(method = "handleTakeItemEntity", at = @At("HEAD"), require = 0)
    private void system22$onTakeItem(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
        if (!system22$onClientThread()) return;
        try {
            SecretAttribution.onTakeItem(packet.getItemId(), packet.getPlayerId());
        } catch (Throwable t) {
            Warn.once("SecretPacketMixin", t);
        }
    }

    @Inject(method = "handleRemoveEntities", at = @At("HEAD"), require = 0)
    private void system22$onRemoveEntities(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
        if (!system22$onClientThread()) return;
        try {
            SecretAttribution.onRemoveEntities(packet.getEntityIds());
        } catch (Throwable t) {
            Warn.once("SecretPacketMixin#2", t);
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("HEAD"), require = 0)
    private void system22$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (packet.getEventId() != SecretAttribution.DEATH_EVENT || !system22$onClientThread()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        try {
            SecretAttribution.onDeathEvent(packet.getEntity(level));
        } catch (Throwable t) {
            Warn.once("SecretPacketMixin#3", t);
        }
    }

    @Inject(method = "handleSoundEvent", at = @At("HEAD"), require = 0)
    private void system22$onSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (packet.getSound().value() != SoundEvents.BAT_DEATH || !system22$onClientThread()) return;
        try {
            SecretAttribution.onBatSound(packet.getX(), packet.getY(), packet.getZ());
        } catch (Throwable t) {
            Warn.once("SecretPacketMixin#4", t);
        }
    }
}
