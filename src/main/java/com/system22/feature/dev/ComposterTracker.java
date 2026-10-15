package com.system22.feature.dev;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.Garden;
import com.system22.util.GuiUtil;
import com.system22.util.Roman;
import com.system22.util.TimeParseUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Objects;

public class ComposterTracker {

    private static final float BASE_OM_COST   = 4_000f;
    private static final float BASE_FUEL_COST = 2_000f;
    private static final float BASE_SECONDS   = 600f;
    private static final float BASE_OM_CAP    = 40_000f;
    private static final float BASE_FUEL_CAP  = 100_000f;

    private static final float SEEDS_PER_BOX = 25_600f;
    private static final float FUEL_PER_OIL  = 20_000f;

    private static final long OPENED_COOLDOWN_MS = 10 * 60 * 1_000L;
    private static final long DEFAULT_REMINDER_MS = 5 * 60 * 1_000L;
    private static final long LOGIN_REMINDER_DELAY_MS = 5_000L;
    private static final long TAB_GUI_GRACE_MS        = 10_000L;
    private static final long TAB_RESAVE_DRIFT_MS     = 60_000L;

    private static final String STAND_NAME    = "COMPOSTER";
    private static final double NEAR_RADIUS   = 4.0;
    private static final int    GFS_GAP_TICKS = 40;

    private static boolean onGarden             = false;
    private static boolean wasComposterOpen     = false;
    private static boolean shownThisOpen        = false;
    private static boolean upgradeScreenScanned = false;
    private static float   lastKnownOM          = -1f;
    private static float   lastKnownFuel        = -1f;
    private static long    lastOpenedMsgMs      = 0L;
    private static long    lastReminderMs   = 0L;

    private static boolean near        = false;
    private static int     boxesNeeded = 0;
    private static int     oilsNeeded  = 0;
    private static int     lastGfsTick = -GFS_GAP_TICKS;
    private static String  lastPromptLog;
    private static boolean keyHeld     = false;
    private static final ArrayDeque<String> gfsQueue = new ArrayDeque<>();

    private static String cachedIntervalText;
    private static long   cachedIntervalMs = DEFAULT_REMINDER_MS;

    private static long cachedInterval() {
        String text = DataStore.settings.composterReminderInterval;
        if (!Objects.equals(text, cachedIntervalText)) {
            cachedIntervalText = text;
            long ms = TimeParseUtil.parseToMs(text);
            cachedIntervalMs = ms <= 0 ? DEFAULT_REMINDER_MS : ms;
        }
        return cachedIntervalMs;
    }
    private static long    lastComposterGuiMs   = 0L;
    private static boolean loginReminderPending = true;
    private static int     tick             = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E703", "Composter Tracker", client -> {
            if (!DataStore.settings.composterTracker) return;
            ++tick;
            Minecraft mc = Minecraft.getInstance();

            int key = DataStore.settings.composterRefillKey;
            boolean down = key != GLFW.GLFW_KEY_UNKNOWN && mc.screen == null && InputConstants.isKeyDown(mc.getWindow(), key);
            if (down && !keyHeld) refill();
            keyHeld = down;

            if (tick % 20 == 0) {
                boolean nowOnGarden = Garden.isOn();
                if (!nowOnGarden) {
                    wasComposterOpen = false;
                    near = false;
                    gfsQueue.clear();
                }
                onGarden = nowOnGarden;
                checkReminder();
            }

            if (onGarden && tick % 10 == 0) checkContainer(mc);
            if (onGarden && tick % 10 == 5) updatePrompt(mc);
            if (onGarden && tick % 100 == 0) scanTab(mc);
            if (!gfsQueue.isEmpty()) sendQueued(mc);
        }));

        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "composter_refill"), ErrorReport.hud("E776", "Composter Refill HUD", (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui || mc.screen != null || !promptVisible()) return;
            drawLine(g, mc);
        }));
    }

    private static void refill() {
        ComposterDebug.log("refill key pressed | prompt " + promptVisible() + ", sizes known " + !capsUnknown()
                + ", needs " + boxesNeeded + " box, " + oilsNeeded + " oil, queue " + gfsQueue);
        if (!promptVisible() || capsUnknown()) return;
        if (oilsNeeded  > 0) gfsQueue.add("gfs sunflower_oil " + oilsNeeded);
        if (boxesNeeded > 0) gfsQueue.add("gfs box_of_seeds " + boxesNeeded);
    }

    private static void sendQueued(Minecraft mc) {
        if (mc.screen != null || mc.getConnection() == null || tick - lastGfsTick < GFS_GAP_TICKS) return;
        lastGfsTick = tick;
        String cmd = gfsQueue.poll();
        ComposterDebug.log("sending /" + cmd);
        mc.getConnection().sendCommand(cmd);
    }

    private static void updatePrompt(Minecraft mc) {
        if (mc.player == null || mc.level == null) { near = false; return; }
        near = !mc.level.getEntitiesOfClass(ArmorStand.class, mc.player.getBoundingBox().inflate(NEAR_RADIUS), s -> {
            Component name = s.getCustomName();
            return name != null && STAND_NAME.equals(ColorUtil.stripColors(name.getString())) && s.distanceTo(mc.player) <= NEAR_RADIUS;
        }).isEmpty();
        int boxesHeld = near ? countHeld(mc, "Box of Seeds") : 0;
        int oilsHeld  = near ? countHeld(mc, "Sunflower Oil") : 0;
        boxesNeeded = near ? Math.max(0, needed(lastKnownOM,   DataStore.composterOmMax,   SEEDS_PER_BOX) - boxesHeld) : 0;
        oilsNeeded  = near ? Math.max(0, needed(lastKnownFuel, DataStore.composterFuelMax, FUEL_PER_OIL)  - oilsHeld)  : 0;

        String line = "near " + near + " | organic matter " + lastKnownOM + " of " + DataStore.composterOmMax
                + ", fuel " + lastKnownFuel + " of " + DataStore.composterFuelMax + " | holding " + boxesHeld + " box, " + oilsHeld
                + " oil | needs " + boxesNeeded + " box, " + oilsNeeded + " oil | prompt " + promptVisible();
        if (!line.equals(lastPromptLog)) {
            lastPromptLog = line;
            ComposterDebug.log(line);
        }
    }

    private static int needed(float current, float max, float perItem) {
        return current < 0 || max <= 0 ? 0 : Math.max(0, (int) Math.floor((max - current) / perItem));
    }

    private static int countHeld(Minecraft mc, String itemName) {
        int count = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ColorUtil.stripColors(s.getHoverName().getString()).equals(itemName)) count += s.getCount();
        }
        return count;
    }

    private static boolean capsUnknown() {
        return DataStore.composterOmMax <= 0 || DataStore.composterFuelMax <= 0;
    }

    private static boolean promptVisible() {
        return DataStore.settings.composterTracker && onGarden && near && gfsQueue.isEmpty()
                && (capsUnknown() || boxesNeeded > 0 || oilsNeeded > 0);
    }

    private static final float SCALE       = 2f;
    private static final int   TITLE_COLOR = 0xFF8CCBFF;
    private static final int   COUNT_COLOR = 0xFFFFD45C;
    private static final int   ITEM_COLOR  = 0xFF9BE38A;
    private static final int   ARROW_COLOR = 0xFF55FFFF;
    private static final int   BAR_COLOR   = 0xFF555555;
    private static final int   TEXT_COLOR  = 0xFFFFFFFF;

    private static Component line() {
        MutableComponent out = Component.literal("Composter").withColor(TITLE_COLOR)
                .append(Component.literal(" » ").withColor(ARROW_COLOR));
        if (capsUnknown()) return out.append(Component.literal("Open it once to read its size").withColor(TEXT_COLOR));
        if (boxesNeeded > 0) item(out, boxesNeeded, boxesNeeded == 1 ? "Box of Seeds" : "Boxes of Seeds");
        if (oilsNeeded  > 0) item(boxesNeeded > 0 ? bar(out) : out, oilsNeeded, "Sunflower Oil");
        int key = DataStore.settings.composterRefillKey;
        String tail = key == GLFW.GLFW_KEY_UNKNOWN ? "Set a key in /22"
                : "Press " + InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
        return bar(out).append(Component.literal(tail).withColor(TEXT_COLOR));
    }

    private static MutableComponent bar(MutableComponent out) {
        return out.append(Component.literal(" | ").withColor(BAR_COLOR));
    }

    private static void item(MutableComponent out, int count, String name) {
        out.append(Component.literal(count + " ").withColor(COUNT_COLOR)).append(Component.literal(name).withColor(ITEM_COLOR));
    }

    private static void drawLine(GuiGraphicsExtractor g, Minecraft mc) {
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        GuiUtil.drawScaledComponent(g, mc, line(), w / 2f, h / 2f - h / 6f - mc.font.lineHeight * SCALE, SCALE, true);
    }

    public static void onDisconnect() {
        onWorldLoad();
        loginReminderPending = true;
    }

    public static void onWorldLoad() {
        wasComposterOpen     = false;
        shownThisOpen        = false;
        upgradeScreenScanned = false;
        lastKnownOM          = -1f;
        lastKnownFuel        = -1f;
        near                 = false;
        gfsQueue.clear();
        lastReminderMs       = System.currentTimeMillis();
    }

    private static double drainPerSec(int speedTier, int costTier, double baseCost) {
        double spc  = BASE_SECONDS / (1.0 + speedTier * 0.20);
        double cost = baseCost * (1.0 - costTier * 0.01);
        return cost / spc;
    }

    private static void checkContainer(Minecraft mc) {
        if (mc.player == null || mc.screen == null) {
            wasComposterOpen     = false;
            shownThisOpen        = false;
            upgradeScreenScanned = false;
            return;
        }

        String title = ColorUtil.stripColors(mc.screen.getTitle().getString());

        if (title.equals("Composter Upgrades")) {
            wasComposterOpen = false;
            if (!upgradeScreenScanned) {
                upgradeScreenScanned = true;
                shownThisOpen        = false;
                scanUpgrades(mc.player.containerMenu);
            }
            return;
        }

        if (!title.contains("Composter")) {
            wasComposterOpen     = false;
            shownThisOpen        = false;
            upgradeScreenScanned = false;
            return;
        }

        upgradeScreenScanned = false;
        lastComposterGuiMs   = System.currentTimeMillis();

        if (!wasComposterOpen) {
            wasComposterOpen = true;
            return;
        }

        long now = System.currentTimeMillis();
        AbstractContainerMenu menu = mc.player.containerMenu;

        float[] omData   = readOM(menu);
        float[] fuelData = readFuel(menu);

        float currentOM      = omData   != null ? omData[0]   : -1f;
        float currentOMMax   = omData   != null ? omData[1]   : -1f;
        float currentFuel    = fuelData != null ? fuelData[0] : -1f;
        float currentFuelMax = fuelData != null ? fuelData[1] : -1f;

        boolean hasOM   = currentOM   >= 0;
        boolean hasFuel = currentFuel >= 0;

        if (!hasOM && !hasFuel) {
            shownThisOpen = true;
            return;
        }

        boolean omRefueled   = hasOM   && lastKnownOM   >= 0 && currentOM   > lastKnownOM   + 1000f;
        boolean fuelRefueled = hasFuel && lastKnownFuel >= 0 && currentFuel > lastKnownFuel + 1000f;
        boolean refueled     = omRefueled || fuelRefueled;

        if (hasOM)   lastKnownOM   = currentOM;
        if (hasFuel) lastKnownFuel = currentFuel;

        boolean capsChanged = (currentOMMax > 0 && currentOMMax != DataStore.composterOmMax)
                           || (currentFuelMax > 0 && currentFuelMax != DataStore.composterFuelMax);
        if (currentOMMax   > 0) DataStore.composterOmMax   = currentOMMax;
        if (currentFuelMax > 0) DataStore.composterFuelMax = currentFuelMax;

        if (!shownThisOpen || refueled || capsChanged) {
            int effSpeed = DataStore.composterSpeedTier;
            int effCost  = DataStore.composterCostTier;
            double omDrain   = drainPerSec(effSpeed, effCost, BASE_OM_COST);
            double fuelDrain = drainPerSec(effSpeed, effCost, BASE_FUEL_COST);
            if (hasOM)   DataStore.composterFueledAt = omDrain   > 0 ? now + (long)(currentOM   / omDrain   * 1000.0) : -1;
            if (hasFuel) DataStore.composterFuelAt   = fuelDrain > 0 ? now + (long)(currentFuel / fuelDrain * 1000.0) : -1;
            DataStore.saveComposter();
        }

        long omLeft   = DataStore.composterFueledAt >= 0 ? DataStore.composterFueledAt - now : -1;
        long fuelLeft = DataStore.composterFuelAt   >= 0 ? DataStore.composterFuelAt   - now : -1;

        if (refueled) {
            if (omRefueled   && omLeft   >= 0) ChatUtil.msg("Composter Refueled: §eOrganic Matter§f: " + fmtTime(omLeft));
            if (fuelRefueled && fuelLeft >= 0) ChatUtil.msg("Composter Refueled: §aFuel§f: " + fmtTime(fuelLeft));
            return;
        }

        if (shownThisOpen) return;
        shownThisOpen = true;

        float omMax   = currentOMMax   > 0 ? currentOMMax   : BASE_OM_CAP;
        float fuelMax = currentFuelMax > 0 ? currentFuelMax : BASE_FUEL_CAP;
        int boxes = hasOM   ? (int) Math.floor((omMax   - currentOM)   / SEEDS_PER_BOX) : 0;
        int oils  = hasFuel ? (int) Math.floor((fuelMax - currentFuel) / FUEL_PER_OIL)  : 0;
        ComposterDebug.log("tracker read screen: organic matter " + currentOM + " of " + currentOMMax + ", fuel " + currentFuel + " of " + currentFuelMax
                + " | needs " + boxes + " box of seeds, " + oils + " sunflower oil | upgradesScanned " + DataStore.composterUpgradesScanned
                + ", speed " + DataStore.composterSpeedTier + ", cost " + DataStore.composterCostTier);

        if (now - lastOpenedMsgMs >= OPENED_COOLDOWN_MS) {
            if (!DataStore.composterUpgradesScanned) {
                ChatUtil.msg("§eOpen §6Composter Upgrades§e screen first so the timers use your upgrade levels");
            } else {
                if (hasOM   && omLeft   >= 0)
                    ChatUtil.msg("§eOrganic Matter§f: " + fmtTime(omLeft)
                            + (boxes > 0 ? " (need §e" + boxes + " boxes of seeds§f)" : ""));
                if (hasFuel && fuelLeft >= 0)
                    ChatUtil.msg("§aFuel§f: " + fmtTime(fuelLeft)
                            + (oils > 0 ? " (need §a" + oils + " sunflower oils§f)" : ""));
            }
            lastOpenedMsgMs = now;
        }
    }

    private static void scanTab(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.getConnection() == null || now - lastComposterGuiMs < TAB_GUI_GRACE_MS) return;

        float om   = -1f;
        float fuel = -1f;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            var comp = info.getTabListDisplayName();
            if (comp == null) continue;
            String line = ColorUtil.stripColors(comp.getString());
            if (line.startsWith("Organic Matter:")) om   = parseAmount(line.substring(15));
            else if (line.startsWith("Fuel:"))      fuel = parseAmount(line.substring(5));
        }
        if (om < 0 && fuel < 0) return;
        if (om != lastKnownOM || fuel != lastKnownFuel)
            ComposterDebug.log("tracker read tab: organic matter " + om + ", fuel " + fuel + " (was " + lastKnownOM + ", " + lastKnownFuel + ")");

        boolean omRefueled   = om   >= 0 && lastKnownOM   >= 0 && om   > lastKnownOM   + 1000f;
        boolean fuelRefueled = fuel >= 0 && lastKnownFuel >= 0 && fuel > lastKnownFuel + 1000f;
        if (om   >= 0) lastKnownOM   = om;
        if (fuel >= 0) lastKnownFuel = fuel;

        int speed = DataStore.composterSpeedTier;
        int cost  = DataStore.composterCostTier;
        long omAt   = om   >= 0 ? now + (long) (om   / drainPerSec(speed, cost, BASE_OM_COST)   * 1000.0) : DataStore.composterFueledAt;
        long fuelAt = fuel >= 0 ? now + (long) (fuel / drainPerSec(speed, cost, BASE_FUEL_COST) * 1000.0) : DataStore.composterFuelAt;
        boolean drifted = Math.abs(omAt   - DataStore.composterFueledAt) > TAB_RESAVE_DRIFT_MS
                       || Math.abs(fuelAt - DataStore.composterFuelAt)   > TAB_RESAVE_DRIFT_MS;
        DataStore.composterFueledAt = omAt;
        DataStore.composterFuelAt   = fuelAt;
        if (omRefueled || fuelRefueled || drifted) DataStore.saveComposter();

        if (omRefueled)   ChatUtil.msg("Composter Refueled: §eOrganic Matter§f: " + fmtTime(omAt - now));
        if (fuelRefueled) ChatUtil.msg("Composter Refueled: §aFuel§f: " + fmtTime(fuelAt - now));
    }

    private static float parseAmount(String raw) {
        String s = raw.trim().replace(",", "");
        if (s.isEmpty()) return -1f;
        float mult = 1f;
        char last = Character.toLowerCase(s.charAt(s.length() - 1));
        if (last == 'k' || last == 'm') {
            mult = last == 'k' ? 1_000f : 1_000_000f;
            s = s.substring(0, s.length() - 1);
        }
        try { return Float.parseFloat(s) * mult; } catch (NumberFormatException e) { return -1f; }
    }

    private static void scanUpgrades(AbstractContainerMenu menu) {
        int speedTier = readUpgradeTierByName(menu, "Composter Speed");
        int costTier  = readUpgradeTierByName(menu, "Cost Reduction");
        boolean changed = false;
        if (speedTier >= 0) { DataStore.composterSpeedTier = speedTier; changed = true; }
        if (costTier  >= 0) { DataStore.composterCostTier  = costTier;  changed = true; }
        if (changed) {
            DataStore.composterUpgradesScanned = true;
            DataStore.saveComposter();
            lastOpenedMsgMs = 0;
            ChatUtil.msg("§aComposter upgrades scanned. §fSpeed §e" + DataStore.composterSpeedTier
                    + "§f, Cost §e" + DataStore.composterCostTier);
        }
    }

    private static int readUpgradeTierByName(AbstractContainerMenu menu, String namePrefix) {
        int limit = Math.min(menu.slots.size(), 54);
        for (int i = 0; i < limit; i++) {
            ItemStack stack = menu.slots.get(i).getItem();
            if (stack.isEmpty()) continue;
            String name = ColorUtil.stripColors(stack.getHoverName().getString());
            if (!name.startsWith(namePrefix)) continue;
            String suffix = name.substring(namePrefix.length()).trim();
            return suffix.isEmpty() ? 0 : fromRoman(suffix);
        }
        return -1;
    }

    private static int fromRoman(String input) {
        if (input == null || input.isEmpty()) return 0;
        try { return Integer.parseInt(input.trim()); } catch (NumberFormatException ignored) {}
        int result = Roman.toInt(input.trim());
        if (result >= 1 && result <= 25) return result;
        ErrorReport.alert("E1706", "Composter Tracker", "upgrade level not understood: " + input);
        return 0;
    }

    private static String lorePlainText(ItemStack stack) {
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return null;
        StringBuilder sb = new StringBuilder();
        for (var line : lore.lines()) sb.append(ColorUtil.stripColors(line.getString())).append(' ');
        return sb.toString();
    }

    private static float[] readOM(AbstractContainerMenu menu) {
        ItemStack stack = findItem(menu, "Organic Matter");
        if (stack.isEmpty()) return null;
        String text = lorePlainText(stack);
        return text != null ? ColorUtil.parseOrganicMatter(text) : null;
    }

    private static float[] readFuel(AbstractContainerMenu menu) {
        ItemStack stack = findItem(menu, "Fuel");
        if (stack.isEmpty()) return null;
        String text = lorePlainText(stack);
        if (text == null) return null;
        float[] level = ColorUtil.parseFuelLevel(text);
        return (level != null && level[1] > 0) ? level : null;
    }

    private static long[] computeTimeLeft(long now) {
        long omEmptyAt   = DataStore.composterFueledAt;
        long fuelEmptyAt = DataStore.composterFuelAt;
        if (omEmptyAt >= 0 && fuelEmptyAt >= 0) {
            long effectiveNow = Math.min(now, Math.min(omEmptyAt, fuelEmptyAt));
            return new long[]{ omEmptyAt - effectiveNow, fuelEmptyAt - effectiveNow };
        }
        long omLeft   = omEmptyAt   >= 0 ? Math.max(0, omEmptyAt   - now) : Long.MAX_VALUE;
        long fuelLeft = fuelEmptyAt >= 0 ? Math.max(0, fuelEmptyAt - now) : Long.MAX_VALUE;
        return new long[]{ omLeft, fuelLeft };
    }

    private static void checkReminder() {
        if (Minecraft.getInstance().player == null) return;
        long now = System.currentTimeMillis();
        boolean login = false;
        if (loginReminderPending) {
            if (now - lastReminderMs < LOGIN_REMINDER_DELAY_MS) return;
            loginReminderPending = false;
            login = DataStore.settings.composterLoginReminder;
        }
        if (!login) {
            if (!DataStore.settings.composterReminder) return;
            long interval = cachedInterval();
            if (now - lastReminderMs < interval) return;
        }

        long[] left = computeTimeLeft(now);
        long cycleMs = (long) (BASE_SECONDS / (1.0 + DataStore.composterSpeedTier * 0.20) * 1000.0);
        boolean omOut   = DataStore.composterFueledAt >= 0 && left[0] <= cycleMs;
        boolean fuelOut = DataStore.composterFuelAt   >= 0 && left[1] <= cycleMs;
        if (!omOut && !fuelOut) return;

        lastReminderMs = now;
        if (omOut && fuelOut)
            ChatUtil.msg("§eComposter Reminder!§f Out of §eOrganic Matter§f and §aFuel§f");
        else if (omOut)
            ChatUtil.msg("§eComposter Reminder!§f Out of §eOrganic Matter§f");
        else
            ChatUtil.msg("§eComposter Reminder!§f Out of §aFuel§f");
    }

    private static ItemStack findItem(AbstractContainerMenu menu, String name) {
        int limit = Math.min(menu.slots.size(), 54);
        for (int i = 0; i < limit; i++) {
            ItemStack stack = menu.slots.get(i).getItem();
            if (!stack.isEmpty() && ColorUtil.stripColors(stack.getHoverName().getString()).equals(name))
                return stack;
        }
        return ItemStack.EMPTY;
    }

    public static String fmtTime(long ms) {
        if (ms <= 0) return "0h 0m";
        long s = ms / 1000;
        return (s / 3600) + "h " + ((s % 3600) / 60) + "m";
    }

    public static long getTimeLeftOmMs() {
        if (DataStore.composterFueledAt < 0) return -1;
        return computeTimeLeft(System.currentTimeMillis())[0];
    }

    public static long getTimeLeftFuelMs() {
        if (DataStore.composterFuelAt < 0) return -1;
        return computeTimeLeft(System.currentTimeMillis())[1];
    }
}
