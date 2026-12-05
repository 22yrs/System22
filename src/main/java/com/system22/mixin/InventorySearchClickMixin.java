package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.InventorySearch;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MouseHandler.class, priority = 500)
public class InventorySearchClickMixin {

    @Inject(method = "onButton", at = @At("HEAD"))
    private void system22$searchClick(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        InventorySearch.takeClick(info, action);
    }
}
