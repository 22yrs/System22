package com.system22.util;

import net.minecraft.client.gui.GuiGraphics;

/** Scale-in-from-center open animation. Mirrors SettingsScreen's exp-smoothed scale. */
public class OpenAnim {
    private float v = 0.85f;
    private long lastNs = 0L;

    public void reset() { v = 0.85f; lastNs = 0L; }

    /** Advance the animation and return the current scale factor. */
    public float tick() {
        long now = System.nanoTime();
        float dt = (lastNs == 0L) ? 0.016f
                : Math.max(0.001f, Math.min(0.05f, (now - lastNs) / 1_000_000_000f));
        lastNs = now;
        v += (1.0f - v) * (1.0f - (float) Math.exp(-14.0f * dt));
        return v;
    }

    /** Push a scale-from-center transform onto the pose stack. Pair with {@link #pop}. */
    public void push(GuiGraphics g, float cx, float cy) {
        float s = tick();
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(cx, cy);
        pose.scale(s, s);
        pose.translate(-cx, -cy);
    }

    public void pop(GuiGraphics g) { g.pose().popMatrix(); }
}
