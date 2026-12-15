package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.combat.VenomousStacks;
import com.system22.feature.dungeon.map.DungeonScore;
import com.system22.feature.dungeon.map.KeyBroken;
import com.system22.feature.dungeon.map.SecretAttribution;
import com.system22.feature.dungeon.puzzles.Blaze;
import com.system22.feature.dungeon.render.GyroWandOverlay;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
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
            ErrorReport.send("E302", "Secret Pickup Tracking", t);
        }
    }

    @Inject(method = "handleRemoveEntities", at = @At("HEAD"), require = 0)
    private void system22$onRemoveEntities(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
        if (!system22$onClientThread()) return;
        try {
            SecretAttribution.onRemoveEntities(packet.entityIds());
        } catch (Throwable t) {
            ErrorReport.send("E303", "Secret Item Tracking", t);
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("HEAD"), require = 0)
    private void system22$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (packet.getEventId() != SecretAttribution.DEATH_EVENT || !system22$onClientThread()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity entity = packet.getEntity(level);
        try {
            SecretAttribution.onDeathEvent(entity);
            DungeonScore.onDeathEvent(entity);
        } catch (Throwable t) {
            ErrorReport.send("E304", "Bat and Score Tracking", t);
        }
        try {
            KeyBroken.onDeathEvent(entity);
        } catch (Throwable t) {
            ErrorReport.send("E1238", "Key Broken Alert", t);
        }
        try {
            Blaze.onDeathEvent(entity);
        } catch (Throwable t) {
            ErrorReport.send("E1337", "Blaze Solver", t);
        }
    }

    @Inject(method = "handleSoundEvent", at = @At("HEAD"), require = 0)
    private void system22$onSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (packet.getSound().value() != SoundEvents.BAT_DEATH || !system22$onClientThread()) return;
        try {
            SecretAttribution.onBatSound(packet.getX(), packet.getY(), packet.getZ());
        } catch (Throwable t) {
            ErrorReport.send("E305", "Bat Sound Tracking", t);
        }
    }

    @Inject(method = "handleSoundEvent", at = @At("HEAD"), require = 0)
    private void system22$onVenomousSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (!system22$onClientThread()) return;
        try {
            VenomousStacks.onSound(packet);
        } catch (Throwable t) {
            ErrorReport.send("E1427", "Venomous Stacks Sound", t);
        }
        try {
            GyroWandOverlay.onSound(packet);
        } catch (Throwable t) {
            ErrorReport.send("E1442", "Gyro Wand Sound", t);
        }
    }
}
