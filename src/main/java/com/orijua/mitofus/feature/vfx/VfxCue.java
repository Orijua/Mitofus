/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Optional;

/**
 * What one moment looks and sounds like: a client resource at {@code assets/<namespace>/vfx/<path>.json}. Layers draw
 * particles at points built from the event (see {@link Shape}); sounds play once per event and never scale with the
 * intensity setting. Counts are written for Medium, the default intensity, so the default settings draw them as written.
 */
public record VfxCue(List<Layer> layers, List<Sound> sounds) {
    public static final Codec<VfxCue> CODEC = RecordCodecBuilder.<VfxCue>create(instance -> instance.group(
            Layer.CODEC.listOf().optionalFieldOf("layers", List.of()).forGetter(VfxCue::layers),
            Sound.CODEC.listOf().optionalFieldOf("sound", List.of()).forGetter(VfxCue::sounds)
    ).apply(instance, VfxCue::new)).validate(cue -> cue.layers.isEmpty() && cue.sounds.isEmpty()
            ? DataResult.error(() -> "a cue needs at least one layer or one sound") : DataResult.success(cue));

    /** Where a layer's particles start. */
    public enum Shape implements StringRepresentable {
        /** At the event's position. */
        POINT("point"),
        /** {@code points} evenly spaced points along the direction, within the reach, never at either end. */
        LINE("line"),
        /** {@code points} evenly spaced points along the arc of the event's cone, at {@link #ARC_RADIUS} of the reach, in the layer's tilted plane. */
        ARC("arc"),
        /** {@code points} evenly spaced points on a level circle around the event's position, at {@link #ARC_RADIUS} of the reach. */
        RING("ring");

        /** Fraction of the reach where {@code arc} points lie: on the trail's band. */
        public static final double ARC_RADIUS = 0.85;

        public static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);
        private final String name;

        Shape(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * What a layer draws: particles, a slash trail, an impact frame on the screen, or a camera shake and hit-stop.
     * {@code screen} and {@code camera} layers play only for the player who acted.
     */
    public enum LayerType implements StringRepresentable {
        PARTICLES("particles"),
        TRAIL("trail"),
        SCREEN("screen"),
        CAMERA("camera"),
        /** Emits {@code particle} each tick on the moving entity the event names (a projectile) for up to {@code duration} ticks. */
        FOLLOW("follow");

        public static final Codec<LayerType> CODEC = StringRepresentable.fromEnum(LayerType::values);
        private final String name;

        LayerType(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * How a trail moves: a sweep across the cone (right to left, or mirrored), a straight thrust along the direction, or a
     * level ring around the event's position that expands to the reach ({@code ring}) or closes in from it ({@code ring_inward}).
     */
    public enum TrailStyle implements StringRepresentable {
        SWEEP("sweep"), SWEEP_MIRRORED("sweep_mirrored"), THRUST("thrust"), RING("ring"), RING_INWARD("ring_inward");

        public boolean ring() {
            return this == RING || this == RING_INWARD;
        }


        public static final Codec<TrailStyle> CODEC = StringRepresentable.fromEnum(TrailStyle::values);
        private final String name;

        TrailStyle(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * One layer of a cue.
     * <p>{@code particles}: each point draws {@code count} particles spread at random (gaussian) by {@code spread} blocks per
     * axis, with a random speed of about {@code speed}, as a vanilla particle packet does. {@code particle} is required.
     * <p>{@code trail}: a slash trail drawn from the strip sprite of the particle type {@code texture}, from {@code inner}
     * of the reach to the full reach, across the event's cone (or along its direction for a thrust); the head takes
     * {@code duration} ticks, then the tail follows in as many. {@code tilt} rolls the swing plane in degrees.
     * <p>{@code screen}: an impact frame over the acting player's screen, frames
     * {@code assets/<namespace>/textures/gui/vfx/<texture path>_<n>.png}, one per tick for {@code duration} ticks, with a
     * stepped flash. {@code camera}: see {@link Camera}.
     *
     * @param secondary      dropped at Low intensity
     * @param essentialCount drawn at every point whatever the intensity and visibility settings (0: not essential)
     */
    public record Layer(LayerType type, Optional<ParticleOptions> particle, Optional<ResourceLocation> texture, Shape shape,
                        int points, int count, List<Float> spread, float speed, float offsetY, boolean secondary,
                        int essentialCount, TrailStyle style, int duration, float inner, float tilt, Optional<Camera> camera) {
        public static final Codec<Layer> CODEC = RecordCodecBuilder.<Layer>create(instance -> instance.group(
                LayerType.CODEC.optionalFieldOf("type", LayerType.PARTICLES).forGetter(Layer::type),
                ParticleTypes.CODEC.optionalFieldOf("particle").forGetter(Layer::particle),
                ResourceLocation.CODEC.optionalFieldOf("texture").forGetter(Layer::texture),
                Shape.CODEC.optionalFieldOf("shape", Shape.POINT).forGetter(Layer::shape),
                Codec.intRange(1, 32).optionalFieldOf("points", 1).forGetter(Layer::points),
                Codec.intRange(1, 256).optionalFieldOf("count", 1).forGetter(Layer::count),
                Codec.floatRange(0, 8).listOf().optionalFieldOf("spread", List.of(0f, 0f, 0f)).forGetter(Layer::spread),
                Codec.floatRange(0, 4).optionalFieldOf("speed", 0f).forGetter(Layer::speed),
                Codec.floatRange(-4, 4).optionalFieldOf("offset_y", 0f).forGetter(Layer::offsetY),
                Codec.BOOL.optionalFieldOf("secondary", false).forGetter(Layer::secondary),
                Codec.intRange(0, 256).optionalFieldOf("essential_count", 0).forGetter(Layer::essentialCount),
                TrailStyle.CODEC.optionalFieldOf("style", TrailStyle.SWEEP).forGetter(Layer::style),
                Codec.intRange(1, 100).optionalFieldOf("duration", 4).forGetter(Layer::duration),
                Codec.floatRange(0, 0.95f).optionalFieldOf("inner", 0.55f).forGetter(Layer::inner),
                Codec.floatRange(-90, 90).optionalFieldOf("tilt", 0f).forGetter(Layer::tilt),
                Camera.CODEC.optionalFieldOf("camera").forGetter(Layer::camera)
        ).apply(instance, Layer::new)).validate(Layer::check);

        private static DataResult<Layer> check(Layer layer) {
            if (layer.spread.size() != 3) {
                return DataResult.error(() -> "spread needs three values (x, y, z)");
            }
            if (layer.essentialCount > layer.count) {
                return DataResult.error(() -> "essential_count cannot exceed count");
            }
            if ((layer.type == LayerType.PARTICLES || layer.type == LayerType.FOLLOW) && layer.particle.isEmpty()) {
                return DataResult.error(() -> "a particles layer needs a particle");
            }
            if ((layer.type == LayerType.TRAIL || layer.type == LayerType.SCREEN) && layer.texture.isEmpty()) {
                return DataResult.error(() -> "a " + layer.type.getSerializedName() + " layer needs a texture");
            }
            if (layer.type == LayerType.CAMERA && layer.camera.isEmpty()) {
                return DataResult.error(() -> "a camera layer needs a camera object");
            }
            return DataResult.success(layer);
        }
    }

    /**
     * A camera layer: a shake of {@code shake} degrees that dies out over {@code shakeTicks}, and a simulated hit-stop that
     * holds Mitofus particles and trails still for {@code hitStop} ticks. Only the acting player's camera; never gameplay.
     */
    public record Camera(float shake, int shakeTicks, int hitStop) {
        public static final Codec<Camera> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0, 4).optionalFieldOf("shake", 0f).forGetter(Camera::shake),
                Codec.intRange(0, 20).optionalFieldOf("shake_ticks", 4).forGetter(Camera::shakeTicks),
                Codec.intRange(0, 5).optionalFieldOf("hit_stop", 0).forGetter(Camera::hitStop)
        ).apply(instance, Camera::new));
    }

    /** A sound event played once at the event's position; {@code pitch} is one value or a [min, max] range. */
    public record Sound(ResourceLocation event, float volume, float pitchMin, float pitchMax) {
        private static final Codec<List<Float>> PITCH = Codec.either(Codec.floatRange(0.5f, 2f), Codec.floatRange(0.5f, 2f).listOf()
                        .validate(list -> list.isEmpty() || list.size() > 2
                                ? DataResult.error(() -> "pitch takes one value or [min, max]") : DataResult.success(list)))
                .xmap(either -> either.map(value -> List.of(value), list -> list), list -> list.size() == 1
                        ? Either.<Float, List<Float>>left(list.get(0)) : Either.<Float, List<Float>>right(list));

        public static final Codec<Sound> CODEC = RecordCodecBuilder.<Sound>create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("event").forGetter(Sound::event),
                Codec.floatRange(0, 4).optionalFieldOf("volume", 1f).forGetter(Sound::volume),
                PITCH.optionalFieldOf("pitch", List.of(1f)).forGetter(sound -> List.of(sound.pitchMin, sound.pitchMax))
        ).apply(instance, (event, volume, pitch) -> new Sound(event, volume, pitch.get(0), pitch.get(pitch.size() - 1))))
                .validate(sound -> sound.pitchMin > sound.pitchMax
                        ? DataResult.error(() -> "pitch range must be [min, max]") : DataResult.success(sound));
    }
}
