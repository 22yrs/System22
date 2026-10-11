package com.system22.feature.general.tablist;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TabListParser {

    private TabListParser() {}

    public static final String ADVERTISEMENT = "HYPIXEL.NET";

    private static final int ROWS_PER_COLUMN = 20;
    private static final int EXPECTED_ENTRIES = ROWS_PER_COLUMN * 4;

    private static final Pattern PLAYER = Pattern.compile("\\[\\d+] (?:\\[[^]]+] )?\\w{1,16}");

    private static final Pattern GOD_POTION = Pattern.compile("You have a God Potion active! (?<timer>.+)");

    private static final Pattern UPGRADE =
            Pattern.compile("(?<name>[A-Za-z][A-Za-z ]*?) +(?<time>\\d[\\dhdms, ]*)");

    private static final Component OTHER_TITLE =
            Component.literal("Other").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);

    private static final TabLine BLANK = new TabLine(Component.empty(), TabLineType.TEXT);

    public static final Comparator<PlayerInfo> PLAYER_ORDER = Comparator
            .comparingInt((PlayerInfo i) -> i.getGameMode() == GameType.SPECTATOR ? 1 : 0)
            .thenComparingInt(PlayerInfo::getTabListOrder)
            .thenComparing(TabListParser::teamName)
            .thenComparing(i -> i.getProfile().name(), String.CASE_INSENSITIVE_ORDER);

    public static List<RenderColumn> parse(Minecraft mc, Component footer) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return null;

        List<PlayerInfo> entries = new ArrayList<>(conn.getListedOnlinePlayers());
        if (entries.size() < EXPECTED_ENTRIES) {
            if (mc.player != null && mc.player.tickCount > 100 && hasServerLine(entries))
                ErrorReport.alert("E1512", "Compact Tab List", "SkyBlock tab list has " + entries.size() + " entries, " + EXPECTED_ENTRIES + " expected, the normal tab list is shown");
            return null;
        }
        entries.sort(PLAYER_ORDER);

        Map<Component, PlayerInfo> heads = new IdentityHashMap<>();
        List<ParsedTabColumn> columns = parseColumns(entries, heads);
        if (footer != null) columns.add(parseFooterAsColumn(footer));

        parseSections(columns);

        List<RenderColumn> rendered = new ArrayList<>();
        combineColumnsToRender(heads, columns, rendered);
        return rendered;
    }

    private static boolean hasServerLine(List<PlayerInfo> entries) {
        for (PlayerInfo info : entries) {
            Component name = info.getTabListDisplayName();
            if (name != null && name.getString().contains("Server: ")) return true;
        }
        return false;
    }

    private static List<ParsedTabColumn> parseColumns(List<PlayerInfo> entries, Map<Component, PlayerInfo> heads) {
        List<ParsedTabColumn> columns = new ArrayList<>();

        for (int entry = 0; entry < EXPECTED_ENTRIES; entry += ROWS_PER_COLUMN) {
            Component title = nameOf(entries.get(entry), heads);

            ParsedTabColumn column = columnWithTitle(columns, TabText.trimmed(title));
            if (column == null) {
                column = new ParsedTabColumn(title);
                columns.add(column);
            }

            for (int row = entry + 1, end = entry + ROWS_PER_COLUMN; row < end; row++) {
                column.addLine(nameOf(entries.get(row), heads));
            }
        }

        return columns;
    }

    private static ParsedTabColumn columnWithTitle(List<ParsedTabColumn> columns, String title) {
        for (ParsedTabColumn column : columns) {
            if (column.getTitleKey().equals(title)) return column;
        }
        return null;
    }

    private static ParsedTabColumn parseFooterAsColumn(Component footer) {
        ParsedTabColumn column = new ParsedTabColumn(OTHER_TITLE);

        List<Component> lines = TabText.splitLines(footer);
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            String plain = TabText.trimmed(line);

            if (plain.contains(ADVERTISEMENT)) continue;

            if (plain.startsWith("Active Effects")) {
                i = addActiveEffects(column, lines, i);
            } else if (plain.startsWith("Cookie Buff")) {
                i = addCookieBuff(column, lines, i);
            } else {
                addFooterLine(column, line, plain);
            }
        }

        return column;
    }

    private static int addActiveEffects(ParsedTabColumn column, List<Component> lines, int start) {
        column.addLine(lines.get(start));
        int end = blockEnd(lines, start);

        for (int i = start + 1; i < end; i++) {
            Component line = lines.get(i);
            String plain = TabText.trimmed(line);

            if (plain.startsWith("No effects active")) {
                column.addLine(TabText.indent(Component.literal("None").withStyle(ChatFormatting.GRAY)));
                break;
            }
            if (plain.contains("/effects") || (plain.startsWith("You have ") && plain.contains(" effect"))) continue;

            Matcher m = GOD_POTION.matcher(plain);
            column.addLine(TabText.indent(m.matches()
                    ? Component.empty()
                            .append(Component.literal("God Potion").withStyle(ChatFormatting.RED))
                            .append(": " + m.group("timer"))
                    : line));
        }

        return end - 1;
    }

    private static int addCookieBuff(ParsedTabColumn column, List<Component> lines, int start) {
        MutableComponent line = Component.empty().append(lines.get(start)).append(":");
        int end = blockEnd(lines, start);

        for (int i = start + 1; i < end; i++) {
            Component part = lines.get(i);
            if (TabText.trimmed(part).contains("Not active!")) {
                line.append(Component.literal(" Not Active").withStyle(ChatFormatting.GRAY));
                break;
            }
            line.append(" ").append(part);
        }

        column.addLine(line);
        return end - 1;
    }

    public static String cookieBuff(Component footer) {
        if (footer == null) return null;
        List<Component> lines = TabText.splitLines(footer);
        for (int i = 0; i < lines.size(); i++) {
            if (!TabText.trimmed(lines.get(i)).startsWith("Cookie Buff")) continue;
            if (i + 1 >= blockEnd(lines, i)) return null;
            String time = TabText.trimmed(lines.get(i + 1)).replaceAll("§.", "").trim();
            if (time.contains("Not active!")) return "Not Active";
            return time.isEmpty() ? null : time;
        }
        return null;
    }

    private static int blockEnd(List<Component> lines, int start) {
        int i = start + 1;
        while (i < lines.size() && !TabText.isBlank(lines.get(i)) && !TabText.isBold(lines.get(i))) i++;
        return i;
    }

    private static void addFooterLine(ParsedTabColumn column, Component line, String plain) {
        if (TabText.isBold(line)) {
            column.addLine(line);
            return;
        }

        Matcher m = UPGRADE.matcher(plain);
        if (m.matches()) {
            int offset = line.getString().indexOf(plain);
            column.addLine(TabText.indent(TabText.slice(line, offset + m.start("name"), offset + m.end("name"))));
            column.addLine(TabText.indent(TabText.slice(line, offset + m.start("time"), offset + m.end("time"))));
            return;
        }

        column.addLine(TabText.indent(line));
    }

    private static void parseSections(List<ParsedTabColumn> columns) {
        for (ParsedTabColumn column : columns) {
            ParsedTabSection current = null;
            for (Component line : column.getLines()) {
                if (TabText.isBlank(line)) {
                    current = null;
                    continue;
                }
                if (current == null) {
                    column.addSection(current = new ParsedTabSection());
                }
                current.addLine(line);
            }
        }
    }

    private static void combineColumnsToRender(Map<Component, PlayerInfo> heads,
                                               List<ParsedTabColumn> columns,
                                               List<RenderColumn> out) {
        int maxLines = Math.max(4, DataStore.settings.compactTabMaxLines);

        RenderColumn current = new RenderColumn();
        out.add(current);
        String lastTitle = null;

        for (ParsedTabColumn column : columns) {
            for (ParsedTabSection section : column.getSections()) {
                boolean needsTitle = !column.getTitleKey().equals(lastTitle);
                int sectionSize = needsTitle ? section.size() + 1 : section.size();
                boolean split = sectionSize >= maxLines / 2;
                int count = current.size();

                if (split ? count >= maxLines : count + sectionSize > maxLines) {
                    out.add(current = new RenderColumn());
                    count = 1;
                } else if (count > 0) {
                    current.addLine(BLANK);
                }

                if (needsTitle) {
                    lastTitle = column.getTitleKey();
                    current.addLine(new TabLine(column.getTitle(), TabLineType.TITLE));
                    count++;
                }

                for (Component line : section.getLines()) {
                    if (split && count >= maxLines) {
                        out.add(current = new RenderColumn());
                        count = 1;
                    }
                    current.addLine(new TabLine(line, TabLineType.TEXT, heads.get(line)));
                    count++;
                }
            }
        }
    }

    private static Component nameOf(PlayerInfo info, Map<Component, PlayerInfo> heads) {
        Component display = info.getTabListDisplayName();
        Component name = display != null ? display : Component.literal(info.getProfile().name());
        if (DataStore.settings.compactTabPlayerHeads && PLAYER.matcher(TabText.trimmed(name)).lookingAt()) {
            heads.put(name, info);
        }
        return name;
    }

    public static String teamName(PlayerInfo info) {
        PlayerTeam team = info != null ? info.getTeam() : null;
        return team != null ? team.getName() : "";
    }
}
