package com.system22.feature.general;

import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OldGemstones {

    private static final String PREFIX = "Gemstones:";

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> ErrorReport.run("E913", "Old Gemstones", () -> modifyTooltip(lines)));
    }

    private static boolean startsWithPrefix(Component line) {
        int[] pos = { 0 };
        return line.visit(content -> {
            for (int c = 0; c < content.length(); c++) {
                if (content.charAt(c) != PREFIX.charAt(pos[0])) return Optional.of(Boolean.FALSE);
                if (++pos[0] == PREFIX.length()) return Optional.of(Boolean.TRUE);
            }
            return Optional.<Boolean>empty();
        }).orElse(Boolean.FALSE);
    }

    public static void modifyTooltip(List<Component> lines) {
        if (!DataStore.settings.oldGemstones) return;

        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            if (!startsWithPrefix(line)) continue;

            List<Cell> cells = new ArrayList<>();
            line.visit((style, content) -> {
                for (int c = 0; c < content.length(); c++) {
                    cells.add(new Cell(content.charAt(c), style));
                }
                return Optional.empty();
            }, Style.EMPTY);

            int start = PREFIX.length();
            while (start < cells.size() && cells.get(start).ch == ' ') start++;
            if (start >= cells.size()) {
                ErrorReport.alert("E1511", "Old Gemstones", "gemstone line with no slots after the label was blanked on " + lines.get(0).getString());
                lines.set(i, Component.literal(" "));
                continue;
            }

            MutableComponent rebuilt = Component.empty();
            rebuilt.append(Component.literal(" ").setStyle(cells.get(start).style));

            StringBuilder run = new StringBuilder();
            Style runStyle = cells.get(start).style;
            for (int c = start; c < cells.size(); c++) {
                Cell cell = cells.get(c);
                if (!cell.style.equals(runStyle)) {
                    rebuilt.append(Component.literal(run.toString()).setStyle(runStyle));
                    run.setLength(0);
                    runStyle = cell.style;
                }
                run.append(cell.ch);
            }
            if (run.length() > 0) rebuilt.append(Component.literal(run.toString()).setStyle(runStyle));

            lines.set(i, rebuilt);
        }
    }

    private record Cell(char ch, Style style) {}
}
