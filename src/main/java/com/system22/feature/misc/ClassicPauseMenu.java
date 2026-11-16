package com.system22.feature.misc;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.util.CommonLinks;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class ClassicPauseMenu {

    private static final int FULL = 204;
    private static final int HALF = 98;

    private ClassicPauseMenu() {}

    public record Built(List<AbstractWidget> widgets, Button disconnect) {}

    public static Built build(PauseScreen screen, Optional<? extends Holder<Dialog>> custom) {
        Minecraft mc = Minecraft.getInstance();
        GridLayout grid = new GridLayout();
        grid.defaultCellSetting().padding(4, 4, 4, 0);
        GridLayout.RowHelper rows = grid.createRowHelper(2);

        rows.addChild(Button.builder(Component.translatable("menu.returnToGame"), b -> {
            mc.gui.setScreen(null);
            mc.mouseHandler.grabMouse();
        }).width(FULL).build(), 2, grid.newCellSettings().paddingTop(50));

        if (mc.player != null) {
            rows.addChild(open(mc, Component.translatable("gui.advancements"),
                () -> new AdvancementsScreen(mc.player.connection.getAdvancements(), screen)));
            rows.addChild(open(mc, Component.translatable("gui.stats"),
                () -> new StatsScreen(screen, mc.player.getStats())));
        }

        if (custom.isEmpty()) {
            addFeedbackButtons(screen, rows);
        } else {
            Button mods = modMenuButton(mc, screen);
            rows.addChild(mods != null ? mods : open(mc, Component.translatable("menu.feedback"), () -> new FeedbackScreen(screen)));
            Holder<Dialog> dialog = custom.get();
            rows.addChild(Button.builder(dialog.value().common().computeExternalTitle(),
                    b -> mc.player.connection.showDialog(dialog, screen))
                .width(HALF)
                .tooltip(Tooltip.create(Component.translatable("menu.custom_options.tooltip")))
                .build());
        }

        rows.addChild(open(mc, Component.translatable("menu.options"), () -> new OptionsScreen(screen, mc.options)));
        if (mc.hasSingleplayerServer() && mc.level != null) {
            rows.addChild(open(mc, Component.translatable("options.worldOptions.button"),
                () -> new WorldOptionsScreen(screen, mc.level)));
        } else {
            rows.addChild(open(mc, Component.translatable("menu.playerReporting"), () -> new SocialInteractionsScreen(screen)));
        }

        Button disconnect = rows.addChild(Button.builder(CommonComponents.disconnectButtonLabel(mc.isLocalServer()), b -> {
            b.active = false;
            mc.getReportingContext().draftReportHandled(mc, screen,
                () -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
        }).width(FULL).build(), 2);

        grid.arrangeElements();
        FrameLayout.alignInRectangle(grid, 0, 0, screen.width, screen.height, 0.5f, 0.25f);
        List<AbstractWidget> widgets = new ArrayList<>();
        grid.visitWidgets(widgets::add);
        return new Built(widgets, disconnect);
    }

    private static void addFeedbackButtons(Screen screen, GridLayout.RowHelper rows) {
        rows.addChild(link(screen, Component.translatable("menu.sendFeedback"),
            SharedConstants.getCurrentVersion().stable() ? CommonLinks.RELEASE_FEEDBACK : CommonLinks.SNAPSHOT_FEEDBACK));
        Button bugs = rows.addChild(link(screen, Component.translatable("menu.reportBugs"), CommonLinks.SNAPSHOT_BUGS_FEEDBACK));
        bugs.active = !SharedConstants.getCurrentVersion().dataVersion().isSideSeries();
    }

    private static Button modMenuButton(Minecraft mc, Screen screen) {
        if (!FabricLoader.getInstance().isModLoaded("modmenu")) return null;
        try {
            Constructor<?> ctor = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen").getConstructor(Screen.class);
            return open(mc, Component.literal("Mod Menu"), () -> {
                try {
                    return (Screen) ctor.newInstance(screen);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (Throwable t) {
            return null;
        }
    }

    private static Button open(Minecraft mc, Component text, Supplier<Screen> target) {
        return Button.builder(text, b -> mc.gui.setScreen(target.get())).width(HALF).build();
    }

    private static Button link(Screen screen, Component text, java.net.URI uri) {
        return Button.builder(text, ConfirmLinkScreen.confirmLink(screen, uri)).width(HALF).build();
    }

    private static final class FeedbackScreen extends Screen {
        private final Screen parent;

        FeedbackScreen(Screen parent) {
            super(Component.translatable("menu.feedback.title"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            GridLayout grid = new GridLayout();
            grid.defaultCellSetting().padding(4, 4, 4, 0);
            GridLayout.RowHelper rows = grid.createRowHelper(2);
            rows.addChild(new StringWidget(FULL, 9, title, font), 2, grid.newCellSettings().paddingTop(50).alignHorizontallyCenter());
            addFeedbackButtons(this, rows);
            rows.addChild(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).width(FULL).build(), 2);
            grid.arrangeElements();
            FrameLayout.alignInRectangle(grid, 0, 0, width, height, 0.5f, 0.25f);
            grid.visitWidgets(this::addRenderableWidget);
        }

        @Override
        public void onClose() {
            minecraft.gui.setScreen(parent);
        }
    }
}
