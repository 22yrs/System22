package com.system22.mixin;

import com.system22.data.DataStore;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
public class HideAbsorptionMixin {

    @ModifyVariable(method = "renderHearts", at = @At("HEAD"), argsOnly = true, index = 10)
    private int system22$zeroAbsorption(int absorption) {
        if (DataStore.settings != null && DataStore.settings.hideAbsorption) {
            return 0;
        }
        return absorption;
    }
}
