package com.system22.mixin;

import com.system22.feature.performance.RoomCulling;
import com.system22.util.ErrorReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.lists.VisibleChunkCollector", remap = false)
public class RoomCullingSodiumMixin {

    @Inject(method = "visit(III)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void system22$cullRoomSection(int x, int y, int z, CallbackInfo ci) {
        if (!RoomCulling.active) return;
        try {
            if (RoomCulling.cullSection(x, z)) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E2021", "Dungeon Room Culling Sodium Sections", t);
        }
    }
}
