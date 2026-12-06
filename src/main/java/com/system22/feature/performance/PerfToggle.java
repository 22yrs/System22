package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;

public final class PerfToggle {

    private static int[] saved;

    private PerfToggle() {}

    public static void toggle() {
        if (!DevMode.isActive()) return;
        Settings s = DataStore.settings;
        if (saved == null) {
            int[] now = {s.roomCulling ? 1 : 0, s.teammateArrows, s.idleStandSkip ? 1 : 0, s.farPlayerDetail ? 1 : 0, s.nametagRange ? 1 : 0};
            if (now[0] + now[1] + now[2] + now[3] + now[4] == 0) {
                ChatUtil.msg("No Performance helpers are on");
                return;
            }
            saved = now;
            s.roomCulling = false;
            s.teammateArrows = 0;
            s.idleStandSkip = false;
            s.farPlayerDetail = false;
            s.nametagRange = false;
            ChatUtil.msg("Performance helpers §coff");
        } else {
            s.roomCulling = saved[0] == 1;
            s.teammateArrows = saved[1];
            s.idleStandSkip = saved[2] == 1;
            s.farPlayerDetail = saved[3] == 1;
            s.nametagRange = saved[4] == 1;
            saved = null;
            ChatUtil.msg("Performance helpers §aon");
        }
        RoomCulling.markDirty();
    }
}
