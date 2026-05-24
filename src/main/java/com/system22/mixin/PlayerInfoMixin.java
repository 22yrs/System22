package com.system22.mixin;

import com.mojang.authlib.GameProfile;
import com.system22.data.DataStore;
import com.system22.util.CosmeticName;
import com.system22.util.CosmeticTextReplacer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInfo.class)
public class PlayerInfoMixin {

    @Shadow @org.jetbrains.annotations.NotNull public native GameProfile getProfile();

    @Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
    private void system22$cosmeticTabName(CallbackInfoReturnable<Component> cir) {
        if (CosmeticName.isOwner(getProfile().id()) && CosmeticName.isActive()) {
            cir.setReturnValue(CosmeticTextReplacer.buildComponent(DataStore.settings.cosmeticNameText));
        }
    }
}
