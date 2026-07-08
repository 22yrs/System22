package com.system22.feature.dungeon.map;

import net.minecraft.resources.Identifier;

/**
 * Texture handles for the dungeon-map icons (copied from Legitcat into
 * {@code assets/system22/map/}). {@code question.png} is optional — the source shipped it
 * only for the "ugly question marks" option (off by default); a missing texture renders as
 * the standard missing-texture placeholder and does not crash.
 *
 * NOTE: this project's mappings name the class {@code Identifier} (not {@code ResourceLocation}).
 */
public final class MapTextures {

    private MapTextures() {}

    public static final Identifier SELF_MARKER  = id("map/self_marker.png");
    public static final Identifier CROSS        = id("map/cross.png");
    public static final Identifier GREEN_CHECK  = id("map/green_check.png");
    public static final Identifier WHITE_CHECK  = id("map/white_check.png");
    public static final Identifier QUESTION     = id("map/question.png");
    public static final Identifier PRINCE_CROWN = id("map/prince_crown_ziyno.png");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("system22", path);
    }
}
