package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.puzzles.SimonSaysTracker;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.general.actionbar.ActionbarParser;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Hud.class, priority = Integer.MAX_VALUE)
public class GuiMixin {

    @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true, index = 1)
    private Component system22$parseActionbar(Component message) {
        if (!CoreLoader.isLoaded() || message == null) return message;
        var st = DataStore.settings;
        if (!st.secretDisplay && !st.roomSecretsTimer && !st.actionbarParser) return message;
        try {
            String text = message.getString();
            Component out = SecretsDisplay.handleActionbar(message, text);
            return out == message ? ActionbarParser.parse(message, text) : out;
        } catch (Throwable t) {
            ErrorReport.send("E901", "Action Bar", t);
            return message;
        }
    }

    @Inject(method = "setSubtitle", at = @At("HEAD"), cancellable = true)
    private void onSetSubtitle(Component component, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            String text = component.getString();
            TerminalSplits.onSubtitle(text);
            SimonSaysTracker.onSubtitle(text);
            if (!TerminalTracker.inGoldorPhase) {
                if (DataStore.settings.terminalTracker && text.contains("The Core entrance is opening")) ci.cancel();
                return;
            }
            TerminalTracker.onSubtitle(text);
            if (DataStore.settings.terminalTracker) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E902", "Terminal and Simon Says Titles", t);
        }
    }

    @Inject(method = "setTitle", at = @At("HEAD"), cancellable = true)
    private void onSetTitle(Component component, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (TerminalTracker.inGoldorPhase && DataStore.settings.terminalTracker) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTitle", at = @At("HEAD"), cancellable = true)
    private void onRenderTitle(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (TerminalTracker.inGoldorPhase && DataStore.settings.terminalTracker) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "extractHearts", at = @At("HEAD"), argsOnly = true, index = 10)
    private int system22$zeroAbsorption(int absorption) {
        if (!CoreLoader.isLoaded()) return absorption;
        if (DataStore.settings.hideAbsorption) {
            return 0;
        }
        return absorption;
    }

    @Inject(method = "getVehicleMaxHearts", at = @At("HEAD"), cancellable = true)
    private void system22$hideMountHealth(LivingEntity vehicle, CallbackInfoReturnable<Integer> cir) {
        if (!CoreLoader.isLoaded()) return;
        if (DataStore.settings.hideMountHealth) cir.setReturnValue(0);
    }
}
