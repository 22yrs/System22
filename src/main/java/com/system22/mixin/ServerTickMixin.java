package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.StormDeathTime;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.tracker.TrackerHooks;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Connection.class, priority = Integer.MAX_VALUE)
public class ServerTickMixin {

    @Inject(method = "channelRead0", at = @At("HEAD"))
    private void onChannelRead(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (packet instanceof ClientboundPingPacket) {
            TerminalSplits.onServerTick();
            DungeonSplits.onServerTick();
            TpsTracker.onServerTick();
            SimonSaysTracker.onServerTick();
            TacticalInsertionTimer.onServerTick();
            StormDeathTime.onServerTick();
            TrackerHooks.onServerTick();
        } else if (packet instanceof ClientboundPongResponsePacket pong) {
            PingTracker.onPong(pong.time());
        } else if (packet instanceof ClientboundSoundPacket sp) {
            Identifier soundId = sp.getSound().value().location();
            if (TacticalInsertionTimer.SOUND_ID.equals(soundId)) {
                TacticalInsertionTimer.onSound(sp.getPitch());
            } else if (DungeonSplits.isWitherDeath(soundId)) {
                Minecraft.getInstance().execute(DungeonSplits::onWitherDeath);
            }
        }
    }
}
