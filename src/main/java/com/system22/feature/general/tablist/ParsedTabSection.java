package com.system22.feature.general.tablist;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class ParsedTabSection {

    private final List<Component> lines = new ArrayList<>();

    public List<Component> getLines() { return lines; }

    public void addLine(Component line) { lines.add(line); }

    public int size() { return lines.size(); }
}
