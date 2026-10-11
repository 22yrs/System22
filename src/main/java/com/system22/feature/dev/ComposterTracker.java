package com.system22.feature.dev;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.DevMode;
import com.system22.util.Garden;
import com.system22.util.Roman;
import com.system22.util.TimeParseUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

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
    private static final long GFS_GARDEN_DELAY   = 4_000L;
    private static final long LOGIN_REMINDER_DELAY_MS = 5_000L;
    private static final long TAB_GUI_GRACE_MS        = 10_000L;
    private static final long TAB_RESAVE_DRIFT_MS     = 60_000L;

    private static boolean onGarden             = false;
    private static boolean wasComposterOpen     = false;
    private static boolean shownThisOpen        = false;
    private static boolean upgradeScreenScanned = false;
    private static float   lastKnownOM          = -1f;
    private static float   lastKnownFuel        = -1f;
    private static long    lastOpenedMsgMs      = 0L;
    private static long    gardenEnteredAt  = 0L;
    private static long    lastReminderMs   = 0L;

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
            if (!DevMode.isActive() || !DataStore.settings.composterTracker) return;
            ++tick;
            Minecraft mc = Minecraft.getInstance();

            if (tick % 20 == 0) {
                boolean nowOnGarden = Garden.isOn();
                if (nowOnGarden && !onGarden) gardenEnteredAt = System.currentTimeMillis();
                if (!nowOnGarden) wasComposterOpen = false;
                onGarden = nowOnGarden;
                checkReminder();
            }

            if (onGarden && tick % 10 == 0) checkContainer(mc);
            if (onGarden && tick % 100 == 0) scanTab(mc);
        }));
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
        gardenEnteredAt      = 0L;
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

        if (!shownThisOpen || refueled) {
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
        int boxesNeeded = hasOM   ? (int) Math.floor((omMax   - currentOM)   / SEEDS_PER_BOX) : 0;
        int oilsNeeded  = hasFuel ? (int) Math.floor((fuelMax - currentFuel) / FUEL_PER_OIL)  : 0;

        if (now - lastOpenedMsgMs >= OPENED_COOLDOWN_MS) {
            if (!DataStore.composterUpgradesScanned) {
                ChatUtil.msg("§eOpen §6Composter Upgrades§e screen first so /gfs uses your actual upgrade levels");
            } else {
                if (hasOM   && omLeft   >= 0)
                    ChatUtil.msg("§eOrganic Matter§f: " + fmtTime(omLeft)
                            + (boxesNeeded > 0 ? " (need §e" + boxesNeeded + " boxes of seeds§f)" : ""));
                if (hasFuel && fuelLeft >= 0)
                    ChatUtil.msg("§aFuel§f: " + fmtTime(fuelLeft)
                            + (oilsNeeded > 0 ? " (need §a" + oilsNeeded + " sunflower oils§f)" : ""));
            }
            lastOpenedMsgMs = now;
        }

        if (!DataStore.settings.composterAutoDeposit || !DataStore.composterUpgradesScanned
                || (oilsNeeded <= 0 && boxesNeeded <= 0)) return;

        long gardenDelay = Math.max(0, GFS_GARDEN_DELAY - (now - gardenEnteredAt));
        if (oilsNeeded > 0) {
            int c = oilsNeeded;
            Background.SCHEDULER.schedule(() -> sendCmd("gfs sunflower_oil " + c), gardenDelay, TimeUnit.MILLISECONDS);
        }
        if (boxesNeeded > 0) {
            int c = boxesNeeded;
            long d = gardenDelay + (oilsNeeded > 0 ? 2000 : 0);
            Background.SCHEDULER.schedule(() -> sendCmd("gfs box_of_seeds " + c), d, TimeUnit.MILLISECONDS);
        }
        List<String> needed = new ArrayList<>();
        if (oilsNeeded  > 0) needed.add("Sunflower Oil");
        if (boxesNeeded > 0) needed.add("Box of Seeds");
        long startDelay = gardenDelay + (oilsNeeded > 0 ? 2000 : 0) + 600;
        Background.SCHEDULER.schedule(() -> waitForItemsThenDeposit(needed, 0), startDelay, TimeUnit.MILLISECONDS);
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

    private static void sendCmd(String cmd) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> { if (mc.getConnection() != null) mc.getConnection().sendCommand(cmd); });
    }

    private static void waitForItemsThenDeposit(List<String> items, int attempts) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player == null || mc.screen == null) return;
            String title = ColorUtil.stripColors(mc.screen.getTitle().getString());
            if (!title.contains("Composter") || title.equals("Composter Upgrades")) return;

            AbstractContainerMenu menu = mc.player.containerMenu;
            boolean allPresent = true;
            for (String name : items) {
                if (!menuHasItem(menu, name)) { allPresent = false; break; }
            }
            if (allPresent) {
                long preDelay = 500 + ThreadLocalRandom.current().nextInt(501);
                Background.SCHEDULER.schedule(() -> depositNext(items, 0), preDelay, TimeUnit.MILLISECONDS);
                return;
            }
            if (attempts >= 60) return;
            Background.SCHEDULER.schedule(() -> waitForItemsThenDeposit(items, attempts + 1), 200, TimeUnit.MILLISECONDS);
        });
    }

    private static boolean menuHasItem(AbstractContainerMenu menu, String itemName) {
        int limit = menu.slots.size();
        for (int i = 0; i < limit; i++) {
            ItemStack s = menu.slots.get(i).getItem();
            if (s.isEmpty()) continue;
            if (ColorUtil.stripColors(s.getHoverName().getString()).equalsIgnoreCase(itemName)) return true;
        }
        return false;
    }

    private static void depositNext(List<String> items, int idx) {
        if (!DataStore.settings.composterAutoDeposit) return;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (idx >= items.size()) return;
            doDepositClick(mc, items.get(idx));
            int nextIdx = idx + 1;
            if (nextIdx < items.size()) {
                long next = 500 + ThreadLocalRandom.current().nextInt(501);
                Background.SCHEDULER.schedule(() -> depositNext(items, nextIdx), next, TimeUnit.MILLISECONDS);
            }
        });
    }

    private static void doDepositClick(Minecraft mc, String itemName) {
        if (mc.player == null || mc.screen == null || mc.gameMode == null) return;
        String title = ColorUtil.stripColors(mc.screen.getTitle().getString());
        if (!title.contains("Composter") || title.equals("Composter Upgrades")) return;

        AbstractContainerMenu menu = mc.player.containerMenu;
        int found = -1;
        int limit = menu.slots.size();
        for (int i = 0; i < limit; i++) {
            ItemStack s = menu.slots.get(i).getItem();
            if (s.isEmpty()) continue;
            String name = ColorUtil.stripColors(s.getHoverName().getString());
            if (name.equalsIgnoreCase(itemName)) { found = i; break; }
        }
        if (found < 0) return;

        mc.gameMode.handleContainerInput(menu.containerId, found, 0, ContainerInput.QUICK_MOVE, mc.player);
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
