package com.system22.gui.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;

public final class TextInput {

    public String value;
    public int cursor, anchor;
    public final int maxLen;
    public final boolean multiline;
    public final boolean newlines;
    public float scroll;
    public long blink = System.currentTimeMillis();

    public TextInput(String value, int maxLen, boolean multiline, boolean newlines) {
        this.maxLen = maxLen;
        this.multiline = multiline;
        this.newlines = newlines;
        set(value);
    }

    public void set(String v) {
        value = v == null ? "" : v;
        if (value.length() > maxLen) value = value.substring(0, maxLen);
        cursor = anchor = value.length();
        scroll = 0f;
    }

    public boolean hasSel()  { return cursor != anchor; }
    public int selStart()    { return Math.min(cursor, anchor); }
    public int selEnd()      { return Math.max(cursor, anchor); }

    public void selectAll() { anchor = 0; cursor = value.length(); }

    public void selectWord(int i) {
        int a = Math.max(0, Math.min(value.length(), i)), b = a;
        while (a > 0 && !Character.isWhitespace(value.charAt(a - 1))) a--;
        while (b < value.length() && !Character.isWhitespace(value.charAt(b))) b++;
        anchor = a;
        cursor = b;
        touch();
    }

    private void touch() { blink = System.currentTimeMillis(); }

    public void insert(String s) {
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n') { if (newlines) clean.append(c); else clean.append(' '); }
            else if (c == '\r' || c == '\t') clean.append(' ');
            else if (c >= 32 && c != 127 && c != '§') clean.append(c);
        }
        int a = selStart(), b = selEnd();
        String ins = clean.toString();
        int room = maxLen - (value.length() - (b - a));
        if (room <= 0) return;
        if (ins.length() > room) ins = ins.substring(0, room);
        value = value.substring(0, a) + ins + value.substring(b);
        cursor = anchor = a + ins.length();
        touch();
    }

    private void deleteRange(int a, int b) {
        a = Math.max(0, a); b = Math.min(value.length(), b);
        if (a >= b) return;
        value = value.substring(0, a) + value.substring(b);
        cursor = anchor = a;
        touch();
    }

    private int wordLeft(int i) {
        while (i > 0 && value.charAt(i - 1) == ' ') i--;
        while (i > 0 && value.charAt(i - 1) != ' ') i--;
        return i;
    }

    private int wordRight(int i) {
        int n = value.length();
        while (i < n && value.charAt(i) == ' ') i++;
        while (i < n && value.charAt(i) != ' ') i++;
        return i;
    }

    private void move(int to, boolean shift) {
        cursor = Math.max(0, Math.min(value.length(), to));
        if (!shift) anchor = cursor;
        touch();
    }

    public boolean charTyped(CharacterEvent e) {
        if (!e.isAllowedChatCharacter()) return false;
        insert(e.codepointAsString());
        return true;
    }

    public boolean keyPressed(KeyEvent e) {
        var kb = Minecraft.getInstance().keyboardHandler;
        if (e.isSelectAll()) { selectAll(); touch(); return true; }
        if (e.isCopy())  { if (hasSel()) kb.setClipboard(value.substring(selStart(), selEnd())); return true; }
        if (e.isCut())   { if (hasSel()) { kb.setClipboard(value.substring(selStart(), selEnd())); deleteRange(selStart(), selEnd()); } return true; }
        if (e.isPaste()) { insert(kb.getClipboard()); return true; }
        boolean shift = e.hasShiftDown(), word = e.hasControlDown();
        switch (e.key()) {
            case InputConstants.KEY_BACKSPACE -> {
                if (hasSel()) deleteRange(selStart(), selEnd());
                else deleteRange(word ? wordLeft(cursor) : cursor - 1, cursor);
                return true;
            }
            case InputConstants.KEY_DELETE -> {
                if (hasSel()) deleteRange(selStart(), selEnd());
                else deleteRange(cursor, word ? wordRight(cursor) : cursor + 1);
                return true;
            }
            case InputConstants.KEY_LEFT -> {
                if (hasSel() && !shift) move(selStart(), false);
                else move(word ? wordLeft(cursor) : cursor - 1, shift);
                return true;
            }
            case InputConstants.KEY_RIGHT -> {
                if (hasSel() && !shift) move(selEnd(), false);
                else move(word ? wordRight(cursor) : cursor + 1, shift);
                return true;
            }
            case InputConstants.KEY_HOME -> { move(0, shift); return true; }
            case InputConstants.KEY_END  -> { move(value.length(), shift); return true; }
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (newlines && !e.hasShiftDown()) { insert("\n"); return true; }
                return false;
            }
            default -> { return false; }
        }
    }

    public void clickTo(int idx, boolean shift) { move(idx, shift); }

    public static List<int[]> wrap(String s, float maxW, UiText.Font f) {
        List<int[]> out = new ArrayList<>();
        int start = 0, n = s.length();
        while (start <= n) {
            int nl = s.indexOf('\n', start);
            int paraEnd = nl < 0 ? n : nl;
            int ls = start;
            if (ls == paraEnd) out.add(new int[]{ls, ls});
            while (ls < paraEnd) {
                int end = ls, lastSpace = -1;
                float w = 0f;
                while (end < paraEnd) {
                    float cw = UiText.width(String.valueOf(s.charAt(end)), f);
                    if (w + cw > maxW) break;
                    w += cw;
                    if (s.charAt(end) == ' ') lastSpace = end;
                    end++;
                }
                if (end < paraEnd && lastSpace >= ls) end = lastSpace + 1;
                if (end == ls) end = ls + 1;
                out.add(new int[]{ls, end});
                ls = end;
            }
            if (nl < 0) break;
            start = nl + 1;
            if (start == n) { out.add(new int[]{n, n}); break; }
        }
        if (out.isEmpty()) out.add(new int[]{0, 0});
        return out;
    }

    public int indexAt(String s, float x, UiText.Font f) {
        float w = 0f;
        for (int i = 0; i < s.length(); i++) {
            float cw = UiText.width(String.valueOf(s.charAt(i)), f);
            if (x < w + cw / 2f) return i;
            w += cw;
        }
        return s.length();
    }
}
