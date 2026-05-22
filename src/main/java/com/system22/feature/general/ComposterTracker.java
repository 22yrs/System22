package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ComposterTracker {

    // Base composter values (tier 0 / no upgrades)
    // Formulas verified against SkyHanni / Hypixel wiki:
    //   secondsPerCompost = 600 / (1 + speedTier * 0.2)
    //   omCostPerCompost  = 4000 * (1 - costTier * 0.01)
    private static final float BASE_OM_COST   = 4_000f;
    private static final float BASE_FUEL_COST = 2_000f;
    private static final float BASE_SECONDS   = 600f;
    private static final float BASE_OM_CAP    = 40_000f;
    private static final float BASE_FUEL_CAP  = 100_000f;

    private static final float SEEDS_PER_BOX = 25_600f;
    private static final float FUEL_PER_OIL  = 20_000f;

    private static final long ALERT_INTERVAL     = 60_000L;
    private static final long OPENED_COOLDOWN_MS = 10 * 60 * 1_000L;
    private static final long GFS_GARDEN_DELAY   = 4_000L;

    private static final int[]    ROMAN_VALS = {10, 9, 5, 4, 1};
    private static final String[] ROMAN_SYMS = {"X", "IX", "V", "IV", "I"};

    private static final ScheduledExecutorService SCHED =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "System22-Composter");
            t.setDaemon(true);
            return t;
        });

    private static boolean onGarden         = false;
    private static boolean wasComposterOpen = false;
    private static boolean shownThisOpen    = false;
    private static float   lastKnownOM      = -1f;
    private static float   lastKnownFuel    = -1f;
    private static long    lastAlertMs      = 0L;
    private static long    lastOpenedMsgMs  = 0L;
    private static long    gardenEnteredAt  = 0L;
    private static int     tick             = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!DataStore.settings.composterTracker) return;
            ++tick;
            Minecraft mc = Minecraft.getInstance();

            if (tick % 20 == 0) {
                boolean nowOnGarden = isOnGarden(mc);
                if (nowOnGarden && !onGarden) gardenEnteredAt = System.currentTimeMillis();
                if (!nowOnGarden) wasComposterOpen = false;
                onGarden = nowOnGarden;
                checkEmptyAlert();
            }

            if (onGarden && tick % 10 == 0) checkContainer(mc);
        });
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        wasComposterOpen = false;
        shownThisOpen    = false;
        lastKnownOM      = -1f;
        lastKnownFuel    = -1f;
        gardenEnteredAt  = 0L;
    }

    // ── Drain rate helpers ─────────────────────────────────────────────────

    private static double omDrainPerSec(int speedTier, int costTier) {
        double spc  = BASE_SECONDS / (1.0 + speedTier * 0.20);
        double cost = BASE_OM_COST * (1.0 - costTier * 0.01);
        return cost / spc;
    }

    private static double fuelDrainPerSec(int speedTier, int costTier) {
        double spc  = BASE_SECONDS / (1.0 + speedTier * 0.20);
        double cost = BASE_FUEL_COST * (1.0 - costTier * 0.01);
        return cost / spc;
    }

    // ── Garden detection ───────────────────────────────────────────────────

    private static boolean isOnGarden(Minecraft mc) {
        if (mc.getConnection() == null) return false;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            var comp = info.getTabListDisplayName();
            if (comp != null && comp.getString().contains("Garden")) return true;
        }
        return false;
    }

    // ── Container scan ─────────────────────────────────────────────────────

    private static void checkContainer(Minecraft mc) {
        if (mc.player == null || mc.screen == null) {
            wasComposterOpen = false;
            shownThisOpen    = false;
            return;
        }

        String title = ColorUtil.stripColors(mc.screen.getTitle().getString());

        // "Composter Upgrades" is a separate screen — scan tiers once per open
        if (title.equals("Composter Upgrades")) {
            wasComposterOpen = false;
            if (!shownThisOpen) {
                shownThisOpen = true;
                scanUpgrades(mc.player.containerMenu);
            }
            return;
        }

        if (!title.contains("Composter")) {
            wasComposterOpen = false;
            shownThisOpen    = false;
            return;
        }

        // First tick after opening: skip to let the server send inventory data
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

        // Detect refuel: values jumped up since last read
        boolean omRefueled   = hasOM   && lastKnownOM   >= 0 && currentOM   > lastKnownOM   + 1000f;
        boolean fuelRefueled = hasFuel && lastKnownFuel >= 0 && currentFuel > lastKnownFuel + 1000f;
        boolean refueled     = omRefueled || fuelRefueled;

        if (hasOM)   lastKnownOM   = currentOM;
        if (hasFuel) lastKnownFuel = currentFuel;

        // Update "empty at" timestamps using actual upgrade tiers — on first read per open, and on any refuel
        if (!shownThisOpen || refueled) {
            int effSpeed = DataStore.composterSpeedTier;
            int effCost  = DataStore.composterCostTier;
            double omDrain   = omDrainPerSec(effSpeed, effCost);
            double fuelDrain = fuelDrainPerSec(effSpeed, effCost);
            if (hasOM)   DataStore.composterFueledAt = omDrain   > 0 ? now + (long)(currentOM   / omDrain   * 1000.0) : -1;
            if (hasFuel) DataStore.composterFuelAt   = fuelDrain > 0 ? now + (long)(currentFuel / fuelDrain * 1000.0) : -1;
            DataStore.saveComposter();
        }

        long omLeft   = DataStore.composterFueledAt >= 0 ? DataStore.composterFueledAt - now : -1;
        long fuelLeft = DataStore.composterFuelAt   >= 0 ? DataStore.composterFuelAt   - now : -1;

        // Refuel message — fires regardless of shownThisOpen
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

        // OM/Fuel summary — throttled so it doesn't repeat on every open within the cooldown window
        if (now - lastOpenedMsgMs >= OPENED_COOLDOWN_MS) {
            if (hasOM   && omLeft   >= 0)
                ChatUtil.msg("§eOrganic Matter§f: " + fmtTime(omLeft)
                        + (boxesNeeded > 0 ? " (need §e" + boxesNeeded + " boxes of seeds§f)" : ""));
            if (hasFuel && fuelLeft >= 0)
                ChatUtil.msg("§aFuel§f: " + fmtTime(fuelLeft)
                        + (oilsNeeded > 0 ? " (need §a" + oilsNeeded + " sunflower oils§f)" : ""));
            lastOpenedMsgMs = now;
        }

        // /gfs — runs every open, gated only on upgrades being scanned
        if (!DataStore.composterUpgradesScanned) {
            if (oilsNeeded > 0 || boxesNeeded > 0)
                ChatUtil.msg("§eOpen §6Composter Upgrades§e screen first so /gfs uses your actual upgrade levels");
        } else {
            long gardenDelay = Math.max(0, GFS_GARDEN_DELAY - (now - gardenEnteredAt));
            if (oilsNeeded > 0) {
                int c = oilsNeeded;
                long d = gardenDelay;
                SCHED.schedule(() -> sendCmd("gfs sunflower_oil " + c), d, TimeUnit.MILLISECONDS);
            }
            if (boxesNeeded > 0) {
                int c = boxesNeeded;
                long d = gardenDelay + (oilsNeeded > 0 ? 2000 : 0);
                SCHED.schedule(() -> sendCmd("gfs box_of_seeds " + c), d, TimeUnit.MILLISECONDS);
            }
        }
    }

    // Scans the "Composter Upgrades" screen for Speed and Cost Reduction tiers.
    // Item hover names use Roman numerals: "Composter Speed XXV", "Cost Reduction X", etc.
    private static void scanUpgrades(AbstractContainerMenu menu) {
        int speedTier = readUpgradeTierByName(menu, "Composter Speed");
        int costTier  = readUpgradeTierByName(menu, "Cost Reduction");
        boolean changed = false;
        if (speedTier >= 0) { DataStore.composterSpeedTier = speedTier; changed = true; }
        if (costTier  >= 0) { DataStore.composterCostTier  = costTier;  changed = true; }
        if (changed) {
            DataStore.composterUpgradesScanned = true;
            DataStore.saveComposter();
            lastOpenedMsgMs = 0; // Reset summary cooldown so next composter open isn't blocked
        }
    }

    // Returns the tier (0 = unupgraded), or -1 if the item wasn't found in the menu.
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

    // Roman numeral → int for I–XXV. Also accepts plain integers for forward compatibility.
    private static int fromRoman(String input) {
        if (input == null || input.isEmpty()) return 0;
        try { return Integer.parseInt(input.trim()); } catch (NumberFormatException ignored) {}
        String s = input.trim().toUpperCase();
        int result = 0;
        for (int i = 0; i < ROMAN_VALS.length; i++) {
            while (s.startsWith(ROMAN_SYMS[i])) {
                result += ROMAN_VALS[i];
                s = s.substring(ROMAN_SYMS[i].length());
            }
        }
        return (result >= 1 && result <= 25) ? result : 0;
    }

    private static void sendCmd(String cmd) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> { if (mc.getConnection() != null) mc.getConnection().sendCommand(cmd); });
    }

    // ── Raw parsers ────────────────────────────────────────────────────────

    private static String lorePlainText(ItemStack stack) {
        var lore = stack.get(net.minecraft.core.component.DataComponents.LORE);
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

    // ── Time-left computation (pause-aware) ────────────────────────────────
    //
    // composterFueledAt / composterFuelAt store the wall-clock time at which
    // OM / fuel will hit 0. The composter needs both to run — whichever empties
    // first freezes the other resource's drain, so we clamp "now" accordingly.

    private static long[] computeTimeLeft(long now) {
        long omEmptyAt   = DataStore.composterFueledAt;
        long fuelEmptyAt = DataStore.composterFuelAt;
        if (omEmptyAt >= 0 && fuelEmptyAt >= 0) {
            long effectiveNow = Math.min(now, Math.min(omEmptyAt, fuelEmptyAt));
            return new long[]{ omEmptyAt - effectiveNow, fuelEmptyAt - effectiveNow };
        }
        long omLeft   = omEmptyAt   >= 0 ? omEmptyAt   - now : Long.MAX_VALUE;
        long fuelLeft = fuelEmptyAt >= 0 ? fuelEmptyAt - now : Long.MAX_VALUE;
        return new long[]{ omLeft, fuelLeft };
    }

    // ── Empty alert ────────────────────────────────────────────────────────

    private static void checkEmptyAlert() {
        long now = System.currentTimeMillis();
        if (now - lastAlertMs < ALERT_INTERVAL) return;

        long[] left   = computeTimeLeft(now);
        long omLeft   = left[0];
        long fuelLeft = left[1];
        if (Math.min(omLeft, fuelLeft) > 0) return;

        lastAlertMs = now;
        if (omLeft <= 0 && fuelLeft <= 0)
            ChatUtil.msg("Refuel §eOrganic Matter§f and §aFuel§f");
        else if (omLeft <= 0)
            ChatUtil.msg("Refuel §eOrganic Matter§f");
        else
            ChatUtil.msg("Refuel §aFuel§f");
    }

    // ── Helpers ────────────────────────────────────────────────────────────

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

    // ── Public API ─────────────────────────────────────────────────────────

    public static long getTimeLeftOmMs() {
        if (DataStore.composterFueledAt < 0) return -1;
        return computeTimeLeft(System.currentTimeMillis())[0];
    }

    public static long getTimeLeftFuelMs() {
        if (DataStore.composterFuelAt < 0) return -1;
        return computeTimeLeft(System.currentTimeMillis())[1];
    }
}
