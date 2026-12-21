package com.orijua.mitofus.feature.equipment.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RatingIndicators;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The rating glints: the vanilla enchantment glint with our textures, one render type per texture. Vanilla chooses the glint in
 * static methods that do not know the item, so the item renderer mixin keeps here the glint of the item being drawn
 * ({@link #begin} and {@link #end}). Render thread only.
 */
public final class RatingGlints {
    /**
     * Brightness against the vanilla glint of the same surface, on top of the player's glint strength option. Our streaks are
     * about as bright as the vanilla item glint and several times brighter than the vanilla armor one.
     */
    private static final float ITEM_STRENGTH = 0.8f;
    private static final float ARMOR_STRENGTH = 0.4f;

    private static final Map<ResourceLocation, RenderType> ITEM = new LinkedHashMap<>();
    private static final Map<ResourceLocation, RenderType> ARMOR = new LinkedHashMap<>();

    static {
        for (ItemRating rating : ItemRating.values()) {
            for (boolean enchanted : new boolean[]{false, true}) {
                RatingIndicators.glint(rating, enchanted).ifPresent(texture -> {
                    ITEM.put(texture, itemType(texture));
                    ARMOR.put(texture, armorType(texture));
                });
            }
        }
    }

    @Nullable
    private static RenderType current;

    private RatingGlints() {
    }

    /** Own buffers, after the vanilla ones: a glint only draws over what is already there. */
    public static void registerBuffers(RegisterRenderBuffersEvent event) {
        ARMOR.values().forEach(event::registerRenderBuffer);
        ITEM.values().forEach(event::registerRenderBuffer);
    }

    /** Draws the pending glints of the level, where vanilla draws its own: before water and glass. */
    public static void endBatches(MultiBufferSource.BufferSource buffers) {
        ARMOR.values().forEach(buffers::endBatch);
        ITEM.values().forEach(buffers::endBatch);
    }

    /** Starts drawing {@code stack}; returns what {@link #end} needs, since a custom renderer may draw another item inside. */
    @Nullable
    public static RenderType begin(ItemStack stack, ItemDisplayContext context) {
        RenderType previous = current;
        current = isCovered(context) ? RatingIndicators.glint(stack).map(ITEM::get).orElse(null) : null;
        return previous;
    }

    public static void end(@Nullable RenderType previous) {
        current = previous;
    }

    /** The glint of the item being drawn, or null when the vanilla rule applies. */
    @Nullable
    public static RenderType current() {
        return current;
    }

    /** The glint of a worn piece of armor, or null when the vanilla rule applies. */
    @Nullable
    public static RenderType armor(ItemStack stack) {
        return RatingIndicators.glint(stack).map(ARMOR::get).orElse(null);
    }

    /** Windows and hands. Dropped and framed items keep the vanilla look. */
    private static boolean isCovered(ItemDisplayContext context) {
        return context == ItemDisplayContext.GUI || context.firstPerson()
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    /** {@link RenderType#glint()} with another texture. */
    private static RenderType itemType(ResourceLocation texture) {
        return RenderType.create("mitofus_rating_glint", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 1536,
                state(texture, RenderStateShard.RENDERTYPE_GLINT_SHADER, RenderStateShard.GLINT_TEXTURING, ITEM_STRENGTH)
                        .createCompositeState(false));
    }

    /** {@link RenderType#armorEntityGlint()} with another texture. */
    private static RenderType armorType(ResourceLocation texture) {
        return RenderType.create("mitofus_rating_armor_glint", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 1536,
                state(texture, RenderStateShard.RENDERTYPE_ARMOR_ENTITY_GLINT_SHADER, RenderStateShard.ENTITY_GLINT_TEXTURING, ARMOR_STRENGTH)
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .createCompositeState(false));
    }

    private static RenderType.CompositeState.CompositeStateBuilder state(ResourceLocation texture, RenderStateShard.ShaderStateShard shader,
                                                                         RenderStateShard.TexturingStateShard scroll, float strength) {
        return RenderType.CompositeState.builder()
                .setShaderState(shader)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .setCullState(RenderStateShard.NO_CULL)
                .setDepthTestState(RenderStateShard.EQUAL_DEPTH_TEST)
                .setTransparencyState(RenderStateShard.GLINT_TRANSPARENCY)
                .setTexturingState(dimmed(scroll, strength));
    }

    /** The vanilla scrolling, with the glint strength lowered only while this type draws. */
    private static RenderStateShard.TexturingStateShard dimmed(RenderStateShard.TexturingStateShard scroll, float strength) {
        float[] before = new float[1];
        return new RenderStateShard.TexturingStateShard("mitofus_rating_glint_texturing", () -> {
            scroll.setupRenderState();
            before[0] = RenderSystem.getShaderGlintAlpha();
            RenderSystem.setShaderGlintAlpha(before[0] * strength);
        }, () -> {
            RenderSystem.setShaderGlintAlpha(before[0]);
            scroll.clearRenderState();
        });
    }
}
