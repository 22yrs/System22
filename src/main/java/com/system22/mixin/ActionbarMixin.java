// credit to devonian (https://github.com/Synnerz/Devonian) for the actionbar parsing approach
package com.system22.mixin;

import com.system22.feature.general.actionbar.ActionbarParser;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
public class ActionbarMixin {
    @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
    private Component system22$parseActionbar(Component message) {
        return ActionbarParser.parse(message);
    }
}
