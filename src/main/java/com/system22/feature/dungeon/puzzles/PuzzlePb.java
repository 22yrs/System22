package com.system22.feature.dungeon.puzzles;

import com.system22.feature.dungeon.tracker.TrackerSplits;

import java.util.Locale;

final class PuzzlePb {

    private PuzzlePb() {}

    static String hover(long took, long prev, boolean isPb) {
        long best = isPb ? took : prev;
        String hover = "§bPersonal Best §a" + TrackerSplits.fmtTime(best) + "s";
        if (isPb && prev > 0) {
            hover += "\n§7Previous §c" + TrackerSplits.fmtTime(prev) + "s §8("
                   + String.format(Locale.US, "%+.2f", (took - prev) / 1000.0) + ")";
        }
        return hover;
    }
}
