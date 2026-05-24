// credit to devonian (https://github.com/Synnerz/Devonian)
package com.system22.mixin;

import com.system22.feature.dungeon.render.OldMasterStar;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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
        Object orig = original.call(instance, type);
        if (!OldMasterStar.isEnabled() || !(orig instanceof Component c)) return orig;
        return OldMasterStar.transformName(c);
    }
}
