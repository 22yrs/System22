package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.performance.FarPlayerDetail;
import com.system22.util.ErrorReport;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class FarPlayerDetailMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void system22$farPlayerDetail(Avatar avatar, AvatarRenderState state, float partial, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.farPlayerDetail) return;
        try {
            FarPlayerDetail.apply(avatar, state);
        } catch (Throwable t) {
            ErrorReport.send("E2035", "Far Player Detail", t);
        }
    }
}
