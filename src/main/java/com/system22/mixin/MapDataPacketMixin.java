package com.system22.mixin;

import com.system22.feature.dungeon.map.DungeonMap;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds vanilla map-item update packets into the dungeon map decoder.
 *
 * Injects at TAIL (matching the source mod) so vanilla has already applied the packet's color
 * patch to the saved {@code MapItemSavedData} before we read {@code colors[]} — injecting at HEAD
 * would read stale/empty data and decode nothing.
 */
@Mixin(ClientPacketListener.class)
public class MapDataPacketMixin {

    @Inject(method = "handleMapItemData", at = @At("TAIL"), require = 0)
    private void system22$onMapData(ClientboundMapItemDataPacket packet, CallbackInfo ci) {
        DungeonMap.onMapPacket(packet);
    }
}
