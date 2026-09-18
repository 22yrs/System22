package com.system22.feature.general.tablist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class TabListRenderer {

    private TabListRenderer() {}

    public static final int HEAD_SIZE = 8;
    public static final int HEAD_GAP = 2;

    private static final int LINE_HEIGHT = 9;
    private static final int PADDING = 3;
    private static final int COLUMN_SPACING = 6;
    private static final int TOP_MARGIN = 10;

    private static final int BACKGROUND_COLOR = 0x80000000;
    private static final int COLUMN_COLOR = 0x20AAAAAA;
    private static final int TEXT_COLOR = 0xFFFFFFFF;

    public static void render(GuiGraphicsExtractor g, Minecraft mc,
                              List<RenderColumn> columns, Component header, Component footer) {
        if (columns == null || columns.isEmpty()) return;

        Font font = mc.font;

        int tallestColumn = 0;
        int totalWidth = 0;
        for (RenderColumn column : columns) {
            tallestColumn = Math.max(tallestColumn, column.size());
            totalWidth += column.getMaxWidth(font) + COLUMN_SPACING;
        }
        totalWidth -= COLUMN_SPACING;

        int totalHeight = tallestColumn * LINE_HEIGHT;

        List<Component> headerAds = advertisements(header, 0);
        List<Component> footerAds = advertisements(footer, 1);
        if (!headerAds.isEmpty()) totalHeight += headerAds.size() * LINE_HEIGHT + PADDING;
        if (!footerAds.isEmpty()) totalHeight += footerAds.size() * LINE_HEIGHT + PADDING;

        int x = Math.max(COLUMN_SPACING, g.guiWidth() / 2 - totalWidth / 2);
        int y = TOP_MARGIN;

        g.fill(x - COLUMN_SPACING, y - PADDING,
               x + totalWidth + COLUMN_SPACING, y + totalHeight + PADDING, BACKGROUND_COLOR);

        int lineY = y;
        for (Component ad : headerAds) {
            drawCentered(g, font, ad, x, totalWidth, lineY);
            lineY += LINE_HEIGHT;
        }
        if (!headerAds.isEmpty()) lineY += PADDING;

        int columnX = x;
        for (RenderColumn column : columns) {
            int columnWidth = column.getMaxWidth(font);
            int rowY = lineY;

            g.fill(columnX - PADDING + 1, rowY - PADDING + 1,
                   columnX + columnWidth + PADDING - 2,
                   rowY + column.size() * LINE_HEIGHT + PADDING - 2, COLUMN_COLOR);

            for (TabLine line : column.getLines()) {
                int textX = line.getType() == TabLineType.TITLE
                        ? columnX + columnWidth / 2 - line.getWidth(font) / 2
                        : columnX;

                PlayerInfo head = line.getHead();
                if (head != null) {
                    PlayerFaceExtractor.extractRenderState(g, head.getSkin().body().texturePath(),
                            textX, rowY, HEAD_SIZE, head.showHat(), false, -1);
                    textX += HEAD_SIZE + HEAD_GAP;
                }

                g.text(font, line.getText(), textX, rowY, TEXT_COLOR, true);
                rowY += LINE_HEIGHT;
            }

            columnX += columnWidth + COLUMN_SPACING;
        }

        if (!footerAds.isEmpty()) {
            int footerY = y + totalHeight - footerAds.size() * LINE_HEIGHT;
            for (Component ad : footerAds) {
                drawCentered(g, font, ad, x, totalWidth, footerY);
                footerY += LINE_HEIGHT;
            }
        }
    }

    private static void drawCentered(GuiGraphicsExtractor g, Font font, Component text,
                                     int left, int width, int y) {
        g.text(font, text, left + width / 2 - font.width(text) / 2, y, TEXT_COLOR, true);
    }

    private static final Component[] adSource = new Component[2];
    private static final List<List<Component>> adCache = new ArrayList<>(List.of(List.of(), List.of()));

    private static List<Component> advertisements(Component source, int slot) {
        if (adSource[slot] == source) return adCache.get(slot);

        List<Component> ads = new ArrayList<>();
        if (source != null) {
            for (Component line : TabText.splitLines(source)) {
                if (line.getString().contains(TabListParser.ADVERTISEMENT)) ads.add(line);
            }
        }
        adSource[slot] = source;
        adCache.set(slot, ads);
        return ads;
    }
}
