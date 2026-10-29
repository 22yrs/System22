package com.system22.feature.dungeon;

import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class M7BlockOverlay {

    public static final int OVERRIDE_Y = 63;

    public static final List<BlockPos> POSITIONS = List.of(
            new BlockPos(53, OVERRIDE_Y, 113), new BlockPos(53, OVERRIDE_Y, 114), new BlockPos(53, OVERRIDE_Y, 115),
            new BlockPos(54, OVERRIDE_Y, 113), new BlockPos(54, OVERRIDE_Y, 114), new BlockPos(54, OVERRIDE_Y, 115),
            new BlockPos(55, OVERRIDE_Y, 113), new BlockPos(55, OVERRIDE_Y, 114), new BlockPos(55, OVERRIDE_Y, 115)
    );

    public static final String[] DEFAULT_BLOCK_IDS = {
            "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks",
            "minecraft:polished_blackstone_bricks", "minecraft:gilded_blackstone",           "minecraft:polished_blackstone_bricks",
            "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks"
    };

    public static volatile Map<BlockPos, BlockState> OVERRIDES = Map.of();

    private static final List<int[]> DIRTY_SECTIONS = new ArrayList<>();

    static {
        Set<Long> seen = new HashSet<>();
        for (BlockPos pos : POSITIONS) {
            int sx = pos.getX() >> 4, sy = pos.getY() >> 4, sz = pos.getZ() >> 4;
            if (seen.add(SectionPos.asLong(sx, sy, sz))) DIRTY_SECTIONS.add(new int[] { sx, sy, sz });
        }
    }

    private M7BlockOverlay() {}

    private static volatile boolean active = false;

    public static void register() {
        rebuildOverrides();
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E712", "M7 Block Overlay", mc -> refresh()));
    }

    public static boolean isActive() {
        return active;
    }

    public static Block resolveBlockId(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            Identifier loc = Identifier.tryParse(id.trim());
            if (loc == null) return null;
            return BuiltInRegistries.BLOCK.getOptional(loc).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    public static void rebuildOverrides() {
        String[] configured = DataStore.settings.m7BlockIds;
        Map<BlockPos, BlockState> next = new HashMap<>();
        for (int i = 0; i < POSITIONS.size(); i++) {
            String id = (configured != null && i < configured.length) ? configured[i] : null;
            Block block = resolveBlockId(id);
            if (block == null) {
                if (id != null && !id.isBlank()) ErrorReport.alert("E1403", "M7 Block Overlay", "block id=" + id + " in slot " + i + " is not a block, default used");
                block = resolveBlockId(DEFAULT_BLOCK_IDS[i]);
                if (block == null) ErrorReport.alert("E1404", "M7 Block Overlay Default", "default block id=" + DEFAULT_BLOCK_IDS[i] + " in slot " + i + " is not a block, air used");
            }
            next.put(POSITIONS.get(i), block != null ? block.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        OVERRIDES = Map.copyOf(next);
    }

    public static void onBlocksChanged() {
        rebuildOverrides();
        if (active) markDirty();
    }

    private static void refresh() {
        boolean now = DataStore.settings.m7BlockOverlay
                   && DungeonState.isInDungeon()
                   && DungeonState.floorNumber() == 7;
        if (now == active) return;
        active = now;
        markDirty();
    }

    private static void markDirty() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.levelRenderer == null) return;
        for (int[] sec : DIRTY_SECTIONS) mc.levelExtractor.setSectionDirty(sec[0], sec[1], sec[2]);
    }

    public static void onToggle() { refresh(); }
}
