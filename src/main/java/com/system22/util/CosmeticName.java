package com.system22.util;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.UUID;

public class CosmeticName {

    private static boolean bypass = false;
    private static String tabText;
    private static Component tabComponent;

    public static boolean isActive() {
        if (!CoreLoader.isLoaded()) return false;
        if (!DataStore.settings.cosmeticName) return false;
        String t = DataStore.settings.cosmeticNameText;
        if (!CosmeticStyle.visible(t) || !NameFilter.isClean(t)) return false;
        return Minecraft.getInstance().player != null;
    }

    public static boolean isSelf(UUID id) {
        if (id == null || Minecraft.getInstance().player == null) return false;
        return id.equals(Minecraft.getInstance().player.getUUID());
    }

    public static Component tabName(String text) {
        if (!text.equals(tabText)) {
            tabComponent = CosmeticStyle.anim(text) != CosmeticStyle.STATIC && Minecraft.getInstance().player != null
                    ? Component.literal(Minecraft.getInstance().player.getGameProfile().name())
                    : CosmeticTextReplacer.buildComponent(text);
            tabText = text;
        }
        return tabComponent;
    }

    public static boolean isBypassed() {
        return bypass;
    }

    public static Component rawTabName(PlayerInfo info) {
        if (info == null) return null;
        bypass = true;
        try {
            return info.getTabListDisplayName();
        } finally {
            bypass = false;
        }
    }
}
