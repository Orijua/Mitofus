package com.orijua.mitofus.feature.effect;

import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.effect.status.StatusService;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the passive bonuses that act on events are applied: the damage the attacker deals (damage bonus, critical hits,
 * damage against the unaware), the damage the victim takes (reduction), what a hit gives back (life steal, statuses), what a
 * kill gives (health, mana) and the health that comes back with time.
 */
public final class TraitEvents {
    /** A critical hit deals this many times the damage before {@link BonusType#CRIT_DAMAGE}. */
    public static final double BASE_CRIT_MULTIPLIER = 1.5;
    private static final int REGEN_INTERVAL_TICKS = 20;

    /** A critical rolled for a hit whose damage has not landed yet: its cue waits for it. */
    private record PendingCritical(DamageSource source, LivingEntity target, long time) {
        private boolean of(DamageSource hit, LivingEntity entity) {
            return source == hit && target == entity;
        }
    }

    /** More than one only when a hit causes another before it lands. Those that never land go with the next roll. */
    private static final List<PendingCritical> PENDING_CRITICALS = new ArrayList<>();

    private TraitEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(TraitEvents::onIncomingDamage);
        gameBus.addListener(TraitEvents::onDamaged);
        gameBus.addListener(TraitEvents::onDeath);
        gameBus.addListener(TraitEvents::onPlayerTick);
    }

    /** The attacker's damage passives (+10 % with swords, at night, critical hits...) and the victim's damage reduction. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer victim) {
            double reduction = ActiveTraits.total(victim, BonusType.DAMAGE_REDUCTION);
            if (reduction > 0) {
                event.setAmount((float) (event.getAmount() * (1 - Math.min(reduction, 1))));
            }
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        // The bonuses are gathered once for the whole hit.
        List<Bonus> bonuses = ActiveTraits.snapshot(attacker);
        int level = ProgressionService.get(attacker).level();
        double bonus = ActiveTraits.damageBonus(attacker, bonuses, level);
        LivingEntity target = event.getEntity();
        if (target instanceof Mob mob && mob.getTarget() != attacker) {
            bonus += ActiveTraits.total(bonuses, level, BonusType.DAMAGE_VS_UNAWARE);
        }
        double multiplier = 1 + bonus;
        long time = target.level().getGameTime();
        PENDING_CRITICALS.removeIf(critical -> critical.time != time || critical.of(event.getSource(), target));
        double critChance = ActiveTraits.total(bonuses, level, BonusType.CRIT_CHANCE);
        if (critChance > 0 && attacker.getRandom().nextDouble() < critChance) {
            multiplier *= BASE_CRIT_MULTIPLIER + ActiveTraits.total(bonuses, level, BonusType.CRIT_DAMAGE);
            com.orijua.mitofus.feature.training.TrainingDummy.critical(target);
            PENDING_CRITICALS.add(new PendingCritical(event.getSource(), target, time));
        }
        if (multiplier != 1) {
            event.setAmount((float) (event.getAmount() * multiplier));
        }
    }

    /** After a hit lands: the life it gives back and the statuses the attacker's passives give the target. Training gives nothing back. */
    private static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getNewDamage() <= 0) {
            return;
        }
        if (PENDING_CRITICALS.removeIf(critical -> critical.of(event.getSource(), event.getEntity()))) {
            if (event.getSource().getDirectEntity() == attacker) {
                VfxEvents.crit(attacker, event.getEntity());
            } else if (event.getEntity() != attacker) {
                VfxEvents.rangedCrit(attacker, event.getEntity());
            }
        }
        // Damage the player actually dealt (damage over time has no attacker, so it never counts): one form credit per action.
        boolean training = com.orijua.mitofus.feature.training.TrainingTargets.is(event.getEntity());
        if (attacker != event.getEntity() && !training) {
            FormService.creditAction(attacker);
        }
        List<Bonus> bonuses = ActiveTraits.snapshot(attacker);
        int level = ProgressionService.get(attacker).level();
        double steal = ActiveTraits.total(bonuses, level, BonusType.LIFE_STEAL);
        if (steal > 0 && !training) {
            attacker.heal((float) (event.getNewDamage() * steal));
        }
        for (Bonus bonus : ActiveTraits.onHitStatuses(attacker, bonuses)) {
            StatusService.apply(attacker, event.getEntity(), bonus.status().get(), bonus.valueAt(level), bonus.intensity(), bonus.duration());
        }
    }

    /** A kill gives back health and mana. */
    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        List<Bonus> bonuses = ActiveTraits.snapshot(killer);
        int level = ProgressionService.get(killer).level();
        double health = ActiveTraits.total(bonuses, level, BonusType.HEAL_ON_KILL);
        if (health > 0) {
            float before = killer.getHealth();
            killer.heal((float) health);
            if (killer.getHealth() > before) {
                VfxEvents.once(killer, VfxEvents.HEAL_ON_KILL, killer);
            }
        }
        double mana = ActiveTraits.total(bonuses, level, BonusType.MANA_ON_KILL);
        if (mana > 0) {
            float max = ProgressionService.maxMana(killer);
            killer.setData(ModAttachments.MANA, (float) Math.min(max, killer.getData(ModAttachments.MANA) + mana));
        }
    }

    /** Health that comes back every second. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % REGEN_INTERVAL_TICKS != 0
                || !player.isAlive() || player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        double regen = ActiveTraits.total(player, BonusType.HEALTH_REGEN);
        if (regen > 0) {
            player.heal((float) regen);
        }
    }
}
