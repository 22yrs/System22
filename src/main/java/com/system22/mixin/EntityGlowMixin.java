package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dev.CustomEsp;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class EntityGlowMixin {

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true, require = 0)
    private void system22$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (CustomEsp.outline(entity) != 0) cir.setReturnValue(true);
        } catch (Throwable t) {
            ErrorReport.send("E1722", "Custom ESP Glow", t);
        }
    }
}
