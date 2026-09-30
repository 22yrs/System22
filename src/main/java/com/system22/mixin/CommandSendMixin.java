package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.MouseLock;
import com.system22.util.ErrorReport;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class CommandSendMixin {

    @Inject(method = "sendCommand", at = @At("HEAD"))
    private void system22$onSendCommand(String command, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            MouseLock.onCommand(command);
        } catch (Throwable t) {
            ErrorReport.send("E401", "Mouse Lock", t);
        }
    }
}
