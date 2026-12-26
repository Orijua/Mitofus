package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.PassiveXpBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.mob.BossMob;
import com.orijua.mitofus.feature.mob.MobKilledEvent;
import com.orijua.mitofus.feature.npc.PeacefulNpc;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import javax.annotation.Nullable;

public final class ProgressionEvents {
    private ProgressionEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ProgressionEvents::onMobSpawn);
        gameBus.addListener(ProgressionEvents::onLivingDeath);
        gameBus.addListener(ProgressionEvents::onLogin);
        gameBus.addListener(ProgressionEvents::onRespawn);
    }

    /** Remembers which mobs came from a spawner, so farms give less XP. */
    private static void onMobSpawn(FinalizeSpawnEvent event) {
        if (MobSpawnType.isSpawner(event.getSpawnType())) {
            event.getEntity().setData(ModAttachments.FROM_SPAWNER, true);
        }
    }

    /** Killing a non-player mob grants Mitofus XP (separate from vanilla XP), in every world; less outside Mitofus. */
    private static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        ServerPlayer killer = creditedKiller(victim, event.getSource());
        if (victim instanceof Player || killer == null) {
            return;
        }
        KillKind kind = kindOf(victim);
        if (kind == KillKind.NO_XP) {
            return;
        }
        int xp = ProgressionRules.killXp(Balance.current(), com.orijua.mitofus.core.config.MobBalance.current(), new ProgressionRules.Victim(
                victim.getMaxHealth(),
                victim.getAttribute(Attributes.ATTACK_DAMAGE) != null ? victim.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0.0,
                victim.getArmorValue(),
                victim.getData(ModAttachments.FROM_SPAWNER),
                victim.getData(ModAttachments.MOB_LEVEL).elite()));
        if (kind == KillKind.PASSIVE) {
            xp = ProgressionRules.passiveKillXp(PassiveXpBalance.current(), xp, ProgressionService.get(killer).level());
        }
        if (!MitofusWorld.is(victim.level())) {
            xp = ProgressionRules.outsideXp(com.orijua.mitofus.core.config.OutsideBalance.current().rewards().in(victim.level().dimension()).xp(), xp);
        }
        ProgressionService.awardXp(killer, xp);
        NeoForge.EVENT_BUS.post(new MobKilledEvent(killer, victim, event.getSource()));
    }

    /** What killing a mob is worth: nothing (and it does not count as a kill), the normal XP, or the XP that falls with the level. */
    public enum KillKind {
        NO_XP, PASSIVE, FULL
    }

    /**
     * Villagers (any {@link AbstractVillager}) and the mod's {@link PeacefulNpc} and training dummies give no XP; monsters, neutral mobs and
     * bosses give the full XP; every other living thing is peaceful and gives less as the player levels.
     */
    public static KillKind kindOf(LivingEntity victim) {
        if (victim instanceof AbstractVillager || victim instanceof PeacefulNpc || com.orijua.mitofus.feature.training.TrainingTargets.is(victim)) {
            return KillKind.NO_XP;
        }
        if (victim instanceof Enemy || victim instanceof NeutralMob || BossMob.is(victim)) {
            return KillKind.FULL;
        }
        return KillKind.PASSIVE;
    }

    /**
     * The player a death counts for: the one who dealt the killing blow, or else the one who hurt the victim last if it
     * was recently (vanilla's kill credit, about 5 s), so a mob that burns, falls or drowns after a hit is still yours.
     */
    public static @Nullable ServerPlayer creditedKiller(LivingEntity victim, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player) {
            return player;
        }
        return victim.getKillCredit() instanceof ServerPlayer player ? player : null;
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionService.refreshEffects(player);
            ProgressionService.grantMissingStartingPoints(player);
            ProfessionService.recognizeLegendary(player);
            // A form the player no longer has access to (e.g. after a rule change) comes off on login.
            com.orijua.mitofus.feature.form.FormService.equipped(player);
        }
    }

    /** Respawn creates a new player entity: stats are copied (copyOnDeath), modifiers must be re-applied. */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionService.refreshEffects(player);
            player.setHealth(player.getMaxHealth());
            // Coming back from death is a fresh start: the mana is full too, not what was left at the moment of dying.
            player.setData(ModAttachments.MANA, ProgressionService.maxMana(player));
        }
    }

}
