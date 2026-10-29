package com.system22.gui.ui;

import com.system22.feature.dungeon.M7BlockOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BlockTiles {

    public record Tile(TextureAtlasSprite sprite, int tint) {}

    public record Entry(String id, String name, String search) {}

    private static final Map<String, Tile> CACHE = new HashMap<>();
    private static List<Entry> all;

    private BlockTiles() {}

    public static List<Entry> all() {
        if (all == null) {
            List<Entry> out = new ArrayList<>();
            for (var key : BuiltInRegistries.BLOCK.keySet()) {
                Block b = BuiltInRegistries.BLOCK.getOptional(key).orElse(null);
                if (b == null || get(key.toString()) == null) continue;
                String name = b.getName().getString();
                out.add(new Entry(key.toString(), name, (name + " " + key).toLowerCase(java.util.Locale.ROOT)));
            }
            out.sort((x, y) -> {
                int c = String.CASE_INSENSITIVE_ORDER.compare(x.name(), y.name());
                return c != 0 ? c : Integer.compare(x.id().length(), y.id().length());
            });
            List<Entry> unique = new ArrayList<>();
            for (Entry e : out) if (unique.isEmpty() || !unique.get(unique.size() - 1).name().equals(e.name())) unique.add(e);
            all = unique;
        }
        return all;
    }

    public static String name(String id) {
        Block b = M7BlockOverlay.resolveBlockId(id);
        return b == null ? id : b.getName().getString();
    }

    private static Object modelSet;

    public static Tile get(String id) {
        Object set = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (set != modelSet) {
            modelSet = set;
            CACHE.clear();
        }
        if (CACHE.containsKey(id)) return CACHE.get(id);
        Tile t = lookup(id);
        CACHE.put(id, t);
        return t;
    }

    public static boolean draw(GuiGraphicsExtractor g, String id, int x, int y, int size, int alpha) {
        Tile t = get(id);
        if (t == null) return false;
        int tint = (Math.max(0, Math.min(255, alpha)) << 24) | (t.tint() & 0xFFFFFF);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, t.sprite(), x, y, size, size, tint);
        return true;
    }

    private static Tile lookup(String id) {
        Block block = M7BlockOverlay.resolveBlockId(id);
        if (block == null) return null;
        try {
            BlockState state = block.defaultBlockState();
            BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(42L), parts);
            for (BlockStateModelPart part : parts) {
                Tile t = fromQuads(state, part.getQuads(Direction.UP));
                if (t != null) return t;
            }
            for (BlockStateModelPart part : parts) {
                Tile t = fromQuads(state, part.getQuads(null));
                if (t != null) return t;
            }
            Material.Baked particle = model.particleMaterial();
            return particle == null || particle.sprite() == null ? null : new Tile(particle.sprite(), 0xFFFFFFFF);
        } catch (Throwable e) {
            return null;
        }
    }

    private static Tile fromQuads(BlockState state, List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            BakedQuad.MaterialInfo info = quad.materialInfo();
            if (info.sprite() == null) continue;
            int tint = 0xFFFFFFFF;
            if (info.isTinted()) {
                int c = Minecraft.getInstance().getBlockColors().getTintSource(state, info.tintIndex()).color(state);
                tint = 0xFF000000 | (c & 0x00FFFFFF);
            }
            return new Tile(info.sprite(), tint);
        }
        return null;
    }
}
