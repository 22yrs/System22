package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.puzzles.Blaze;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class BlazeNoRenderMixin {

    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean system22$hideBlaze(boolean original, Entity entity, Frustum frustum,
                                       double camX, double camY, double camZ) {
        if (!original) return false;
        if (!CoreLoader.isLoaded()) return true;
        try {
            return !Blaze.shouldHide(entity);
        } catch (Throwable t) {
            ErrorReport.send("E912", "Don't Render Blazes", t);
            return true;
        }
    }
}
