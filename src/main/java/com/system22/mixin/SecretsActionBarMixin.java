package com.system22.mixin;

import com.system22.feature.dungeon.SecretsDisplay;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures Hypixel's "§7X/Y Secrets" action bar directly off the packet pipeline — mirrors
 * Legitcat's SecretsActionBarMixin. Hypixel delivers the dungeon action bar either as a dedicated
 * action-bar-text packet or as a system-chat packet with overlay=true; both are handled here.
 */
@Mixin(ClientPacketListener.class)
public class SecretsActionBarMixin {

    @Inject(method = "setActionBarText", at = @At("TAIL"), require = 0)
    private void system22$secretsActionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        try {
            SecretsDisplay.captureFrom(packet.text().getString());
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "handleSystemChat", at = @At("TAIL"), require = 0)
    private void system22$secretsSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        try {
            if (packet.overlay()) {
                SecretsDisplay.captureFrom(packet.content().getString());
            }
        } catch (Throwable ignored) {
        }
    }
}
