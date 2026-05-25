package com.system22.util;

import com.system22.auth.Whitelist;
import com.system22.data.DataStore;

public class DevMode {

    public static boolean isActive() {
        return DataStore.settings.devMode && Whitelist.isDev();
    }

    public static void toggle() {
        if (!Whitelist.isDev()) return;
        DataStore.settings.devMode = !DataStore.settings.devMode;
        DataStore.saveSettings();
        ChatUtil.msg(DataStore.settings.devMode ? "§aDev mode enabled." : "§cDev mode disabled.");
    }
}
