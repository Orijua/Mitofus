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

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Cuelebre;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Sends visual events. One packet per event, to the players tracking the acting entity and to that entity if it is a
 * player, so distant players get nothing. Gameplay never depends on what is sent here.
 */
public final class VfxEvents {
    /** Default cues: the look each effect type had before cues, so content without {@code vfx} looks as it did. */
    public static final ResourceLocation DEFAULT_AREA_DAMAGE = Mitofus.id("default_area_damage");
    public static final ResourceLocation DEFAULT_PROJECTILE = Mitofus.id("default_projectile");
    public static final ResourceLocation DEFAULT_SELF_BUFF = Mitofus.id("default_self_buff");
    /** Played with the hit cue when a skill's hit kills: the impact frame of a finishing blow. */
    public static final ResourceLocation DEFAULT_KILL = Mitofus.id("finisher");
    /** A critical hit in melee (a vanilla jump critical or a Mitofus critical). */
    public static final ResourceLocation MELEE_CRIT = Mitofus.id("melee_crit");
    /** A Mitofus critical that something the attacker sent dealt (an arrow, a fire bolt): the text only. */
    public static final ResourceLocation RANGED_CRIT = Mitofus.id("ranged_crit");

    /** A passive's healing on a kill, on the killer, only when their health really went up. */
    public static final ResourceLocation HEAL_ON_KILL = Mitofus.id("heal_on_kill");

    /** A hit that got the bonus against the unaware, on its target; only the attacker sees and hears it. */
    public static final ResourceLocation SURPRISE_HIT = Mitofus.id("surprise_hit");

    /** Test seam: when set, every event is also handed to it. Game tests only. */
    private static Consumer<VfxPayload> recorder;

    private VfxEvents() {
    }

    /**
     * The cast cue of an effect: its own {@code vfx.cast}, or the effect type's default. Plays once per cast, whether or
     * not anything is hit, with the origin, direction, reach and cone the server used.
     */
    public static void cast(Entity caster, Optional<Vfx> vfx, ResourceLocation defaultCue, Vec3 origin, Vec3 direction,
                            double reach, double arc, Optional<ResourceLocation> element, int level) {
        ResourceLocation cue = vfx.flatMap(Vfx::cast).orElse(defaultCue);
        send(caster, payload(cue, caster, origin, direction, reach, arc, element, level, (byte) 0));
    }

    /** The hit cue, on one target the server confirmed was hit. Nothing is sent when the effect names no hit cue. */
    public static void hit(Entity caster, Optional<Vfx> vfx, Entity target, Vec3 direction, Optional<ResourceLocation> element, int level) {
        vfx.flatMap(Vfx::hit).ifPresent(cue ->
                send(caster, payload(cue, caster, middle(target), direction, 0, 0, element, level, VfxPayload.FLAG_HIT)));
    }

    /** The finishing-blow cue, on a target the server confirmed was killed by this hit: {@code vfx.kill}, or the default. */
    public static void kill(Entity caster, Optional<Vfx> vfx, Entity target, Vec3 direction, Optional<ResourceLocation> element, int level) {
        ResourceLocation cue = vfx.flatMap(Vfx::kill).orElse(DEFAULT_KILL);
        send(caster, payload(cue, caster, middle(target), direction, 0, 0, element, level, VfxPayload.FLAG_HIT));
    }

    /** Tag prefixes a Mitofus projectile carries, so its hit and kill cues can be sent when its damage lands. */
    public static final String PROJECTILE_TAG = "mitofus.vfx";
    private static final String HIT_TAG = "mitofus.vfx.hit=";
    private static final String KILL_TAG = "mitofus.vfx.kill=";

    /** The launch cue of one projectile, which follows it in flight; its hit and kill cues are kept on it for later. */
    public static void launch(Entity projectile, Entity caster, Optional<Vfx> vfx, Vec3 direction, int level) {
        projectile.addTag(PROJECTILE_TAG);
        vfx.flatMap(Vfx::hit).ifPresent(cue -> projectile.addTag(HIT_TAG + cue));
        vfx.flatMap(Vfx::kill).ifPresent(cue -> projectile.addTag(KILL_TAG + cue));
        vfx.flatMap(Vfx::launch).ifPresent(cue ->
                send(caster, payload(cue, projectile, projectile.position(), direction, 0, 0, Optional.empty(), level, (byte) 0)));
    }

    /** A Mitofus projectile's damage landed on {@code target}: its hit cue, if it has one. */
    public static void projectileHit(Entity projectile, Entity owner, Entity target) {
        cueTag(projectile, HIT_TAG).ifPresent(cue -> send(audience(owner, target), payload(cue, owner, middle(target),
                projectile.getDeltaMovement(), 0, 0, Optional.empty(), 0, VfxPayload.FLAG_HIT)));
    }

    /** A Mitofus projectile killed {@code target}: its kill cue, or the default finisher. */
    public static void projectileKill(Entity projectile, Entity owner, Entity target) {
        if (!projectile.getTags().contains(PROJECTILE_TAG)) {
            return;
        }
        ResourceLocation cue = cueTag(projectile, KILL_TAG).orElse(DEFAULT_KILL);
        send(audience(owner, target), payload(cue, owner, middle(target), projectile.getDeltaMovement(), 0, 0,
                Optional.empty(), 0, VfxPayload.FLAG_HIT));
    }

    /** Where a cue on {@code target} plays: its middle or, for a creature with a long body, the piece of it that was struck. */
    private static Vec3 middle(Entity target) {
        return target instanceof Cuelebre boss ? boss.struckAt() : target.getBoundingBox().getCenter();
    }

    /**
     * Whose onlookers see a cue on {@code target}: the attacker's, or the target's when the attacker has left its dimension since
     * the shot, so the impact never shows at the same coordinates of another world.
     */
    public static Entity audience(Entity attacker, Entity target) {
        return attacker.level() == target.level() ? attacker : target;
    }

    private static Optional<ResourceLocation> cueTag(Entity projectile, String prefix) {
        return projectile.getTags().stream().filter(tag -> tag.startsWith(prefix)).findFirst()
                .map(tag -> ResourceLocation.tryParse(tag.substring(prefix.length())));
    }

    /** The last critical cue sent: attacker, target and game time. A vanilla and a Mitofus critical on one hit play once. */
    private static int lastCritAttacker = -1;
    private static int lastCritTarget = -1;
    private static long lastCritTime = Long.MIN_VALUE;

    /** The critical-hit cue, on the target a melee critical hit damaged; once per hit, however many criticals it rolls. */
    public static void crit(Entity attacker, Entity target) {
        crit(MELEE_CRIT, attacker, target);
    }

    /** The critical-hit cue of a projectile or a spell in flight, on the target it damaged; once per hit. */
    public static void rangedCrit(Entity attacker, Entity target) {
        crit(RANGED_CRIT, attacker, target);
    }

    private static void crit(ResourceLocation cue, Entity attacker, Entity target) {
        long time = attacker.level().getGameTime();
        if (attacker.getId() == lastCritAttacker && target.getId() == lastCritTarget && time == lastCritTime) {
            return;
        }
        lastCritAttacker = attacker.getId();
        lastCritTarget = target.getId();
        lastCritTime = time;
        Vec3 direction = middle(target).subtract(attacker.getEyePosition());
        send(attacker, payload(cue, attacker, middle(target), direction, 0, 0, Optional.empty(), 0, VfxPayload.FLAG_HIT)
                .following(target));
    }

    /**
     * The weight of a full-charge weapon hit on its target: the lean, ground chips and thud. A hit that killed says so, and
     * then the vanilla death fall plays alone.
     */
    public static void hitWeight(Entity attacker, HitWeight weight, Entity target, boolean killed) {
        Vec3 direction = target.position().subtract(attacker.position()).multiply(1, 0, 1);
        byte flags = killed ? VfxPayload.FLAG_HIT | VfxPayload.FLAG_KILL : VfxPayload.FLAG_HIT;
        send(attacker, payload(weight.cue(), attacker, middle(target), direction, 0, 0, Optional.empty(), 0, flags)
                .following(target));
    }

    /** A cue of the server's own on {@code target}, as a hit cue (e.g. the Mirror Arrow's double, feature.effect.MirrorArrow). */
    public static void on(Entity caster, ResourceLocation cue, Entity target) {
        Vec3 direction = middle(target).subtract(caster.getEyePosition());
        send(audience(caster, target), payload(cue, caster, middle(target), direction, 0, 0, Optional.empty(), 0, VfxPayload.FLAG_HIT));
    }

    /** Where {@link #blow} shows its cue, from the target's eyes: towards the attacker, to one side and up, in blocks. */
    private static final double BLOW_DISTANCE = 0.9;
    private static final double BLOW_ASIDE = 0.6;
    private static final double BLOW_LIFT = 0.35;
    /** The least of that offset that is kept against an attacker that touches the target. */
    private static final double BLOW_CLOSEST = 0.55;

    /**
     * As {@link #on}, for a boss's blow: outside the target's body, on the attacker's side and beside the head, so the hurt
     * player sees the flash in first person and their own body does not hide it from the camera behind. It moves with the
     * target, whom the blow may throw back.
     */
    public static void blow(Entity attacker, ResourceLocation cue, Entity target) {
        Vec3 towards = attacker.position().subtract(target.position()).multiply(1, 0, 1);
        // Standing on the same spot: in front of where the target looks.
        Vec3 side = towards.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, target.getYRot()) : towards.normalize();
        // Closer in when the attacker is so near that the flash would be inside its body.
        double room = Math.clamp((towards.length() - attacker.getBbWidth() / 2) / BLOW_DISTANCE, BLOW_CLOSEST, 1.0);
        Vec3 offset = side.scale(BLOW_DISTANCE).add(-side.z * BLOW_ASIDE, BLOW_LIFT, side.x * BLOW_ASIDE).scale(room);
        Vec3 origin = target.getEyePosition().add(offset);
        send(audience(attacker, target), payload(cue, attacker, origin, side.scale(-1), 0, 0, Optional.empty(), 0,
                (byte) (VfxPayload.FLAG_HIT | VfxPayload.FLAG_CARRIED)).following(target));
    }

    /** The {@link #once} and {@link #toSelfOnce} cues sent during {@link #onceTime}: at most one of each per caster and game tick. */
    private static final Set<SentCue> SENT_ONCE = new HashSet<>();
    private static long onceTime = Long.MIN_VALUE;

    private record SentCue(int caster, ResourceLocation cue) {
    }

    /** As {@link #on}, but only the first time in a game tick, so a blow that reaches several targets sounds once. */
    public static void once(Entity caster, ResourceLocation cue, Entity target) {
        if (firstThisTick(caster, cue)) {
            on(caster, cue, target);
        }
    }

    /** As {@link #toSelf}, but only the first time in a game tick, so a shift-click that makes several things sounds once. */
    public static void toSelfOnce(ServerPlayer player, ResourceLocation cue) {
        if (firstThisTick(player, cue)) {
            toSelf(player, cue);
        }
    }

    private static boolean firstThisTick(Entity caster, ResourceLocation cue) {
        long time = caster.level().getGameTime();
        if (time != onceTime) {
            onceTime = time;
            SENT_ONCE.clear();
        }
        return SENT_ONCE.add(new SentCue(caster.getId(), cue));
    }

    /**
     * A cue on the caster's held weapon, from their eyes and facing where they look: the Almond Staff blossoming on an
     * Earth spell. A {@code held_look_ticks} cue also switches the main-hand item's look on the clients for that long.
     */
    public static void held(Entity caster, ResourceLocation cue) {
        send(caster, payload(cue, caster, caster.getEyePosition(), caster.getLookAngle(), 1, 0, Optional.empty(), 0, (byte) 0));
    }

    /** A form cue (put on or taken off) on the player, from their feet and facing their body. */
    public static void form(Entity player, ResourceLocation cue, Optional<ResourceLocation> element) {
        Vec3 facing = Vec3.directionFromRotation(0, player.getVisualRotationYInDegrees());
        send(player, payload(cue, player, player.position(), facing, 1, 0, element, 0, (byte) 0));
    }

    /** The world part of the final class reveal: the players around see it at once; the player's own client plays it with the screen reveal. */
    public static final ResourceLocation FINAL_CLASS_REVEAL = Mitofus.id("final_class/reveal");

    /** The final class reveal around {@code player}, sent to the players tracking them but not to themselves. */
    public static void finalClassToOthers(Entity player) {
        VfxPayload payload = finalClassPayload(player);
        if (recorder != null) {
            recorder.accept(payload);
        }
        PacketDistributor.sendToPlayersTrackingEntity(player, payload);
    }

    /** A cue only {@code player} sees and hears, on themselves: private feedback such as a sale. */
    public static void toSelf(ServerPlayer player, ResourceLocation cue) {
        sendToSelf(player, payload(cue, player, player.getBoundingBox().getCenter(), player.getLookAngle(), 0, 0, Optional.empty(), 0, (byte) 0));
    }

    /**
     * As {@link #toSelf}, but drawn at the eyes of {@code target}, in the player's own world. It is not a hit event, so it
     * sounds on the player: an archer hears it however far the target is.
     */
    public static void onToSelf(ServerPlayer player, ResourceLocation cue, Entity target) {
        Vec3 origin = target.getEyePosition();
        sendToSelf(player, payload(cue, player, origin, origin.subtract(player.getEyePosition()), 0, 0, Optional.empty(), 0, (byte) 0)
                .following(target));
    }

    private static void sendToSelf(ServerPlayer player, VfxPayload payload) {
        if (recorder != null) {
            recorder.accept(payload);
        }
        PacketDistributor.sendToPlayer(player, payload);
    }

    /** The reveal cue from the player's feet, facing their body; also built by their own client. */
    public static VfxPayload finalClassPayload(Entity player) {
        return payload(FINAL_CLASS_REVEAL, player, player.position(), Vec3.directionFromRotation(0, player.getVisualRotationYInDegrees()),
                1.5, 0, Optional.empty(), 0, (byte) 0);
    }

    static VfxPayload payload(ResourceLocation cue, Entity caster, Vec3 origin, Vec3 direction, double reach, double arc,
                              Optional<ResourceLocation> element, int level, byte flags) {
        Vec3 unit = direction.lengthSqr() < 1.0E-9 ? new Vec3(0, 0, 1) : direction.normalize();
        return new VfxPayload(cue, caster.getId(), origin.x, origin.y, origin.z,
                VfxRules.yaw(unit.x, unit.z), VfxRules.pitch(unit.y), (float) reach, (float) arc,
                VfxPalette.of(element), flags, (byte) Math.clamp(level, 0, 255));
    }

    private static void send(Entity caster, VfxPayload payload) {
        if (recorder != null) {
            recorder.accept(payload);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, payload);
    }

    /** Records every event sent while {@code body} runs. For game tests. */
    public static void recording(Consumer<VfxPayload> sink, Runnable body) {
        Consumer<VfxPayload> previous = recorder;
        recorder = sink;
        try {
            body.run();
        } finally {
            recorder = previous;
        }
    }
}
