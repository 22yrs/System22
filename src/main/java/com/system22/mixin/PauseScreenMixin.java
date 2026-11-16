package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.misc.ClassicPauseMenu;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.server.dialog.Dialog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    @Shadow private Button disconnectButton;

    @Shadow private Optional<? extends Holder<Dialog>> getCustomAdditions() { return Optional.empty(); }

    protected PauseScreenMixin() { super(null); }

    @Inject(method = "createPauseMenu", at = @At("HEAD"), cancellable = true)
    private void system22$classicPauseMenu(CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (!DataStore.settings.classicPauseMenu) return;
        try {
            ClassicPauseMenu.Built built = ClassicPauseMenu.build((PauseScreen) (Object) this, getCustomAdditions());
            built.widgets().forEach(this::addRenderableWidget);
            disconnectButton = built.disconnect();
            ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E926", "Classic Pause Menu", t);
        }
    }
}
