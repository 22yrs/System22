package com.system22.feature.general.tablist;

import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;

public class RenderColumn {

    private final List<TabLine> lines = new ArrayList<>();

    public List<TabLine> getLines() { return lines; }

    public int size() { return lines.size(); }

    public void addLine(TabLine line) { lines.add(line); }

    private int cachedMaxWidth = -1;

    public int getMaxWidth(Font font) {
        if (cachedMaxWidth >= 0) return cachedMaxWidth;
        int maxWidth = 0;
        for (TabLine line : lines) {
            maxWidth = Math.max(maxWidth, line.getWidth(font));
        }
        cachedMaxWidth = maxWidth;
        return maxWidth;
    }
}
