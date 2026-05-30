package com.system22.util;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;

import java.util.UUID;

public class CosmeticName {

    public static boolean isSelf(UUID id) {
        if (id == null || Minecraft.getInstance().player == null) return false;
        return id.equals(Minecraft.getInstance().player.getUUID());
    }

    public static boolean isActive() {
        if (DataStore.settings == null) return false;
        if (!DataStore.settings.cosmeticName) return false;
        String t = DataStore.settings.cosmeticNameText;
        if (t == null || t.isEmpty()) return false;
        return Minecraft.getInstance().player != null;
    }
}
