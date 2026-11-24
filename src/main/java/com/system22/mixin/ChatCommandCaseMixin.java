package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.CommandCase;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatScreen.class)
public class ChatCommandCaseMixin {

    @ModifyVariable(method = "handleChatInput", at = @At("HEAD"), argsOnly = true)
    private String system22$commandCase(String msg) {
        if (!CoreLoader.isLoaded()) return msg;
        try {
            return CommandCase.fix(msg);
        } catch (Throwable t) {
            ErrorReport.send("E1932", "Command Case", t);
            return msg;
        }
    }
}
