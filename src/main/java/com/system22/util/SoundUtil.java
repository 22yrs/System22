package com.system22.util;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

public final class SoundUtil {

    private static final Path SOUNDS_DIR = FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("sounds");
    private static final int MAX_PCM = 64 << 20;

    private record Buf(int id, long stamp) {}
    private record Pcm(ByteBuffer data, int format, int rate) {}
    private record Req(float volume, float pitch, SoundEvent fallback, long at) {}

    private static final Map<String, Buf>       BUFFERS  = new HashMap<>();
    private static final Map<String, List<Req>> DECODING = new HashMap<>();
    private static final Set<String>            MISSING  = new HashSet<>();
    private static final List<Integer>          SOURCES  = new ArrayList<>();

    private SoundUtil() {}

    public static void play(String id, float volume, float pitch, SoundEvent fallback) {
        float v = Math.max(0f, Math.min(1f, volume));
        float p = Math.max(0.5f, Math.min(2.0f, pitch));
        boolean file = isFile(id);
        if (file && playFile(id, v, p, fallback)) return;
        Identifier loc = id == null ? null : Identifier.tryParse(id);
        SoundEvent sound = loc == null ? null : BuiltInRegistries.SOUND_EVENT.getOptional(loc).orElse(null);
        if (sound == null) {
            if (id != null && !id.isBlank() && !file) ErrorReport.alert("E1806", "Sound", "id=" + id + " is not a sound, played the default");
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

    public static boolean isFile(String id) {
        if (id == null) return false;
        String n = id.toLowerCase(Locale.ROOT);
        return n.endsWith(".ogg") || n.endsWith(".mp3") || n.endsWith(".mp4") || n.endsWith(".m4a");
    }

    public static List<String> customSoundFiles() {
        try (Stream<Path> files = Files.list(soundsDir())) {
            return files.map(f -> f.getFileName().toString()).filter(SoundUtil::isFile).sorted().toList();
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
        Thread.ofPlatform().daemon().name("System22-Sound").start(() -> decode(name, file));
        return true;
    }

    private static void decode(String name, Path file) {
        long stamp = stamp(file);
        String n = name.toLowerCase(Locale.ROOT);
        Pcm decoded = null;
        try {
            decoded = n.endsWith(".ogg") ? ogg(file) : n.endsWith(".mp3") ? mp3(file) : mp4(file);
            if (decoded.format() == AL10.AL_FORMAT_MONO16) decoded = stereo(decoded);
        } catch (Throwable e) {
            if (n.endsWith(".ogg")) ErrorReport.send("E108", "Custom Sound", e);
            else if (n.endsWith(".mp3")) ErrorReport.send("E107", "Custom MP3 Sound", e);
            else ErrorReport.send("E109", "Custom MP4 Sound", e);
        }
        final Pcm pcm = decoded;
        Minecraft.getInstance().execute(() -> {
            List<Req> reqs = DECODING.remove(name);
            if (pcm == null) {
                MISSING.add(name);
            } else {
                int id = AL10.alGenBuffers();
                AL10.alBufferData(id, pcm.format(), pcm.data(), pcm.rate());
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

    private static Pcm ogg(Path file) throws Exception {
        try (InputStream in = Files.newInputStream(file); JOrbisAudioStream ogg = new JOrbisAudioStream(in)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (ByteBuffer chunk; (chunk = ogg.read(1 << 16)).hasRemaining(); ) {
                byte[] bytes = new byte[chunk.remaining()];
                chunk.get(bytes);
                out.writeBytes(bytes);
                if (out.size() > MAX_PCM) throw new IOException("more than 64 MB of audio, use a shorter sound");
            }
            return pcm(out, ogg.getFormat().getChannels() == 1 ? 1 : 2, (int) ogg.getFormat().getSampleRate());
        }
    }

    private static Pcm mp3(Path file) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int channels = 0;
        int rate = 0;
        try (InputStream in = Files.newInputStream(file)) {
            Bitstream bits = new Bitstream(in);
            javazoom.jl.decoder.Decoder decoder = new javazoom.jl.decoder.Decoder();
            for (Header h; (h = bits.readFrame()) != null; bits.closeFrame()) {
                javazoom.jl.decoder.SampleBuffer buf = (javazoom.jl.decoder.SampleBuffer) decoder.decodeFrame(h, bits);
                channels = buf.getChannelCount();
                rate = buf.getSampleFrequency();
                short[] s = buf.getBuffer();
                for (int i = 0, len = buf.getBufferLength(); i < len; i++) {
                    out.write(s[i]);
                    out.write(s[i] >> 8);
                }
                if (out.size() > MAX_PCM) throw new IOException("more than 64 MB of audio, use a shorter sound");
            }
        }
        return pcm(out, channels, rate);
    }

    private static Pcm mp4(Path file) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        net.sourceforge.jaad.SampleBuffer buf = new net.sourceforge.jaad.SampleBuffer();
        buf.setBigEndian(false);
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            Mp4 mp4 = new Mp4(raf);
            net.sourceforge.jaad.aac.Decoder decoder = net.sourceforge.jaad.aac.Decoder.create(mp4.config);
            for (int i = 0; i < mp4.count; i++) {
                byte[] frame = new byte[mp4.sizes[i]];
                raf.seek(mp4.offsets[i]);
                raf.readFully(frame);
                decoder.decodeFrame(frame, buf);
                out.writeBytes(buf.getData());
                if (out.size() > MAX_PCM) throw new IOException("more than 64 MB of audio, use a shorter sound");
            }
        }
        return pcm(out, buf.getChannels(), buf.getSampleRate());
    }

    private static final class Mp4 {
        private static final int MAX_FRAMES = 1 << 20;
        private static final int MAX_FRAME = 1 << 20;
        private static final int MAX_TABLE = 16 << 20;
        private static final int FTYP = cc("ftyp"), MOOV = cc("moov"), MDAT = cc("mdat"), FREE = cc("free"),
            SKIP = cc("skip"), WIDE = cc("wide"), PNOT = cc("pnot"), MOOF = cc("moof"), MVEX = cc("mvex"),
            TRAK = cc("trak"), MDIA = cc("mdia"), HDLR = cc("hdlr"), MINF = cc("minf"), STBL = cc("stbl"),
            STSD = cc("stsd"), STSZ = cc("stsz"), STZ2 = cc("stz2"), STSC = cc("stsc"), STCO = cc("stco"),
            CO64 = cc("co64"), MP4A = cc("mp4a"), ESDS = cc("esds"), WAVE = cc("wave"), SOUN = cc("soun");

        private final RandomAccessFile f;
        private final long len;
        private byte[] config;
        private long[] offsets;
        private int[] sizes;
        private int count;
        private boolean fragmented, aac;

        private Mp4(RandomAccessFile f) throws IOException {
            this.f = f;
            len = f.length();
            boolean moov = false;
            try {
                for (long pos = 0; len - pos >= 8; ) {
                    long[] b = box(pos, len);
                    int type = b == null ? 0 : (int) b[0];
                    if (pos == 0 && b != null && type != FTYP && type != MOOV && type != MDAT && type != FREE
                        && type != SKIP && type != WIDE && type != PNOT) throw new IOException("not an MP4 file");
                    if (b == null || !text(type)) {
                        if (moov) break;
                        throw new EOFException("file ends early or is not an MP4");
                    }
                    if (type == MOOV && !moov) {
                        moov = true;
                        moov(b);
                    } else if (type == MOOF) fragmented = true;
                    pos = b[2];
                }
            } catch (IndexOutOfBoundsException e) {
                throw new IOException("broken MP4 file", e);
            }
            if (!moov) throw new EOFException("file ends early or is not an MP4");
            if (!aac) throw new IOException("no AAC audio track in the file");
            if (config == null) throw new IOException(fragmented ? "fragmented MP4 files are not supported" : "no audio in the file");
        }

        private void moov(long[] m) throws IOException {
            for (long pos = m[1]; m[2] - pos >= 8; ) {
                long[] b = box(pos, m[2]);
                if (b == null) break;
                if ((int) b[0] == MVEX) fragmented = true;
                else if ((int) b[0] == TRAK && config == null) trak(b);
                pos = b[2];
            }
        }

        private void trak(long[] t) throws IOException {
            long[] mdia = find(t, MDIA), hdlr = find(mdia, HDLR);
            if (hdlr == null || hdlr[2] - hdlr[1] < 12) return;
            f.seek(hdlr[1] + 8);
            if (f.readInt() != SOUN) return;
            long[] stbl = find(find(mdia, MINF), STBL), stsd = find(stbl, STSD);
            byte[] cfg = stsd == null ? null : entry(read(stsd[1], stsd[2] - stsd[1], stsd[2]));
            if (cfg == null) return;
            aac = true;
            samples(stbl);
            if (count > 0) config = cfg;
        }

        private void samples(long[] stbl) throws IOException {
            long[] z = find(stbl, STSZ), stsc = find(stbl, STSC), co = find(stbl, STCO);
            boolean compact = z == null, wide = co == null;
            if (compact) z = find(stbl, STZ2);
            if (wide) co = find(stbl, CO64);
            if (z == null || stsc == null || co == null) return;
            byte[] zh = read(z[1], 12, z[2]);
            long fixed = compact ? 0 : u32(zh, 4);
            int bits = compact ? zh[7] & 255 : 32;
            long n = u32(zh, 8);
            if (bits != 4 && bits != 8 && bits != 16 && bits != 32) throw new IOException("broken MP4 sample table");
            if (n > MAX_FRAMES) throw new IOException("more than 64 MB of audio, use a shorter sound");
            byte[] zs = fixed == 0 ? read(z[1] + 12, (n * bits + 7) / 8, z[2]) : null;
            byte[] sc = read(stsc[1], stsc[2] - stsc[1], stsc[2]);
            byte[] cs = read(co[1], co[2] - co[1], co[2]);
            long entries = u32(sc, 4), chunks = u32(cs, 4);
            int step = wide ? 8 : 4;
            if (entries > (sc.length - 8) / 12 || chunks > (cs.length - 8) / step) throw new IOException("broken MP4 sample table");
            offsets = new long[(int) n];
            sizes = new int[(int) n];
            int s = 0;
            long c = 1;
            for (int i = 0; i < entries && s < n; i++) {
                long first = u32(sc, 8 + 12 * i), per = u32(sc, 12 + 12 * i);
                long next = i + 1 < entries ? u32(sc, 20 + 12 * i) : chunks + 1;
                for (c = Math.max(c, first); c < next && c <= chunks && s < n; c++) {
                    int at = (int) (8 + step * (c - 1));
                    long off = wide ? u32(cs, at) << 32 | u32(cs, at + 4) : u32(cs, at);
                    for (long k = 0; k < per && s < n; k++, s++) {
                        long size = fixed != 0 ? fixed : bits == 32 ? u32(zs, 4 * s) : bits == 16 ? u16(zs, 2 * s)
                            : bits == 8 ? zs[s] & 255 : (zs[s >> 1] & 255) >> ((s & 1) == 0 ? 4 : 0) & 15;
                        if (size > MAX_FRAME) throw new IOException("broken MP4 sample size");
                        if (off < 0 || size > len - off) throw new EOFException("file ends early or is not an MP4");
                        offsets[s] = off;
                        sizes[s] = (int) size;
                        off += size;
                    }
                }
            }
            count = s;
        }

        private static byte[] entry(byte[] d) {
            if (d.length < 16 || u32(d, 4) == 0 || u32(d, 12) != MP4A) return null;
            long size = u32(d, 8);
            if (size < 36 || size > d.length - 8) return null;
            int end = (int) (8 + size), version = u16(d, 24);
            int kids = 8 + (version == 1 ? 52 : version == 2 ? 72 : 36);
            byte[] dsi = kids < end ? esds(d, kids, end, true) : null;
            return dsi == null && kids != 44 ? esds(d, 44, end, true) : dsi;
        }

        private static byte[] esds(byte[] d, int p, int end, boolean wave) {
            while (end - p >= 8) {
                long size = u32(d, p);
                int type = (int) u32(d, p + 4);
                if (size < 8 || size > end - p) return null;
                if (type == ESDS) return dsi(d, p + 12, (int) (p + size));
                if (type == WAVE && wave) {
                    byte[] r = esds(d, p + 8, (int) (p + size), false);
                    if (r != null) return r;
                }
                p += (int) size;
            }
            return null;
        }

        private static byte[] dsi(byte[] d, int p, int end) {
            int want = 3;
            while (end - p >= 2) {
                int tag = d[p++] & 255, n = 0;
                for (int i = 0, b = 128; i < 4 && b > 127 && p < end; i++) {
                    b = d[p++] & 255;
                    n = n << 7 | b & 127;
                }
                if (n > end - p) return null;
                if (tag != want) {
                    p += n;
                    continue;
                }
                end = p + n;
                if (tag == 5) return Arrays.copyOfRange(d, p, end);
                if (tag == 4) {
                    int oti = n < 13 ? 0 : d[p] & 255;
                    if (oti != 0x40 && (oti < 0x66 || oti > 0x68)) return null;
                    p += 13;
                } else {
                    if (n < 3) return null;
                    int flags = d[p + 2] & 255;
                    p += (flags & 128) != 0 ? 5 : 3;
                    if ((flags & 64) != 0 && p < end) p += 1 + (d[p] & 255);
                    if ((flags & 32) != 0) p += 2;
                }
                want++;
            }
            return null;
        }

        private long[] box(long pos, long end) throws IOException {
            if (end - pos < 8) return null;
            f.seek(pos);
            long size = f.readInt() & 0xFFFFFFFFL;
            int type = f.readInt();
            int head = 8;
            if (size == 1) {
                if (end - pos < 16) return null;
                size = f.readLong();
                head = 16;
            } else if (size == 0) size = end - pos;
            if (size < head || size > end - pos) return null;
            return new long[] {type, pos + head, pos + size};
        }

        private long[] find(long[] parent, int type) throws IOException {
            if (parent == null) return null;
            for (long pos = parent[1]; parent[2] - pos >= 8; ) {
                long[] b = box(pos, parent[2]);
                if (b == null) return null;
                if ((int) b[0] == type) return b;
                pos = b[2];
            }
            return null;
        }

        private byte[] read(long pos, long n, long end) throws IOException {
            if (n < 0 || n > end - pos) throw new IOException("broken MP4 sample table");
            if (n > MAX_TABLE) throw new IOException("MP4 table too large");
            byte[] d = new byte[(int) n];
            f.seek(pos);
            f.readFully(d);
            return d;
        }

        private static boolean text(int type) {
            for (int i = 0; i < 32; i += 8) {
                int c = type >>> i & 255;
                if (c < 0x20 || c > 0x7E) return false;
            }
            return true;
        }

        private static long u32(byte[] d, int at) {
            return (d[at] & 255L) << 24 | (d[at + 1] & 255) << 16 | (d[at + 2] & 255) << 8 | d[at + 3] & 255;
        }

        private static int u16(byte[] d, int at) {
            return (d[at] & 255) << 8 | d[at + 1] & 255;
        }

        private static int cc(String s) {
            return s.charAt(0) << 24 | s.charAt(1) << 16 | s.charAt(2) << 8 | s.charAt(3);
        }
    }

    private static Pcm pcm(ByteArrayOutputStream out, int channels, int rate) throws IOException {
        if (out.size() == 0) throw new IOException("no audio in the file");
        if (channels != 1 && channels != 2) throw new IOException(channels + " channels, only mono and stereo play");
        ByteBuffer data = ByteBuffer.allocateDirect(out.size());
        data.put(out.toByteArray()).flip();
        return new Pcm(data, channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, rate);
    }

    private static Pcm stereo(Pcm mono) {
        ByteBuffer in = mono.data();
        ByteBuffer out = ByteBuffer.allocateDirect(in.remaining() * 2);
        while (in.remaining() >= 2) {
            byte lo = in.get(), hi = in.get();
            out.put(lo).put(hi).put(lo).put(hi);
        }
        return new Pcm(out.flip(), AL10.AL_FORMAT_STEREO16, mono.rate());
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
