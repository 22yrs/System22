package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class ScreenRenderGuardMixin {

    @WrapOperation(method = "extractGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
    private void system22$guardRender(Screen s, GuiGraphicsExtractor g, int mx, int my, float delta, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s, g, mx, my, delta); return; }
        try {
            op.call(s, g, mx, my, delta);
        } catch (Throwable t) {
            ErrorReport.screen("E1101", s, t);
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> { if (mc.screen == s) mc.setScreen(null); });
        }
    }
}
