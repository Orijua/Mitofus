package com.orijua.mitofus.feature.weapon.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.orijua.mitofus.Mitofus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Banner pattern layers for the named shields, clipped to each shield's outline: the vanilla shield pattern mask
 * (textures/entity/shield/<pattern>.png) keeps only the pixels where the shield texture itself is drawn, so a round
 * rodela or heart-shaped adarga shows no pattern outside its plate. The Mitofus motifs are emblems rather than field
 * divisions, so instead of being cut they are shrunk (same proportions, finer pixels) until they sit whole inside the
 * plate's rim; vanilla patterns keep vanilla's clipping. Built once per shield texture and pattern, on the render thread,
 * and dropped on resource reload.
 */
public final class ShieldPatternTextures implements ResourceManagerReloadListener {
    public static final ShieldPatternTextures INSTANCE = new ShieldPatternTextures();

    private record Key(ResourceLocation shield, ResourceLocation pattern) {
    }

    private final Map<Key, Optional<ResourceLocation>> clipped = new HashMap<>();
    private int next;

    private ShieldPatternTextures() {
    }

    /** The clipped layer texture for this shield texture and pattern asset id, or empty if either image is missing. */
    public Optional<ResourceLocation> clipped(ResourceLocation shieldTexture, ResourceLocation patternAsset) {
        return clipped.computeIfAbsent(new Key(shieldTexture, patternAsset), this::build);
    }

    private Optional<ResourceLocation> build(Key key) {
        ResourceLocation patternTexture = key.pattern().withPath(path -> "textures/entity/shield/" + path + ".png");
        try (NativeImage shield = read(key.shield()); NativeImage pattern = read(patternTexture)) {
            if (shield == null || pattern == null) {
                return Optional.empty();
            }
            NativeImage layer = key.pattern().getNamespace().equals(Mitofus.MODID) ? fit(pattern, shield) : null;
            if (layer == null) {
                layer = clip(pattern, shield);
            }
            ResourceLocation id = Mitofus.id("shield_pattern/" + next++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(layer));
            return Optional.of(id);
        }
    }

    /** A copy of the pattern mask with every pixel cleared where the shield is see-through (sizes may differ). */
    static NativeImage clip(NativeImage pattern, NativeImage shield) {
        int width = pattern.getWidth();
        int height = pattern.getHeight();
        NativeImage layer = new NativeImage(width, height, true);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int shieldPixel = shield.getPixelRGBA(x * shield.getWidth() / width, y * shield.getHeight() / height);
                layer.setPixelRGBA(x, y, (shieldPixel >>> 24) == 0 ? 0 : pattern.getPixelRGBA(x, y));
            }
        }
        return layer;
    }

    /** Resolution of a fitted motif layer over its pattern mask, so a shrunk motif keeps every pixel of its drawing. */
    static final int FIT_RESOLUTION = 4;
    /** How far, in layer pixels (a quarter of a shield pixel each), a fitted motif stays inside the shield's outline. */
    private static final int FIT_INSET = 6;
    /** Vertical nudges, in mask pixels, tried at each size so a motif can also sit higher or lower on a tapered plate. */
    private static final double[] FIT_OFFSETS = {0, 0.5, -0.5, 1, -1, 1.5, -1.5, 2, -2, 2.5, -2.5, 3, -3};

    /**
     * The pattern's motif on the shield's front face, shrunk evenly from full size down to 40% in 5% steps until every
     * motif pixel lands at least {@link #FIT_INSET} inside the shield's outline, centred on the shield's plate. The layer
     * is {@link #FIT_RESOLUTION} times the mask's size. Null when the mask has no motif on the front face, the motif
     * already fits at full size away from the rim, or it does not fit at any size.
     */
    static NativeImage fit(NativeImage pattern, NativeImage shield) {
        int width = pattern.getWidth();
        int height = pattern.getHeight();
        int outWidth = width * FIT_RESOLUTION;
        int outHeight = height * FIT_RESOLUTION;
        // The vanilla shield plate's front face: u 1..13, v 1..23 of a 64x64 texture.
        int faceX0 = width / 64;
        int faceX1 = width * 13 / 64;
        int faceY0 = height / 64;
        int faceY1 = height * 23 / 64;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        for (int y = faceY0; y < faceY1; y++) {
            for (int x = faceX0; x < faceX1; x++) {
                if ((pattern.getPixelRGBA(x, y) >>> 24) != 0) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0 || fitsUnscaled(pattern, shield)) {
            return null;
        }
        int plateX0 = Integer.MAX_VALUE;
        int plateY0 = Integer.MAX_VALUE;
        int plateX1 = -1;
        int plateY1 = -1;
        for (int y = faceY0 * FIT_RESOLUTION; y < faceY1 * FIT_RESOLUTION; y++) {
            for (int x = faceX0 * FIT_RESOLUTION; x < faceX1 * FIT_RESOLUTION; x++) {
                if (opaque(shield, x, y, outWidth, outHeight)) {
                    plateX0 = Math.min(plateX0, x);
                    plateX1 = Math.max(plateX1, x + 1);
                    plateY0 = Math.min(plateY0, y);
                    plateY1 = Math.max(plateY1, y + 1);
                }
            }
        }
        if (plateX1 < 0) {
            return null;
        }
        double motifX = (minX + maxX + 1) / 2.0;
        double motifY = (minY + maxY + 1) / 2.0;
        double plateX = (plateX0 + plateX1) / 2.0 / FIT_RESOLUTION;
        double plateY = (plateY0 + plateY1) / 2.0 / FIT_RESOLUTION;
        for (int step = 20; step >= 8; step--) {
            double scale = step / 20.0;
            for (double offset : FIT_OFFSETS) {
                NativeImage layer = new NativeImage(outWidth, outHeight, true);
                if (draw(layer, pattern, shield, faceX0, faceX1, faceY0, faceY1, motifX, motifY, plateX, plateY + offset, scale)) {
                    return layer;
                }
                layer.close();
            }
        }
        return null;
    }

    /** Draws the motif scaled about its centre onto the plate centre; false as soon as a pixel would leave the plate. */
    private static boolean draw(NativeImage layer, NativeImage pattern, NativeImage shield, int faceX0, int faceX1, int faceY0,
                                int faceY1, double motifX, double motifY, double plateX, double plateY, double scale) {
        int outWidth = layer.getWidth();
        int outHeight = layer.getHeight();
        for (int y = faceY0 * FIT_RESOLUTION; y < faceY1 * FIT_RESOLUTION; y++) {
            for (int x = faceX0 * FIT_RESOLUTION; x < faceX1 * FIT_RESOLUTION; x++) {
                int u = (int) Math.floor(motifX + ((x + 0.5) / FIT_RESOLUTION - plateX) / scale);
                int v = (int) Math.floor(motifY + ((y + 0.5) / FIT_RESOLUTION - plateY) / scale);
                if (u < faceX0 || u >= faceX1 || v < faceY0 || v >= faceY1) {
                    continue;
                }
                int pixel = pattern.getPixelRGBA(u, v);
                if ((pixel >>> 24) == 0) {
                    continue;
                }
                if (!inside(shield, x, y, outWidth, outHeight)) {
                    return false;
                }
                layer.setPixelRGBA(x, y, pixel);
            }
        }
        return true;
    }

    /** True when the plain clip would already keep the whole motif, rim inset included: then nothing is resized. */
    private static boolean fitsUnscaled(NativeImage pattern, NativeImage shield) {
        int outWidth = pattern.getWidth() * FIT_RESOLUTION;
        int outHeight = pattern.getHeight() * FIT_RESOLUTION;
        for (int y = 0; y < outHeight; y++) {
            for (int x = 0; x < outWidth; x++) {
                if ((pattern.getPixelRGBA(x / FIT_RESOLUTION, y / FIT_RESOLUTION) >>> 24) != 0 && !inside(shield, x, y, outWidth, outHeight)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean inside(NativeImage shield, int x, int y, int width, int height) {
        return opaque(shield, x, y, width, height) && opaque(shield, x + FIT_INSET, y, width, height)
                && opaque(shield, x - FIT_INSET, y, width, height) && opaque(shield, x, y + FIT_INSET, width, height)
                && opaque(shield, x, y - FIT_INSET, width, height);
    }

    /** Whether the shield is drawn at layer pixel (x, y) of a width x height layer. */
    private static boolean opaque(NativeImage shield, int x, int y, int width, int height) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return false;
        }
        return (shield.getPixelRGBA(x * shield.getWidth() / width, y * shield.getHeight() / height) >>> 24) != 0;
    }

    private static NativeImage read(ResourceLocation texture) {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open()) {
            return NativeImage.read(in);
        } catch (IOException e) {
            Mitofus.LOGGER.warn("Could not read {} for a shield pattern", texture, e);
            return null;
        }
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        clipped.values().forEach(id -> id.ifPresent(Minecraft.getInstance().getTextureManager()::release));
        clipped.clear();
    }
}
