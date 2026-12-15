package com.system22.feature.dev.streamchat;

import com.mojang.blaze3d.platform.NativeImage;
import com.system22.util.ErrorReport;
import org.lwjgl.stb.STBImageResize;
import org.lwjgl.system.MemoryUtil;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class GifDecoder {

    private GifDecoder() {}

    private static final int MAX_FRAMES = 160;

    private static final int TARGET_HEIGHT = 32;

    public record Result(int width, int height, List<NativeImage> frames, List<Integer> delaysMs) {}

    public static Result decode(byte[] bytes) throws Exception {
        return decode(bytes, Integer.MAX_VALUE, TARGET_HEIGHT, 0);
    }

    public static Result decode(byte[] bytes, int maxW, int maxH, long budget) throws Exception {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
        if (!readers.hasNext()) return null;
        ImageReader reader = readers.next();
        List<NativeImage> frames = new ArrayList<>();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(in, false, false);
            int count = reader.getNumImages(true);
            if (count <= 0) return null;

            int[] screen = readScreenSize(reader);
            int w = screen[0], h = screen[1];
            BufferedImage firstFrame = null;
            if (w <= 0 || h <= 0) {
                firstFrame = reader.read(0);
                w = firstFrame.getWidth();
                h = firstFrame.getHeight();
            }

            BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = canvas.createGraphics();

            List<Integer> delays = new ArrayList<>();
            BufferedImage previous = null;

            double s = Math.min(1.0, Math.min(maxW / (double) w, maxH / (double) h));
            long one = 4L * Math.max(1, Math.round(w * s)) * Math.max(1, Math.round(h * s));
            int k = budget <= 0 ? 1 : (int) Math.max(1, Math.ceil(one * (double) count / budget));
            int limit = budget <= 0 ? Math.min(count, MAX_FRAMES) : count;
            for (int i = 0; i < limit; i++) {
                BufferedImage frame = (i == 0 && firstFrame != null) ? firstFrame : reader.read(i);
                int[] meta = readFrameMeta(reader, i);
                int left = meta[0], top = meta[1], delayCs = meta[2], disposal = meta[3];

                if (disposal == DISPOSE_PREVIOUS) previous = copy(canvas);

                g.drawImage(frame, left, top, null);
                int ms = delayCs <= (budget > 0 ? 1 : 0) ? 100 : delayCs * 10;
                if (i % k == 0) {
                    frames.add(budget > 0 ? frame(canvas, maxW, maxH) : toNativeImage(downscale(canvas, maxW, maxH)));
                    delays.add(ms);
                } else {
                    delays.set(delays.size() - 1, delays.get(delays.size() - 1) + ms);
                }

                if (disposal == DISPOSE_BACKGROUND) {
                    var old = g.getComposite();
                    g.setComposite(AlphaComposite.Clear);
                    g.fillRect(left, top, frame.getWidth(), frame.getHeight());
                    g.setComposite(old);
                } else if (disposal == DISPOSE_PREVIOUS && previous != null) {
                    var old = g.getComposite();
                    g.setComposite(AlphaComposite.Src);
                    g.drawImage(previous, 0, 0, null);
                    g.setComposite(old);
                }
            }
            g.dispose();
            NativeImage first = frames.get(0);
            return new Result(first.getWidth(), first.getHeight(), frames, delays);
        } catch (Throwable t) {
            int made = frames.size();
            for (NativeImage f : frames) f.close();
            frames.clear();
            if (made > 0 && budget <= 0) ErrorReport.logOnce("E1731", "Animated Emote Decode", "GIF broke after " + made + " frames, " + made + " freed | " + t);
            throw t;
        } finally {
            reader.dispose();
        }
    }

    private static final int DISPOSE_BACKGROUND = 2;
    private static final int DISPOSE_PREVIOUS   = 3;

    private static int[] readScreenSize(ImageReader reader) {
        try {
            IIOMetadata meta = reader.getStreamMetadata();
            if (meta == null) return new int[]{ 0, 0 };
            Node root = meta.getAsTree("javax_imageio_gif_stream_1.0");
            Node lsd = findChild(root, "LogicalScreenDescriptor");
            if (lsd == null) return new int[]{ 0, 0 };
            return new int[]{
                    attrInt(lsd, "logicalScreenWidth", 0),
                    attrInt(lsd, "logicalScreenHeight", 0)
            };
        } catch (Exception e) {
            return new int[]{ 0, 0 };
        }
    }

    private static int[] readFrameMeta(ImageReader reader, int index) {
        int left = 0, top = 0, delay = 0, disposal = 0;
        try {
            IIOMetadata meta = reader.getImageMetadata(index);
            Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
            Node desc = findChild(root, "ImageDescriptor");
            if (desc != null) {
                left = attrInt(desc, "imageLeftPosition", 0);
                top  = attrInt(desc, "imageTopPosition", 0);
            }
            Node gce = findChild(root, "GraphicControlExtension");
            if (gce != null) {
                delay = attrInt(gce, "delayTime", 0);
                String d = attrStr(gce, "disposalMethod");
                if ("restoreToBackgroundColor".equals(d)) disposal = DISPOSE_BACKGROUND;
                else if ("restoreToPrevious".equals(d))   disposal = DISPOSE_PREVIOUS;
            }
        } catch (Exception t) {
            ErrorReport.send("E503", "Animated Emotes", t);
        }
        return new int[]{ left, top, delay, disposal };
    }

    private static Node findChild(Node parent, String name) {
        if (parent == null) return null;
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (name.equals(n.getNodeName())) return n;
        }
        return null;
    }

    private static String attrStr(Node n, String name) {
        var attrs = n.getAttributes();
        if (attrs == null) return null;
        Node a = attrs.getNamedItem(name);
        return a == null ? null : a.getNodeValue();
    }

    private static int attrInt(Node n, String name, int fallback) {
        String s = attrStr(n, name);
        if (s == null) return fallback;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return fallback; }
    }

    private static BufferedImage copy(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static BufferedImage downscale(BufferedImage src, int maxW, int maxH) {
        double s = Math.min(maxW / (double) src.getWidth(), maxH / (double) src.getHeight());
        if (s >= 1.0) return src;
        int w = Math.max(1, (int) Math.round(src.getWidth() * s));
        int h = Math.max(1, (int) Math.round(src.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static NativeImage frame(BufferedImage src, int maxW, int maxH) {
        NativeImage full = new NativeImage(src.getWidth(), src.getHeight(), false);
        int[] px = ((DataBufferInt) src.getRaster().getDataBuffer()).getData();
        MemoryUtil.memIntBuffer(full.getPointer(), px.length).put(px);
        NativeImage out = shrink(full, maxW, maxH);
        int[] argb = out.getPixelsABGR();
        for (int i = 0; i < argb.length; i++) out.setPixel(i % out.getWidth(), i / out.getWidth(), argb[i]);
        return out;
    }

    public static NativeImage shrink(NativeImage src, int maxW, int maxH) {
        int w = src.getWidth(), h = src.getHeight();
        double s = Math.min(maxW / (double) w, maxH / (double) h);
        if (s >= 1.0) return src;
        try (src) {
            NativeImage out = new NativeImage(Math.max(1, (int) Math.round(w * s)), Math.max(1, (int) Math.round(h * s)), false);
            STBImageResize.nstbir_resize(src.getPointer(), w, h, 0, out.getPointer(), out.getWidth(), out.getHeight(), 0,
                    STBImageResize.STBIR_RGBA, STBImageResize.STBIR_TYPE_UINT8, STBImageResize.STBIR_EDGE_CLAMP, STBImageResize.STBIR_FILTER_BOX);
            return out;
        }
    }

    private static NativeImage toNativeImage(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        NativeImage img = new NativeImage(w, h, false);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            src.getRGB(0, y, w, 1, row, 0, w);
            for (int x = 0; x < w; x++) {
                img.setPixel(x, y, row[x]);
            }
        }
        return img;
    }
}
