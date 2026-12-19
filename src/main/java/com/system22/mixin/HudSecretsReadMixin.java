package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = Hud.class, priority = 1)
public class HudSecretsReadMixin {

    @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true, index = 1)
    private Component system22$readSecrets(Component message) {
        if (!CoreLoader.isLoaded() || message == null) return message;
        if (!DataStore.settings.secretDisplay && !DataStore.settings.roomSecretsTimer && !DataStore.settings.partialSecretsMsg && DataStore.settings.mapRoomText == 0) return message;
        try {
            SecretsDisplay.captureFrom(message.getString());
        } catch (Throwable t) {
            ErrorReport.send("E928", "Secrets Display", t);
        }
        return message;
    }
}
