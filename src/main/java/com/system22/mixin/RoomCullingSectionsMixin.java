package com.system22.mixin;

import com.system22.feature.performance.RoomCulling;
import com.system22.util.ErrorReport;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(SectionOcclusionGraph.class)
public class RoomCullingSectionsMixin {

    @Inject(method = "addSectionsInFrustum", at = @At("RETURN"))
    private void system22$cullRoomSections(Frustum frustum, List<SectionRenderDispatcher.RenderSection> visible,
                                           List<SectionRenderDispatcher.RenderSection> nearby, CallbackInfo ci) {
        if (!RoomCulling.active) return;
        try {
            visible.removeIf(RoomCullingSectionsMixin::system22$culled);
            nearby.removeIf(RoomCullingSectionsMixin::system22$culled);
        } catch (Throwable t) {
            ErrorReport.send("E2022", "Dungeon Room Culling Sections", t);
        }
    }

    @Unique
    private static boolean system22$culled(SectionRenderDispatcher.RenderSection s) {
        long node = s.getSectionNode();
        return RoomCulling.cullSection(SectionPos.x(node), SectionPos.z(node));
    }
}
