package com.system22.mixin;

import com.system22.data.DataStore;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.contextualbar.ExperienceBarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceBarRenderer.class)
public class HideXpBarMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void system22$hideXpBar(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (DataStore.settings != null && DataStore.settings.hideXpBar) {
            ci.cancel();
        }
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void system22$hideXpBarBg(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (DataStore.settings != null && DataStore.settings.hideXpBar) {
            ci.cancel();
        }
    }
}
