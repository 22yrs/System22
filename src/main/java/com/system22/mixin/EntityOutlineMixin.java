package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dev.CustomEsp;
import com.system22.util.ErrorReport;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class EntityOutlineMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void system22$outline(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            int c = CustomEsp.outline(entity);
            if (c != EntityRenderState.NO_OUTLINE) state.outlineColor = c;
        } catch (Throwable t) {
            ErrorReport.send("E1721", "Custom ESP Outline", t);
        }
    }
}
