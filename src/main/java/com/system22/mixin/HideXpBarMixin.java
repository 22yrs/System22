package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ExperienceBarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceBarRenderer.class)
public class HideXpBarMixin {

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void system22$hideXpBar(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (DataStore.settings.hideXpBar) {
            ci.cancel();
        }
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void system22$hideXpBarBg(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (DataStore.settings.hideXpBar) {
            ci.cancel();
        }
    }
}
