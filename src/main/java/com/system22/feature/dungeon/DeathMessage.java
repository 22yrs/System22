// credit to azuredclient
package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DeathMessage {

    private static final Pattern DEATH_PAT = Pattern.compile("^ ☠ (\\S+) .+");

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.deathMessage) return;
        if (raw == null || raw.isEmpty()) return;

        Matcher m = DEATH_PAT.matcher(raw);
        if (!m.find()) return;
        if (raw.contains("reconnected") || raw.contains("Cata Level")) return;
        if (!isInDungeon()) return;

        String name = m.group(1);
        Minecraft mc = Minecraft.getInstance();
        String selfName = mc.player != null ? mc.player.getGameProfile().name() : "";

        if (DataStore.settings.deathMessageExcludeOwn
            && (raw.contains("You") || (!selfName.isEmpty() && raw.contains(selfName)))) return;

        String text = DataStore.settings.deathMessageText;
        if (text == null || text.isBlank()) return;
        text = text.replace("<name>", name);

        if (text.contains(",")) {
            String[] options = text.split(",");
            String pick = options[ThreadLocalRandom.current().nextInt(options.length)].trim();
            if (pick.isEmpty()) return;
            text = pick;
        }

        sendPartyChat(mc, text);
    }

    private static void sendPartyChat(Minecraft mc, String message) {
        if (mc.player == null || message.isBlank()) return;
        long delayMs = ThreadLocalRandom.current().nextLong(50, 251);
        String cmd = "pc " + message.trim();
        Background.SCHEDULER.schedule(() -> mc.execute(() -> {
            if (mc.player != null) mc.player.connection.sendCommand(cmd);
        }), delayMs, TimeUnit.MILLISECONDS);
    }

    private static boolean isInDungeon() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null) return false;
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
            String display = info.getTabListDisplayName() != null
                    ? info.getTabListDisplayName().getString()
                    : info.getProfile().name();
            if (ChatUtil.stripColor(display).contains("Dungeon: Catacombs")) return true;
        }
        return false;
    }
}
