package com.orijua.mitofus.feature.equipment.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RatingIndicators;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The rating effect of the pieces from Epic up, instead of the enchantment glint: an aura around items ({@link RatingAura}), a
 * band of light that crosses the best and the enchanted ones, and a line of light on worn armor. The light moves pixel by
 * pixel and follows the player's glint strength and speed options. The item renderer mixin keeps here the item being drawn
 * ({@link #begin} and {@link #end}), because the methods where vanilla picks the glint do not know it. Render thread only.
 */
public final class RatingGlints {
    /** One pass of the light at vanilla's default glint speed; it crosses the piece in two fifths of it and then rests. */
    private static final int PERIOD_MILLIS = 3900;
    private static final float PASS = 2.5f;
    private static final int GLEAM_LENGTH = 128;
    private static final int WAVE_LENGTH = 64;
    private static final double DEFAULT_SPEED = 0.5;

    private static final Map<ResourceLocation, RenderType> GLEAMS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, RenderType> WAVES = new LinkedHashMap<>();
    /** In drawing order: the light needs the piece's own depth, so it goes before the aura. */
    private static final List<RenderType> TYPES = new ArrayList<>();

    static {
        for (ItemRating rating : ItemRating.values()) {
            for (boolean enchanted : new boolean[]{false, true}) {
                RatingIndicators.wave(rating, enchanted).ifPresent(texture -> WAVES.put(texture, waveType(texture)));
                RatingIndicators.gleam(rating, enchanted).ifPresent(texture -> GLEAMS.put(texture, gleamType(texture)));
            }
        }
        TYPES.addAll(WAVES.values());
        TYPES.addAll(GLEAMS.values());
        TYPES.add(RatingAura.SOLID);
        TYPES.add(RatingAura.FLAT);
    }

    /** The silhouettes of our shields, by texture. */
    private static final Map<ResourceLocation, int[]> PLATES = new HashMap<>();

    /** The rated item being drawn; {@code gleam} is null when no light crosses it. */
    public record Drawing(ItemRating rating, @Nullable RenderType gleam, boolean firstPerson, MultiBufferSource buffers) {
    }

    @Nullable
    private static Drawing current;
    /** The pose of the custom renderer at work, or null while a baked model is drawn. */
    @Nullable
    private static PoseStack.Pose customPose;
    /** Whether that renderer already drew its own aura. */
    private static boolean plateDrawn;

    private RatingGlints() {
    }

    /** Own buffers, after the vanilla ones: the effect only draws over what is already there. */
    public static void registerBuffers(RegisterRenderBuffersEvent event) {
        TYPES.forEach(event::registerRenderBuffer);
    }

    /** Draws the pending effects of the level, where vanilla draws its own glints: before water and glass. */
    public static void endBatches(MultiBufferSource.BufferSource buffers) {
        TYPES.forEach(buffers::endBatch);
    }

    /** Starts drawing {@code stack}; returns what {@link #end} needs, since a custom renderer may draw another item inside. */
    @Nullable
    public static Drawing begin(ItemStack stack, ItemDisplayContext context, MultiBufferSource buffers) {
        Drawing previous = current;
        current = !isCovered(context) ? null : RatingIndicators.aura(stack)
                .map(rating -> new Drawing(rating, RatingIndicators.gleam(rating, stack.hasFoil()).map(GLEAMS::get).orElse(null),
                        context.firstPerson(), buffers))
                .orElse(null);
        return previous;
    }

    public static void end(@Nullable Drawing previous) {
        current = previous;
    }

    /** Runs a custom item renderer (shields, tridents), whose vertices then carry the effect. */
    public static void custom(PoseStack poseStack, Runnable renderer) {
        PoseStack.Pose previous = customPose;
        boolean previousDrawn = plateDrawn;
        customPose = poseStack.last().copy();
        plateDrawn = false;
        try {
            renderer.run();
        } finally {
            customPose = previous;
            plateDrawn = previousDrawn;
        }
    }

    /**
     * For our own shields, whose plates are see-through outside their outline: draws the aura around the plate's silhouette
     * instead of a box around the model. Call it before asking for the buffer.
     */
    public static void plate(ResourceLocation texture) {
        if (current != null && customPose != null) {
            RatingAura.drawPlate(current, customPose, PLATES.computeIfAbsent(texture, RatingGlints::readPlate));
            plateDrawn = true;
        }
    }

    private static int[] readPlate(ResourceLocation texture) {
        try (InputStream file = Minecraft.getInstance().getResourceManager().open(texture); NativeImage image = NativeImage.read(file)) {
            return RatingAura.plate(image);
        } catch (IOException e) {
            Mitofus.LOGGER.warn("No aura for {}: its texture cannot be read", texture, e);
            return AuraPattern.rings((x, y) -> false);
        }
    }

    /** Where the piece's own vertices go, without the enchantment glint, or null when the vanilla rule applies. */
    @Nullable
    public static VertexConsumer foilBuffer(MultiBufferSource buffers, RenderType type) {
        if (current == null) {
            return null;
        }
        if (customPose == null) {
            return buffers.getBuffer(type);
        }
        VertexConsumer effect = RatingAura.around(current, customPose, !plateDrawn);
        return VertexMultiConsumer.create(effect, buffers.getBuffer(type));
    }

    /** Draws the aura of a baked model; returns where its quads go, with the light added when there is one. */
    public static VertexConsumer baked(BakedModel model, PoseStack poseStack, VertexConsumer piece) {
        if (current == null) {
            return piece;
        }
        RatingAura.Shape shape = RatingAura.shape(model);
        shape.draw(current, poseStack.last());
        return current.gleam == null ? piece
                : VertexMultiConsumer.create(shape.onItsPixels(current.buffers.getBuffer(current.gleam)), piece);
    }

    /** The light of a worn piece of armor, or null when the vanilla rule applies. */
    @Nullable
    public static RenderType armor(ItemStack stack) {
        return RatingIndicators.aura(stack).flatMap(rating -> RatingIndicators.wave(rating, stack.hasFoil())).map(WAVES::get).orElse(null);
    }

    /** The clock of the effect: real time at the player's glint speed. */
    static long millis() {
        return (long) (Util.getMillis() * (Minecraft.getInstance().options.glintSpeed().get() / DEFAULT_SPEED));
    }

    /** Windows and hands. Dropped and framed items keep the vanilla look. */
    private static boolean isCovered(ItemDisplayContext context) {
        return context == ItemDisplayContext.GUI || context.firstPerson()
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    private static RenderType gleamType(ResourceLocation texture) {
        return RenderType.create("mitofus_rating_gleam", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 1536,
                light(texture, RenderStateShard.RENDERTYPE_GLINT_SHADER, () -> new Matrix4f().translation(shift(GLEAM_LENGTH), 0, 0))
                        .createCompositeState(false));
    }

    private static RenderType waveType(ResourceLocation texture) {
        return RenderType.create("mitofus_rating_wave", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 1536,
                light(texture, RenderStateShard.RENDERTYPE_ARMOR_ENTITY_GLINT_SHADER, () -> new Matrix4f().translation(0, shift(WAVE_LENGTH), 0))
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .createCompositeState(false));
    }

    /** How far the texture has moved, in whole pixels, as a fraction of its length. */
    private static float shift(int length) {
        float passed = millis() % PERIOD_MILLIS / (float) PERIOD_MILLIS * PASS;
        return -Math.min(length - 1, (int) (passed * length)) / (float) length;
    }

    /** The state of the vanilla glint, with crisp pixels and our own movement. */
    private static RenderType.CompositeState.CompositeStateBuilder light(ResourceLocation texture, RenderStateShard.ShaderStateShard shader,
                                                                         Supplier<Matrix4f> movement) {
        return RenderType.CompositeState.builder()
                .setShaderState(shader)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .setCullState(RenderStateShard.NO_CULL)
                .setDepthTestState(RenderStateShard.EQUAL_DEPTH_TEST)
                .setTransparencyState(RenderStateShard.GLINT_TRANSPARENCY)
                .setTexturingState(new RenderStateShard.TexturingStateShard("mitofus_rating_light",
                        () -> RenderSystem.setTextureMatrix(movement.get()), RenderSystem::resetTextureMatrix));
    }
}
