package com.system22.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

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
}
