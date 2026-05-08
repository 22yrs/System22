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

    // Organic Matter: max 790k, drains over 7h 18m at max upgrades
    private static final float OM_MAX           = 790_000f;
    private static final long  OM_DURATION_MS   = (7 * 3600L + 18 * 60L) * 1000L;

    // Fuel: drains over 15h 43m at max upgrades; max parsed live from lore
    private static final long  FUEL_DURATION_MS = (15 * 3600L + 43 * 60L) * 1000L;

    // Each Box of Seeds gives 25,600 organic matter; Sunflower Oil gives 20,000 fuel
    private static final float SEEDS_PER_BOX    = 25_600f;
    private static final float FUEL_PER_OIL     = 20_000f;

    private static final long  ALERT_INTERVAL     = 60_000L;
    private static final long  OPENED_COOLDOWN_MS = 10 * 60 * 1000L;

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
    private static int     tick             = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!DataStore.settings.composterTracker) return;
            int t = ++tick;
            Minecraft mc = Minecraft.getInstance();

            if (t % 20 == 0) {
                onGarden = isOnGarden(mc);
                if (!onGarden) wasComposterOpen = false;
                checkEmptyAlert(); // fires anywhere, not just on the garden
            }

            if (t % 10 == 0 && onGarden) checkContainer(mc);
        });
    }

    public static void onWorldLoad() {
        wasComposterOpen = false;
        shownThisOpen    = false;
        lastKnownOM      = -1f;
        lastKnownFuel    = -1f;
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
        if (!title.contains("Composter")) {
            wasComposterOpen = false;
            shownThisOpen    = false;
            return;
        }

        if (!wasComposterOpen) { wasComposterOpen = true; return; }
        if (shownThisOpen) return;

        long now = System.currentTimeMillis();
        AbstractContainerMenu menu = mc.player.containerMenu;

        float   currentOM = readOM(menu);
        float[] fuelLevel = readFuel(menu);

        boolean hasOM   = currentOM >= 0;    // >= 0 so empty (0) still counts as found
        boolean hasFuel = fuelLevel != null;

        if (!hasOM && !hasFuel) return;

        // Detect refuel events
        boolean omRefueled   = hasOM   && lastKnownOM   >= 0 && currentOM    > lastKnownOM   + 1000f;
        boolean fuelRefueled = hasFuel && lastKnownFuel >= 0 && fuelLevel[0] > lastKnownFuel + 1000f;
        boolean refueled     = omRefueled || fuelRefueled;

        // Update last-known values and persist timestamps — only when values are present
        if (hasOM) {
            lastKnownOM = currentOM;
            DataStore.composterFueledAt = now - (OM_DURATION_MS - (long)(currentOM / OM_MAX * OM_DURATION_MS));
        }
        if (hasFuel) {
            lastKnownFuel = fuelLevel[0];
            DataStore.composterFuelAt = now - (FUEL_DURATION_MS - (long)(fuelLevel[0] / fuelLevel[1] * FUEL_DURATION_MS));
        }
        DataStore.saveData(); // at least one of hasOM/hasFuel is true (guarded above)

        if (!refueled && now - lastOpenedMsgMs < OPENED_COOLDOWN_MS) {
            shownThisOpen = true;
            return;
        }

        // Calculate time left for each resource
        long omLeft   = hasOM   ? (long)(currentOM    / OM_MAX       * OM_DURATION_MS)   : Long.MAX_VALUE;
        long fuelLeft = hasFuel ? (long)(fuelLevel[0] / fuelLevel[1] * FUEL_DURATION_MS) : Long.MAX_VALUE;

        // Items needed to fill from current level to max
        int boxesNeeded = hasOM   ? (int) Math.floor((OM_MAX       - currentOM)    / SEEDS_PER_BOX) : 0;
        int oilsNeeded  = hasFuel ? (int) Math.floor((fuelLevel[1] - fuelLevel[0]) / FUEL_PER_OIL)  : 0;

        if (refueled) {
            if (hasOM)
                ChatUtil.msg("Composter Refueled: §eOrganic Matter§f: " + fmtTime(omLeft));
            if (hasFuel)
                ChatUtil.msg("Composter Refueled: §aFuel§f: " + fmtTime(fuelLeft));
        } else {
            if (hasOM)
                ChatUtil.msg("§eOrganic Matter§f: " + fmtTime(omLeft)
                        + (boxesNeeded > 0 ? " (need §e" + boxesNeeded + " boxes of seeds§f)" : ""));
            if (hasFuel)
                ChatUtil.msg("§aFuel§f: " + fmtTime(fuelLeft)
                        + (oilsNeeded > 0 ? " (need §a" + oilsNeeded + " sunflower oils§f)" : ""));
        }

        // /gfs commands — only on regular open, not after a refuel
        if (!refueled) {
            boolean needOil   = oilsNeeded  > 0;
            boolean needSeeds = boxesNeeded > 0;
            if (needOil) {
                int count = oilsNeeded;
                SCHED.schedule(() -> sendCmd("gfs sunflower_oil " + count), 0, TimeUnit.MILLISECONDS);
            }
            if (needSeeds) {
                int count = boxesNeeded;
                long delay = needOil ? 2000 : 0;
                SCHED.schedule(() -> sendCmd("gfs box_of_seeds " + count), delay, TimeUnit.MILLISECONDS);
            }
        }

        if (!refueled) lastOpenedMsgMs = now;
        shownThisOpen = true;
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

    private static float readOM(AbstractContainerMenu menu) {
        ItemStack stack = findItem(menu, "Organic Matter");
        if (stack.isEmpty()) return -1f;
        String text = lorePlainText(stack);
        return text != null ? ColorUtil.parseOrganicMatter(text) : -1f;
    }

    private static float[] readFuel(AbstractContainerMenu menu) {
        ItemStack stack = findItem(menu, "Fuel");
        if (stack.isEmpty()) return null;
        String text = lorePlainText(stack);
        if (text == null) return null;
        float[] level = ColorUtil.parseFuelLevel(text);
        return (level != null && level[1] > 0) ? level : null;
    }

    // ── Time-left computation (pause-aware) ───────────────────────────────
    //
    // The composter needs both OM and fuel to run. Whichever empties first
    // stops the composter, freezing the other resource's drain at that moment.
    // We model this by clamping "now" to the earlier empty time so the
    // surviving resource's countdown stays frozen.

    private static long[] computeTimeLeft(long now) {
        if (DataStore.composterFueledAt >= 0 && DataStore.composterFuelAt >= 0) {
            long omEmptyAt   = DataStore.composterFueledAt + OM_DURATION_MS;
            long fuelEmptyAt = DataStore.composterFuelAt   + FUEL_DURATION_MS;
            long effectiveNow = Math.min(now, Math.min(omEmptyAt, fuelEmptyAt));
            return new long[]{ omEmptyAt - effectiveNow, fuelEmptyAt - effectiveNow };
        }
        // Only one or neither known — compute independently, no pause possible
        long omLeft   = DataStore.composterFueledAt >= 0 ? DataStore.composterFueledAt + OM_DURATION_MS   - now : Long.MAX_VALUE;
        long fuelLeft = DataStore.composterFuelAt   >= 0 ? DataStore.composterFuelAt   + FUEL_DURATION_MS - now : Long.MAX_VALUE;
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
