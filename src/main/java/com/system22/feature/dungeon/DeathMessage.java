package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DeathMessage {

    private static final Pattern DEATH_PAT = Pattern.compile("^ ☠ (\\S+) .+");

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.deathMessage) return;
        if (raw == null || !raw.startsWith(" ☠ ")) return;

        Matcher m = DEATH_PAT.matcher(raw);
        if (!m.find()) return;
        if (raw.contains("reconnected") || raw.contains(" disconnected ") || raw.contains("Cata Level")) return;
        if (!DungeonState.isInDungeon()) return;

        String name = m.group(1);
        Minecraft mc = Minecraft.getInstance();
        String selfName = mc.player != null ? mc.player.getGameProfile().name() : "";

        boolean own = "You".equals(name) || (!selfName.isEmpty() && selfName.equals(name));
        if (DataStore.settings.deathMessageExcludeOwn && own) return;
        if ("You".equals(name) && !selfName.isEmpty()) name = selfName;

        String text = DataStore.settings.deathMessageText;
        if (text == null || text.isBlank()) return;
        text = text.replace("<name>", name);

        if (text.contains(",")) {
            String[] options = Arrays.stream(text.split(",")).map(String::trim).filter(o -> !o.isEmpty()).toArray(String[]::new);
            if (options.length == 0) return;
            text = options[ThreadLocalRandom.current().nextInt(options.length)];
        }

        ChatUtil.partyChat(text);
    }
}
