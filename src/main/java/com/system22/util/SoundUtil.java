package com.system22.util;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

public final class SoundUtil {

    private static final Path SOUNDS_DIR = FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("sounds");

    private record Buf(int id, long stamp) {}
    private record Req(float volume, float pitch, SoundEvent fallback, long at) {}

    private static final Map<String, Buf>       BUFFERS  = new HashMap<>();
    private static final Map<String, List<Req>> DECODING = new HashMap<>();
    private static final Set<String>            MISSING  = new HashSet<>();
    private static final List<Integer>          SOURCES  = new ArrayList<>();

    private SoundUtil() {}

    public static void play(String id, float volume, float pitch, SoundEvent fallback) {
        float v = Math.max(0f, Math.min(1f, volume));
        float p = Math.max(0.5f, Math.min(2.0f, pitch));
        if (id != null && id.endsWith(".ogg") && playFile(id, v, p, fallback)) return;
        Identifier loc = id == null ? null : Identifier.tryParse(id);
        SoundEvent sound = loc == null ? null : BuiltInRegistries.SOUND_EVENT.getOptional(loc).orElse(null);
        if (sound == null) {
            if (id != null && !id.isBlank() && !id.endsWith(".ogg")) ErrorReport.alert("E1806", "Sound", "id=" + id + " is not a sound, played the default");
            sound = fallback;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, p, v));
    }

    public static void playRepeated(String id, float volume, float pitch, int repeats, long gapMs,
                                    SoundEvent fallback) {
        play(id, volume, pitch, fallback);
        for (int i = 1; i < repeats; i++) {
            Background.SCHEDULER.schedule(
                () -> Minecraft.getInstance().execute(() -> play(id, volume, pitch, fallback)),
                gapMs * i, TimeUnit.MILLISECONDS);
        }
    }

    public static Path soundsDir() {
        try { Files.createDirectories(SOUNDS_DIR); } catch (Exception e) { ErrorReport.send("E1807", "Custom Sounds Folder", e); }
        return SOUNDS_DIR;
    }

    public static List<String> customSoundFiles() {
        try (Stream<Path> files = Files.list(soundsDir())) {
            return files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".ogg")).sorted().toList();
        } catch (Exception e) {
            ErrorReport.send("E1808", "Custom Sounds List", e);
            return List.of();
        }
    }

    private static boolean playFile(String name, float volume, float pitch, SoundEvent fallback) {
        Path file = SOUNDS_DIR.resolve(name).normalize();
        if (!file.startsWith(SOUNDS_DIR)) return false;

        Buf buf = BUFFERS.get(name);
        if (buf != null) {
            Background.IO.execute(() -> {
                if (stamp(file) != buf.stamp()) Minecraft.getInstance().execute(() -> drop(name, buf));
            });
            return playBuffer(buf.id(), volume, pitch);
        }

        if (MISSING.contains(name)) {
            Background.IO.execute(() -> {
                if (Files.isRegularFile(file)) Minecraft.getInstance().execute(() -> MISSING.remove(name));
            });
            return false;
        }

        Req req = new Req(volume, pitch, fallback, System.currentTimeMillis());
        List<Req> queued = DECODING.get(name);
        if (queued != null) {
            queued.add(req);
            return true;
        }
        queued = new ArrayList<>();
        queued.add(req);
        DECODING.put(name, queued);
        Background.IO.execute(() -> decode(name, file));
        return true;
    }

    private static void decode(String name, Path file) {
        long stamp = stamp(file);
        ByteBuffer pcm = null;
        int format = 0;
        int rate = 0;
        try (InputStream in = Files.newInputStream(file); JOrbisAudioStream ogg = new JOrbisAudioStream(in)) {
            pcm = ogg.readAll();
            format = ogg.getFormat().getChannels() == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
            rate = (int) ogg.getFormat().getSampleRate();
        } catch (Exception e) {
            ErrorReport.send("E108", "Custom Sound", e);
        }
        final ByteBuffer data = pcm;
        final int fmt = format;
        final int hz = rate;
        Minecraft.getInstance().execute(() -> {
            List<Req> reqs = DECODING.remove(name);
            if (data == null) {
                MISSING.add(name);
            } else {
                int id = AL10.alGenBuffers();
                AL10.alBufferData(id, fmt, data, hz);
                BUFFERS.put(name, new Buf(id, stamp));
            }
            if (reqs == null || reqs.isEmpty()) return;
            long first = reqs.get(0).at();
            for (Req r : reqs) {
                long delay = r.at() - first;
                Runnable replay = () -> play(name, r.volume(), r.pitch(), r.fallback());
                if (delay <= 0) replay.run();
                else Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(replay), delay, TimeUnit.MILLISECONDS);
            }
        });
    }

    private static long stamp(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (Exception e) {
            return -1L;
        }
    }

    private static void drop(String name, Buf buf) {
        if (!BUFFERS.remove(name, buf)) return;
        SOURCES.removeIf(s -> {
            if (AL10.alGetSourcei(s, AL10.AL_BUFFER) != buf.id()) return false;
            AL10.alSourceStop(s);
            AL10.alDeleteSources(s);
            return true;
        });
        AL10.alDeleteBuffers(buf.id());
    }

    private static boolean playBuffer(int buffer, float volume, float pitch) {
        try {
            SOURCES.removeIf(s -> {
                if (AL10.alGetSourcei(s, AL10.AL_SOURCE_STATE) != AL10.AL_STOPPED) return false;
                AL10.alDeleteSources(s);
                return true;
            });
            int src = AL10.alGenSources();
            AL10.alSourcei(src, AL10.AL_BUFFER, buffer);
            AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSourcef(src, AL10.AL_GAIN, volume * Minecraft.getInstance().options.getFinalSoundSourceVolume(SoundSource.MASTER));
            AL10.alSourcef(src, AL10.AL_PITCH, pitch);
            AL10.alSourcePlay(src);
            SOURCES.add(src);
            return true;
        } catch (Exception e) {
            ErrorReport.send("E1809", "Custom Sound Playback", e);
            return false;
        }
    }
}
