package com.system22.feature.dungeon;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.CosmeticName;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;

public final class ClassMessage {

    public static final int LIMIT = ChatUtil.MAX_PC;

    private static final int MAX_IGN = 16;

    private static final Map<String, String> TAGS = Map.of(
            "healer",  "Healer",
            "mage",    "Mage",
            "berserk", "Berserk",
            "bers",    "Berserk",
            "archer",  "Archer",
            "tank",    "Tank");

    private static final Map<String, String> WORST = worstNames();

    private static boolean held;

    private ClassMessage() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E709", "Class Message", mc -> {
            if (!DataStore.settings.classMessage) {
                held = false;
                return;
            }
            int key = DataStore.settings.classMessageKey;
            if (key < 0 || mc.gui.screen() != null || mc.player == null) {
                held = false;
                return;
            }
            boolean down = InputConstants.isKeyDown(key);
            if (down && !held) send(mc);
            held = down;
        }));
    }

    private static void send(Minecraft mc) {
        String text = DataStore.settings.classMessageText;
        if (text == null || text.isBlank()) return;
        if (!DungeonState.isInDungeon()) return;

        Map<String, String> names = classNames(mc);
        String out = expand(text, names);
        if (out == null) {
            ChatUtil.msg("§cClass Message not sent | A class in the message isn't in the party");
            ErrorReport.logOnce("E1417", "Class Message", "not sent, classes in the tab list=" + names.keySet() + " text=" + text);
            return;
        }
        ChatUtil.partyChat(out);
    }

    public static boolean fits(String text) {
        String out = expand(text, WORST);
        return out != null && out.length() <= LIMIT;
    }

    private static Map<String, String> worstNames() {
        Map<String, String> worst = new HashMap<>(6);
        for (String cls : TAGS.values()) worst.put(cls, "x".repeat(MAX_IGN));
        return worst;
    }

    private static String expand(String text, Map<String, String> byClass) {
        StringBuilder out = new StringBuilder(text.length() + 32);
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '<') {
                int end = text.indexOf('>', i + 1);
                if (end > i) {
                    String cls = TAGS.get(text.substring(i + 1, end).toLowerCase(Locale.ROOT));
                    if (cls != null) {
                        String name = byClass.get(cls);
                        if (name == null) return null;
                        out.append(name);
                        i = end + 1;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static Map<String, String> classNames(Minecraft mc) {
        Map<String, String> byClass = new HashMap<>(6);
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return byClass;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            Component disp = CosmeticName.rawTabName(info);
            if (disp == null) continue;
            Matcher m = DungeonState.TABLIST.matcher(ColorUtil.stripColors(disp.getString()));
            if (!m.find()) continue;
            byClass.putIfAbsent(m.group(3), m.group(2));
        }
        return byClass;
    }
}
