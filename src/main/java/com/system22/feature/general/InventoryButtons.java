package com.system22.feature.general;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.croesus.CroesusIcons;
import com.system22.gui.ui.Theme;
import com.system22.mixin.ContainerScreenAccessor;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import com.system22.util.SmoothShapes;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class InventoryButtons {

    private InventoryButtons() {}

    public record Spot(String id, int x, int y) {}

    public record Icon(String item, String skyblock, String skin, String model, int color, boolean glow) {}

    public static final class Button {
        public final Spot spot;
        public final String name, command;
        public final Icon icon;
        private ItemStack stack;

        public Button(Spot spot, String name, String command, Icon icon) {
            this.spot = spot;
            this.name = name;
            this.command = command;
            this.icon = icon;
        }

        public ItemStack stack() {
            if (stack == null) stack = build(icon);
            return stack;
        }
    }

    public static final int SIZE = 18;
    private static final int REACH = 2;
    private static final int BOOK_REPLACES_BELOW = 379;
    public static final float R = 5.5f;

    private static final int[] DARK = {0xDE3D3D3E, 0xD8121214, 0x46000000};
    private static final int[] LIGHT = {0xB1F7F7F9, 0xA3F5F5F8, 0x2D000000};
    private static final int TOP = 0, MID = 1, SHADOW = 2;

    private static final int ARC = 6, POINTS = 4 * (ARC + 1);
    private static final float[] RIM_AT = {0f, 0.32f, 0.66f, 1f};
    private static final float[] RIM_ALPHA = {0.85f, 0.22f, 0.14f, 0.55f};

    public static final Map<String, Spot> SPOTS = spots();
    public static final List<Button> BUTTONS = new ArrayList<>();

    private static int pressed;

    private static Map<String, Spot> spots() {
        Map<String, Spot> m = new LinkedHashMap<>();
        put(m, "M0", 76, 7); put(m, "M1", 76, 25); put(m, "M2", 76, 43);
        put(m, "S0", 76, 61); put(m, "N0", 96, 61); put(m, "N1", 114, 61);
        put(m, "C0", 97, 17); put(m, "C1", 115, 17); put(m, "C2", 97, 35); put(m, "C3", 115, 35); put(m, "O0", 153, 27);
        put(m, "U0", 133, 7); put(m, "U1", 153, 7); put(m, "D0", 133, 61); put(m, "D1", 153, 61);
        for (int i = 0; i < 9; i++) put(m, "T" + i, 3 + 19 * i, -22);
        for (int i = 0; i < 8; i++) put(m, "L" + i, -22, 4 + 20 * i);
        for (int i = 0; i < 8; i++) put(m, "R" + i, 180, 4 + 20 * i);
        for (int i = 0; i < 9; i++) put(m, "B" + i, 3 + 19 * i, 170);
        return m;
    }

    private static void put(Map<String, Spot> m, String id, int x, int y) {
        m.put(id, new Spot(id, x, y));
    }

    public static void read(JsonObject o) {
        String id = string(o, "spot");
        try {
            Spot spot = SPOTS.get(id);
            if (spot == null) throw new IllegalArgumentException("unknown spot");
            JsonObject i = o.getAsJsonObject("icon");
            Icon icon = new Icon(string(i, "item"), string(i, "skyblock"), string(i, "skin"), string(i, "model"),
                    i.has("color") ? i.get("color").getAsInt() : -1, i.has("glow") && i.get("glow").getAsBoolean());
            Identifier item = Identifier.tryParse(icon.item);
            if (item == null || !BuiltInRegistries.ITEM.containsKey(item)) throw new IllegalArgumentException("unknown item " + icon.item);
            String command = string(o, "command").trim();
            if (command.startsWith("/")) command = command.substring(1).trim();
            BUTTONS.removeIf(b -> b.spot == spot);
            BUTTONS.add(new Button(spot, string(o, "name").trim(), command, icon));
        } catch (RuntimeException e) {
            ErrorReport.logOnce("E1538", "Inventory Button " + id, "skipped: " + e.getMessage());
            throw e;
        }
    }

    public static JsonObject write() {
        JsonArray list = new JsonArray();
        for (Button b : BUTTONS) {
            JsonObject o = new JsonObject(), i = new JsonObject();
            i.addProperty("item", b.icon.item);
            if (!b.icon.skyblock.isEmpty()) i.addProperty("skyblock", b.icon.skyblock);
            if (!b.icon.skin.isEmpty()) i.addProperty("skin", b.icon.skin);
            if (!b.icon.model.isEmpty()) i.addProperty("model", b.icon.model);
            if (b.icon.color >= 0) i.addProperty("color", b.icon.color);
            if (b.icon.glow) i.addProperty("glow", true);
            o.addProperty("spot", b.spot.id);
            o.addProperty("name", b.name);
            o.addProperty("command", b.command.isEmpty() ? "" : "/" + b.command);
            o.add("icon", i);
            list.add(o);
        }
        JsonObject out = new JsonObject();
        out.add("buttons", list);
        return out;
    }

    public static Button get(Spot spot) {
        for (Button b : BUTTONS) if (b.spot == spot) return b;
        return null;
    }

    private static String string(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : "";
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ErrorReport.run("E1536", "Inventory Buttons", () -> attach(screen)));
    }

    private static void attach(Screen screen) {
        if (!(screen instanceof InventoryScreen s)) return;
        pressed = 0;
        ScreenMouseEvents.allowMouseClick(screen).register((x, e) -> !taken(s, e, true));
        ScreenMouseEvents.allowMouseRelease(screen).register((x, e) -> !taken(s, e, false));
    }

    private static boolean taken(InventoryScreen s, MouseButtonEvent e, boolean press) {
        try {
            return press ? press(s, e) : release(s, e);
        } catch (Throwable t) {
            ErrorReport.send("E1536", "Inventory Buttons Click", t);
            return false;
        }
    }

    private static boolean press(InventoryScreen s, MouseButtonEvent e) {
        Button b = at(s, e.x(), e.y());
        if (b == null) return false;
        pressed |= 1 << e.button();
        if (e.button() == InputConstants.MOUSE_BUTTON_LEFT && s.getMenu().getCarried().isEmpty()) ErrorReport.run("E1537", "Inventory Button Command", () -> run(b.command));
        return true;
    }

    private static boolean release(InventoryScreen s, MouseButtonEvent e) {
        int bit = 1 << e.button();
        boolean ours = (pressed & bit) != 0;
        pressed &= ~bit;
        return ours || ((ContainerScreenAccessor) s).system22$quickCraftSlots().isEmpty() && at(s, e.x(), e.y()) != null;
    }

    private static void run(String command) {
        var conn = Minecraft.getInstance().getConnection();
        if (conn != null) conn.sendCommand(command);
    }

    private static boolean on() {
        return CoreLoader.isLoaded() && DataStore.settings.inventoryButtons && !BUTTONS.isEmpty() && (Location.skyBlockTab() || Location.inDungeon());
    }

    private static boolean bookOpen() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getRecipeBook().isOpen(RecipeBookType.CRAFTING);
    }

    private static boolean shown(Button b, Screen s, boolean book) {
        return !b.command.isEmpty() && !(book && (s.width < BOOK_REPLACES_BELOW || b.spot.x < 0));
    }

    private static Button at(InventoryScreen s, double mx, double my) {
        if (!on()) return null;
        ContainerScreenAccessor a = (ContainerScreenAccessor) s;
        int x = (int) Math.floor(mx) - a.system22$leftPos(), y = (int) Math.floor(my) - a.system22$topPos();
        boolean book = bookOpen();
        Button near = null;
        int best = Integer.MAX_VALUE;
        for (Button b : BUTTONS) {
            int l = x - b.spot.x, t = y - b.spot.y;
            if (l < -REACH || l >= SIZE + REACH || t < -REACH || t >= SIZE + REACH || !shown(b, s, book)) continue;
            if (l >= 0 && l < SIZE && t >= 0 && t < SIZE) return b;
            int d = Math.max(Math.max(-l, l - SIZE + 1), Math.max(-t, t - SIZE + 1));
            if (d < best) {
                best = d;
                near = b;
            }
        }
        if (near == null) return null;
        for (Slot slot : s.getMenu().slots) {
            if (slot.isActive() && x >= slot.x - 1 && x < slot.x + 17 && y >= slot.y - 1 && y < slot.y + 17) return null;
        }
        return near;
    }

    public static boolean coversTitle() {
        if (!on()) return false;
        for (Button b : BUTTONS) if (b.spot.id.equals("U0") && !b.command.isEmpty()) return true;
        return false;
    }

    public static boolean above(Screen s) {
        if (!(s instanceof InventoryScreen) || !on()) return false;
        boolean book = bookOpen();
        for (Button b : BUTTONS) if (b.spot.y < 0 && shown(b, s, book)) return true;
        return false;
    }

    public static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mx, int my) {
        if (!(screen instanceof InventoryScreen s) || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        ContainerScreenAccessor a = (ContainerScreenAccessor) s;
        Theme theme = Theme.current();
        float px = 1f / mc.getWindow().getGuiScale();
        boolean book = bookOpen();
        Button hover = s.getMenu().getCarried().isEmpty() ? at(s, mx, my) : null;
        for (Button b : BUTTONS) if (shown(b, s, book)) shadow(g, a.system22$leftPos() + b.spot.x, a.system22$topPos() + b.spot.y, px, theme);
        for (Button b : BUTTONS) {
            if (!shown(b, s, book)) continue;
            int x = a.system22$leftPos() + b.spot.x, y = a.system22$topPos() + b.spot.y;
            tile(g, x, y, px, theme, b == hover);
            g.item(b.stack(), x + 1, y + 1);
        }
        if (hover == null) return;
        Component command = Component.literal("/" + hover.command);
        g.setComponentTooltipForNextFrame(mc.font, hover.name.isEmpty() ? List.of(command)
                : List.of(Component.literal(hover.name), command.copy().withStyle(ChatFormatting.GRAY)), mx, my);
    }

    private static float inset(float px) {
        return Math.round(0.5f / px) * px;
    }

    public static void shadow(GuiGraphicsExtractor g, float x, float y, float px, Theme theme) {
        float in = inset(px), end = SIZE - in;
        SmoothShapes.halo(g, x + in, y + in, x + end, y + end, R, 2.5f, (theme.light ? LIGHT : DARK)[SHADOW]);
    }

    public static void tile(GuiGraphicsExtractor g, float x, float y, float px, Theme theme, boolean hover) {
        int[] c = theme.light ? LIGHT : DARK;
        float in = inset(px), size = SIZE - 2 * in;
        x += in;
        y += in;
        SmoothShapes.gradient(g, x, y, x + size, y + size, R, c[TOP], c[MID], false, 0.45f);
        SmoothShapes.gradient(g, x, y, x + size, y + size, R, 0x00FFFFFF, 0x0DFFFFFF, false);
        if (hover) SmoothShapes.stroke(g, x, y, x + size, y + size, R, 1f, theme.accent(0));
        else rim(g, x, y, size, px);
    }

    private static void rim(GuiGraphicsExtractor g, float x, float y, float size, float px) {
        float w = Math.max(1, Math.round(0.4f / px)) * px, in = px / 2f, r = R - in;
        float[] xs = new float[POINTS], ys = new float[POINTS];
        int[] cs = new int[POINTS];
        for (int corner = 0, n = 0; corner < 4; corner++) {
            float cx = corner == 1 || corner == 2 ? size - R : R, cy = corner >= 2 ? size - R : R;
            for (int i = 0; i <= ARC; i++, n++) {
                double t = Math.PI * (1 + corner * 0.5 + 0.5 * i / ARC);
                float lx = cx + r * (float) Math.cos(t), ly = cy + r * (float) Math.sin(t);
                xs[n] = x + lx;
                ys[n] = y + ly;
                cs[n] = Math.round(rimAlpha((lx + ly) / (2f * size)) * 255) << 24 | 0xFFFFFF;
            }
        }
        SmoothShapes.polyStroke(g, xs, ys, cs, POINTS, true, Math.max(0.001f, w - px));
    }

    private static float rimAlpha(float t) {
        int i = 0;
        while (i < RIM_AT.length - 2 && t > RIM_AT[i + 1]) i++;
        return RIM_ALPHA[i] + (RIM_ALPHA[i + 1] - RIM_ALPHA[i]) * (t - RIM_AT[i]) / (RIM_AT[i + 1] - RIM_AT[i]);
    }

    static ItemStack build(Icon icon) {
        ItemStack s = icon.skin.isEmpty() ? new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(icon.item))) : CroesusIcons.head(icon.skin);
        Identifier model = icon.model.isEmpty() ? null : Identifier.tryParse(icon.model);
        if (model != null && !(Minecraft.getInstance().getModelManager().getItemModel(model) instanceof MissingItemModel)) s.set(DataComponents.ITEM_MODEL, model);
        if (icon.color >= 0) s.set(DataComponents.DYED_COLOR, new DyedItemColor(icon.color));
        if (icon.glow) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }
}
