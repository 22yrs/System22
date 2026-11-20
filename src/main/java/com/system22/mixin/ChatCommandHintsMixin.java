package com.system22.mixin;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.dev.LegitToggle;
import com.system22.feature.misc.partycommands.ChatCommandHints;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(CommandSuggestions.class)
public abstract class ChatCommandHintsMixin {

    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private EditBox input;
    @Shadow private CompletableFuture<Suggestions> pendingSuggestions;
    @Shadow private boolean allowSuggestions;
    @Shadow private boolean keepSuggestions;

    @Shadow public abstract void showSuggestions(boolean immediateNarration);

    @Inject(method = "showSuggestions", at = @At("HEAD"))
    private void system22$hideLegitToggle(boolean immediateNarration, CallbackInfo ci) {
        if (pendingSuggestions == null || !pendingSuggestions.isDone() || !CoreLoader.isLoaded() || !LegitToggle.on() || !DevMode.isActive()) return;
        try {
            Suggestions s = pendingSuggestions.join();
            List<Suggestion> kept = s.getList().stream().filter(x -> !x.getText().equalsIgnoreCase("togglelegit")).toList();
            if (kept.size() != s.getList().size()) pendingSuggestions = CompletableFuture.completedFuture(new Suggestions(s.getRange(), kept));
        } catch (Throwable t) {
            ErrorReport.send("E513", "Hide Toggle Legit Suggestion", t);
        }
    }

    @Inject(method = "updateCommandInfo", at = @At("TAIL"))
    private void system22$chatCommandHints(CallbackInfo ci) {
        if (keepSuggestions || !CoreLoader.isLoaded() || !DataStore.settings.chatCommands) return;
        try {
            String text = input.getValue();
            if (input.getCursorPosition() != text.length()) return;
            ChatCommandHints.Hint h = ChatCommandHints.of(text);
            if (h == null) return;
            input.setSuggestion(h.ghost());
            pendingSuggestions = CompletableFuture.completedFuture(h.suggestions());
            if (!h.suggestions().isEmpty() && allowSuggestions && minecraft.options.autoSuggestions().get()) showSuggestions(false);
        } catch (Throwable t) {
            ErrorReport.send("E432", "Chat Command Hints", t);
        }
    }
}
