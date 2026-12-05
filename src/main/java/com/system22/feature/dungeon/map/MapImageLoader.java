package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.Warn;
import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MapImageLoader {

    private MapImageLoader() {}

    public static final String NO_IMAGE = "No image";

    private static final Set<String> EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "jpe", "jfif", "gif", "webp", "bmp", "tga", "psd", "tif", "tiff", "ppm", "pgm", "hdr");
    private static final long FRAME_BUDGET = 256L << 20;
    private static final long DECODE_CAP = 768L << 20;

    private static final Path IMAGES_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("images");
    private static final Path OLD_IMAGES_PATH = IMAGES_PATH.resolveSibling("map_images");

    public record ImageData(Identifier[] ids, int[] ends, long stamp, int w, int h) {
        public Identifier id() {
            if (ids.length == 1) return ids[0];
            long t = Util.getMillis() % ends[ends.length - 1];
            int i = 0;
            while (ends[i] <= t) i++;
            return ids[i];
        }
    }

    public record Frames(int w, int h, List<NativeImage> images, int[] delays) {}

    private static final Map<String, ImageData> LOADED = new ConcurrentHashMap<>();
    private static final Map<String, Path> AVAILABLE = new ConcurrentHashMap<>();
    private static final Map<String, Long> STAMPS = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Map<String, Long> FAILED = new ConcurrentHashMap<>();
    private static boolean started = false;

    public static Path getImagesPath() { return IMAGES_PATH; }

    public static void init() {
        if (started) return;
        started = true;
        Background.IO.execute(() -> {
            moveOldFolder();
            rescan();
        });
    }

    private static void moveOldFolder() {
        try {
            if (Files.isDirectory(OLD_IMAGES_PATH) && Files.notExists(IMAGES_PATH)) Files.move(OLD_IMAGES_PATH, IMAGES_PATH);
        } catch (Exception e) {
            ErrorReport.send("E210", "Images Folder Move", e);
        }
    }

    public static void rescan() {
        try {
            Files.createDirectories(IMAGES_PATH);
            AVAILABLE.clear();
            STAMPS.clear();
            try (var stream = Files.list(IMAGES_PATH)) {
                for (Path p : stream.sorted(Comparator.comparing((Path f) -> !ext(f).equals("png")).thenComparing(Comparator.naturalOrder())).toList()) {
                    if (!EXTENSIONS.contains(ext(p))) continue;
                    String file = p.getFileName().toString();
                    String base = nameWithoutExt(file);
                    if (AVAILABLE.containsKey(base)) base = file;
                    AVAILABLE.put(base, p);
                    try {
                        STAMPS.put(base, Files.getLastModifiedTime(p).toMillis());
                    } catch (Exception ignored) {
                        STAMPS.put(base, 0L);
                    }
                }
            }
        } catch (Exception e) {
            ErrorReport.send("E207", "Images Folder", e);
            return;
        }
        for (String name : new ArrayList<>(LOADED.keySet())) {
            ImageData data = LOADED.get(name);
            Long stamp = STAMPS.get(name);
            if (data != null && (stamp == null || stamp != data.stamp())) unloadImage(name);
        }
    }

    private static void requestLoad(String name) {
        Path file = AVAILABLE.get(name);
        if (file == null) return;
        if (failed(name)) return;
        if (!LOADING.add(name)) return;
        Thread.ofPlatform().daemon().name("System22-Image").start(() -> loadImage(name, file));
    }

    private static void loadImage(String fileName, Path path) {
        long stamp;
        try {
            stamp = Files.getLastModifiedTime(path).toMillis();
        } catch (Exception e) {
            stamp = 0L;
        }
        final long fileStamp = stamp;
        Frames f;
        try {
            f = decode(Files.readAllBytes(path));
        } catch (IOException e) {
            FAILED.put(fileName, fileStamp);
            String why = e.getMessage() != null && (e.getMessage().startsWith("GIF too big") || e.getMessage().startsWith("image too big")) ? "Too big to load" : "Not a supported image";
            Minecraft.getInstance().execute(() -> {
                LOADING.remove(fileName);
                STAMPS.put(fileName, fileStamp);
                ChatUtil.send(Component.literal(ChatUtil.prefix() + "§cCouldn't load image §f" + fileName + " §8| §7" + why)
                        .withStyle(st -> st.withClickEvent(new ClickEvent.OpenFile(IMAGES_PATH.toFile()))
                                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to open the images folder")))));
            });
            return;
        } catch (Throwable e) {
            ErrorReport.send("E211", "Image Loading", e);
            FAILED.put(fileName, fileStamp);
            Minecraft.getInstance().execute(() -> {
                LOADING.remove(fileName);
                STAMPS.put(fileName, fileStamp);
            });
            return;
        }
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 5);
        String safe = fileName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        Minecraft.getInstance().execute(() -> {
            var textures = Minecraft.getInstance().getTextureManager();
            int n = f.images().size();
            Identifier[] ids = new Identifier[n];
            int[] ends = new int[n];
            try {
                for (int i = 0; i < n; i++) {
                    Identifier id = Identifier.fromNamespaceAndPath("system22", "map_bg_" + safe + suffix + "f" + i);
                    ids[i] = id;
                    textures.register(id, new DynamicTexture(id::toString, f.images().get(i)));
                    ends[i] = (i == 0 ? 0 : ends[i - 1]) + f.delays()[i];
                }
            } catch (Throwable e) {
                ErrorReport.send("E212", "Image Upload", e);
                for (Identifier id : ids) if (id != null) textures.release(id);
                for (NativeImage img : f.images()) img.close();
                FAILED.put(fileName, fileStamp);
                STAMPS.put(fileName, fileStamp);
                LOADING.remove(fileName);
                return;
            }
            ImageData old = LOADED.put(fileName, new ImageData(ids, ends, fileStamp, f.w(), f.h()));
            if (old != null) for (Identifier id : old.ids()) textures.release(id);
            LOADING.remove(fileName);
        });
    }

    private static Frames decode(byte[] b) throws IOException {
        return decode(b, FRAME_BUDGET);
    }

    public static Frames decode(byte[] b, long budget) throws IOException {
        if (b.length > 12 && new String(b, 0, 12, StandardCharsets.ISO_8859_1).matches("RIFF....WEBP")) return webp(b, budget);
        Frames f = stb(b, budget);
        if (f != null) return f;
        BufferedImage img = ImageIO.read(new MemoryCacheImageInputStream(new ByteArrayInputStream(b)));
        if (img == null) throw new IOException("not a supported image: " + STBImage.stbi_failure_reason());
        return still(img);
    }

    private static byte[] gifWithoutRestore(byte[] in) {
        byte[] b = in.clone();
        if (b.length < 13) return b;
        int p = 13;
        if ((b[10] & 0x80) != 0) p += 3 << ((b[10] & 7) + 1);
        while (p < b.length) {
            int t = b[p] & 0xFF;
            if (t == 0x21 && p + 1 < b.length) {
                if ((b[p + 1] & 0xFF) == 0xF9 && p + 3 < b.length && (b[p + 3] & 0x1C) == 0x0C) b[p + 3] = (byte) ((b[p + 3] & ~0x1C) | 0x04);
                p += 2;
            } else if (t == 0x2C && p + 9 < b.length) {
                int f = b[p + 9] & 0xFF;
                p += 10;
                if ((f & 0x80) != 0) p += 3 << ((f & 7) + 1);
                p++;
            } else break;
            while (p < b.length && b[p] != 0) p += (b[p] & 0xFF) + 1;
            p++;
        }
        return b;
    }

    static long gifDecodeBytes(byte[] b) {
        if (b.length < 13) return 0;
        long w = (b[6] & 0xFF) | (b[7] & 0xFF) << 8, h = (b[8] & 0xFF) | (b[9] & 0xFF) << 8;
        long frames = 0;
        int p = 13;
        if ((b[10] & 0x80) != 0) p += 3 << ((b[10] & 7) + 1);
        while (p < b.length) {
            int t = b[p] & 0xFF;
            if (t == 0x21 && p + 1 < b.length) {
                p += 2;
            } else if (t == 0x2C && p + 9 < b.length) {
                frames++;
                int f = b[p + 9] & 0xFF;
                p += 10;
                if ((f & 0x80) != 0) p += 3 << ((f & 7) + 1);
                p++;
            } else break;
            while (p < b.length && b[p] != 0) p += (b[p] & 0xFF) + 1;
            p++;
        }
        return 4L * w * h * Math.max(1, frames);
    }

    private static Frames stb(byte[] in, long budget) throws IOException {
        boolean gif = in.length > 3 && in[0] == 'G' && in[1] == 'I' && in[2] == 'F';
        long cap = Math.min(DECODE_CAP, budget * 8);
        long need = gif ? gifDecodeBytes(in) : 0;
        if (need > cap) throw new IOException("GIF too big to decode: " + (need >> 20) + " MB");
        byte[] b = gif ? gifWithoutRestore(in) : in;
        ByteBuffer buf = MemoryUtil.memAlloc(b.length).put(b).flip();
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer w = st.mallocInt(1), h = st.mallocInt(1), n = st.ints(1), c = st.mallocInt(1);
            if (!gif && STBImage.stbi_info_from_memory(buf, w, h, c) && 4L * w.get(0) * h.get(0) > cap) {
                throw new IOException("image too big to decode: " + w.get(0) + "x" + h.get(0));
            }
            PointerBuffer delays = st.callocPointer(1);
            ByteBuffer px = gif ? STBImage.stbi_load_gif_from_memory(buf, delays, w, h, n, c, 4)
                    : STBImage.stbi_load_from_memory(buf, w, h, c, 4);
            if (px == null) return null;
            try {
                int fw = w.get(0), fh = h.get(0), count = n.get(0), k = step(fw, fh, count, budget);
                long size = 4L * fw * fh;
                List<NativeImage> images = new ArrayList<>();
                int[] ms = new int[(count + k - 1) / k];
                for (int i = 0; i < count; i++) {
                    if (gif) ms[i / k] += delay(MemoryUtil.memGetInt(delays.get(0) + 4L * i));
                    if (i % k != 0) continue;
                    NativeImage img = new NativeImage(fw, fh, false);
                    MemoryUtil.memCopy(MemoryUtil.memAddress(px) + i * size, img.getPointer(), size);
                    images.add(img);
                }
                return new Frames(fw, fh, images, ms);
            } finally {
                STBImage.stbi_image_free(px);
                STBImage.nstbi_image_free(delays.get(0));
            }
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    private static Frames webp(byte[] b, long budget) throws IOException {
        ImageReader r = new WebPImageReaderSpi().createReaderInstance(null);
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(b))) {
            r.setInput(in);
            List<int[]> anmf = new ArrayList<>();
            int cw = 0, ch = 0;
            for (int p = 12, size; p + 8 <= b.length; p += 8 + size + (size & 1)) {
                size = le(b, p + 4, 4);
                if (size < 0 || size > b.length) break;
                String tag = new String(b, p, 4, StandardCharsets.ISO_8859_1);
                if (tag.equals("VP8X") && p + 18 <= b.length) {
                    cw = le(b, p + 12, 3) + 1;
                    ch = le(b, p + 15, 3) + 1;
                } else if (tag.equals("ANMF") && p + 24 <= b.length) {
                    anmf.add(new int[] { le(b, p + 8, 3) * 2, le(b, p + 11, 3) * 2, le(b, p + 20, 3), b[p + 23] });
                }
            }
            if (anmf.isEmpty() || cw == 0) return still(r.read(0));
            int n = r.getNumImages(true);
            if (n != anmf.size()) {
                ErrorReport.alert("E1607", "Animated WebP", n + " frames read but " + anmf.size() + " frame headers, showing the first frame");
                return still(r.read(0));
            }
            int k = step(cw, ch, n, budget);
            int[] canvas = new int[cw * ch], ms = new int[(n + k - 1) / k];
            List<NativeImage> images = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int[] a = anmf.get(i);
                BufferedImage frame = r.read(i);
                int fw = frame.getWidth(), fh = frame.getHeight(), x0 = a[0], y0 = a[1];
                int[] src = frame.getRGB(0, 0, fw, fh, null, 0, fw);
                boolean blend = (a[3] & 2) == 0;
                for (int y = 0; y < fh && y0 + y < ch; y++) {
                    for (int x = 0; x < fw && x0 + x < cw; x++) {
                        int at = (y0 + y) * cw + x0 + x;
                        canvas[at] = blend ? over(src[y * fw + x], canvas[at]) : src[y * fw + x];
                    }
                }
                ms[i / k] += delay(a[2]);
                if (i % k == 0) images.add(toNative(canvas, cw, ch));
                if ((a[3] & 1) != 0) {
                    for (int y = y0; y < y0 + fh && y < ch; y++) Arrays.fill(canvas, y * cw + Math.min(x0, cw), y * cw + Math.min(x0 + fw, cw), 0);
                }
            }
            return new Frames(cw, ch, images, ms);
        } finally {
            r.dispose();
        }
    }

    private static Frames still(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        return new Frames(w, h, List.of(toNative(img.getRGB(0, 0, w, h, null, 0, w), w, h)), new int[1]);
    }

    private static NativeImage toNative(int[] argb, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) img.setPixel(x, y, argb[y * w + x]);
        }
        return img;
    }

    private static int step(int w, int h, int frames, long budget) {
        return (int) Math.max(1, Math.ceil(4.0 * w * h * frames / budget));
    }

    private static int delay(int ms) {
        return ms <= 10 ? 100 : ms;
    }

    private static int over(int s, int d) {
        int sa = s >>> 24;
        if (sa == 255) return s;
        if (sa == 0) return d;
        int da = (d >>> 24) * (255 - sa) / 255, a = sa + da, out = a << 24;
        for (int sh = 0; sh < 24; sh += 8) out |= ((s >> sh & 255) * sa + (d >> sh & 255) * da) / a << sh;
        return out;
    }

    private static int le(byte[] b, int at, int len) {
        int v = 0;
        for (int i = len - 1; i >= 0; i--) v = v << 8 | (b[at + i] & 255);
        return v;
    }

    private static void unloadImage(String fileName) {
        ImageData data = LOADED.remove(fileName);
        if (data == null) return;
        Minecraft.getInstance().execute(() -> {
            try {
                for (Identifier id : data.ids()) Minecraft.getInstance().getTextureManager().release(id);
            } catch (Exception t) {
                Warn.once("MapImageLoader", t);
            }
        });
    }

    public static Identifier getImageId(String name) {
        ImageData d = getImage(name);
        return d == null ? null : d.id();
    }

    public static ImageData getImage(String name) {
        ImageData d = LOADED.get(name);
        if (d == null) requestLoad(name);
        return d;
    }

    public static boolean failed(String name) {
        Long stamp = FAILED.get(name);
        return stamp != null && stamp.equals(STAMPS.get(name));
    }

    private static long namesScannedAt;

    public static List<String> getImageNames() {
        long now = System.currentTimeMillis();
        if (now - namesScannedAt > 1000) {
            namesScannedAt = now;
            rescan();
        }
        List<String> names = new ArrayList<>();
        names.add(NO_IMAGE);
        var sorted = new ArrayList<>(AVAILABLE.keySet());
        sorted.sort(String::compareToIgnoreCase);
        names.addAll(sorted);
        return names;
    }

    private static String ext(Path p) {
        String s = p.getFileName().toString();
        return s.substring(s.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private static String nameWithoutExt(String s) {
        int dot = s.lastIndexOf('.');
        return dot < 0 ? s : s.substring(0, dot);
    }
}
