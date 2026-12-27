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

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

import java.util.Optional;

/**
 * Visual cues of combat outside the skill effects themselves: a vanilla jump critical that hurts shows the melee critical cue,
 * and the damage and kills of Mitofus projectiles show their hit and kill cues. A player's full-charge weapon hit shows its
 * weight.
 */
public final class VfxCombatEvents {
    /**
     * A player's own attack that has something to show, from vanilla's critical check until its damage lands: the weight of a
     * full-charge weapon hit, a critical, or both. Skills deal the same damage type, so the hit is told apart by its
     * {@link DamageSource} instance: the first one that reaches the target.
     */
    private static final class Strike {
        private final ServerPlayer attacker;
        private final Entity target;
        private final Optional<HitWeight> weight;
        private final boolean critical;
        private final long time;
        private DamageSource source;

        private Strike(ServerPlayer attacker, Entity target, Optional<HitWeight> weight, boolean critical) {
            this.attacker = attacker;
            this.target = target;
            this.weight = weight;
            this.critical = critical;
            this.time = attacker.level().getGameTime();
        }

        private boolean matches(Entity entity, DamageSource damage) {
            return entity == target && damage.getDirectEntity() == attacker && entity.level().getGameTime() == time
                    && (source == null || source == damage);
        }
    }

    /** The attack being resolved; attacks run one at a time on the server thread. */
    private static Strike strike;

    private VfxCombatEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(VfxCombatEvents::onCriticalHit);
        // First, so damage that other listeners deal from inside this hit is not taken for it.
        gameBus.addListener(EventPriority.HIGHEST, VfxCombatEvents::onIncomingDamage);
        gameBus.addListener(VfxCombatEvents::onDamaged);
        gameBus.addListener(VfxCombatEvents::onDeath);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (strike != null && strike.source == null && strike.matches(event.getEntity(), event.getSource())) {
            strike.source = event.getSource();
        }
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        if (strike != null && strike.source != null && strike.matches(event.getEntity(), event.getSource())) {
            Strike landed = strike;
            strike = null;
            if (event.getNewDamage() > 0) {
                landed.weight.ifPresent(weight ->
                        VfxEvents.hitWeight(landed.attacker, weight, event.getEntity(), event.getEntity().isDeadOrDying()));
                if (landed.critical) {
                    VfxEvents.crit(landed.attacker, event.getEntity());
                }
            }
        }
        Entity projectile = event.getSource().getDirectEntity();
        Entity owner = event.getSource().getEntity();
        if (projectile != null && owner != null && projectile != owner && event.getNewDamage() > 0) {
            VfxEvents.projectileHit(projectile, owner, event.getEntity());
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        Entity projectile = event.getSource().getDirectEntity();
        Entity owner = event.getSource().getEntity();
        if (projectile != null && owner != null && projectile != owner) {
            VfxEvents.projectileKill(projectile, owner, event.getEntity());
        }
    }

    /** Vanilla asks this for every direct attack of a player, critical or not, just before its damage; never for a skill. */
    private static void onCriticalHit(CriticalHitEvent event) {
        if (event.getEntity() instanceof ServerPlayer attacker) {
            // Above 0.9, as vanilla's strong hit. A multipart enemy takes the damage as a whole.
            Entity target = event.getTarget() instanceof PartEntity<?> part ? part.getParent() : event.getTarget();
            Optional<HitWeight> weight = attacker.getAttackStrengthScale(0.5f) > 0.9f ? HitWeight.of(attacker.getWeaponItem()) : Optional.empty();
            strike = weight.isPresent() || event.isCriticalHit() ? new Strike(attacker, target, weight, event.isCriticalHit()) : null;
        }
    }
}
