package com.system22.mixin;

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
        Whitelist.ensureChecked();
        // Wait briefly for either cached or fresh result; if denied, swap to lockout.
        // Note: ensureChecked() reads the cache synchronously, so a previously-stored
        // "denied" decision takes effect immediately. A fresh remote denial arrives
        // asynchronously; the tick guard below catches that case.
        if (Whitelist.isDenied()) {
            Minecraft.getInstance().setScreen(new LockoutScreen());
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void system22$tickGate(CallbackInfo ci) {
        if (Whitelist.isDenied()) {
            Minecraft.getInstance().setScreen(new LockoutScreen());
        }
    }
}
