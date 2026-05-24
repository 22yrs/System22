package com.system22.mixin;

import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts {@link ClientboundPingPacket} in Netty's channel pipeline.
 *
 * <p>Hypixel sends one {@code ClientboundPingPacket} (Mojang: {@code common.ClientboundPingPacket},
 * Yarn: {@code CommonPingS2CPacket}) per server tick, giving a true server-side tick counter —
 * identical to how Blade's {@code Events.ON_SERVER_TICK} works under the hood.</p>
 */
@Mixin(Connection.class)
public class ServerTickMixin {

    @Inject(method = "channelRead0", at = @At("HEAD"))
    private void onChannelRead(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ClientboundPingPacket) {
            TerminalSplits.onServerTick();
            TpsTracker.onServerTick();
            SimonSaysTracker.onServerTick();
            TacticalInsertionTimer.onServerTick();
        } else if (packet instanceof ClientboundPongResponsePacket pong) {
            PingTracker.onPong(pong.time());
        } else if (packet instanceof ClientboundSoundPacket sp) {
            String soundId = sp.getSound().value().location().toString();
            TacticalInsertionTimer.onSound(soundId, sp.getPitch());
            DungeonSplits.onSound(soundId);
        }
    }
}
