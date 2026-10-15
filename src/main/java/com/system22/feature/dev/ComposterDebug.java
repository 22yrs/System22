package com.system22.feature.dev;

import com.system22.feature.general.tablist.TabListParser;
import com.system22.util.ColorUtil;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import com.system22.util.Garden;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class ComposterDebug {

    private static final Logger LOG = LoggerFactory.getLogger("System22/ComposterDebug");

    private static final double ENTITY_RADIUS    = 20.0;
    private static final int    BLOCK_RADIUS     = 12;
    private static final int    DUMP_DELAY_TICKS = 10;

    private static final Map<Integer, String> nearEntities    = new HashMap<>();
    private static final Set<BlockPos>        composterBlocks = new HashSet<>();

    private static ClientLevel  level;
    private static boolean      onGarden;
    private static String       screenTitle;
    private static int          screenTicks;
    private static BlockPos     lastPos;
    private static List<String> lastWidget = List.of();
    private static Vec3         composterAt;
    private static int          tick;

    private ComposterDebug() {}

    public static void log(String msg) {
        if (DevMode.isActive()) LOG.info(msg);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E748", "Composter Debug", client -> {
            if (!DevMode.isActive()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.getConnection() == null) return;
            if (mc.level != level) {
                level = mc.level;
                nearEntities.clear();
                composterBlocks.clear();
                lastPos = null;
                log("world changed");
            }
            ++tick;

            boolean nowOnGarden = Garden.isOn();
            if (nowOnGarden != onGarden) {
                onGarden = nowOnGarden;
                log(onGarden ? "entered Garden at " + fmt(mc.player.position()) : "left Garden");
                if (onGarden) dumpTab(mc);
            }
            if (!onGarden) return;

            screen(mc);
            if (tick % 20 != 0) return;
            position(mc);
            entities(mc);
            widget(mc);
        }));
    }

    private static void screen(Minecraft mc) {
        String title = mc.screen == null ? null : ColorUtil.stripColors(mc.screen.getTitle().getString());
        if (!Objects.equals(title, screenTitle)) {
            if (screenTitle != null) log("screen closed: '" + screenTitle + "' at " + fmt(mc.player.position()) + near(mc.player.position()));
            screenTitle = title;
            screenTicks = 0;
            if (title == null) return;
            log("screen opened: '" + title + "' (" + mc.screen.getClass().getSimpleName() + ") at "
                    + fmt(mc.player.position()) + near(mc.player.position()) + " | crosshair " + target(mc));
            if (title.contains("Composter") && !title.equals("Composter Upgrades")) {
                Vec3 at = targetPos(mc);
                composterAt = at != null ? at : mc.player.position();
                log("composter anchor set to " + fmt(composterAt) + (at != null ? " (crosshair)" : " (player, crosshair hit nothing)"));
            }
        }
        if (title != null && ++screenTicks == DUMP_DELAY_TICKS && title.contains("Compost")) dumpSlots(mc, title);
    }

    private static void position(Minecraft mc) {
        BlockPos p = mc.player.blockPosition();
        if (p.equals(lastPos)) return;
        lastPos = p;
        log("pos " + fmt(mc.player.position()) + near(mc.player.position()) + (mc.screen != null ? " | screen open" : ""));
        for (BlockPos b : BlockPos.betweenClosed(p.offset(-BLOCK_RADIUS, -BLOCK_RADIUS, -BLOCK_RADIUS), p.offset(BLOCK_RADIUS, BLOCK_RADIUS, BLOCK_RADIUS))) {
            if (mc.level.getBlockState(b).is(Blocks.COMPOSTER) && composterBlocks.add(b.immutable()))
                log("composter block at " + b.toShortString() + near(Vec3.atCenterOf(b)));
        }
    }

    private static void entities(Minecraft mc) {
        Set<Integer> seen = new HashSet<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || e.distanceTo(mc.player) > ENTITY_RADIUS) continue;
            int id = e.getId();
            seen.add(id);
            String d = describe(e);
            String old = nearEntities.put(id, d);
            if (old == null) log("entity + #" + id + " " + d + " at " + fmt(e.position()) + near(e.position()));
            else if (!old.equals(d)) log("entity ~ #" + id + " " + old + " -> " + d + " at " + fmt(e.position()));
        }
        nearEntities.entrySet().removeIf(en -> {
            if (seen.contains(en.getKey())) return false;
            log("entity - #" + en.getKey() + " " + en.getValue());
            return true;
        });
    }

    private static void widget(Minecraft mc) {
        List<String> all = tabLines(mc);
        List<String> widget = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            if (!all.get(i).trim().startsWith("Composter")) continue;
            for (int j = i; j < all.size() && !all.get(j).isBlank(); j++) widget.add(all.get(j).trim());
            break;
        }
        if (widget.equals(lastWidget)) return;
        lastWidget = widget;
        log("tab widget: " + (widget.isEmpty() ? "none" : String.join(" | ", widget)));
    }

    private static void dumpTab(Minecraft mc) {
        List<String> all = tabLines(mc);
        log("tab dump, " + all.size() + " entries");
        for (int i = 0; i < all.size(); i++) if (!all.get(i).isBlank()) log("  tab " + i + ": " + all.get(i));
    }

    private static void dumpSlots(Minecraft mc, String title) {
        AbstractContainerMenu menu = mc.player.containerMenu;
        int limit = Math.min(menu.slots.size(), 54);
        log("slots of '" + title + "', " + menu.slots.size() + " total");
        for (int i = 0; i < limit; i++) {
            ItemStack s = menu.slots.get(i).getItem();
            if (s.isEmpty()) continue;
            String name = ColorUtil.stripColors(s.getHoverName().getString());
            if (name.isBlank()) continue;
            StringBuilder sb = new StringBuilder();
            var lore = s.get(DataComponents.LORE);
            if (lore != null) for (Component line : lore.lines()) sb.append(" / ").append(ColorUtil.stripColors(line.getString()));
            log("  slot " + i + ": " + s.getCount() + "x '" + name + "'" + sb);
        }
    }

    private static List<String> tabLines(Minecraft mc) {
        List<PlayerInfo> entries = new ArrayList<>(mc.getConnection().getListedOnlinePlayers());
        entries.sort(TabListParser.PLAYER_ORDER);
        List<String> out = new ArrayList<>(entries.size());
        for (PlayerInfo info : entries) {
            Component c = info.getTabListDisplayName();
            out.add(c == null ? "" : ColorUtil.stripColors(c.getString()));
        }
        return out;
    }

    private static String target(Minecraft mc) {
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK)
            return "block " + BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(b.getBlockPos()).getBlock())
                    + " at " + b.getBlockPos().toShortString() + " face " + b.getDirection();
        if (hit instanceof EntityHitResult e)
            return "entity #" + e.getEntity().getId() + " " + describe(e.getEntity()) + " at " + fmt(e.getEntity().position());
        return "nothing";
    }

    private static Vec3 targetPos(Minecraft mc) {
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) return Vec3.atCenterOf(b.getBlockPos());
        if (hit instanceof EntityHitResult e) return e.getEntity().position();
        return null;
    }

    private static String describe(Entity e) {
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        Component custom = e.getCustomName();
        String name = ColorUtil.stripColors((custom != null ? custom : e.getName()).getString());
        return type + " '" + name + "'" + (custom != null && e.isCustomNameVisible() ? " shown" : "");
    }

    private static String near(Vec3 v) {
        return composterAt == null ? "" : String.format(Locale.ROOT, " | %.1f from composter", v.distanceTo(composterAt));
    }

    private static String fmt(Vec3 v) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", v.x, v.y, v.z);
    }
}
