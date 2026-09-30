package com.system22.feature.dev.streamchat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StreamChatConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("System22").resolve("settings").resolve("streamchat.json");

    public boolean enabled = false;

    public boolean twitchEnabled = false;
    public String  twitchChannel = "";

    public boolean youtubeEnabled = false;
    public String  youtubeVideo  = "";

    public String twitchPrefix  = "\u00a7d[T]";
    public String youtubePrefix = "\u00a7c[YT]";
    public boolean showPrefix     = true;
    public boolean useAuthorColor = true;
    public int  defaultNameColor = 0xFF55FFFF;
    public int  messageColor     = 0xFFE6E6E6;

    public boolean showEmotes    = true;
    public boolean animateEmotes = true;
    public boolean use7tv        = true;
    public boolean useBttv       = true;
    public boolean useFfz        = true;
    public boolean useTwitchEmotes = true;
    public float emoteScale = 1.15f;

    public int  rateLimitPerSecond = 8;
    public boolean hideCommands = true;
    public List<String> blockedUsers = new ArrayList<>();

    public boolean filterProfanity = false;
    public List<String> extraBlockedWords = new ArrayList<>();
    public List<String> extraFilteredWords = new ArrayList<>();

    private static StreamChatConfig instance;

    public static StreamChatConfig get() {
        if (instance == null) load();
        return instance;
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                String json = Files.readString(FILE);
                instance = GSON.fromJson(json, StreamChatConfig.class);
            }
        } catch (Exception e) {
            DataStore.quarantine(FILE, e);
        }
        if (instance == null) instance = new StreamChatConfig();
        if (instance.blockedUsers == null)       instance.blockedUsers = new ArrayList<>();
        if (instance.extraBlockedWords == null)  instance.extraBlockedWords = new ArrayList<>();
        if (instance.extraFilteredWords == null) instance.extraFilteredWords = new ArrayList<>();
    }

    public static void save() {
        if (instance == null) return;
        String json = GSON.toJson(instance);
        Background.IO.execute(() -> {
            try {
                DataStore.writeAtomic(FILE, json);
            } catch (Exception t) {
                ErrorReport.send("E506", "Stream Chat Settings Save", t);
            }
        });
    }

    public boolean isBlocked(String login) {
        if (login == null) return false;
        String l = login.toLowerCase(Locale.ROOT);
        for (String b : blockedUsers) if (b != null && b.equalsIgnoreCase(l)) return true;
        return false;
    }
}
