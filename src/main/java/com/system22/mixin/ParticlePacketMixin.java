package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dev.CustomEsp;
import com.system22.feature.dev.ShinySafariEsp;
import com.system22.feature.dungeon.combat.VenomousStacks;
import com.system22.feature.dungeon.render.GyroWandOverlay;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ParticlePacketMixin {

    @Inject(method = "handleParticleEvent", at = @At("HEAD"), require = 0)
    private void system22$onParticle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !Minecraft.getInstance().isSameThread()) return;
        try {
            CustomEsp.onParticle(packet);
        } catch (Throwable t) {
            ErrorReport.send("E1718", "Custom ESP Invisibug", t);
        }
        try {
            ShinySafariEsp.onParticle(packet);
        } catch (Throwable t) {
            ErrorReport.send("E1732", "Sparkling ESP", t);
        }
        try {
            VenomousStacks.onParticle(packet);
        } catch (Throwable t) {
            ErrorReport.send("E1428", "Venomous Stacks Particles", t);
        }
        try {
            GyroWandOverlay.onParticle(packet);
        } catch (Throwable t) {
            ErrorReport.send("E1443", "Gyro Wand Particles", t);
        }
    }
}
