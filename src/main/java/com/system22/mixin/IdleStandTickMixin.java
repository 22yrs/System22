package com.system22.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.system22.auth.CoreLoader;
import com.system22.feature.performance.IdleStandSkip;
import com.system22.util.ErrorReport;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public class IdleStandTickMixin {

    @WrapWithCondition(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
    private boolean system22$skipIdleStand(Entity entity) {
        if (!CoreLoader.isLoaded()) return true;
        try {
            return !IdleStandSkip.skip(entity);
        } catch (Throwable t) {
            ErrorReport.send("E2010", "Idle Armour Stand Skip", t);
            return true;
        }
    }
}
