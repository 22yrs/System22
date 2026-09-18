package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Garden {

    private static final long RECHECK_MS = 500L;

    private static long    checkedAtMs = 0L;
    private static boolean on          = false;

    private Garden() {}

    public static boolean isOn() {
        long now = System.currentTimeMillis();
        if (now - checkedAtMs < RECHECK_MS) return on;
        checkedAtMs = now;
        on = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return false;
        for (var info : mc.getConnection().getListedOnlinePlayers()) {
            Component name = info.getTabListDisplayName();
            if (name != null && name.getString().contains("Area: Garden")) {
                on = true;
                break;
            }
        }
        return on;
    }
}
