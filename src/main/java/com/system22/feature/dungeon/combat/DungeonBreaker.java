package com.system22.feature.dungeon.combat;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.SecretAttribution;
import com.system22.util.ErrorReport;
import com.system22.util.DevMode;
import com.system22.util.ItemUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.util.Set;

public class DungeonBreaker {

    private static final Set<Block> BLACKLIST = Set.of(
        Blocks.CHEST, Blocks.TRAPPED_CHEST,
        Blocks.OAK_BUTTON, Blocks.SPRUCE_BUTTON, Blocks.BIRCH_BUTTON,
        Blocks.JUNGLE_BUTTON, Blocks.ACACIA_BUTTON, Blocks.DARK_OAK_BUTTON,
        Blocks.CHERRY_BUTTON, Blocks.MANGROVE_BUTTON, Blocks.BAMBOO_BUTTON,
        Blocks.PALE_OAK_BUTTON, Blocks.CRIMSON_BUTTON, Blocks.WARPED_BUTTON,
        Blocks.STONE_BUTTON, Blocks.POLISHED_BLACKSTONE_BUTTON,
        Blocks.OAK_TRAPDOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.BIRCH_TRAPDOOR,
        Blocks.JUNGLE_TRAPDOOR, Blocks.ACACIA_TRAPDOOR, Blocks.DARK_OAK_TRAPDOOR,
        Blocks.CHERRY_TRAPDOOR, Blocks.MANGROVE_TRAPDOOR, Blocks.BAMBOO_TRAPDOOR,
        Blocks.PALE_OAK_TRAPDOOR, Blocks.IRON_TRAPDOOR,
        Blocks.FERN, Blocks.CARROTS, Blocks.WHEAT, Blocks.POTATOES,
        Blocks.NETHER_WART, Blocks.PUMPKIN_STEM, Blocks.MELON_STEM,
        Blocks.POPPY, Blocks.DANDELION, Blocks.OAK_SAPLING,
        Blocks.DEAD_BUSH, Blocks.SUNFLOWER,
        Blocks.PLAYER_HEAD, Blocks.REDSTONE_TORCH, Blocks.ANVIL,
        Blocks.FLOWER_POT, Blocks.LADDER, Blocks.CAULDRON, Blocks.IRON_BLOCK,
        Blocks.LEVER
    );

    private static final Set<String> KEY_HEAD_ROOMS = Set.of("Redstone Crypt", "Redstone Key", "Golden Oasis");

    private static boolean holdsDungeonBreaker = false;
    private static ItemStack cachedStack = null;

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ErrorReport.startTick("E710", "Dungeon Breaker", DungeonBreaker::tick));
    }

    private static void tick(Minecraft mc) {
        if (!DevMode.isActive() || !DataStore.settings.dungeonBreakerBlacklist || mc.player == null) {
            holdsDungeonBreaker = false;
            cachedStack = null;
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (stack == cachedStack) return;
        cachedStack = stack;
        holdsDungeonBreaker = "DUNGEONBREAKER".equals(ItemUtil.skyblockId(stack));
    }

    public static boolean isBlacklistActive() {
        return DevMode.isActive() && DataStore.settings.dungeonBreakerBlacklist && holdsDungeonBreaker && DungeonState.isInDungeon();
    }

    public static boolean shouldSkip(BlockPos pos) {
        if (!isBlacklistActive()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        Block block = mc.level.getBlockState(pos).getBlock();
        if (!BLACKLIST.contains(block)) return false;
        if (block == Blocks.PLAYER_HEAD && mc.level.getBlockEntity(pos) instanceof SkullBlockEntity skull) return SecretAttribution.isSecretHead(skull) && !(SecretAttribution.isKeyHead(skull) && inKeyHeadRooms(pos));
        return true;
    }

    private static boolean inKeyHeadRooms(BlockPos pos) {
        Room.Tile tile = DungeonMap.roomIn(pos.getX(), pos.getZ());
        Room room = tile == null ? null : tile.getOwner();
        return room != null && room.getData() != null && KEY_HEAD_ROOMS.contains(room.getData().getName());
    }
}
