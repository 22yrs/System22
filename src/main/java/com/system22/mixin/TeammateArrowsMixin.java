package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.feature.performance.TeammateArrows;
import com.system22.util.ErrorReport;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
public class TeammateArrowsMixin {

    @ModifyReturnValue(method = "isEntityVisible", at = @At("RETURN"))
    private boolean system22$hideArrow(boolean original, Entity entity, Frustum frustum, double x, double y, double z, float partial, long fade) {
        if (!original || !CoreLoader.isLoaded()) return original;
        try {
            return !TeammateArrows.hide(entity);
        } catch (Throwable t) {
            ErrorReport.send("E2030", "Teammate Arrows", t);
            return true;
        }
    }
}
