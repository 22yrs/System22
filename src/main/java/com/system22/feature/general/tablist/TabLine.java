package com.system22.feature.general.tablist;

import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

public class TabLine {

    private final Component text;
    private final TabLineType type;
    private final PlayerInfo head;

    public TabLine(Component text, TabLineType type) {
        this(text, type, null);
    }

    public TabLine(Component text, TabLineType type, PlayerInfo head) {
        this.text = text;
        this.type = type;
        this.head = head;
    }

    public Component getText() { return text; }

    public TabLineType getType() { return type; }

    public PlayerInfo getHead() { return head; }

    private int cachedWidth = -1;

    public int getWidth(Font font) {
        if (cachedWidth >= 0) return cachedWidth;
        int width = font.width(text);
        if (head != null) {
            width += TabListRenderer.HEAD_SIZE + TabListRenderer.HEAD_GAP;
        }
        cachedWidth = width;
        return width;
    }
}
