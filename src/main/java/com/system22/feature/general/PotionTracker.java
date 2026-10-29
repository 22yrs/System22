package com.system22.feature.general;

import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PotionTracker {

    private static final Pattern SOLD = Pattern.compile("^You sold Healing VIII Splash Potion x(\\d{1,6}) for (\\d[\\d,]{0,18}) Coins!$");

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.potionTracker || raw == null) return;
        String plain = ChatFormatting.stripFormatting(raw);
        if (plain == null) return;
        plain = plain.trim();
        Matcher m = SOLD.matcher(plain);
        if (!m.matches()) {
            if (plain.startsWith("You sold Healing VIII Splash Potion")) ErrorReport.alert("E1504", "Potion Tracker", "sale line not understood: " + plain);
            return;
        }
        if (DungeonState.noSave()) {
            ErrorReport.alpha("E1021", "Potion Tracker", "sale not counted: " + plain.trim());
            return;
        }

        int sold = Integer.parseInt(m.group(1));
        long coins = Long.parseLong(m.group(2).replace(",", ""));
        DataStore.potionsSold += sold;
        DataStore.potionCoins += coins;
        DataStore.saveData();

        String line = String.format(Locale.US, "§fSold: §c%dx §f| Profit: §a%.2fm",
                DataStore.potionsSold, DataStore.potionCoins / 1_000_000.0);
        Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(() -> ChatUtil.msg(line)),
                10, TimeUnit.MILLISECONDS);
    }
}
