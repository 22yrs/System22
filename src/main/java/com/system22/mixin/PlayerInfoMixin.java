package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.CosmeticName;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerInfo.class)
public class PlayerInfoMixin {

    @Shadow public native GameProfile getProfile();

    @ModifyReturnValue(method = "getTabListDisplayName", at = @At("RETURN"))
    private Component system22$cosmeticTabName(Component original) {
        if (!CoreLoader.isLoaded() || CosmeticName.isBypassed()) return original;
        try {
            if (CosmeticName.isSelf(getProfile().id()) && CosmeticName.isActive()) {
                return CosmeticName.tabName(DataStore.settings.cosmeticNameText);
            }
        } catch (Throwable t) {
            ErrorReport.send("E907", "Cosmetic Tab Name", t);
        }
        return original;
    }
}
