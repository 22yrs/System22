package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.performance.IdleStandSkip;
import com.system22.util.ErrorReport;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorStand.class)
public class IdleStandPushMixin {

    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void system22$skipClientPush(CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.idleStandSkip) return;
        try {
            ArmorStand self = (ArmorStand) (Object) this;
            if (self.level().isClientSide() && IdleStandSkip.idle(self)) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E2011", "Idle Armour Stand Skip Push", t);
        }
    }
}
