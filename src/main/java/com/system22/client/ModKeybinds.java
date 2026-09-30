package com.system22.client;

import com.system22.util.ErrorReport;
import com.system22.command.OpenGuiCommand;
import com.system22.feature.dungeon.puzzles.SimonSaysPractice;
import com.system22.feature.general.ChatPeek;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class ModKeybinds {

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("system22", "general"));

    public static KeyMapping PRACTICE_SS;
    public static KeyMapping OPEN_GUI;
    public static KeyMapping MAP_INSIGHT;
    public static KeyMapping CHAT_PEEK;

    private ModKeybinds() {
    }

    public static void register() {
        PRACTICE_SS = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.practice_ss", GLFW.GLFW_KEY_UNKNOWN, CATEGORY)
        );

        OPEN_GUI = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.open_gui", GLFW.GLFW_KEY_RIGHT_CONTROL, CATEGORY)
        );

        MAP_INSIGHT = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.map_insight", GLFW.GLFW_KEY_UNKNOWN, CATEGORY)
        );

        CHAT_PEEK = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.chat_peek", GLFW.GLFW_KEY_Z, CATEGORY)
        );

        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E701", "Keybinds", client -> {
            ChatPeek.tick();
            while (PRACTICE_SS.consumeClick()) {
                SimonSaysPractice.toggle();
            }
            while (OPEN_GUI.consumeClick()) {
                OpenGuiCommand.openSettings();
            }
        }));
    }
}
