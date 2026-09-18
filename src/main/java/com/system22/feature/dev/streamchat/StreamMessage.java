package com.system22.feature.dev.streamchat;

import java.util.List;

public record StreamMessage(Platform platform,
                            String author,
                            int nameColor,
                            List<Segment> segments) {

    public enum Platform { TWITCH, YOUTUBE }

    public record Segment(String text, EmoteStore.Emote emote) {
        public static Segment text(String s)              { return new Segment(s, null); }
        public static Segment emote(EmoteStore.Emote e)   { return new Segment(e.name(), e); }
        public boolean isEmote()                          { return emote != null; }
    }
}
