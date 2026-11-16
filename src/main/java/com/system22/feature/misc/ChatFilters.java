package com.system22.feature.misc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class ChatFilters {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("System22").resolve("settings").resolve("chat_filters.json");

    private static final Pattern SPACES = Pattern.compile(" {2,}");

    private record Data(List<String> filters) {}

    private static List<String> filters = List.of();
    private static Pattern[] patterns = new Pattern[0];
    private static Set<String> blanks = Set.of();
    private static boolean deletedDirty;

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Data d = GSON.fromJson(Files.readString(FILE), Data.class);
                if (d != null && d.filters() != null) filters = d.filters().stream().filter(Objects::nonNull).toList();
            }
        } catch (Exception e) {
            DataStore.quarantine(FILE, e);
        }
        compile();
    }

    public static List<String> get() {
        return filters;
    }

    public static void set(List<String> list) {
        filters = List.copyOf(list);
        compile();
        String json = GSON.toJson(new Data(filters));
        Background.IO.execute(() -> {
            try {
                DataStore.writeAtomic(FILE, json);
            } catch (Exception e) {
                ErrorReport.send("E106", "Chat Filters Save", e);
            }
        });
    }

    public static boolean isValid(String regex) {
        try {
            Pattern.compile(spaces(regex));
            return true;
        } catch (PatternSyntaxException e) {
            return false;
        }
    }

    public static boolean shouldHide(String raw) {
        if (!DataStore.settings.chatFilters) return false;
        Pattern[] ps = patterns;
        Set<String> bs = blanks;
        boolean hideBlank = DataStore.settings.chatFiltersHideBlank;
        if (ps.length == 0 && bs.isEmpty() && !hideBlank) return false;
        String plain = ChatUtil.stripColor(raw);
        if (bs.contains(plain) || (hideBlank && plain.isBlank())) return hide();
        if (ps.length == 0) return false;
        String msg = spaces(plain);
        for (Pattern p : ps) if (p.matcher(msg).matches()) return hide();
        return false;
    }

    private static boolean hide() {
        DataStore.chatFiltersDeleted++;
        deletedDirty = true;
        return true;
    }

    public static void flushDeleted() {
        if (!deletedDirty) return;
        deletedDirty = false;
        DataStore.saveData();
    }

    private static void compile() {
        List<Pattern> out = new ArrayList<>(filters.size());
        List<String> blankOut = new ArrayList<>();
        for (String f : filters) {
            if (f.isBlank()) {
                if (!f.isEmpty()) blankOut.add(f);
                continue;
            }
            try {
                out.add(Pattern.compile(spaces(f)));
            } catch (PatternSyntaxException ignored) {}
        }
        patterns = out.toArray(new Pattern[0]);
        blanks = Set.copyOf(blankOut);
    }

    private static String spaces(String s) {
        return SPACES.matcher(s).replaceAll(" ").strip();
    }

    private ChatFilters() {}
}
