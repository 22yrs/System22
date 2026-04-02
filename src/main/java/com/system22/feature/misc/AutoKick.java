package com.system22.feature.misc;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public class AutoKick {

    private static final long DELAY_MS = 400L;

    // "Party Finder > PlayerName joined the dungeon group! ..."
    private static final Pattern JOIN_PATTERN = Pattern.compile("Party Finder > (\\w+) joined the dungeon group!");
    private static final Pattern STRIP        = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    private static final ScheduledExecutorService SCHEDULER =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "System22-AutoKick");
            t.setDaemon(true);
            return t;
        });

    // ── Entry point ────────────────────────────────────────────────────────

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.autoKick) return;
        var m = JOIN_PATTERN.matcher(STRIP.matcher(raw).replaceAll(""));
        if (!m.find()) return;
        String name = m.group(1);
        if (!DataStore.settings.kickList.containsKey(name.toLowerCase())) return;
        SCHEDULER.schedule(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null)
                mc.execute(() -> mc.getConnection().sendCommand("pc !kick " + name));
        }, DELAY_MS, TimeUnit.MILLISECONDS);
    }

    // ── Commands ───────────────────────────────────────────────────────────

    public static void addPlayer(String ign) {
        DataStore.settings.kickList.put(ign.toLowerCase(), "");
        DataStore.saveSettings();
        ChatUtil.msg("§aAdded §e" + ign + " §ato auto-kick list.");
    }

    public static void removePlayer(String ign) {
        if (DataStore.settings.kickList.remove(ign.toLowerCase()) != null) {
            DataStore.saveSettings();
            ChatUtil.msg("§aRemoved §e" + ign + " §afrom auto-kick list.");
        } else {
            ChatUtil.msg("§e" + ign + " §cwas not in the auto-kick list.");
        }
    }

    public static void listPlayers() {
        var list = DataStore.settings.kickList;
        if (list.isEmpty()) { ChatUtil.msg("§7Auto-kick list is empty."); return; }
        ChatUtil.msg("§6Auto-kick list §7(" + list.size() + ")§6:");
        list.keySet().stream().sorted().forEach(n -> ChatUtil.msg("  §c" + n));
    }
}
