package com.system22.client;

import com.system22.data.DataStore;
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

    private ModKeybinds() {
    }

    public static void register() {
        // Practice SS is a dev-only keybind; only register it (so it shows in
        // the Controls menu) when dev mode is enabled at game start.
        if (!DataStore.settings.devMode) return;

        PRACTICE_SS = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.practice_ss", GLFW.GLFW_KEY_UNKNOWN, CATEGORY)
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (PRACTICE_SS.consumeClick()) {
                PracticeSimonSays.toggle();
            }
        });
    }
}
