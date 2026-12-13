package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.general.InventoryButtons;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class InventoryButtonsMixin {

    @Inject(method = "extractContents", at = @At("TAIL"))
    private void system22$drawButtons(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.inventoryButtons) return;
        try {
            InventoryButtons.draw((AbstractContainerScreen<?>) (Object) this, g, mouseX, mouseY);
        } catch (Throwable t) {
            ErrorReport.send("E1535", "Inventory Buttons", t);
        }
    }
}
