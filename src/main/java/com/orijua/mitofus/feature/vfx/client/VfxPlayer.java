/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx.client;

import com.orijua.mitofus.feature.vfx.GroundParticleOptions;
import com.orijua.mitofus.feature.vfx.ImpactSounds;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Plays a visual event on the client: its cue's particles, scaled by the settings, and its sounds, once. */
public final class VfxPlayer {
    /** The cue name of a local play around an entity; only its layers are used. */
    private static final net.minecraft.resources.ResourceLocation AROUND = com.orijua.mitofus.Mitofus.id("around");
    private static final ImpactSounds IMPACT_SOUNDS = new ImpactSounds();

    private VfxPlayer() {
    }

    public static void play(VfxPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        VfxCues.INSTANCE.get(payload.cue()).ifPresent(cue -> play(level, minecraft, cue, payload));
    }

    private static void play(ClientLevel level, Minecraft minecraft, VfxCue cue, VfxPayload payload) {
        if (cue.lean().isPresent()) {
            Entity target = level.getEntity(payload.target());
            if (target == null || !VfxSettings.hitReaction()) {
                return;
            }
            HitLeans.start(target, cue.lean().get(), payload);
        }
        cue.sequence().ifPresent(sequence -> VfxTimelines.start(level, minecraft, sequence, payload.source()));
        cue.pose().ifPresent(pose -> SkillPoses.play(level.getEntity(payload.source()), pose));
        if (cue.heldLookTicks() > 0) {
            HeldLooks.start(level.getEntity(payload.source()), cue.heldLookTicks());
        }
        playLayers(level, minecraft, cue.layers(), payload, true);
        if (ImpactSounds.coalesces(payload)) {
            Vec3 ear = minecraft.gameRenderer.getMainCamera().getPosition();
            IMPACT_SOUNDS.add(payload, ear.x, ear.y, ear.z);
        } else {
            playSounds(level, cue, payload);
        }
    }

    /** Plays the impact sounds collected since the last tick, so a cast that hit several targets sounds once. */
    public static void tick() {
        List<VfxPayload> impacts = IMPACT_SOUNDS.drain();
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            impacts.forEach(payload -> VfxCues.INSTANCE.get(payload.cue()).ifPresent(cue -> playSounds(level, cue, payload)));
        }
    }

    private static void playSounds(ClientLevel level, VfxCue cue, VfxPayload payload) {
        RandomSource random = level.random;
        Vec3 origin = new Vec3(payload.x(), payload.y(), payload.z());
        Vec3 soundAt = soundPosition(level, payload, origin);
        for (VfxCue.Sound sound : cue.sounds()) {
            float pitch = sound.pitchMin() + random.nextFloat() * (sound.pitchMax() - sound.pitchMin());
            level.playLocalSound(soundAt.x, soundAt.y, soundAt.z, SoundEvent.createVariableRangeEvent(sound.event()),
                    SoundSource.PLAYERS, sound.volume(), pitch, false);
        }
    }

    /**
     * Plays the given layers of a cue around an entity, from its feet and facing its body, with no packet: the form auras,
     * which the client draws from state it already has. {@code reach} sizes the rings.
     */
    public static void playAround(Entity entity, List<VfxCue.Layer> layers, float reach) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || layers.isEmpty()) {
            return;
        }
        playLayers(minecraft.level, minecraft, layers, around(entity, reach), true);
    }

    /** A whole cue (layers and sounds) around an entity, for the beats of a sequence; {@code impact} allows its screen and camera layers. */
    static void playAround(Entity entity, VfxCue cue, float reach, boolean impact) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        VfxPayload at = around(entity, reach);
        playLayers(minecraft.level, minecraft, cue.layers(), at, impact);
        playSounds(minecraft.level, cue, at);
    }

    private static VfxPayload around(Entity entity, float reach) {
        return new VfxPayload(AROUND, entity.getId(), entity.getX(), entity.getY(), entity.getZ(),
                entity.getVisualRotationYInDegrees(), 0, reach, 0, (byte) 0, (byte) 0, (byte) 0);
    }

    private static void playLayers(ClientLevel level, Minecraft minecraft, List<VfxCue.Layer> layers, VfxPayload payload, boolean impact) {
        // A projectile acts for its owner: own effects, others' effects and impact frames follow the one who shot it.
        Entity source = level.getEntity(payload.source());
        int actor = source instanceof Projectile projectile && projectile.getOwner() != null ? projectile.getOwner().getId() : payload.source();
        boolean own = minecraft.player != null && minecraft.player.getId() == actor;
        boolean visible = own ? VfxSettings.own() : VfxSettings.others();
        VfxRules.Intensity intensity = VfxSettings.intensity();
        RandomSource random = level.random;
        Vec3 origin = new Vec3(payload.x(), payload.y(), payload.z());
        double[] d = VfxRules.direction(payload.yaw(), payload.pitch());
        Vec3 direction = new Vec3(d[0], d[1], d[2]);

        for (VfxCue.Layer layer : layers) {
            if (layer.type() == VfxCue.LayerType.SCREEN || layer.type() == VfxCue.LayerType.CAMERA) {
                // Impact feedback is for the player who acted, never for onlookers.
                if (own && impact) {
                    if (layer.type() == VfxCue.LayerType.SCREEN) {
                        VfxImpact.screen(layer);
                    } else {
                        layer.camera().ifPresent(VfxImpact::camera);
                    }
                }
                continue;
            }
            if (layer.type() == VfxCue.LayerType.TEXT) {
                // Also only for the player who acted; it says a hit was critical, so it stays at every intensity.
                if (own && visible && VfxSettings.criticalText()) {
                    HitText.show(level, layer, payload);
                }
                continue;
            }
            if (layer.type() == VfxCue.LayerType.FOLLOW) {
                if (source != null) {
                    minecraft.particleEngine.add(new VfxFollowEmitter(level, source, layer, visible));
                }
                continue;
            }
            if (layer.type() == VfxCue.LayerType.TRAIL) {
                trail(level, minecraft, layer, payload, origin, d, own, visible, intensity);
                continue;
            }
            Vec3 from = origin;
            ParticleOptions particle;
            if (layer.type() == VfxCue.LayerType.GROUND_CHIPS) {
                Entity target = level.getEntity(payload.target());
                BlockState below = target == null ? null : level.getBlockState(BlockPos.containing(target.getX(), target.getY() - 0.2, target.getZ()));
                // Air and water have no chips.
                if (below == null || below.getRenderShape() == RenderShape.INVISIBLE) {
                    continue;
                }
                particle = new BlockParticleOption(ParticleTypes.BLOCK, below);
                from = target.position();
            } else {
                particle = layer.particle().orElseThrow();
            }
            if (particle instanceof GroundParticleOptions ground) {
                particle = ground.fitted(payload.reach());
            }
            Entity carrier = (payload.flags() & VfxPayload.FLAG_CARRIED) != 0 ? level.getEntity(payload.target()) : null;
            for (Vec3 point : points(layer, from, direction, payload)) {
                int count = VfxRules.scaledCount(layer.count(), layer.essentialCount(), layer.secondary(), intensity, visible, random.nextDouble());
                for (int i = 0; i < count; i++) {
                    // As a vanilla particle packet spreads its particles, so a cue matches the server particles it replaced.
                    double x = point.x + random.nextGaussian() * layer.spread().get(0);
                    double y = point.y + random.nextGaussian() * layer.spread().get(1);
                    double z = point.z + random.nextGaussian() * layer.spread().get(2);
                    if (layer.speed() < 0) {
                        // Gathers: straight towards the event's position.
                        Vec3 inward = from.subtract(x, y, z).normalize().scale(-layer.speed());
                        level.addParticle(particle, x, y, z, inward.x, inward.y, inward.z);
                    } else {
                        double xd = random.nextGaussian() * layer.speed();
                        double yd = random.nextGaussian() * layer.speed();
                        double zd = random.nextGaussian() * layer.speed();
                        if (carrier == null) {
                            level.addParticle(particle, x, y, z, xd, yd, zd);
                        } else if (minecraft.particleEngine.createParticle(particle, x, y, z, xd, yd, zd) instanceof VfxSpriteParticle mark) {
                            mark.carriedBy(carrier);
                        }
                    }
                }
            }
        }
    }

    /** A cast sounds from the caster's block, as the server sounds did; a hit sounds on its target. */
    private static Vec3 soundPosition(ClientLevel level, VfxPayload payload, Vec3 origin) {
        if ((payload.flags() & VfxPayload.FLAG_HIT) != 0) {
            return origin;
        }
        Entity source = level.getEntity(payload.source());
        return source != null ? Vec3.atCenterOf(source.blockPosition()) : origin;
    }

    /** Draws a trail layer, unless the settings hide it (Off, hidden effects, or own trails hidden in first person). */
    private static void trail(ClientLevel level, Minecraft minecraft, VfxCue.Layer layer, VfxPayload payload, Vec3 origin,
                              double[] look, boolean own, boolean visible, VfxRules.Intensity intensity) {
        if (!VfxRules.drawTrail(intensity, visible)) {
            return;
        }
        boolean ownFirstPerson = own && minecraft.options.getCameraType().isFirstPerson();
        VfxSettings.FirstPersonTrails mode = VfxSettings.firstPersonTrails();
        if (ownFirstPerson && mode == VfxSettings.FirstPersonTrails.HIDDEN) {
            return;
        }
        Entity viewer = level.getEntity(payload.source());
        if (viewer == null) {
            viewer = minecraft.player;
        }
        if (viewer == null) {
            return;
        }
        double inner = VfxRules.trailInner(layer.inner(), ownFirstPerson && mode == VfxSettings.FirstPersonTrails.TRIMMED);
        Entity eyes = viewer;
        layer.texture().flatMap(VfxParticles::trailSprites).ifPresent(sprites -> minecraft.particleEngine.add(layer.style().drawn()
                ? new DrawnSlashParticle(level, eyes, sprites.get(0, 1), layer, origin, look, payload.reach(), payload.arc(), inner)
                : new SlashTrailParticle(level, eyes, sprites.get(0, 1), layer, origin, look, payload.reach(), payload.arc(), inner)));
    }

    static List<Vec3> points(VfxCue.Layer layer, Vec3 origin, Vec3 direction, VfxPayload payload) {
        double reach = payload.reach();
        Vec3 lift = new Vec3(0, layer.offsetY(), 0);
        return switch (layer.shape()) {
            case POINT -> List.of(origin.add(lift));
            case LINE -> {
                List<Vec3> points = new ArrayList<>(layer.points());
                for (int i = 1; i <= layer.points(); i++) {
                    points.add(origin.add(direction.scale(VfxRules.lineDistance(i, layer.points(), reach))).add(lift));
                }
                yield points;
            }
            case RING -> {
                double[][] directions = VfxRules.ringDirections(Math.max(3, layer.points()));
                List<Vec3> points = new ArrayList<>(layer.points());
                for (int i = 0; i < layer.points(); i++) {
                    double[] d = directions[i];
                    points.add(origin.add(new Vec3(d[0], 0, d[2]).scale(reach * VfxCue.Shape.ARC_RADIUS)).add(lift));
                }
                yield points;
            }
            case ARC -> {
                double[][] directions = VfxRules.arcDirections(direction.x, direction.y, direction.z, payload.arc(), layer.tilt(),
                        Math.max(1, layer.points() - 1));
                List<Vec3> points = new ArrayList<>(directions.length);
                for (double[] d : directions) {
                    points.add(origin.add(new Vec3(d[0], d[1], d[2]).scale(reach * VfxCue.Shape.ARC_RADIUS)).add(lift));
                }
                yield layer.points() == 1 ? List.of(origin.add(direction.scale(reach * VfxCue.Shape.ARC_RADIUS)).add(lift)) : points;
            }
        };
    }
}
