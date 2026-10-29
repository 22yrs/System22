package com.system22.feature.dungeon.splits;

import java.util.regex.Pattern;

public final class TerminalPatterns {

    public static final Pattern TERMINAL_PAT = Pattern.compile(
        "activated a terminal.*\\((\\d{1,3})/(\\d{1,3})\\)", Pattern.CASE_INSENSITIVE);
    public static final Pattern DEVICE_PAT   = Pattern.compile(
        "completed a device.*\\((\\d{1,3})/(\\d{1,3})\\)",   Pattern.CASE_INSENSITIVE);
    public static final Pattern LEVER_PAT    = Pattern.compile(
        "activated a lever.*\\((\\d{1,3})/(\\d{1,3})\\)",    Pattern.CASE_INSENSITIVE);

    private TerminalPatterns() {}
}
