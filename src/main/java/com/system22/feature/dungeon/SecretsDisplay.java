package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.RoomData;
import com.system22.util.ColorUtil;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-room secrets display (e.g. "1/4").
 *
 * The "§7X/Y Secrets" action bar already carries the current room's count, so it's the source of
 * truth; {@link #captureFrom} (fed by SecretsActionBarMixin) parses it. At render time the current
 * room's {@link RoomData} total is cross-referenced to reject a stale count left over from a room
 * transition; if room data isn't resolved yet, the action bar value is trusted. A freshness timeout
 * hides the display once the bar stops reporting secrets.
 *
 * Text supports &lt;found&gt;, &lt;total&gt; and &lt;color&gt; (the configurable per-completion colour)
 * plus &amp;-style codes incl. &amp;#RRGGBB, rendered via {@link CosmeticTextReplacer}.
 */
public final class SecretsDisplay {

    private SecretsDisplay() {}

    private static final Pattern COUNT_RE = Pattern.compile("(\\d+)\\s*/\\s*(\\d+)\\s+Secrets");
    /** Strips the secrets segment from the bar, tolerating interleaved colour codes. */
    private static final Pattern STRIP_RE = Pattern.compile(
        "\\s*(?:§[0-9a-fk-orA-FK-OR])*\\d+(?:§[0-9a-fk-orA-FK-OR])*\\s*/\\s*(?:§[0-9a-fk-orA-FK-OR])*\\d+\\s+Secrets");

    /** Hide the display this long after the bar stops reporting secrets. */
    private static final long FRESH_MS = 1500L;

    private static volatile int  found     = -1;
    private static volatile int  parsedMax = -1;
    private static volatile long lastSeen  = 0L;

    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.secretDisplay) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui || mc.player == null) return;
            render(g, mc);
        });
    }

    public static void onWorldChange() {
        found = -1;
        parsedMax = -1;
        lastSeen = 0L;
    }

    /**
     * Strips the secrets segment from the action bar for "Hide on Action Bar" when the Actionbar
     * Customizer isn't running (it performs the same strip itself when it is). Called from
     * ActionbarMixin. Capture happens separately at the packet level (SecretsActionBarMixin).
     */
    public static Component handleActionbar(Component msg) {
        if (!DataStore.settings.secretDisplay || msg == null) return msg;
        if (DataStore.settings.actionbarParser) return msg;
        if (!DataStore.settings.abHideSecrets)  return msg;
        String s = msg.getString();
        String stripped = STRIP_RE.matcher(s).replaceFirst("");
        return stripped.equals(s) ? msg : Component.literal(stripped);
    }

    /** Packet-level capture entry (see SecretsActionBarMixin). */
    public static void captureFrom(String text) {
        if (!DataStore.settings.secretDisplay || text == null || text.indexOf("Secrets") < 0) return;
        Matcher m = COUNT_RE.matcher(ColorUtil.stripColors(text));
        if (m.find()) {
            try {
                found     = Integer.parseInt(m.group(1));
                parsedMax = Integer.parseInt(m.group(2));
                lastSeen  = System.currentTimeMillis();
            } catch (NumberFormatException ignored) {
            }
        }
    }

    /** Secret total of the room the player is standing in, or -1 if unknown. */
    private static int currentRoomTotal() {
        Room.Tile t = DungeonMap.roomPlayerIn();
        if (t == null) return -1;
        Room r = t.getOwner();
        if (r == null) return -1;
        RoomData data = r.getData();
        return data == null ? -1 : data.getSecrets();
    }

    /** The configured colour for the current completion, as an {@code &#RRGGBB} token. */
    private static String colorHexFor(int f, int total) {
        int argb;
        if (total <= 0)         argb = DataStore.settings.secretColorLow;
        else if (f >= total)    argb = DataStore.settings.secretColorFull;
        else if (f * 2 < total) argb = DataStore.settings.secretColorLow;
        else                    argb = DataStore.settings.secretColorMid;
        return String.format("&#%06X", argb & 0xFFFFFF);
    }

    /** Build the styled component, substituting tokens and applying & / &#RRGGBB colours. */
    private static Component build(int f, int total) {
        String raw = DataStore.settings.secretDisplayText;
        if (raw == null || raw.isEmpty()) raw = "<color><found>&f/&a<total>";
        String text = raw.replace("<color>", colorHexFor(f, total))
                         .replace("<found>", Integer.toString(f))
                         .replace("<total>", Integer.toString(total));
        return CosmeticTextReplacer.buildComponent(text);
    }

    private static void render(GuiGraphics g, Minecraft mc) {
        int f = found, pmax = parsedMax;
        if (f < 0 || pmax < 0) return;
        if (System.currentTimeMillis() - lastSeen > FRESH_MS) return;

        int total = currentRoomTotal();
        if (total > 0) {
            if (pmax != total) return;
        } else {
            total = pmax;
        }

        GuiUtil.drawScaledComponent(g, mc, build(Math.min(f, total), total),
            DataStore.secretsX, DataStore.secretsY, DataStore.secretsScale, true);
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        GuiUtil.drawScaledComponent(g, mc, build(3, 4),
            DataStore.secretsX, DataStore.secretsY, DataStore.secretsScale, true);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(build(3, 4));
    }
}
