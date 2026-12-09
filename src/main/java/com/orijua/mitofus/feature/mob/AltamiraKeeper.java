package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.AltamiraBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.feature.progression.ProgressionService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The Keeper of Altamira, who guards the sanctum of the cave (feature.world.Altamira). It is a vanilla stray placed by the
 * structure: when it first joins the world it becomes an elite a few levels above the nearest player, with extra health.
 * While it fights, it lets out a frost burst every few seconds that slows, chills and hurts the players around it. Its
 * numbers are in {@link AltamiraBalance}; its reward is its own loot table.
 */
public final class AltamiraKeeper {
    /** Entity tag of the Keeper. */
    public static final String TAG = Mitofus.MODID + ".altamira_keeper";
    /** Its reward: {@code data/mitofus/loot_table/entities/altamira_keeper.json}. */
    public static final ResourceLocation LOOT = Mitofus.id("entities/altamira_keeper");
    private static final ResourceLocation HEALTH_ID = Mitofus.id("altamira_keeper_health");
    private static final double PLAYER_RANGE = 128.0;

    private AltamiraKeeper() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(AltamiraKeeper::onJoin);
    }

    public static boolean is(Mob mob) {
        return mob.getTags().contains(TAG);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && is(mob)) {
            prepare(mob);
        }
    }

    /** Levels the Keeper once (a saved level is kept) and gives it its frost burst (goals are not saved, so every join). */
    public static void prepare(Mob keeper) {
        if (!MobLevelService.get(keeper).isLeveled()) {
            AltamiraBalance balance = AltamiraBalance.current();
            Player nearest = keeper.level().getNearestPlayer(keeper, PLAYER_RANGE);
            int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
            MobLevelService.assign(keeper, new MobLevel(balance.keeperLevel(playerLevel), true), MobBalance.current());
            AttributeInstance health = keeper.getAttribute(Attributes.MAX_HEALTH);
            if (health != null && balance.healthMultiplier() > 1.0) {
                health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_ID, balance.healthMultiplier() - 1.0,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                keeper.setHealth(keeper.getMaxHealth());
            }
        }
        keeper.goalSelector.addGoal(1, new FrostBurstGoal(keeper));
    }

    /** Lets out a frost burst now; returns the players it caught (survival players in the level within the radius). */
    public static List<Player> burst(Mob keeper) {
        return burstAmong(keeper, keeper.level().players());
    }

    /** A frost burst among {@code players} (the level's, or the test's): those within the radius are slowed, chilled and hurt. */
    public static List<Player> burstAmong(Mob keeper, List<? extends Player> players) {
        AltamiraBalance balance = AltamiraBalance.current();
        if (!(keeper.level() instanceof ServerLevel level)) {
            return List.of();
        }
        double radius = balance.burstRadius();
        List<Player> caught = new ArrayList<>();
        for (Player player : players) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && player.level() == level
                    && player.distanceToSqr(keeper) <= radius * radius) {
                caught.add(player);
            }
        }
        for (Player player : caught) {
            if (balance.burstDamage() > 0) {
                player.hurt(level.damageSources().freeze(), (float) balance.burstDamage());
            }
            if (balance.burstSlowSeconds() > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, balance.burstSlowSeconds() * 20,
                        balance.burstSlowAmplifier()), keeper);
            }
            // The frost on the screen, without the extra damage of being fully frozen.
            player.setTicksFrozen(Math.max(player.getTicksFrozen(), player.getTicksRequiredToFreeze() / 2));
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE, keeper.getX(), keeper.getY() + 1.0, keeper.getZ(), 80,
                radius / 2, 0.6, radius / 2, 0.05);
        level.playSound(null, keeper.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.0F, 0.6F);
        return caught;
    }

    /** While the Keeper has a target, a burst every {@link AltamiraBalance#burstIntervalSeconds()}; it doesn't stop it moving or shooting. */
    static final class FrostBurstGoal extends Goal {
        private final Mob keeper;
        private int cooldown;

        FrostBurstGoal(Mob keeper) {
            this.keeper = keeper;
            setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return keeper.isAlive() && keeper.getTarget() != null && keeper.getTarget().isAlive();
        }

        @Override
        public void start() {
            cooldown = interval();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (--cooldown <= 0) {
                burst(keeper);
                cooldown = interval();
            }
        }

        private static int interval() {
            return AltamiraBalance.current().burstIntervalSeconds() * 20;
        }
    }
}
