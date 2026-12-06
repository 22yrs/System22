package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.feature.performance.RoomCulling;
import com.system22.util.ErrorReport;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public class RoomCullingEntityMixin {

    @Inject(method = "extract", at = @At("HEAD"))
    private void system22$roomCullingFrame(DeltaTracker delta, Camera camera, float partial, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            RoomCulling.frame(camera);
        } catch (Throwable t) {
            ErrorReport.send("E2020", "Dungeon Room Culling", t);
            try { RoomCulling.off(); } catch (Throwable ignored) {}
        }
    }

    @ModifyReturnValue(method = "isEntityVisible", at = @At("RETURN"))
    private boolean system22$cullRoomEntity(boolean original, Entity entity, Frustum frustum, double x, double y, double z, float partial, long fade) {
        if (!original || !RoomCulling.active) return original;
        try {
            return !RoomCulling.cullEntity(entity);
        } catch (Throwable t) {
            ErrorReport.send("E2023", "Dungeon Room Culling Entities", t);
            return true;
        }
    }
}
