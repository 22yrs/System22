package com.system22.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.command.OpenGuiCommand;
import com.system22.feature.dungeon.puzzles.SimonSaysPractice;
import com.system22.feature.general.ChatPeek;
import com.system22.feature.performance.PerfToggle;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModKeybinds {

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("system22", "general"));

    public static KeyMapping PRACTICE_SS;
    public static KeyMapping OPEN_GUI;
    public static KeyMapping MAP_INSIGHT;
    public static KeyMapping CHAT_PEEK;
    public static KeyMapping NOTCH_PLAY;
    public static KeyMapping NOTCH_NEXT;
    public static KeyMapping NOTCH_PREV;
    public static KeyMapping NOTCH_VOL_UP;
    public static KeyMapping NOTCH_VOL_DOWN;
    public static KeyMapping PERF_TOGGLE;

    private ModKeybinds() {
    }

    public static void register() {
        PRACTICE_SS = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.practice_ss", InputConstants.UNKNOWN.getValue(), CATEGORY)
        );

        OPEN_GUI = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.open_gui", InputConstants.KEY_RCONTROL, CATEGORY)
        );

        MAP_INSIGHT = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.map_insight", InputConstants.UNKNOWN.getValue(), CATEGORY)
        );

        CHAT_PEEK = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.system22.chat_peek", InputConstants.KEY_Z, CATEGORY)
        );

        NOTCH_PLAY = unbound("key.system22.notch_play");
        NOTCH_NEXT = unbound("key.system22.notch_next");
        NOTCH_PREV = unbound("key.system22.notch_prev");
        NOTCH_VOL_UP = unbound("key.system22.notch_volume_up");
        NOTCH_VOL_DOWN = unbound("key.system22.notch_volume_down");
        PERF_TOGGLE = unbound("key.system22.perf_toggle");

        ErrorReport.run("E110", "Keybind Backup", ModKeybinds::syncBackup);

        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E701", "Keybinds", client -> {
            ChatPeek.tick();
            while (PRACTICE_SS.consumeClick()) {
                SimonSaysPractice.toggle();
            }
            while (OPEN_GUI.consumeClick()) {
                OpenGuiCommand.openSettings();
            }
            while (PERF_TOGGLE.consumeClick()) {
                PerfToggle.toggle();
            }
        }));
    }

    private static KeyMapping unbound(String name) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.UNKNOWN.getValue(), CATEGORY));
    }

    private static void syncBackup() {
        Path file = FabricLoader.getInstance().getGameDir().resolve("options.txt");
        Map<String, String> found = new LinkedHashMap<>();
        if (Files.exists(file)) {
            try {
                for (String line : Files.readAllLines(file)) {
                    int i = line.indexOf(':');
                    if (line.startsWith("key_key.system22.") && i > 0) found.put(line.substring(4, i), line.substring(i + 1));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        if (found.isEmpty()) {
            for (KeyMapping k : List.of(PRACTICE_SS, OPEN_GUI, MAP_INSIGHT, CHAT_PEEK, NOTCH_PLAY, NOTCH_NEXT, NOTCH_PREV, NOTCH_VOL_UP, NOTCH_VOL_DOWN, PERF_TOGGLE)) {
                String saved = DataStore.keybinds.get(k.getName());
                if (saved != null) k.setKey(InputConstants.getKey(saved));
            }
        } else if (!found.equals(DataStore.keybinds)) {
            DataStore.keybinds.clear();
            DataStore.keybinds.putAll(found);
            DataStore.saveData();
        }
    }
}
