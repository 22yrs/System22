package com.system22.mixin;

import com.system22.feature.general.PetSwapTitle;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts system chat packets at HEAD with max priority — runs before any other
 * mod can cancel/modify the message. Mirrors LegitCatMod's approach so features that
 * absolutely must see Hypixel messages (pet swap titles, etc.) cannot be hidden.
 */
@Mixin(value = ClientPacketListener.class, priority = Integer.MAX_VALUE)
public class SystemChatPacketMixin {

    @Inject(method = "handleSystemChat", at = @At("HEAD"))
    private void system22$onSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        try {
            Component component = packet.content();
            PetSwapTitle.onChatMessage(component);
        } catch (Throwable ignored) { /* never let a packet handler throw */ }
    }
}
