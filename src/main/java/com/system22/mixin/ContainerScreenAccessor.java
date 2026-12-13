package com.system22.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Set;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
    @Accessor("leftPos")
    int system22$leftPos();

    @Accessor("topPos")
    int system22$topPos();

    @Accessor("imageWidth")
    int system22$imageWidth();

    @Accessor("imageHeight")
    int system22$imageHeight();

    @Accessor("quickCraftSlots")
    Set<Slot> system22$quickCraftSlots();
}
