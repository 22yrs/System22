package com.system22.feature.general;

import com.system22.data.DataStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.regex.Pattern;

public class PartyFinderJoinSound {

    private static final Pattern JOIN_PATTERN = Pattern.compile(
        "^Party Finder > \\w{1,16} joined the dungeon group! \\((?:Archer|Berserk|Healer|Mage|Tank) Level \\d{1,2}\\)$");

    private static String lastTriggerPlain = null;
    private static long   lastTriggerMs    = 0L;

    public static final String[] SOUND_OPTIONS = {
        "minecraft:block.note_block.pling",
        "minecraft:block.note_block.bell",
        "minecraft:block.note_block.chime",
        "minecraft:block.note_block.bit",
        "minecraft:entity.experience_orb.pickup",
        "minecraft:entity.player.levelup"
    };

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.partyFinderJoinSound) return;
        if (raw == null) return;
        String plain = ChatFormatting.stripFormatting(raw);
        if (plain == null) return;
        plain = plain.trim();

        if (!JOIN_PATTERN.matcher(plain).matches()) return;

        long now = System.currentTimeMillis();
        if (plain.equals(lastTriggerPlain) && now - lastTriggerMs < 200L) return;
        lastTriggerPlain = plain;
        lastTriggerMs    = now;

        playConfiguredSound();
    }

    public static void playConfiguredSound() {
        Minecraft mc = Minecraft.getInstance();
        SoundEvent sound = resolveSound(DataStore.settings.partyFinderJoinSoundId);
        if (sound == null) sound = SoundEvents.NOTE_BLOCK_PLING.value();
        float vol   = Math.max(0f, Math.min(1f, DataStore.settings.partyFinderJoinSoundVolume));
        float pitch = Math.max(0.5f, Math.min(2.0f, DataStore.settings.partyFinderJoinSoundPitch));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, vol));
    }

    private static SoundEvent resolveSound(String id) {
        try {
            Identifier loc = Identifier.tryParse(id);
            if (loc == null) return null;
            return BuiltInRegistries.SOUND_EVENT.getOptional(loc).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
