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
 * rodela or heart-shaped adarga shows no pattern outside its plate. Built once per shield texture and pattern, on the
 * render thread, and dropped on resource reload.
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
            NativeImage layer = clip(pattern, shield);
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
