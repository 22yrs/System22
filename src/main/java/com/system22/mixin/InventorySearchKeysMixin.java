package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.InventorySearch;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyboardHandler.class, priority = 500)
public class InventorySearchKeysMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void system22$searchKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (InventorySearch.takeKey(action, event)) ci.cancel();
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void system22$searchChar(long window, CharacterEvent event, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (InventorySearch.takeChar(event)) ci.cancel();
    }
}
