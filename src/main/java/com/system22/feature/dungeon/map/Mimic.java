package com.system22.feature.dungeon.map;

import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;

import java.util.List;
import java.util.Map;

public final class Mimic {

    private Mimic() {}

    private static final int SCAN_INTERVAL_TICKS = 20;
    private static int tickCounter = 0;

    public static void register() {
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            if (Scan.mimicChest != null || DungeonScore.mimicKilled) return;
            if (!DungeonMap.anyFeatureEnabled()) return;
            if (++tickCounter < SCAN_INTERVAL_TICKS) return;
            tickCounter = 0;
            try {
                detect();
            } catch (Throwable t) {
                ErrorReport.send("E205", "Mimic Detection", t);
            }
        });
    }

    private static void detect() {
        if (!DungeonState.isInDungeon()) return;
        int floor = DungeonState.floorNumber();
        if (floor != 6 && floor != 7) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Room room : Scan.rooms) {
            RoomData data = room.getData();
            if (data == null || room.getRotation() == Room.Rotation.NONE) continue;
            Map<String, List<BlockPos>> details = data.getSecretDetails();
            List<BlockPos> chests = details == null ? null : details.get("chest");
            if (chests == null) continue;

            for (BlockPos local : chests) {
                if (room.offset(local, cursor) == null) continue;
                if (mc.level.getBlockEntity(cursor) instanceof TrappedChestBlockEntity) {
                    room.setMimic(true);
                    Scan.mimicChest = cursor.immutable();
                    return;
                }
            }
        }
    }
}
