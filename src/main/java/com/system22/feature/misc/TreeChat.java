package com.system22.feature.misc;

import com.system22.data.DataStore;
import com.system22.mixin.ChatComponentAccessor;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TreeChat {

    private static final String NUM = "\\d[\\d,]*(?:\\.\\d+)?";
    private static final Pattern SWEEP = Pattern.compile("Sweep Details: (" + NUM + ").? Sweep");
    private static final Pattern TOUGHNESS = Pattern.compile("\\s*.+ Tree Toughness: " + NUM + " (" + NUM + ") Logs");
    private static final Pattern PENALTY = Pattern.compile("\\s*[^:]+: -" + NUM + "% Sweep (" + NUM + ") Logs(?: .+)?");
    private static final int GREEN = 0x55FF55;
    private static final long GIFT_MS = 2000;

    private static String sweep;
    private static String logs;
    private static boolean inGift;
    private static long giftAt;

    public static void reset() {
        sweep = null;
        logs = null;
        inGift = false;
    }

    public static boolean shouldHide(Component message, String raw) {
        if (!DataStore.settings.compactTreeMessages) return false;
        String plain = ChatUtil.stripColor(raw).strip();
        if (inGift && PacketClock.ms() - giftAt > GIFT_MS) {
            inGift = false;
            ErrorReport.logOnce("E1035", "Compact Tree Messages", "a tree gift had no closing line");
        }
        if (inGift) {
            if (separator(plain)) {
                inGift = false;
                return true;
            }
            return plain.isEmpty() || plain.equals("BONUS GIFT")
                    || (plain.startsWith("You helped cut ") && plain.endsWith(" Tree."));
        }
        if (ChatUtil.isPlayerChat(plain)) return false;
        Matcher m = logsLine(raw);
        if (m != null) {
            logs = m.group(1);
            if (sweep != null && greenAt(message, m.start(1))) flush(true);
            return true;
        }
        if (sweep != null) flush(false);
        if (plain.startsWith("Sweep Details: ") && (m = SWEEP.matcher(plain)).matches()) {
            sweep = m.group(1);
            return true;
        }
        if (plain.equals("TREE GIFT")) {
            dropSeparator();
            inGift = true;
            giftAt = PacketClock.ms();
            return true;
        }
        return false;
    }

    private static Matcher logsLine(String raw) {
        if (raw.contains(" Tree Toughness: ")) {
            Matcher m = TOUGHNESS.matcher(raw);
            if (m.matches()) return m;
        }
        if (raw.contains("% Sweep ")) {
            Matcher m = PENALTY.matcher(raw);
            if (m.matches()) return m;
        }
        return null;
    }

    private static boolean greenAt(Component message, int index) {
        int[] pos = {0};
        return message.visit((style, text) -> {
            int end = pos[0] + text.length();
            if (index < end) {
                TextColor c = style.getColor();
                return Optional.of(c != null && c.getValue() == GREEN);
            }
            pos[0] = end;
            return Optional.<Boolean>empty();
        }, Style.EMPTY).orElse(false);
    }

    private static void flush(boolean green) {
        String s = sweep, l = logs;
        sweep = null;
        logs = null;
        if (l == null) {
            ErrorReport.logOnce("E1034", "Compact Tree Messages", "Sweep Details " + s + " had no Tree Toughness line");
            return;
        }
        if (!green) ErrorReport.logOnce("E1034", "Compact Tree Messages", "Sweep Details " + s + " ended without a green logs number");
        Component line = Component.literal(ChatUtil.prefix())
                .append(Component.literal("Sweep: " + s).withStyle(ChatFormatting.DARK_GREEN))
                .append(Component.literal(" -> ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(Double.parseDouble(l.replace(",", "")) + " logs").withStyle(ChatFormatting.GREEN));
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(line);
    }

    private static void dropSeparator() {
        Minecraft mc = Minecraft.getInstance();
        ChatComponentAccessor chat = (ChatComponentAccessor) mc.gui.hud.getChat();
        List<GuiMessage> all = chat.getAllMessages();
        if (all.isEmpty()) return;
        GuiMessage last = all.get(0);
        if (mc.gui.hud.getGuiTicks() - last.addedTime() > 5 || !separator(last.content().getString().strip())) return;
        all.remove(0);
        chat.getTrimmedMessages().removeIf(l -> l.parent() == last);
    }

    private static boolean separator(String s) {
        if (s.length() < 8) return false;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) != '▬') return false;
        return true;
    }

    private TreeChat() {}
}
