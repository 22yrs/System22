package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Mimic detection on F6/F7: a room that should have a normal chest but instead has a
 * <b>trapped</b> chest contains the mimic. Each tick we resolve every room's expected chest
 * positions ({@code RoomData.secretDetails["chest"]} mapped to world coords via {@link Room#offset})
 * and check the block entity there; a trapped chest marks the room as the mimic room.
 *
 * Ported from Legitcat's {@code Mimic} (the 3D chest ESP render is part of M6, not this).
 */
public final class Mimic {

    private Mimic() {}

    public static void register() {
        ClientTickEvents.END_WORLD_TICK.register(level -> {
            try {
                if (!DataStore.settings.mapEnabled) return;
                if (!DungeonState.isInDungeon()) return;
                int floor = DungeonState.floorNumber();
                if (floor != 6 && floor != 7) return;
                if (DungeonScore.mimicKilled) return;
                if (Scan.chest != null) return;

                Minecraft mc = Minecraft.getInstance();
                if (mc.level == null) return;

                for (Room room : new ArrayList<>(Scan.rooms)) {
                    RoomData data = room.getData();
                    boolean rot = room.getRotation() != Room.Rotation.NONE;
                    List<BlockPos> chestPositions =
                            (data != null && data.getSecretDetails() != null) ? data.getSecretDetails().get("chest") : null;
                    if (!rot || chestPositions == null) continue;

                    for (BlockPos local : chestPositions) {
                        BlockPos world = room.offset(local);
                        if (world == null) continue;
                        BlockEntity be = mc.level.getBlockEntity(world);
                        if (be instanceof TrappedChestBlockEntity) {
                            room.setMimic(true);
                            Scan.chest = world;
                            return;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        });
    }
}
