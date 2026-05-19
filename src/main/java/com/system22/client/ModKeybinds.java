package com.system22.client;

import com.system22.feature.dungeon.puzzles.PracticeSimonSays;
import com.system22.gui.SettingsScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class ModKeybinds {

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("system22", "general"));

    public static final KeyMapping OPEN_SETTINGS = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.open_settings", GLFW.GLFW_KEY_GRAVE_ACCENT, CATEGORY)
    );

    public static final KeyMapping PRACTICE_SS = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.practice_ss", GLFW.GLFW_KEY_UNKNOWN, CATEGORY)
    );

    private ModKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_SETTINGS.consumeClick()) {
                client.setScreen(new SettingsScreen());
            }
            while (PRACTICE_SS.consumeClick()) {
                PracticeSimonSays.toggle();
            }
        });
    }
}
