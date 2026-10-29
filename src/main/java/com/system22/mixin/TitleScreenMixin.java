package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.auth.LockoutScreen;
import com.system22.auth.Whitelist;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {

    protected TitleScreenMixin() { super(null); }

    @Inject(method = "init", at = @At("RETURN"))
    private void system22$gate(CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || Whitelist.isDenied()) {
            Minecraft.getInstance().gui.setScreen(new LockoutScreen());
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void system22$tickGate(CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || Whitelist.isDenied()) {
            Minecraft.getInstance().gui.setScreen(new LockoutScreen());
        }
    }
}
