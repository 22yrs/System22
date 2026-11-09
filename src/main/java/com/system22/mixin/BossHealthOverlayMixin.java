package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.misc.Notch;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

@Mixin(BossHealthOverlay.class)
public class BossHealthOverlayMixin {

    @Shadow @Final private Map<UUID, LerpingBossEvent> events;

    @Unique private boolean system22$moved;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void system22$notchHead(GuiGraphicsExtractor g, CallbackInfo ci) {
        system22$moved = false;
        if (!CoreLoader.isLoaded()) return;
        try {
            Notch.bossBars(events.size());
            float dy = Notch.bossOffset();
            if (dy > 0 && !events.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(0, dy);
                system22$moved = true;
            }
        } catch (Throwable t) {
            ErrorReport.send("E923", "Notch Boss Bar", t);
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void system22$notchReturn(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!system22$moved) return;
        system22$moved = false;
        g.pose().popMatrix();
    }
}
