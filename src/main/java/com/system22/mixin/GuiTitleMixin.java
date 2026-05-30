package com.system22.mixin;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiTitleMixin {

    @Inject(method = "setSubtitle", at = @At("HEAD"), cancellable = true)
    private void onSetSubtitle(Component component, CallbackInfo ci) {
        if (TerminalTracker.inGoldorPhase) {
            String text = component.getString();
            TerminalTracker.onSubtitle(text);
            TerminalSplits.onSubtitle(text);
            SimonSaysTracker.onSubtitle(text);
            if (DataStore.settings.terminalTracker) ci.cancel();
        }
    }

    @Inject(method = "setTitle", at = @At("HEAD"), cancellable = true)
    private void onSetTitle(Component component, CallbackInfo ci) {
        if (TerminalTracker.inGoldorPhase && DataStore.settings.terminalTracker) {
            ci.cancel();
        }
    }

    @Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
    private void onRenderTitle(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (TerminalTracker.inGoldorPhase && DataStore.settings.terminalTracker) {
            ci.cancel();
        }
    }
}
