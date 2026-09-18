package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.map.DungeonMap;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class MapDataPacketMixin {

    @Inject(method = "handleMapItemData", at = @At("TAIL"), require = 0)
    private void system22$onMapData(ClientboundMapItemDataPacket packet, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        DungeonMap.onMapPacket(packet);
    }
}
