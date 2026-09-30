package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.system22.auth.CoreLoader;
import com.system22.feature.general.tablist.CompactTabList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {

    @Shadow private Component header;
    @Shadow private Component footer;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void system22$compactTabList(GuiGraphicsExtractor g, int width,
                                         Scoreboard scoreboard, Objective objective,
                                         CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (CompactTabList.render(g, header, footer)) {
                ci.cancel();
            }
        } catch (Throwable t) {
            ErrorReport.send("E904", "Compact Tab List", t);
        }
    }
}
