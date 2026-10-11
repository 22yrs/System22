package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.SoundUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

import java.util.concurrent.TimeUnit;

public class PartyFinderJoinSound {

    public static final int FULL_PARTY_SIZE = 5;

    private static final long COALESCE_MS = 250L;

    private static String lastTriggerPlain = null;
    private static long   lastTriggerMs    = 0L;
    private static long   lastPlayMs       = 0L;

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.partyFinderJoinSound) return;
        if (raw == null) return;
        String plain = ChatFormatting.stripFormatting(raw);
        if (plain == null) return;
        plain = plain.trim();

        String joiner = PartyTracker.partyFinderJoiner(plain);
        if (joiner == null || joiner.equalsIgnoreCase(PartyTracker.selfName())) return;

        long now = System.currentTimeMillis();
        if (plain.equals(lastTriggerPlain) && now - lastTriggerMs < 200L) return;
        lastTriggerPlain = plain;
        lastTriggerMs    = now;

        long delay = Math.max(COALESCE_MS, (long) (Math.min(5f, DataStore.settings.partyFinderJoinSoundDelay) * 1000f));
        Background.SCHEDULER.schedule(
            () -> Minecraft.getInstance().execute(() -> {
                if (!DataStore.settings.partyFinderJoinSound || !PartyTracker.isMember(joiner)
                        || DataStore.settings.autoKickSound && AutoKick.isListed(joiner)) return;
                long t = System.currentTimeMillis();
                if (t - lastPlayMs < COALESCE_MS) return;
                lastPlayMs = t;
                if (PartyTracker.size() > FULL_PARTY_SIZE)
                    ErrorReport.alert("E1517", "Party Finder Join Sound", "party tracker has " + PartyTracker.size() + " members after a dungeon group join, more than " + FULL_PARTY_SIZE);
                if (DataStore.settings.partyFinderFullPartySound && PartyTracker.size() >= FULL_PARTY_SIZE) {
                    playFullPartySound();
                } else {
                    playConfiguredSound();
                }
            }),
            delay, TimeUnit.MILLISECONDS);
    }

    public static void playConfiguredSound() {
        play(DataStore.settings.partyFinderJoinSoundId,
                DataStore.settings.partyFinderJoinSoundVolume, DataStore.settings.partyFinderJoinSoundPitch);
    }

    public static void playKicklistSound() {
        var s = DataStore.settings;
        if (s.autoKickSoundCustom) play(s.autoKickSoundId, s.autoKickSoundVolume, s.autoKickSoundPitch);
        else playConfiguredSound();
    }

    public static void playFullPartySound() {
        String id   = DataStore.settings.partyFinderFullPartySoundId;
        float  vol  = DataStore.settings.partyFinderFullPartyVolume;
        float  pit  = DataStore.settings.partyFinderFullPartyPitch;
        int    reps = Math.max(1, Math.min(10, DataStore.settings.partyFinderFullPartyRepeats));
        long   gap  = (long) (Math.max(0.05f, Math.min(2.0f,
                          DataStore.settings.partyFinderFullPartyRepeatDelay)) * 1000f);

        SoundUtil.playRepeated(id, vol, pit, reps, gap, SoundEvents.NOTE_BLOCK_PLING.value());
    }

    private static void play(String id, float volume, float pitch) {
        SoundUtil.play(id, volume, pitch, SoundEvents.NOTE_BLOCK_PLING.value());
    }
}
