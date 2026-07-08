package com.system22.client;

import com.system22.command.OpenGuiCommand;
import com.system22.feature.dungeon.puzzles.PracticeSimonSays;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class ModKeybinds {

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("system22", "general"));

    public static KeyMapping PRACTICE_SS;
    public static KeyMapping OPEN_GUI;
    /**
     * Hold to "peek": reveals the cheater map + player-name labels, and keeps the map visible
     * during the boss (mirrors the reference's "Hud Insight" / show-HUD key).
     */
    public static KeyMapping MAP_INSIGHT;

    private ModKeybinds() {
    }

    public static void register() {
        PRACTICE_SS = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.practice_ss", GLFW.GLFW_KEY_UNKNOWN, CATEGORY)
        );

        OPEN_GUI = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.open_gui", GLFW.GLFW_KEY_RIGHT_CONTROL, CATEGORY)
        );

        MAP_INSIGHT = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.map_insight", GLFW.GLFW_KEY_UNKNOWN, CATEGORY)
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (PRACTICE_SS.consumeClick()) {
                PracticeSimonSays.toggle();
            }
            while (OPEN_GUI.consumeClick()) {
                OpenGuiCommand.openSettings();
            }
        });
    }
}
