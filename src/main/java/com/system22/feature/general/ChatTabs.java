package com.system22.feature.general;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.feature.misc.IrcChat;
import com.system22.mixin.ChatComponentAccessor;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.regex.Pattern;

public final class ChatTabs {

    public enum Tab {
        ALL("All"),
        PARTY("Party"),
        GUILD("Guild"),
        PRIVATE("Private"),
        COOP("Co-op"),
        IRC("IRC");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private static final Tab[] TABS = Tab.values();
    private static final int LEFT = 4;
    private static final int GAP = 10;
    private static final int ABOVE = 3;
    private static final int BOX_H = 13;
    private static final int ON = 0xFFFFFFFF;
    private static final int OFF = 0xFF8A8A92;
    private static final int HISTORY = 100;

    private static final String RANK = "(?:\\[[^\\]]+] )?";
    private static final Pattern PRIVATE = Pattern.compile("^(?:From|To) " + RANK + "\\w{1,16}: ");
    private static final Pattern PARTY_EVENT = Pattern.compile(
        "^(?:" + RANK + "\\w{1,16} joined the party\\."
        + "|" + RANK + "\\w{1,16} has left the party\\."
        + "|You left the party\\."
        + "|" + RANK + "\\w{1,16} has been removed from the party\\."
        + "|Kicked " + RANK + "\\w{1,16} because they were offline\\."
        + "|" + RANK + "\\w{1,16} was removed from your party because they disconnected\\."
        + "|You have been kicked from the party by "
        + "|" + RANK + "\\w{1,16} has disbanded the party!"
        + "|The party was disbanded "
        + "|The party was transferred to "
        + "|" + RANK + "\\w{1,16} invited " + RANK + "\\w{1,16} to the party!"
        + "|" + RANK + "\\w{1,16} has invited you to join their party!"
        + "|You have joined " + RANK + "\\w{1,16}'s? party!"
        + "|The party invite "
        + "|" + RANK + "\\w{1,16} has (?:promoted|demoted) .* Party "
        + "|The party leader,? "
        + "|" + RANK + "\\w{1,16} has disconnected, they have "
        + "|You'll be partying with: "
        + "|Party Finder > )");

    private static Tab selected = Tab.ALL;
    private static Tab applied = Tab.ALL;
    private static boolean open;
    private static boolean rebuilding;
    private static int[] widths;
    private static GuiMessage lastMsg;
    private static Tab lastTab;
    private static final EnumMap<Tab, List<GuiMessage>> HIST = new EnumMap<>(Tab.class);
    private static final EnumMap<Tab, Integer> SCROLL = new EnumMap<>(Tab.class);

    private ChatTabs() {}

    private static boolean on() {
        return DataStore.settings.chatTabs;
    }

    private static boolean shown(Tab t) {
        if (t == Tab.COOP) return DataStore.settings.chatTabsCoop;
        if (t == Tab.IRC) return DataStore.settings.ircChat;
        return true;
    }

    public static boolean ircTyping() {
        return open && on() && selected == Tab.IRC && shown(Tab.IRC);
    }

    private static Tab effective() {
        return on() ? selected : Tab.ALL;
    }

    public static boolean shows(GuiMessage m) {
        if (rebuilding || applied == Tab.ALL) return true;
        return tabOf(m) == applied;
    }

    private static Tab tabOf(GuiMessage m) {
        if (m != lastMsg) {
            lastTab = channel(m.content().getString());
            lastMsg = m;
        }
        return lastTab;
    }

    public static void record(GuiMessage m) {
        if (!on()) return;
        Tab t = tabOf(m);
        if (t == Tab.ALL) return;
        List<GuiMessage> h = HIST.computeIfAbsent(t, k -> new ArrayList<>());
        h.addFirst(m);
        while (h.size() > HISTORY) h.removeLast();
    }

    public static void forget(GuiMessage m) {
        for (List<GuiMessage> h : HIST.values()) h.removeIf(x -> x == m);
    }

    public static void clear() {
        HIST.clear();
        SCROLL.clear();
        lastMsg = null;
    }

    public static List<GuiMessage> history() {
        return applied == Tab.ALL ? null : HIST.getOrDefault(applied, List.of());
    }

    public static void rebuilding(boolean v) {
        rebuilding = v;
    }

    public static void tick() {
        if (!shown(selected)) selected = Tab.ALL;
        if (effective() != applied) {
            applied = effective();
            refresh();
        }
    }

    static Tab channel(String raw) {
        String s = firstLine(ChatUtil.stripColor(raw));
        if (s.startsWith(IrcChat.LINE_PREFIX) || s.startsWith(IrcChat.BRIDGE_PREFIX)) return Tab.IRC;
        if (s.startsWith("Party > ") || s.startsWith("P > ")) return Tab.PARTY;
        if (s.startsWith("Guild > ") || s.startsWith("G > ") || s.startsWith("Officer > ") || s.startsWith("O > ")) return Tab.GUILD;
        if (s.startsWith("Co-op > ")) return Tab.COOP;
        if ((s.startsWith("From ") || s.startsWith("To ")) && PRIVATE.matcher(s).find()) return Tab.PRIVATE;
        if (s.contains("arty") && PARTY_EVENT.matcher(s).find()) return Tab.PARTY;
        return Tab.ALL;
    }

    private static String firstLine(String s) {
        int start = 0, n = s.length();
        while (start < n) {
            int end = s.indexOf('\n', start);
            if (end < 0) end = n;
            int a = start, b = end;
            while (a < b && s.charAt(a) <= ' ') a++;
            while (b > a && s.charAt(b - 1) <= ' ') b--;
            if (a < b && !separator(s, a, b)) return s.substring(a, b);
            start = end + 1;
        }
        return "";
    }

    private static boolean separator(String s, int a, int b) {
        for (int i = a; i < b; i++) {
            char c = s.charAt(i);
            if (c != '-' && c != '=' && c != '▬' && c > ' ') return false;
        }
        return true;
    }

    public static void onOpen() {
        if (on()) open = true;
    }

    public static void onClose() {
        open = false;
    }

    private static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) mc.gui.hud.getChat().rescaleChat();
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (!open || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        Font f = mc.font;
        int[] w = widths(f);
        int top = boxTop(mc, g.guiHeight());
        int x = LEFT;
        for (int i = 0; i < TABS.length; i++) {
            Tab t = TABS[i];
            if (!shown(t)) continue;
            boolean sel = t == selected;
            g.text(f, t.label, x, top + 2, sel ? ON : OFF, true);
            if (sel) g.fill(x, top + BOX_H - 1, x + w[i] - 1, top + BOX_H, ON);
            x += w[i] - 1 + GAP;
        }
    }

    public static boolean click(double mx, double my, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !open || !on()) return false;
        Minecraft mc = Minecraft.getInstance();
        int[] w = widths(mc.font);
        int top = boxTop(mc, mc.getWindow().getGuiScaledHeight());
        if (my < top || my >= top + BOX_H) return false;
        int x = LEFT;
        for (int i = 0; i < TABS.length; i++) {
            if (!shown(TABS[i])) continue;
            int r = x + w[i] - 1;
            if (mx >= x - GAP / 2.0 && mx < r + GAP / 2.0) {
                select(TABS[i]);
                return true;
            }
            x = r + GAP;
        }
        return false;
    }

    private static void select(Tab t) {
        if (t == selected) return;
        Minecraft mc = Minecraft.getInstance();
        ChatComponent chat = mc.gui.hud.getChat();
        SCROLL.put(selected, ((ChatComponentAccessor) chat).getChatScrollbarPos());
        selected = t;
        applied = effective();
        chat.rescaleChat();
        int back = SCROLL.getOrDefault(t, 0);
        if (back > 0) chat.scrollChat(back);
    }

    private static int[] widths(Font f) {
        int[] w = widths;
        if (w != null) return w;
        w = new int[TABS.length];
        for (int i = 0; i < TABS.length; i++) w[i] = f.width(TABS[i].label);
        return widths = w;
    }

    private static int boxTop(Minecraft mc, int guiHeight) {
        ChatComponent chat = mc.gui.hud.getChat();
        ChatComponentAccessor acc = (ChatComponentAccessor) chat;
        float scale = mc.options.chatScale().get().floatValue();
        int lineH = (int) (9.0 * (mc.options.chatLineSpacing().get() + 1.0));
        int bottom = Mth.floor((guiHeight - 40) / scale);
        int n = Math.max(0, Math.min(acc.getTrimmedMessages().size() - acc.getChatScrollbarPos(), chat.getLinesPerPage()));
        int chatTop = Mth.floor((bottom - n * lineH) * scale);
        return chatTop - ABOVE - BOX_H;
    }
}
