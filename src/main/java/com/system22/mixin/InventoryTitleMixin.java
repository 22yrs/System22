package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.general.InventoryButtons;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryTitleMixin {

    @Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
    private void system22$hideTitle(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.inventoryButtons) return;
        try {
            if (InventoryButtons.coversTitle()) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E1539", "Inventory Buttons Title", t);
        }
    }
}
