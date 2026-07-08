package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.system22.util.ChatUtil;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Loads custom map background images (PNG) from {@code config/System22/map_images/} and registers
 * them as runtime textures so the map can draw one behind the rooms. A background thread watches the
 * folder for create/delete so users can drop images in while the game runs.
 *
 * Ported from Legitcat's {@code MapImageLoader}. Uses {@link NativeImage}/{@link DynamicTexture}
 * with verified 1.21.11 names.
 */
public final class MapImageLoader {

    private MapImageLoader() {}

    public static final String NO_IMAGE = "No image";

    private static final Path IMAGES_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("map_images");

    private record ImageData(Identifier id, DynamicTexture texture) {}

    private static final Map<String, ImageData> LOADED = new ConcurrentHashMap<>();
    private static WatchService watchService;
    private static boolean started = false;

    public static Path getImagesPath() { return IMAGES_PATH; }

    /** Initialize: ensure folder exists, load existing PNGs, start the watcher thread. */
    public static void init() {
        if (started) return;
        started = true;
        try {
            Files.createDirectories(IMAGES_PATH);
            try (var stream = Files.list(IMAGES_PATH)) {
                stream.filter(p -> p.toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                      .forEach(MapImageLoader::loadImage);
            }
            watchService = IMAGES_PATH.getFileSystem().newWatchService();
            IMAGES_PATH.register(watchService,
                    StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE);
            Thread t = new Thread(MapImageLoader::watchLoop, "System22-MapImageLoader");
            t.setDaemon(true);
            t.start();
        } catch (Exception e) {
        }
    }

    private static void watchLoop() {
        while (true) {
            WatchKey key;
            try {
                key = watchService.poll(1, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                break;
            }
            if (key == null) continue;
            for (var event : key.pollEvents()) {
                if (event.kind() == StandardWatchEventKinds.OVERFLOW) continue;
                Path name = (Path) event.context();
                Path file = IMAGES_PATH.resolve(name);
                String base = nameWithoutExt(name.getFileName().toString());
                try {
                    if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE) {
                        Thread.sleep(200);
                        if (Files.exists(file) && file.toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
                            loadImage(file);
                        }
                    } else if (event.kind() == StandardWatchEventKinds.ENTRY_DELETE) {
                        if (LOADED.containsKey(base)) unloadImage(base);
                    }
                } catch (Exception ignored) {}
            }
            key.reset();
        }
    }

    private static void loadImage(Path path) {
        String fileName = nameWithoutExt(path.getFileName().toString());
        if (!path.toString().toLowerCase(Locale.ROOT).endsWith(".png")) return;
        try (InputStream in = Files.newInputStream(path)) {
            NativeImage img = NativeImage.read(in);
            int w = img.getWidth(), h = img.getHeight();
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 5);
            String safe = fileName.toLowerCase(Locale.ROOT).replace(" ", "_");
            Identifier id = Identifier.fromNamespaceAndPath("system22", "map_bg_" + safe + suffix + "f");
            Minecraft.getInstance().execute(() -> {
                DynamicTexture tex = new DynamicTexture(id::toString, img);
                Minecraft.getInstance().getTextureManager().register(id, tex);
                LOADED.put(fileName, new ImageData(id, tex));
                ChatUtil.msg("§a[Map] Loaded image: §f" + fileName + " §7(" + w + "x" + h + ")");
            });
        } catch (Exception e) {
            ChatUtil.msg("§c[Map] Failed to load image '" + fileName + "': " + e.getMessage());
        }
    }

    private static void unloadImage(String fileName) {
        ImageData data = LOADED.remove(fileName);
        if (data == null) return;
        Minecraft.getInstance().execute(() -> {
            try { Minecraft.getInstance().getTextureManager().release(data.id()); } catch (Exception ignored) {}
        });
    }

    /** Texture id for the selected image name, or null (use background color instead). */
    public static Identifier getImageId(String name) {
        ImageData d = LOADED.get(name);
        return d != null ? d.id() : null;
    }

    /** All available image names, with {@link #NO_IMAGE} first (for the config combo). */
    public static List<String> getImageNames() {
        List<String> names = new ArrayList<>();
        names.add(NO_IMAGE);
        var sorted = new ArrayList<>(LOADED.keySet());
        sorted.sort(String::compareToIgnoreCase);
        names.addAll(sorted);
        return names;
    }

    private static String nameWithoutExt(String s) {
        int dot = s.lastIndexOf('.');
        return dot < 0 ? s : s.substring(0, dot);
    }
}
