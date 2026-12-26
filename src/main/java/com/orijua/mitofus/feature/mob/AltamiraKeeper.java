package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.AltamiraBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The Keeper of Altamira, who guards the sanctum of the cave (feature.world.Altamira). It is a vanilla stray placed by the
 * structure: when it first joins the world it becomes an elite a few levels above the nearest player, with extra health.
 * While it fights, it lets out a frost burst every few seconds that slows, chills and hurts the players around it, after a
 * short frost-ring warning that shows its reach. Its element is fixed (Water), whatever the biome. Its numbers are in
 * {@link AltamiraBalance}; its reward is its own loot table.
 */
public final class AltamiraKeeper {
    /** Entity tag of the Keeper. */
    public static final String TAG = Mitofus.MODID + ".altamira_keeper";
    /** Its reward: {@code data/mitofus/loot_table/entities/altamira_keeper.json}. */
    public static final ResourceLocation LOOT = Mitofus.id("entities/altamira_keeper");
    /** On each player whose damage from the burst landed; silent, because the freeze damage has its own sound. */
    public static final ResourceLocation FROST_HIT_CUE = Mitofus.id("altamira_frost_hit");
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

    /**
     * Levels the Keeper once (a saved level is kept), sets its fixed element and gives it its frost burst (goals are not
     * saved, so every join).
     */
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
        // Its fixed element, also for a Keeper saved before it had one: only the element changes, not its level or health.
        MobLevel level = MobLevelService.get(keeper);
        Optional<ResourceLocation> element = Optional.of(AltamiraBalance.current().keeperElement());
        if (!level.element().equals(element)) {
            keeper.setData(ModAttachments.MOB_LEVEL, level.withElement(element));
        }
        keeper.goalSelector.addGoal(1, new FrostBurstGoal(keeper, () -> keeper.level().players()));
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
            if (balance.burstDamage() > 0 && player.hurt(level.damageSources().freeze(), (float) balance.burstDamage())) {
                VfxEvents.blow(keeper, FROST_HIT_CUE, player);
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

    /** The Keeper's burst goal against {@code players}: the level's in the game, or the test's. */
    public static FrostBurstGoal burstGoal(Mob keeper, Supplier<List<? extends Player>> players) {
        return new FrostBurstGoal(keeper, players);
    }

    /**
     * While the Keeper has a living target, one burst every {@link AltamiraBalance#burstIntervalTicks()}, each announced by a
     * frost ring that grows from the Keeper out to the burst radius for {@link AltamiraBalance#burstWindupTicks()}, with one
     * quiet sound at its start. Nothing lands during the warning; the burst lands once, when the ring reaches the edge, on
     * whoever is still inside it. Losing the target or dying cancels a warning in progress. It doesn't stop it moving or shooting.
     */
    public static final class FrostBurstGoal extends Goal {
        /** A ring every this many ticks of the warning. */
        private static final int RING_EVERY = 3;
        private final Mob keeper;
        private final Supplier<List<? extends Player>> players;
        /** Ticks until the next warning starts. */
        private int cooldown;
        /** Ticks left in the warning in progress; 0 when there is none. */
        private int windup;

        FrostBurstGoal(Mob keeper, Supplier<List<? extends Player>> players) {
            this.keeper = keeper;
            this.players = players;
            setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return keeper.isAlive() && keeper.getTarget() != null && keeper.getTarget().isAlive();
        }

        @Override
        public void start() {
            AltamiraBalance balance = AltamiraBalance.current();
            cooldown = balance.burstIntervalTicks() - balance.burstWindupTicks();
            windup = 0;
        }

        /** A warning in progress is dropped: no late or second burst. */
        @Override
        public void stop() {
            windup = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        /** Whether a warning is in progress (the ring is growing and the burst has not landed). */
        public boolean windingUp() {
            return windup > 0;
        }

        @Override
        public void tick() {
            if (!canUse()) {
                windup = 0;
                return;
            }
            AltamiraBalance balance = AltamiraBalance.current();
            if (windup > 0) {
                windup--;
                if (windup == 0) {
                    burstAmong(keeper, players.get());
                    cooldown = balance.burstIntervalTicks() - balance.burstWindupTicks();
                } else if (windup % RING_EVERY == 0) {
                    ring(balance, 1.0 - (double) windup / balance.burstWindupTicks());
                }
            } else if (--cooldown <= 0) {
                windup = balance.burstWindupTicks();
                ring(balance, 0.0);
                SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(balance.burstWindupSound());
                if (sound != null) {
                    keeper.level().playSound(null, keeper.getX(), keeper.getY(), keeper.getZ(), sound, SoundSource.HOSTILE, 0.6F, 1.3F);
                }
            }
        }

        /** The warning ring on the floor around the Keeper, {@code progress} (0 to 1) of the way out to the burst radius. */
        private void ring(AltamiraBalance balance, double progress) {
            if (!(keeper.level() instanceof ServerLevel level)) {
                return;
            }
            double radius = Math.max(0.75, balance.burstRadius() * progress);
            int points = Math.max(8, (int) Math.round(radius * 4));
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2 * i / points;
                level.sendParticles(ParticleTypes.SNOWFLAKE, keeper.getX() + Math.cos(angle) * radius, keeper.getY() + 0.1,
                        keeper.getZ() + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }
}
