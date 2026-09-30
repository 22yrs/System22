package com.system22.mixin;

import com.system22.util.PacketClock;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public class PacketArrivalMixin {

    @Unique private long system22$arrival;
    @Unique private int system22$arrivalTicks;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void system22$stamp(CallbackInfo ci) {
        system22$arrival = PacketClock.nanos();
        system22$arrivalTicks = PacketClock.ticksNow();
    }

    @Inject(method = "handle", at = @At("HEAD"))
    private void system22$begin(CallbackInfo ci) {
        if (Minecraft.getInstance().isSameThread()) PacketClock.begin(system22$arrival, system22$arrivalTicks);
    }

    @Inject(method = "handle", at = @At("RETURN"))
    private void system22$end(CallbackInfo ci) {
        if (Minecraft.getInstance().isSameThread()) PacketClock.end();
    }
}
