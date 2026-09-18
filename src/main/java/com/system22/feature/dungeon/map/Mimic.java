package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;

import java.util.List;

public final class Mimic {

    private Mimic() {}

    private static final int SCAN_INTERVAL_TICKS = 20;
    private static int tickCounter = 0;

    public static void register() {
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            try {
                if (!DataStore.settings.mapEnabled) return;
                if (!DungeonState.isInDungeon()) return;
                int floor = DungeonState.floorNumber();
                if (floor != 6 && floor != 7) return;
                if (DungeonScore.mimicKilled) return;
                if (Scan.chest != null) return;
                if (++tickCounter < SCAN_INTERVAL_TICKS) return;
                tickCounter = 0;

                Minecraft mc = Minecraft.getInstance();
                if (mc.level == null) return;

                BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
                for (Room room : Scan.rooms) {
                    RoomData data = room.getData();
                    boolean rot = room.getRotation() != Room.Rotation.NONE;
                    List<BlockPos> chestPositions =
                            (data != null && data.getSecretDetails() != null) ? data.getSecretDetails().get("chest") : null;
                    if (!rot || chestPositions == null) continue;

                    for (BlockPos local : chestPositions) {
                        if (room.offset(local, cursor) == null) continue;
                        BlockEntity be = mc.level.getBlockEntity(cursor);
                        if (be instanceof TrappedChestBlockEntity) {
                            room.setMimic(true);
                            Scan.chest = cursor.immutable();
                            return;
                        }
                    }
                }
            } catch (Throwable t) {
                Warn.once("Mimic.tick", t);
            }
        });
    }
}
