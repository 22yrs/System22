package com.system22.feature.dungeon.combat;

import com.system22.util.DevMode;
import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.Optional;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Set;

public class DungeonBreaker {

    // Mirrors LCM's exact blacklist — interactables and decoratives that should never be mined
    private static final Set<Block> BLACKLIST = Set.of(
        // Containers
        Blocks.CHEST, Blocks.TRAPPED_CHEST,
        // All buttons
        Blocks.OAK_BUTTON, Blocks.SPRUCE_BUTTON, Blocks.BIRCH_BUTTON,
        Blocks.JUNGLE_BUTTON, Blocks.ACACIA_BUTTON, Blocks.DARK_OAK_BUTTON,
        Blocks.CHERRY_BUTTON, Blocks.MANGROVE_BUTTON, Blocks.BAMBOO_BUTTON,
        Blocks.PALE_OAK_BUTTON, Blocks.CRIMSON_BUTTON, Blocks.WARPED_BUTTON,
        Blocks.STONE_BUTTON, Blocks.POLISHED_BLACKSTONE_BUTTON,
        // All trapdoors
        Blocks.OAK_TRAPDOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.BIRCH_TRAPDOOR,
        Blocks.JUNGLE_TRAPDOOR, Blocks.ACACIA_TRAPDOOR, Blocks.DARK_OAK_TRAPDOOR,
        Blocks.CHERRY_TRAPDOOR, Blocks.MANGROVE_TRAPDOOR, Blocks.BAMBOO_TRAPDOOR,
        Blocks.PALE_OAK_TRAPDOOR, Blocks.IRON_TRAPDOOR,
        // Plants and decoratives
        Blocks.FERN, Blocks.CARROTS, Blocks.WHEAT, Blocks.POTATOES,
        Blocks.NETHER_WART, Blocks.PUMPKIN_STEM, Blocks.MELON_STEM,
        Blocks.POPPY, Blocks.DANDELION, Blocks.OAK_SAPLING,
        Blocks.DEAD_BUSH, Blocks.SUNFLOWER,
        // Misc
        Blocks.PLAYER_HEAD, Blocks.REDSTONE_TORCH, Blocks.ANVIL,
        Blocks.FLOWER_POT, Blocks.LADDER, Blocks.CAULDRON, Blocks.IRON_BLOCK,
        Blocks.LEVER
    );

    // Tracks whether we were suppressing attacks on a blacklisted block while holding.
    // When true and we move to a valid block, we inject a virtual click to re-trigger the break.
    private static boolean holding = false;

    public static boolean isActive() {
        return DevMode.isActive() && DataStore.settings.dungeonBreaker && isInDungeon() && holdsDungeonBreaker();
    }

    // Mirrors LCM's item check — only activates when holding the Dungeon Breaker item.
    private static boolean holdsDungeonBreaker() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getMainHandItem();
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return false;
        CompoundTag tag = customData.copyTag();
        return tag.getString("id")
            .or(() -> tag.getCompound("ExtraAttributes").flatMap(e -> e.getString("id")))
            .map("DUNGEONBREAKER"::equals)
            .orElse(false);
    }

    public static boolean isBlacklistActive() {
        return DevMode.isActive() && DataStore.settings.dungeonBreakerBlacklist && isInDungeon() && holdsDungeonBreaker();
    }

    private static boolean isInDungeon() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null) return false;
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
            String display = info.getTabListDisplayName() != null
                    ? info.getTabListDisplayName().getString()
                    : info.getProfile().name();
            if (display.replaceAll("§.", "").contains("Dungeon: Catacombs")) return true;
        }
        return false;
    }

    // Returns true if attacks on this block should be suppressed
    public static boolean shouldSkip(BlockPos pos) {
        if (!isBlacklistActive()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        return BLACKLIST.contains(mc.level.getBlockState(pos).getBlock());
    }

    public static boolean isHolding() { return holding; }
    public static void setHolding(boolean v) { holding = v; }
}
