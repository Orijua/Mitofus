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
public record VfxCue(List<Layer> layers, List<Sound> sounds, Optional<Aura> aura, Optional<Sequence> sequence,
                     Optional<ResourceLocation> pose, int heldLookTicks, Optional<Lean> lean) {
    public static final Codec<VfxCue> CODEC = RecordCodecBuilder.<VfxCue>create(instance -> instance.group(
            Layer.CODEC.listOf().optionalFieldOf("layers", List.of()).forGetter(VfxCue::layers),
            Sound.CODEC.listOf().optionalFieldOf("sound", List.of()).forGetter(VfxCue::sounds),
            Aura.CODEC.optionalFieldOf("aura").forGetter(VfxCue::aura),
            Sequence.CODEC.optionalFieldOf("sequence").forGetter(VfxCue::sequence),
            // A body pose of the acting player, played only by clients with the optional Player Animation Library.
            ResourceLocation.CODEC.optionalFieldOf("pose").forGetter(VfxCue::pose),
            // Ticks the acting entity's main-hand item shows its cast look (item property mitofus:casting); 0 = none.
            Codec.intRange(0, 40).optionalFieldOf("held_look_ticks", 0).forGetter(VfxCue::heldLookTicks),
            // The hit reaction of the entity the event names.
            Lean.CODEC.optionalFieldOf("lean").forGetter(VfxCue::lean)
    ).apply(instance, VfxCue::new)).validate(VfxCue::validate);

    /** A cue played once per event. */
    public VfxCue(List<Layer> layers, List<Sound> sounds) {
        this(layers, sounds, Optional.empty(), Optional.empty(), Optional.empty(), 0, Optional.empty());
    }

    public VfxCue(List<Layer> layers, List<Sound> sounds, Optional<Aura> aura, Optional<Sequence> sequence, Optional<ResourceLocation> pose) {
        this(layers, sounds, aura, sequence, pose, 0, Optional.empty());
    }

    private static DataResult<VfxCue> validate(VfxCue cue) {
        if (cue.layers.isEmpty() && cue.sounds.isEmpty() && cue.aura.isEmpty() && cue.sequence.isEmpty()
                && cue.pose.isEmpty() && cue.heldLookTicks == 0 && cue.lean.isEmpty()) {
            return DataResult.error(() -> "a cue needs at least one layer, one sound, an aura, a sequence, a pose, a held look or a lean");
        }
        if (cue.aura.isPresent() && cue.aura.get().firstPerson().stream().anyMatch(index -> index >= cue.layers.size())) {
            return DataResult.error(() -> "aura first_person names a layer the cue does not have");
        }
        return DataResult.success(cue);
    }

    /**
     * Makes the cue a hit reaction: the model of the entity the event names leans {@code degrees} around its feet, away
     * from the attacker and to their left, and settles with a small rebound within {@code ticks}. {@code squash} is the
     * fraction of its height it loses at the peak. The hit reaction setting turns the whole cue off.
     */
    public record Lean(float degrees, float squash, int ticks) {
        public static final Codec<Lean> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0, 45).fieldOf("degrees").forGetter(Lean::degrees),
                Codec.floatRange(0, 0.5f).optionalFieldOf("squash", 0f).forGetter(Lean::squash),
                Codec.intRange(1, 40).fieldOf("ticks").forGetter(Lean::ticks)
        ).apply(instance, Lean::new));
    }

    /**
     * Makes the cue a short timeline on the acting entity: each beat plays another cue {@code at} a tick, once or
     * {@code every} so many ticks {@code until} a tick, from the entity's feet and following it. {@code reach} sizes the
     * beat's rings. With {@code camera}, your own sequence also turns your view to the front third person and holds you
     * still for {@code ticks} (the transformation of a form); moving, attacking or being hit ends that early.
     * The entity's form aura waits for the last beat. If the entity is in the air, in water or riding when it starts,
     * only the last beat plays.
     */
    public record Sequence(int ticks, boolean camera, List<Beat> beats) {
        public static final Codec<Sequence> CODEC = RecordCodecBuilder.<Sequence>create(instance -> instance.group(
                Codec.intRange(1, 200).optionalFieldOf("ticks", 40).forGetter(Sequence::ticks),
                Codec.BOOL.optionalFieldOf("camera", false).forGetter(Sequence::camera),
                Beat.CODEC.listOf().fieldOf("beats").forGetter(Sequence::beats)
        ).apply(instance, Sequence::new)).validate(sequence -> sequence.beats.isEmpty()
                ? DataResult.error(() -> "a sequence needs at least one beat")
                : sequence.beats.stream().anyMatch(beat -> beat.at >= sequence.ticks)
                ? DataResult.error(() -> "a beat starts after the sequence ends") : DataResult.success(sequence));

        /** The tick of the last beat to start: the burst, after which the aura shows. */
        public int lastBeat() {
            return beats.stream().mapToInt(Beat::at).max().orElse(0);
        }
    }

    /** One beat of a {@link Sequence}: {@code cue} at tick {@code at}, again {@code every} ticks while the tick is below {@code until} (0 = once). */
    public record Beat(int at, ResourceLocation cue, int every, int until, float reach) {
        public static final Codec<Beat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 200).optionalFieldOf("at", 0).forGetter(Beat::at),
                ResourceLocation.CODEC.fieldOf("cue").forGetter(Beat::cue),
                Codec.intRange(0, 200).optionalFieldOf("every", 0).forGetter(Beat::every),
                Codec.intRange(0, 200).optionalFieldOf("until", 0).forGetter(Beat::until),
                Codec.floatRange(0.1f, 16).optionalFieldOf("reach", 1f).forGetter(Beat::reach)
        ).apply(instance, Beat::new));

        /** Whether this beat plays on tick {@code tick} of its sequence. */
        public boolean playsAt(int tick) {
            if (tick == at) {
                return true;
            }
            return every > 0 && tick > at && tick < until && (tick - at) % every == 0;
        }
    }

    /**
     * Makes the cue a form aura, played over and over on every visible player wearing a form of its element (see
     * {@code form.ElementVfx}) instead of once per event.
     * <ul>
     *   <li>{@code interval}: ticks between two plays of the layers; each player starts at its own offset.</li>
     *   <li>{@code first_person}: the indices of the layers still played for your own aura in first person (the feet).</li>
     *   <li>{@code overlay}: the body layer, see {@link Overlay}.</li>
     *   <li>{@code pulse} every {@code pulse_every} ticks: an extra cue, such as a ring at the feet.</li>
     * </ul>
     */
    public record Aura(int interval, List<Integer> firstPerson, Optional<Overlay> overlay, Optional<ResourceLocation> pulse,
                       int pulseEvery) {
        public static final Codec<Aura> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(1, 100).optionalFieldOf("interval", 6).forGetter(Aura::interval),
                Codec.intRange(0, 31).listOf().optionalFieldOf("first_person", List.of()).forGetter(Aura::firstPerson),
                Overlay.CODEC.optionalFieldOf("overlay").forGetter(Aura::overlay),
                ResourceLocation.CODEC.optionalFieldOf("pulse").forGetter(Aura::pulse),
                Codec.intRange(20, 1200).optionalFieldOf("pulse_every", 60).forGetter(Aura::pulseEvery)
        ).apply(instance, Aura::new));
    }

    /**
     * A texture drawn over the player's body, a little larger than armor so it shows over it, glowing in the dark and
     * scrolling by {@code scroll} [u, v] texture widths per tick. {@code alpha} is its strength at Medium intensity.
     */
    public record Overlay(ResourceLocation texture, float alpha, List<Float> scroll, Blend blend) {
        private static final Codec<List<Float>> SCROLL = Codec.floatRange(-0.1f, 0.1f).listOf().validate(list -> list.size() == 2
                ? DataResult.success(list) : DataResult.error(() -> "scroll takes [u, v]"));

        public static final Codec<Overlay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Overlay::texture),
                Codec.floatRange(0, 1).optionalFieldOf("alpha", 0.5f).forGetter(Overlay::alpha),
                SCROLL.optionalFieldOf("scroll", List.of(0f, 0.01f)).forGetter(Overlay::scroll),
                Blend.CODEC.optionalFieldOf("blend", Blend.ADDITIVE).forGetter(Overlay::blend)
        ).apply(instance, Overlay::new));
    }

    /** How a body layer mixes with what is under it. */
    public enum Blend implements StringRepresentable {
        /** Adds light, like the charged creeper: fire, lightning, light, water. */
        ADDITIVE("additive"),
        /** Covers like paint, so it can also darken: shadow, earth. */
        TRANSLUCENT("translucent");

        public static final Codec<Blend> CODEC = StringRepresentable.fromEnum(Blend::values);
        private final String name;

        Blend(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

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
     * What a layer draws: particles, a slash trail, an impact frame on the screen, a camera shake and hit-stop, or a word.
     * {@code screen}, {@code camera} and {@code text} layers play only for the player who acted.
     */
    public enum LayerType implements StringRepresentable {
        PARTICLES("particles"),
        TRAIL("trail"),
        SCREEN("screen"),
        CAMERA("camera"),
        /** Emits {@code particle} each tick on the moving entity the event names (a projectile) for up to {@code duration} ticks. */
        FOLLOW("follow"),
        /** A word above the entity the event follows, for {@code duration} ticks; {@code texture} names the word and its font. */
        TEXT("text"),
        /** Like {@code particles}, but chips of the block just below the feet of the entity the event names; none in the air. */
        GROUND_CHIPS("ground_chips");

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
     * A {@code slash} (right to left, or mirrored) crosses the cone as a sweep does, but is drawn frame by frame.
     */
    public enum TrailStyle implements StringRepresentable {
        SWEEP("sweep"), SWEEP_MIRRORED("sweep_mirrored"), THRUST("thrust"), RING("ring"), RING_INWARD("ring_inward"),
        SLASH("slash"), SLASH_MIRRORED("slash_mirrored");

        /** A slash drawn frame by frame: its texture is a sheet, not a strip. */
        public boolean drawn() {
            return this == SLASH || this == SLASH_MIRRORED;
        }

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
     * axis, with a random speed of about {@code speed}, as a vanilla particle packet does. A negative {@code speed} sends
     * them instead straight towards the event's position at that speed (a ring that gathers inwards). {@code particle} is required.
     * <p>{@code trail}: a slash trail drawn from the strip sprite of the particle type {@code texture}, from {@code inner}
     * of the reach to the full reach, across the event's cone (or along its direction for a thrust); the head takes
     * {@code duration} ticks, then the tail follows in as many. {@code tilt} rolls the swing plane in degrees.
     * <p>{@code follow}: draws {@code particle} each tick at {@code points} points spread along what the event's moving entity
     * flew in that tick (1: only where it is now), for up to {@code duration} ticks and never while it is at rest.
     * <p>{@code screen}: an impact frame over the acting player's screen, frames
     * {@code assets/<namespace>/textures/gui/vfx/<texture path>_<n>.png}, one per tick for {@code duration} ticks, with a
     * stepped flash. {@code camera}: see {@link Camera}.
     * <p>{@code ground_chips}: as {@code particles}, from the target's feet, with the look of the block below instead of a {@code particle}.
     * <p>{@code text}: the translated word {@code vfx.<namespace>.<texture path>} in the font {@code texture}, on the acting
     * player's HUD above the event's target; one at a time, the newest.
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
                Codec.floatRange(-4, 4).optionalFieldOf("speed", 0f).forGetter(Layer::speed),
                Codec.floatRange(-4, 4).optionalFieldOf("offset_y", 0f).forGetter(Layer::offsetY),
                Codec.BOOL.optionalFieldOf("secondary", false).forGetter(Layer::secondary),
                Codec.intRange(0, 256).optionalFieldOf("essential_count", 0).forGetter(Layer::essentialCount),
                TrailStyle.CODEC.optionalFieldOf("style", TrailStyle.SWEEP).forGetter(Layer::style),
                Codec.intRange(1, 100).optionalFieldOf("duration", 4).forGetter(Layer::duration),
                Codec.floatRange(0, 0.95f).optionalFieldOf("inner", 0.55f).forGetter(Layer::inner),
                Codec.floatRange(-90, 90).optionalFieldOf("tilt", 0f).forGetter(Layer::tilt),
                Camera.CODEC.optionalFieldOf("camera").forGetter(Layer::camera)
        ).apply(instance, Layer::new)).validate(Layer::check);

        /** This layer drawn around a body {@code factor} times a player's size: its spread and height scale with it. */
        public Layer scaled(float factor) {
            if (factor == 1f) {
                return this;
            }
            return new Layer(type, particle, texture, shape, points, count, spread.stream().map(value -> value * factor).toList(), speed,
                    offsetY * factor, secondary, essentialCount, style, duration, inner, tilt, camera);
        }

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
            if ((layer.type == LayerType.TRAIL || layer.type == LayerType.SCREEN || layer.type == LayerType.TEXT)
                    && layer.texture.isEmpty()) {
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
