package com.system22.feature.dungeon.combat;

import com.system22.mixin.MinecraftAccessor;
import com.system22.util.DevMode;
import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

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

    private static boolean holding = false;
    private static boolean holdsDungeonBreaker = false;
    private static boolean justSwapped = false;
    private static String  cachedItemName = "";

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(DungeonBreaker::tick);
    }

    private static void tick(Minecraft mc) {
        justSwapped = false;
        if (mc.player == null) {
            holdsDungeonBreaker = false;
            cachedItemName = "";
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        String name = stack.getHoverName().getString();
        if (name.equals(cachedItemName)) return;
        cachedItemName = name;

        boolean nowHolds = checkIsDungeonBreaker(stack);
        if (nowHolds && !holdsDungeonBreaker) {
            ((MinecraftAccessor) mc).system22$setMissTime(0);
            justSwapped = true;
        }
        holdsDungeonBreaker = nowHolds;
    }

    private static boolean checkIsDungeonBreaker(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return false;
        CompoundTag tag = customData.copyTag();
        return tag.getString("id")
            .or(() -> tag.getCompound("ExtraAttributes").flatMap(e -> e.getString("id")))
            .map("DUNGEONBREAKER"::equals)
            .orElse(false);
    }

    public static boolean isActive() {
        return DevMode.isActive() && DataStore.settings.dungeonBreaker && holdsDungeonBreaker && isInDungeon();
    }

    public static boolean isBlacklistActive() {
        return DevMode.isActive() && DataStore.settings.dungeonBreakerBlacklist && holdsDungeonBreaker && isInDungeon();
    }

    public static boolean shouldInstamine(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || player != mc.player) return false;
        return DevMode.isActive() && DataStore.settings.dungeonBreaker && holdsDungeonBreaker && isInDungeon();
    }

    public static boolean justSwapped() { return justSwapped; }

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

    public static boolean shouldSkip(BlockPos pos) {
        if (!isBlacklistActive()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        return BLACKLIST.contains(mc.level.getBlockState(pos).getBlock());
    }

    public static boolean isHolding() { return holding; }
    public static void setHolding(boolean v) { holding = v; }
}
