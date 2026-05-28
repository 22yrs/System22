package com.system22.feature.dungeon.splits;

import java.util.regex.Pattern;

public final class TerminalPatterns {

    public static final Pattern TERMINAL_PAT = Pattern.compile(
        "activated a terminal.*\\((\\d+)/(\\d+)\\)", Pattern.CASE_INSENSITIVE);
    public static final Pattern DEVICE_PAT   = Pattern.compile(
        "completed a device.*\\((\\d+)/(\\d+)\\)",   Pattern.CASE_INSENSITIVE);
    public static final Pattern LEVER_PAT    = Pattern.compile(
        "activated a lever.*\\((\\d+)/(\\d+)\\)",    Pattern.CASE_INSENSITIVE);

    private TerminalPatterns() {}
}
