package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ColorUtil;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;

public final class SecretAttribution {

    private SecretAttribution() {}

    enum Kind {
        CHEST("chest", 2.5),
        WITHER("wither", 2.5),
        KEY("redstone_key", 2.5),
        ITEM("item", 5.0),
        BAT("bat", 128.0);

        final String category;
        final double radiusSq;

        Kind(String category, double radius) {
            this.category = category;
            this.radiusSq = radius * radius;
        }
    }

    record Action(BlockPos pos, Kind kind, long at, int tick) {}

    public static final byte DEATH_EVENT = 3;

    private static final int    MAX_ACTIONS = 256;
    private static final long   BAT_KILL_MS = 1000L;
    private static final long   BAT_SAME_MS = 1500L;
    private static final double BAT_SAME_SQ = 36.0;
    private static final double ITEM_VANISH_SQ = 36.0;

    private static final String KEY_HEAD = "fed95410-aba1-39df-9b95-1d4f361eb66e";
    private static final Set<String> WITHER_HEADS = Set.of(
            "2865274b-3097-394e-8149-ec629c72d850", "e0f3e929-869e-3dca-9504-54c666ee6f23");
    private static final Set<String> SECRET_ITEMS = Set.of(
            "Health Potion VIII Splash Potion", "Healing Potion 8 Splash Potion",
            "Healing Potion VIII Splash Potion", "Healing VIII Splash Potion",
            "Healing 8 Splash Potion", "Decoy", "Inflatable Jerry", "Spirit Leap",
            "Trap", "Training Weights", "Defuse Kit", "Dungeon Chest Key",
            "Treasure Talisman", "Revive Stone", "Architect's First Draft",
            "Secret Dye", "Candycomb");

    private static final ArrayDeque<Action> log = new ArrayDeque<>();
    private static final IntOpenHashSet collected = new IntOpenHashSet();
    private static long lastSwingMs = 0L;
    private static boolean holdingKey = false;
    private static long lastBatMs = 0L;
    private static double lastBatX, lastBatY, lastBatZ;

    public static void reset() {
        log.clear();
        collected.clear();
        lastSwingMs = 0L;
        holdingKey = false;
        lastBatMs = 0L;
    }

    private static boolean active() {
        return DataStore.settings.roomSecretsTimer && DungeonState.isInDungeon();
    }

    private static void record(BlockPos pos, Kind kind) {
        log.addLast(new Action(pos, kind, System.currentTimeMillis(), RoomSecretsTracker.ticks()));
        if (log.size() > MAX_ACTIONS) log.removeFirst();
    }

    public static void onBlockUse(BlockPos pos, ItemStack held) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !active()) return;
        BlockState state = level.getBlockState(pos);
        Kind kind = null;
        if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)) {
            kind = Kind.CHEST;
        } else if (level.getBlockEntity(pos) instanceof SkullBlockEntity skull) {
            String owner = ownerOf(skull);
            if (KEY_HEAD.equals(owner)) {
                holdingKey = true;
                kind = Kind.KEY;
            } else if (owner != null && WITHER_HEADS.contains(owner)) {
                kind = Kind.WITHER;
            }
        }
        if (kind == null && holdingKey && held.is(Items.PLAYER_HEAD)) {
            holdingKey = false;
            kind = Kind.KEY;
        }
        if (kind != null) record(pos, kind);
    }

    public static boolean isSecretHead(SkullBlockEntity skull) {
        String owner = ownerOf(skull);
        return owner != null && (KEY_HEAD.equals(owner) || WITHER_HEADS.contains(owner));
    }

    public static boolean isKeyHead(SkullBlockEntity skull) {
        return KEY_HEAD.equals(ownerOf(skull));
    }

    private static String ownerOf(SkullBlockEntity skull) {
        ResolvableProfile owner = skull.getOwnerProfile();
        return owner == null ? null : String.valueOf(owner.partialProfile().id());
    }

    public static void onSwing() {
        lastSwingMs = System.currentTimeMillis();
    }

    public static void onTakeItem(int itemId, int collectorId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !active()) return;
        ItemEntity item = secretItem(mc.level, itemId);
        if (item == null) return;
        collected.add(itemId);
        if (collectorId == mc.player.getId()) record(item.blockPosition(), Kind.ITEM);
    }

    public static void onRemoveEntities(IntList ids) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !active()) return;
        for (int i = 0, n = ids.size(); i < n; i++) {
            int id = ids.getInt(i);
            if (collected.remove(id)) continue;
            ItemEntity item = secretItem(mc.level, id);
            if (item != null && item.distanceToSqr(player) <= ITEM_VANISH_SQ) record(item.blockPosition(), Kind.ITEM);
        }
    }

    private static ItemEntity secretItem(ClientLevel level, int id) {
        if (level == null || !(level.getEntity(id) instanceof ItemEntity item)) return null;
        return SECRET_ITEMS.contains(ColorUtil.stripColors(item.getItem().getHoverName().getString())) ? item : null;
    }

    public static void onDeathEvent(Entity entity) {
        if (entity instanceof Bat && active()) batDied(entity.getX(), entity.getY(), entity.getZ());
    }

    public static void onBatSound(double x, double y, double z) {
        if (active()) batDied(x, y, z);
    }

    private static void batDied(double x, double y, double z) {
        long now = System.currentTimeMillis();
        if (now - lastSwingMs > BAT_KILL_MS) return;
        double dx = x - lastBatX, dy = y - lastBatY, dz = z - lastBatZ;
        if (now - lastBatMs <= BAT_SAME_MS && dx * dx + dy * dy + dz * dz <= BAT_SAME_SQ) return;
        lastBatMs = now;
        lastBatX = x;
        lastBatY = y;
        lastBatZ = z;
        record(BlockPos.containing(x, y, z), Kind.BAT);
    }

    static void collect(Room room, long from, List<Action> out) {
        for (Action a : log) {
            if (a.at() < from) continue;
            if (a.kind() != Kind.BAT) {
                Room.Tile tile = DungeonMap.roomIn(a.pos().getX(), a.pos().getZ());
                if (tile == null || tile.getOwner() != room) continue;
            }
            out.add(a);
        }
    }
}
