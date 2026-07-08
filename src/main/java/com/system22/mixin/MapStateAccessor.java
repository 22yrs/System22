package com.system22.mixin;

import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Exposes {@link MapItemSavedData}'s private {@code decorations} field.
 *
 * Vanilla stores map markers in a {@code LinkedHashMap<String, MapDecoration>} keyed by
 * insertion order ({@code "icon-0"}, {@code "icon-1"}, …) — the same order Hypixel sends them.
 * {@code ClientboundMapItemDataPacket.decorations()} only exposes the values as a list and is
 * absent on color-only packets, so reading the saved-data map directly gives us the authoritative,
 * always-present, ordered marker set used to position off-render teammate heads.
 *
 * Mirrors NoammAddons's {@code IMapState} accessor.
 */
@Mixin(MapItemSavedData.class)
public interface MapStateAccessor {
    @Accessor("decorations")
    Map<String, MapDecoration> getDecorations();
}
