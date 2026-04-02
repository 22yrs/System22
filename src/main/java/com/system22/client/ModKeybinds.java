package com.system22.client;

import com.system22.gui.SettingsScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class ModKeybinds {

    public static final KeyMapping OPEN_SETTINGS = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.system22.open_settings", GLFW.GLFW_KEY_GRAVE_ACCENT, KeyMapping.Category.MISC)
    );

    private ModKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_SETTINGS.consumeClick()) {
                client.setScreen(new SettingsScreen());
            }
        });
    }
}
