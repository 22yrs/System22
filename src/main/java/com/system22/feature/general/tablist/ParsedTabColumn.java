package com.system22.feature.general.tablist;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class ParsedTabColumn {

    private final Component title;
    private final String titleKey;
    private final List<Component> lines = new ArrayList<>();
    private final List<ParsedTabSection> sections = new ArrayList<>();

    public ParsedTabColumn(Component title) {
        this.title = title;
        this.titleKey = TabText.trimmed(title);
    }

    public Component getTitle() { return title; }

    public String getTitleKey() { return titleKey; }

    public List<Component> getLines() { return lines; }

    public List<ParsedTabSection> getSections() { return sections; }

    public void addLine(Component line) { lines.add(line); }

    public void addSection(ParsedTabSection section) { sections.add(section); }
}
