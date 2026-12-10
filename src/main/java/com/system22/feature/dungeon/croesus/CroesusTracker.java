package com.system22.feature.dungeon.croesus;

import com.system22.feature.dungeon.map.DungeonState;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CroesusTracker {

    private CroesusTracker() {}

    private static final Pattern RUN_TITLE = Pattern.compile("(?:Master )?Catacombs - Flo.*");
    private static final Pattern REWARDS   = Pattern.compile("(?:WOOD|IRON|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK) CHEST REWARDS");
    private static final Pattern AMOUNT    = Pattern.compile("(.+) x(\\d{1,9})");

    private static AbstractContainerMenu runMenu;
    private static boolean runClaimed;
    private static boolean firstChest = true;
    private static long    rewardsUntil;
    private static int     pendingKismets;

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ErrorReport.run("E914", "Croesus Loot Tracker Screen", () -> onInit(screen)));
    }

    public static void onWorldLoad() {
        runMenu = null;
        runClaimed = false;
        firstChest = true;
        rewardsUntil = 0;
    }

    private static void onInit(Screen screen) {
        if (!DataStore.settings.croesusTracker || !(screen instanceof AbstractContainerScreen<?> cs)) return;
        if (!RUN_TITLE.matcher(ChatUtil.stripColor(screen.getTitle().getString())).matches()) return;
        runMenu = cs.getMenu();
        runClaimed = false;
        onSlots(runMenu.containerId, -1);
        ScreenEvents.remove(screen).register(s -> {
            runMenu = null;
            firstChest = !runClaimed;
        });
    }

    public static void onSlots(int containerId, int slot) {
        AbstractContainerMenu menu = runMenu;
        if (menu == null || runClaimed || menu.containerId != containerId) return;
        int end = menu.slots.size() - 36;
        if (slot >= end) return;
        if (slot >= 0) {
            runClaimed = opened(menu.getSlot(slot).getItem());
            return;
        }
        for (int i = 0; i < end && !runClaimed; i++) runClaimed = opened(menu.getSlot(i).getItem());
    }

    private static boolean opened(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) return false;
        for (Component line : lore.lines()) {
            if (line.getString().contains("Already opened!")) return true;
        }
        return false;
    }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.croesusTracker) return;
        if (msg.contains("Kismet Feather!") && ChatUtil.stripColor(msg).trim().equals("You used a Kismet Feather!")) {
            pendingKismets++;
            return;
        }
        if (rewardsUntil == 0 && !msg.contains("CHEST REWARDS")) return;
        if (DungeonState.noSave()) {
            if (msg.contains("CHEST REWARDS")) ErrorReport.alpha("E1017", "Croesus Loot", "chest rewards not counted: " + ChatUtil.stripColor(msg).trim());
            return;
        }
        if (rewardsUntil != 0) {
            String line = ChatUtil.stripColor(msg);
            if (System.currentTimeMillis() < rewardsUntil && line.length() > 4 && line.startsWith("    ") && line.charAt(4) != ' ') {
                add(line.substring(4).replace("✪", "").trim());
                return;
            }
            rewardsUntil = 0;
        }
        if (!msg.contains("CHEST REWARDS")) return;
        int kismets = pendingKismets;
        pendingKismets = 0;
        if (!REWARDS.matcher(ChatUtil.stripColor(msg).trim()).matches()) return;
        DataStore.croesusKismets += kismets;
        if (firstChest) DataStore.croesusRuns++;
        firstChest = false;
        runClaimed = true;
        rewardsUntil = System.currentTimeMillis() + 1000;
        Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(DataStore::saveCroesus), 1, TimeUnit.SECONDS);
    }

    public static String clean(String name) {
        return name.startsWith("RARE REWARD! ") ? name.substring(13) : name;
    }

    private static void add(String name) {
        name = clean(name);
        Matcher m = AMOUNT.matcher(name);
        if (m.matches()) DataStore.croesusLoot.merge(m.group(1), Integer.parseInt(m.group(2)), Integer::sum);
        else if (!name.isEmpty()) DataStore.croesusLoot.merge(name, 1, Integer::sum);
    }
}
