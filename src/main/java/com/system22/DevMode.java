package com.system22;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;

import java.util.UUID;

public class DevMode {

    private static final UUID DEV_UUID = UUID.fromString("785a29b3-94b2-4e66-9388-36dd7ffecc08");

    public static boolean isActive() {
        Minecraft mc = Minecraft.getInstance();
        return DataStore.settings.devMode && mc.player != null && DEV_UUID.equals(mc.player.getUUID());
    }

    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !DEV_UUID.equals(mc.player.getUUID())) return;
        DataStore.settings.devMode = !DataStore.settings.devMode;
        DataStore.saveSettings();
        ChatUtil.msg(DataStore.settings.devMode ? "§aDev mode enabled." : "§cDev mode disabled.");
    }
}
