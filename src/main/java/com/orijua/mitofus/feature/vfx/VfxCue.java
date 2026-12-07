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
        LINE("line");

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

    /** The only layer type so far; the trail arrives with the second step of the visual effects standard. */
    public enum LayerType implements StringRepresentable {
        PARTICLES("particles");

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
     * A group of particles. Each point draws {@code count} particles spread at random (gaussian) by {@code spread} blocks
     * per axis, with a random speed of about {@code speed}, as a vanilla particle packet does.
     *
     * @param secondary      dropped at Low intensity
     * @param essentialCount drawn at every point whatever the intensity and visibility settings (0: not essential)
     */
    public record Layer(LayerType type, ParticleOptions particle, Shape shape, int points, int count, List<Float> spread,
                        float speed, float offsetY, boolean secondary, int essentialCount) {
        public static final Codec<Layer> CODEC = RecordCodecBuilder.<Layer>create(instance -> instance.group(
                LayerType.CODEC.optionalFieldOf("type", LayerType.PARTICLES).forGetter(Layer::type),
                ParticleTypes.CODEC.fieldOf("particle").forGetter(Layer::particle),
                Shape.CODEC.optionalFieldOf("shape", Shape.POINT).forGetter(Layer::shape),
                Codec.intRange(1, 32).optionalFieldOf("points", 1).forGetter(Layer::points),
                Codec.intRange(1, 256).optionalFieldOf("count", 1).forGetter(Layer::count),
                Codec.floatRange(0, 8).listOf().optionalFieldOf("spread", List.of(0f, 0f, 0f)).forGetter(Layer::spread),
                Codec.floatRange(0, 4).optionalFieldOf("speed", 0f).forGetter(Layer::speed),
                Codec.floatRange(-4, 4).optionalFieldOf("offset_y", 0f).forGetter(Layer::offsetY),
                Codec.BOOL.optionalFieldOf("secondary", false).forGetter(Layer::secondary),
                Codec.intRange(0, 256).optionalFieldOf("essential_count", 0).forGetter(Layer::essentialCount)
        ).apply(instance, Layer::new)).validate(layer -> layer.spread.size() != 3
                ? DataResult.error(() -> "spread needs three values (x, y, z)")
                : layer.essentialCount > layer.count
                ? DataResult.error(() -> "essential_count cannot exceed count")
                : DataResult.success(layer));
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
