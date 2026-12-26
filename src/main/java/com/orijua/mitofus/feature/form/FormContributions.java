package com.orijua.mitofus.feature.form;

import com.orijua.mitofus.feature.effect.EffectTargets;
import com.orijua.mitofus.feature.effect.status.StatusService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

import javax.annotation.Nullable;

/**
 * The support results that earn form use XP besides damage (which {@code TraitEvents} credits), each passed to
 * {@link FormService#credit} only once it is known to have worked:
 * <ul>
 *   <li>healing: an explicit heal the player cast (Instant Health from a skill, a healing weapon option) that raised the
 *       health of the player or of another player it reached, see {@link #heal};</li>
 *   <li>protection: damage from an enemy that the player's shield actually blocked or their absorption actually took, and the
 *       damage Stone Skin took off. It pays once until the player's next damaging action;</li>
 *   <li>control: a harmful effect the player put on someone they may hit that took hold: new on the target or stronger than
 *       what it had. A renewal of the same effect, a refused or immune target and the effect's own ticks give nothing.</li>
 * </ul>
 * Heals over time (Regeneration), passive regeneration, life steal and health on kill are not credited: they are not an
 * explicit heal, or the ticks that heal no longer say who caused them.
 */
public final class FormContributions {
    private FormContributions() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, FormContributions::onEffectAdded);
        gameBus.addListener(EventPriority.LOWEST, FormContributions::onDamaged);
    }

    /** Runs {@code heal} on {@code receiver} and credits {@code healer} if it restored health to an eligible receiver. */
    public static void heal(@Nullable LivingEntity healer, LivingEntity receiver, Runnable heal) {
        float before = receiver.getHealth();
        heal.run();
        if (healer instanceof ServerPlayer player && receiver.getHealth() > before && healable(player, receiver)) {
            FormService.credit(player, FormService.Contribution.HEALING);
        }
    }

    /** The healer or another player: the heal effect itself already chose who it reaches, and a healed mob earns nothing. */
    static boolean healable(ServerPlayer healer, LivingEntity receiver) {
        return receiver == healer || receiver instanceof Player;
    }

    /** Stone Skin took {@code prevented} damage off a hit on {@code player}. */
    public static void prevented(ServerPlayer player, float prevented) {
        if (prevented > 0) {
            FormService.credit(player, FormService.Contribution.PROTECTION);
        }
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || !EffectTargets.canAffect(attacker, player)) {
            return;
        }
        if (event.getBlockedDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0) {
            FormService.credit(player, FormService.Contribution.PROTECTION);
        }
    }

    private static void onEffectAdded(MobEffectEvent.Added event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || !(event.getEffectSource() instanceof ServerPlayer player)) {
            return;
        }
        MobEffectInstance added = event.getEffectInstance();
        MobEffectInstance old = event.getOldEffectInstance() != null ? event.getOldEffectInstance()
                : StatusService.replacing(added).orElse(null);
        if (takesHold(added, old) && EffectTargets.canAffect(player, target)) {
            FormService.credit(player, FormService.Contribution.CONTROL);
        }
    }

    /** A harmful effect that the target did not have, or had weaker: not a renewal of what it already had. */
    static boolean takesHold(MobEffectInstance added, @Nullable MobEffectInstance old) {
        return added.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && added.getDuration() > 0
                && (old == null || old.getAmplifier() < added.getAmplifier());
    }
}
