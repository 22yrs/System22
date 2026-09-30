package com.system22.util;

import com.system22.auth.CoreLoader;
import com.system22.auth.Whitelist;
import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

public class DevMode {

    public static boolean isActive() {
        return CoreLoader.isLoaded() && DataStore.settings.devMode && Whitelist.isDev();
    }

    public static void toggle() {
        if (!CoreLoader.isLoaded() || !Whitelist.isDev()) return;
        DataStore.settings.devMode = !DataStore.settings.devMode;
        DataStore.saveSettings();
        ClientCommands.refreshCommandCompletions();
        ChatUtil.msg(DataStore.settings.devMode ? "§aDev mode enabled." : "§cDev mode disabled.");
    }
}
