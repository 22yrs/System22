package com.system22.feature.misc;

import com.system22.System22;
import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

public class FirstInstallMessage {

    private static final String DIVIDER = "§f§m─────────────────────────────────────";
    private static final String[] LINES = {
        DIVIDER,
        "§fThanks for installing §b§lSystem22§f!",
        "§fRun §b/22 §fto open settings.",
        DIVIDER
    };

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ErrorReport.run("E844", "Changelog Check", () -> {
            if (client.player == null || System22.MOD_VERSION.equals(DataStore.lastVersion)) return;
            if (!DataStore.settings.firstInstall) Updater.announceChangelog();
            DataStore.lastVersion = System22.MOD_VERSION;
            DataStore.saveData();
        }));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ErrorReport.run("E838", "First Install Message", () -> {
            if (!DataStore.settings.firstInstall || client.player == null) return;

            Font font = client.font;
            int targetWidth = font.width(ChatUtil.stripColor(DIVIDER));
            for (String line : LINES) {
                int w = font.width(ChatUtil.stripColor(line));
                int spaces = Math.max(0, (targetWidth - w) / 8);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < spaces; i++) sb.append(' ');
                sb.append(line);
                client.player.sendSystemMessage(Component.literal(sb.toString()));
            }

            DataStore.settings.firstInstall = false;
            DataStore.saveSettings();
        }));
    }
}
