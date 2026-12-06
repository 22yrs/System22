package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.performance.RoomCulling;
import com.system22.util.ErrorReport;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class RoomCullingWallMixin {

    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void system22$wallBroken(BlockPos pos, BlockState old, BlockState now, int flags, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.roomCulling || old.isAir() || !now.isAir()) return;
        try {
            RoomCulling.blockChanged(pos);
        } catch (Throwable t) {
            ErrorReport.send("E2024", "Dungeon Room Culling Broken Walls", t);
        }
    }
}
