package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.world.CuelebreCave;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The xana that the {@link Cuelebre} keeps in the pool of its cave, behind the curtain of water. When it is beaten she walks to
 * the heap with its stone, leaves the reward there (the boss pays it), thanks the players and walks back into the water. Nothing touches her and she
 * is never saved: after a restart the boss brings her back to her pool, or what was left of her walk is skipped.
 */
public class Xana extends PathfinderMob {
    /** What she is doing, synced so the client can pose her. */
    private enum State { CAPTIVE, BRINGING, STAYING, LEAVING }

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Xana.class, EntityDataSerializers.INT);
    private static final double WALK = 0.17;
    private static final int STAY_TICKS = 25;
    /** Whoever is this close to the heap is in the cave and hears her. */
    private static final double HEARD = 20.0;
    /** She stands in the water of the pool, not on it. */
    private static final double IN_THE_WATER = -0.6;

    @Nullable
    private Cuelebre keeper;
    private Vec3 water = Vec3.ZERO;
    private Vec3 turn = Vec3.ZERO;
    private Vec3 stop = Vec3.ZERO;
    private Vec3 heap = Vec3.ZERO;
    /** Where she still has to go through, in order. */
    private final Deque<Vec3> way = new ArrayDeque<>();
    private double speed;
    private int staysFor;

    public Xana(EntityType<? extends Xana> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setNoAi(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, WALK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, State.CAPTIVE.ordinal());
    }

    public boolean isCaptive() {
        return entityData.get(STATE) == State.CAPTIVE.ordinal();
    }

    public boolean carriesStone() {
        return entityData.get(STATE) == State.BRINGING.ordinal();
    }

    private void setState(State state) {
        entityData.set(STATE, state.ordinal());
    }

    /** She waits in the pool of {@code keeper}'s cave, looking at the heap, for as long as it lives. */
    static @Nullable Xana captive(ServerLevel level, Cuelebre keeper) {
        Xana xana = ModEntities.XANA.get().create(level);
        if (xana == null) {
            return null;
        }
        xana.keeper = keeper;
        xana.water = keeper.inLair(CuelebreCave.POOL.x, IN_THE_WATER, CuelebreCave.POOL.z);
        xana.turn = keeper.inLair(CuelebreCave.INSIDE_THE_GAP.x, 0, CuelebreCave.INSIDE_THE_GAP.z);
        xana.stop = keeper.inLair(CuelebreCave.BY_THE_HEAP.x, 0, CuelebreCave.BY_THE_HEAP.z);
        xana.heap = keeper.heap();
        if (xana.stop.x < xana.heap.x && xana.stop.z < xana.heap.z) {
            // The serpent's neck and wings are always drawn at the north-west of the heap: there she takes the other side.
            xana.stop = keeper.inLair(-CuelebreCave.BY_THE_HEAP.x, 0, CuelebreCave.BY_THE_HEAP.z);
        }
        xana.moveTo(xana.water.x, xana.water.y, xana.water.z, 0, 0);
        xana.lookAlong(xana.heap.subtract(xana.water));
        return level.addFreshEntity(xana) ? xana : null;
    }

    /** She leaves the water and is at the heap {@code ticks} later. */
    void free(int ticks) {
        way.addAll(List.of(turn, stop));
        speed = (water.distanceTo(turn) + turn.distanceTo(stop)) / Math.max(1, ticks);
        staysFor = STAY_TICKS;
        setState(State.BRINGING);
        splash();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (isCaptive()) {
            if (keeper == null || keeper.isRemoved()) {
                discard();
            }
        } else if (staysFor > 0) {
            if (walk(speed)) {
                if (staysFor == STAY_TICKS) {
                    say(level().players(), "message.mitofus.xana_thanks");
                }
                setState(State.STAYING);
                lookAlong(heap.subtract(position()));
                if (--staysFor == 0) {
                    way.addAll(List.of(turn, water));
                }
            }
        } else {
            setState(State.LEAVING);
            if (walk(WALK)) {
                splash();
                discard();
            }
        }
    }

    /** {@code step} blocks further along her {@link #way}; returns whether she is at its end. */
    private boolean walk(double step) {
        while (!way.isEmpty()) {
            Vec3 left = way.getFirst().subtract(position());
            double far = left.length();
            if (far > step) {
                setPos(position().add(left.scale(step / far)));
                lookAlong(left);
                return false;
            }
            setPos(way.removeFirst());
            step -= far;
        }
        return true;
    }

    private void lookAlong(Vec3 direction) {
        float yaw = (float) (Math.atan2(direction.z, direction.x) * 180.0 / Math.PI) - 90.0f;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** A short line of hers above the hotbar of the {@code players} in the cave; it stops nothing and covers nothing of the fight. */
    void say(List<? extends Player> players, String key) {
        for (Player player : players) {
            if (player.level() == level() && player.position().distanceTo(heap) <= HEARD) {
                player.displayClientMessage(Component.translatable(key, getDisplayName()), true);
            }
        }
        playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.2f);
    }

    private void splash() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.6, getZ(), 30, 0.4, 0.3, 0.4, 0.1);
        }
        playSound(SoundEvents.PLAYER_SPLASH, 0.8f, 1.3f);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }
}
