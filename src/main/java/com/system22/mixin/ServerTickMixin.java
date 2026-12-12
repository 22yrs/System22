package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.StormPadPredictor;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import com.system22.util.PacketClock;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Connection.class, priority = Integer.MAX_VALUE)
public class ServerTickMixin {

    @Inject(method = "channelRead0", at = @At("HEAD"))
    private void onChannelRead(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            system22$onPacket(packet);
        } catch (Throwable t) {
            ErrorReport.send("E903", "Server Tick Tracking", t);
        }
    }

    @Unique
    private static void system22$onPacket(Packet<?> packet) {
        if (packet instanceof ClientboundPingPacket ping) {
            if (ping.getId() == 0) return;
            PacketClock.serverTick();
            TpsTracker.onServerTick();
            SimonSaysTracker.onServerTick();
            TacticalInsertionTimer.onServerTick();
        } else if (packet instanceof ClientboundBlockUpdatePacket || packet instanceof ClientboundSectionBlocksUpdatePacket) {
            SimonSaysTracker.onBlockPacket(packet);
            StormPadPredictor.onBlockPacket(packet);
        } else if (packet instanceof ClientboundSetTimePacket time) {
            StormPadPredictor.onGameTime(time.gameTime());
        } else if (packet instanceof ClientboundPongResponsePacket pong) {
            PingTracker.onPong(pong.time());
        } else if (packet instanceof ClientboundSoundPacket sp) {
            Identifier soundId = sp.getSound().value().location();
            if (TacticalInsertionTimer.SOUND_ID.equals(soundId)) {
                TacticalInsertionTimer.onSound(sp.getPitch());
            }
        }
    }
}
