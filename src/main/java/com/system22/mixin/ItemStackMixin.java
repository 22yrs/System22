package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.render.OldMasterStar;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public class ItemStackMixin {
    @WrapOperation(
        method = "getCustomName",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;", ordinal = 0)
    )
    private Object system22$oldMasterStar(ItemStack instance, DataComponentType<?> type, Operation<Object> original) {
        if (!CoreLoader.isLoaded()) return original.call(instance, type);
        Object orig = original.call(instance, type);
        if (!OldMasterStar.isEnabled() || !(orig instanceof Component c)) return orig;
        try {
            return OldMasterStar.transformName(c);
        } catch (Throwable t) {
            ErrorReport.send("E906", "Old Master Star", t);
            return orig;
        }
    }
}
