package com.system22.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Map;
import java.util.WeakHashMap;

public final class ItemUtil {

    private ItemUtil() {}

    private static final Map<ItemStack, String> ID_CACHE = new WeakHashMap<>();

    public static String skyblockId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        String cached = ID_CACHE.get(stack);
        if (cached != null) return cached;

        String id = "";
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd != null) {
            CompoundTag tag = cd.copyTag();
            id = tag.getString("id")
                    .or(() -> tag.getCompound("ExtraAttributes").flatMap(e -> e.getString("id")))
                    .orElse("");
        }
        if (!id.isEmpty()) ID_CACHE.put(stack, id);
        return id;
    }
}
