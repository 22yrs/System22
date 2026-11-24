package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.general.InventorySearch;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerSearchMixin {

    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void system22$dimSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.inventorySearch) return;
        try {
            InventorySearch.afterSlot(g, slot);
        } catch (Throwable t) {
            ErrorReport.send("E1523", "Inventory Search Slot", t);
        }
    }
}
