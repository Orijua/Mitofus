package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.feature.effect.EffectTargets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The one boundary between training and real combat. Whatever pays a player for hitting something (experience, form and skill
 * use, life steal, weapon ageing, effects on others) asks {@link #is} about the creature that was hit. It is a question about
 * the target, never about the player: a blow that also reaches a real enemy pays for that enemy as always.
 * <p>
 * A skill's use is one payment for the whole cast, so {@link #cast} follows what the cast hits, its arrows and fireballs
 * included, and pays once: at the first damage to a real creature or, when there is none, once nothing of it is left in the air
 * and none of it reached a dummy.
 */
public final class TrainingTargets {
    /** How far a skill's shot is followed to see whether it is aimed at a dummy. */
    private static final double AIM_RANGE = 64.0;
    /** A shot still in the air after this long counts as lost. */
    static final int MAX_FLIGHT_TICKS = 400;

    /** One use of a skill and what it has hit so far. */
    private static final class Cast {
        private final ServerPlayer caster;
        private final boolean aimedAtDummy;
        private final long start;
        private final List<Entity> flying = new ArrayList<>();
        private @Nullable Loadout loadout;
        private boolean dummy;
        private boolean real;
        /** A shot whose end nobody saw: it left the loaded world or flew too long. */
        private boolean lost;
        /** What the cast pays, until it has paid or can no longer. */
        private @Nullable Consumer<ServerPlayer> credit;

        private Cast(ServerPlayer caster, boolean aimedAtDummy) {
            this.caster = caster;
            this.aimedAtDummy = aimedAtDummy;
            this.start = caster.level().getGameTime();
        }

        private void pay() {
            Consumer<ServerPlayer> due = credit;
            credit = null;
            // A caster who died since then is another player object.
            ServerPlayer player = caster.isRemoved() ? caster.server.getPlayerList().getPlayer(caster.getUUID()) : caster;
            if (due != null && player != null) {
                due.accept(player);
            }
        }

        /** Nothing more will be hit, or it does not matter any more. */
        private void close() {
            flying.clear(); // SHOTS must not keep its own keys
            if (!dummy && !(lost && aimedAtDummy)) {
                pay();
            }
            credit = null;
        }
    }

    /** The skill being cast; null outside a cast. Server thread only, as all of this. */
    private static @Nullable Cast casting;
    /** The cast each arrow or fireball came from, for as long as it exists. */
    private static final Map<Entity, Cast> SHOTS = new WeakHashMap<>();
    /** Casts still to be paid, with something in the air. */
    private static final List<Cast> PENDING = new ArrayList<>();

    private TrainingTargets() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener(TrainingTargets::onDamage);
        gameBus.addListener((ServerTickEvent.Post event) -> tick());
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> leave(event.getEntity()));
        gameBus.addListener((ServerStartingEvent event) -> {
            SHOTS.clear();
            PENDING.clear();
        });
    }

    /** Whether hitting {@code entity} is training, so it must pay nothing. */
    public static boolean is(Entity entity) {
        return entity instanceof TrainingDummy;
    }

    /**
     * Runs a skill and gives its {@code credit} once, now or when its shots land, if the {@code outcome} {@code earns} it and it
     * was not only training.
     */
    public static <T> T cast(ServerPlayer caster, boolean dealsDamage, Supplier<T> skill, Predicate<T> earns, Consumer<ServerPlayer> credit) {
        // Looked at before the cast: a leap moves the caster.
        boolean aimed = dealsDamage && EffectTargets.lookTarget(caster, AIM_RANGE).filter(TrainingTargets::is).isPresent();
        Cast before = casting;
        Cast mine = new Cast(caster, aimed);
        casting = mine;
        T outcome;
        try {
            outcome = skill.get();
        } finally {
            casting = before;
        }
        if (earns.test(outcome)) {
            mine.credit = credit;
            if (mine.real) {
                mine.pay();
            } else if (!mine.flying.isEmpty()) {
                PENDING.add(mine);
                return outcome;
            }
        }
        mine.close();
        return outcome;
    }

    /** The skill being cast shot {@code shot}. */
    public static void launched(Entity shot) {
        if (casting == null) {
            return;
        }
        if (casting.loadout == null) {
            casting.loadout = Loadout.of(casting.caster);
        }
        casting.flying.add(shot);
        SHOTS.put(shot, casting);
    }

    /** What the caster fought with when a skill shot {@code shot}; empty for any other. */
    static Optional<Loadout> launchedWith(@Nullable Entity shot) {
        return Optional.ofNullable(shot).map(SHOTS::get).map(cast -> cast.loadout);
    }

    private static @Nullable Cast castOf(DamageSource source) {
        Entity direct = source.getDirectEntity();
        Cast shot = direct == null ? null : SHOTS.get(direct);
        return shot != null ? shot : casting != null && source.getEntity() == casting.caster ? casting : null;
    }

    /** A blow reached a dummy, whether or not it was accepted. */
    static void reachedDummy(DamageSource source) {
        Cast cast = castOf(source);
        if (cast != null) {
            cast.dummy = true;
        }
    }

    /** Only damage that a real creature took counts: one that shrugs the blow off does not make training a fight. */
    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || is(event.getEntity())
                || event.getNewDamage() <= 0 && event.getReduction(DamageContainer.Reduction.ABSORPTION) <= 0) {
            return;
        }
        Cast cast = castOf(event.getSource());
        if (cast != null && event.getEntity() != cast.caster) {
            cast.real = true;
            cast.pay();
        }
    }

    private static void tick() {
        PENDING.removeIf(cast -> {
            cast.flying.removeIf(shot -> {
                Entity.RemovalReason gone = shot.getRemovalReason();
                cast.lost |= gone != null && !gone.shouldDestroy();
                return gone != null || shot instanceof AbstractArrow arrow && arrow.inGround;
            });
            if (cast.caster.server.overworld().getGameTime() - cast.start > MAX_FLIGHT_TICKS) {
                cast.lost |= !cast.flying.isEmpty();
                cast.flying.clear();
            }
            if (cast.credit != null && !cast.flying.isEmpty()) {
                return false;
            }
            cast.close();
            return true;
        });
    }

    /** {@code player} logs out: what they have in the air is settled before they are saved. */
    private static void leave(Entity player) {
        PENDING.removeIf(cast -> {
            if (!cast.caster.getUUID().equals(player.getUUID())) {
                return false;
            }
            cast.lost = true;
            cast.close();
            return true;
        });
    }
}
