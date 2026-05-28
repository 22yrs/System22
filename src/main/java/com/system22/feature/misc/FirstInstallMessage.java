package com.system22.feature.misc;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

public class FirstInstallMessage {

    private static final String DIVIDER = "§f§m─────────────────────────────────────";
    private static final String[] LINES = {
        DIVIDER,
        "§fThanks for installing §b§lSystem22§f!",
        "§fRun §b/22 §fto open settings.",
        "§fBug reports §8» §fDM §b22yrs §fon Discord",
        DIVIDER
    };

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!DataStore.settings.firstInstall) return;
            if (client.player == null || client.level == null) return;

            Font font = client.font;
            int targetWidth = font.width(stripColor(DIVIDER));
            for (String line : LINES) {
                int w = font.width(stripColor(line));
                int spaces = Math.max(0, (targetWidth - w) / 8);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < spaces; i++) sb.append(' ');
                sb.append(line);
                client.player.displayClientMessage(Component.literal(sb.toString()), false);
            }

            DataStore.settings.firstInstall = false;
            DataStore.saveSettings();
        });
    }

    private static String stripColor(String s) {
        return s.replaceAll("§.", "");
    }
}
