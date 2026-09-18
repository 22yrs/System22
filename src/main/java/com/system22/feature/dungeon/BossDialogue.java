package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.util.ColorUtil;

public final class BossDialogue {

    public static boolean isBossLine(String raw) {
        if (raw == null || raw.indexOf("[BOSS]") < 0) return false;
        return ColorUtil.stripColors(raw).startsWith("[BOSS] ");
    }

    public static boolean shouldHide(String raw) {
        return DataStore.settings.hideBossDialogue && isBossLine(raw);
    }

    private BossDialogue() {}
}
