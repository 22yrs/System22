package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.performance.NametagRange;
import com.system22.util.ErrorReport;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public class NametagRangeMixin {

    @WrapOperation(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z"))
    private boolean system22$nametagRange(EntityRenderer<?, ?> renderer, Entity entity, double distSq, Operation<Boolean> original) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.nametagRange) return original.call(renderer, entity, distSq);
        if (!original.call(renderer, entity, distSq)) return false;
        try {
            return !NametagRange.hide(entity, distSq);
        } catch (Throwable t) {
            ErrorReport.send("E2036", "Nametag Range", t);
            return true;
        }
    }
}
