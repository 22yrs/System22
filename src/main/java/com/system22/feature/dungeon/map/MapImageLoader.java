package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.Warn;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MapImageLoader {

    private MapImageLoader() {}

    public static final String NO_IMAGE = "No image";

    private static final Path IMAGES_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("images");
    private static final Path OLD_IMAGES_PATH = IMAGES_PATH.resolveSibling("map_images");

    public record ImageData(Identifier id, DynamicTexture texture, long stamp, int w, int h) {}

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
                for (Path p : stream.toList()) {
                    if (!p.toString().toLowerCase(Locale.ROOT).endsWith(".png")) continue;
                    String base = nameWithoutExt(p.getFileName().toString());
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
        Background.IO.execute(() -> loadImage(name, file));
    }

    private static void loadImage(String fileName, Path path) {
        long stamp;
        try {
            stamp = Files.getLastModifiedTime(path).toMillis();
        } catch (Exception e) {
            stamp = 0L;
        }
        final long fileStamp = stamp;
        try (InputStream in = Files.newInputStream(path)) {
            NativeImage img = NativeImage.read(in);
            int w = img.getWidth(), h = img.getHeight();
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 5);
            String safe = fileName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
            Identifier id = Identifier.fromNamespaceAndPath("system22", "map_bg_" + safe + suffix + "f");
            Minecraft.getInstance().execute(() -> {
                var textures = Minecraft.getInstance().getTextureManager();
                DynamicTexture tex = new DynamicTexture(id::toString, img);
                textures.register(id, tex);
                ImageData old = LOADED.put(fileName, new ImageData(id, tex, fileStamp, w, h));
                if (old != null) textures.release(old.id());
                LOADING.remove(fileName);
            });
        } catch (Exception e) {
            FAILED.put(fileName, fileStamp);
            Minecraft.getInstance().execute(() -> {
                LOADING.remove(fileName);
                ChatUtil.send(Component.literal(ChatUtil.prefix() + "§cCouldn't load image §f" + fileName + " §8| §7Not a valid PNG")
                        .withStyle(st -> st.withClickEvent(new ClickEvent.OpenFile(IMAGES_PATH.toFile()))
                                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to open the images folder")))));
            });
        }
    }

    private static void unloadImage(String fileName) {
        ImageData data = LOADED.remove(fileName);
        if (data == null) return;
        Minecraft.getInstance().execute(() -> {
            try { Minecraft.getInstance().getTextureManager().release(data.id()); } catch (Exception t) {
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

    public static List<String> getImageNames() {
        rescan();
        List<String> names = new ArrayList<>();
        names.add(NO_IMAGE);
        var sorted = new ArrayList<>(AVAILABLE.keySet());
        sorted.sort(String::compareToIgnoreCase);
        names.addAll(sorted);
        return names;
    }

    private static String nameWithoutExt(String s) {
        int dot = s.lastIndexOf('.');
        return dot < 0 ? s : s.substring(0, dot);
    }
}
