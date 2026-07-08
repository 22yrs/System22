package com.system22.mixin;

import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.general.actionbar.ActionbarParser;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
public class ActionbarMixin {
    @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true, index = 1)
    private Component system22$parseActionbar(Component message) {
        if (message != null) SecretsDisplay.captureFrom(message.getString());
        return ActionbarParser.parse(SecretsDisplay.handleActionbar(message));
    }
}
