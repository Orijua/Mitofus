package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.CuelebreBalance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Cuélebre, a serpent coiled on its gold (numbers in {@code cuelebre/default.json}, see {@link CuelebreBalance}). This
 * entity is its <b>head</b>, so blows, arrows and skills reach it like any other creature; the coils and the neck are only
 * drawn, from the heap (the {@link #heap anchor}) to the head.
 * <ul>
 *   <li>Using the heap takes one piece of gold, which is never an item. A moment later the head lunges at the thief.</li>
 *   <li>A thief who crosses one of the four gaps with the head behind leads its neck into it: it is stuck, with its throat open.</li>
 *   <li>Not robbed for a while, it yawns with its throat open. The rest of the time its scales stop most of a blow.</li>
 *   <li>It bites and sweeps its tail at whoever stays near the heap.</li>
 * </ul>
 * Only the heap is saved: loaded again, it is at rest there with every piece in place.
 */
public class Cuelebre extends Monster implements BossMob {
    /** What it is doing, synced so the client can pose it. {@code SNAP} and {@code SWING} are the blows just dealt. */
    public enum State {
        REST(true), BITE(true), SNAP(true), SWEEP(true), SWING(true), YAWN(true), ALERT(false), LUNGE(false), STUCK(false), RETURN(false);

        private final boolean robbable;

        State(boolean robbable) {
            this.robbable = robbable;
        }
    }

    /** What came of trying to take a piece. */
    public enum Robbery { TAKEN, NOT_A_THIEF, PIECE_OUT, HEAD_AWAY }

    /** How high over the heap the head rests. */
    private static final double REST_HEIGHT = 2.2;
    /** How high over the ground the head goes through a gap. */
    private static final double GAP_HEIGHT = 0.3;
    /** Before a gap, the head first lines up with it this many blocks away. */
    private static final double LINE_UP = 2.5;
    private static final double TOUCH = 0.25;
    private static final int BLOW_TICKS = 8;
    private static final float TURN = 25.0f;
    private static final int NOBODY = -1;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> HEAP = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> THIEF = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> AIM = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.FLOAT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(BossSupport.barName(this), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.NOTCHED_10);
    private boolean heapSet;
    /** Ticks left in the current state. */
    private int stateTicks;
    /** On the client: when the current state began, in the entity's age. */
    private int stateSince;
    private int ticksSinceHurt;
    private int ticksSinceTheft;
    private int biteCooldown;
    private int sweepCooldown;
    /** Who holds the piece now, only while it is out. */
    @Nullable
    private Player thief;
    private Vec3 thiefWas = Vec3.ZERO;
    private int pieceTicks;
    /** The gap the thief led it into, until the neck gets there and while it is stuck. */
    @Nullable
    private Gap trap;

    public Cuelebre(EntityType<? extends Cuelebre> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
        CuelebreBalance balance = CuelebreBalance.current();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health());
        getAttribute(Attributes.ARMOR).setBaseValue(balance.armor());
        setHealth(getMaxHealth());
        biteCooldown = balance.bite().everySeconds() * 20;
        sweepCooldown = balance.sweep().everySeconds() * 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, CuelebreBalance.DEFAULT.health())
                .add(Attributes.ATTACK_DAMAGE, CuelebreBalance.DEFAULT.bite().damage())
                .add(Attributes.ARMOR, CuelebreBalance.DEFAULT.armor())
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, State.REST.ordinal());
        builder.define(HEAP, BlockPos.ZERO);
        builder.define(THIEF, NOBODY);
        builder.define(AIM, 0.0f);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key)) {
            stateSince = tickCount;
        }
    }

    // --- Its place -------------------------------------------------------------------------------------------------------

    /** The middle of its heap, on the ground: always the corner where four blocks meet, so an even gap can be built around it. */
    public Vec3 heap() {
        return Vec3.atLowerCornerOf(entityData.get(HEAP));
    }

    /** Gives it its heap and puts the head at rest on it. */
    public void settle(BlockPos heap) {
        entityData.set(HEAP, heap.immutable());
        heapSet = true;
        Vec3 home = home();
        moveTo(home.x, home.y, home.z, getYRot(), 0.0f);
    }

    public Vec3 home() {
        return heap().add(0, REST_HEIGHT, 0);
    }

    /** One of the four gaps: a place around the heap, whatever blocks are there. {@code out} points away from the heap. */
    public record Gap(Vec3 center, Vec3 out, double halfWidth, double height) {
        /** Above 0 on the outer side, below 0 on the side of the heap. */
        double side(Vec3 at) {
            return at.subtract(center).dot(out);
        }

        /** Whether going straight from {@code from} to {@code to} goes through it, in either direction. */
        public boolean crossed(Vec3 from, Vec3 to) {
            double before = side(from);
            double after = side(to);
            if (before < 0 == after < 0) {
                return false;
            }
            Vec3 at = from.lerp(to, before / (before - after)).subtract(center);
            double across = Math.abs(at.x * out.z - at.z * out.x);
            return across <= halfWidth && at.y >= -1.0 && at.y < height;
        }
    }

    public List<Gap> gaps() {
        CuelebreBalance.Gaps gaps = CuelebreBalance.current().gaps();
        return Direction.Plane.HORIZONTAL.stream().map(direction -> {
            Vec3 out = Vec3.atLowerCornerOf(direction.getNormal());
            return new Gap(heap().add(out.scale(gaps.distance())), out, gaps.width() / 2, gaps.height());
        }).toList();
    }

    // --- What the client and the tests read ------------------------------------------------------------------------------

    public State state() {
        int ordinal = entityData.get(STATE);
        return ordinal >= 0 && ordinal < State.values().length ? State.values()[ordinal] : State.REST;
    }

    /** On the client: ticks since the current state began. */
    public int stateAge() {
        return tickCount - stateSince;
    }

    /** Where its bite or its tail aims, as a yaw. */
    public float aim() {
        return entityData.get(AIM);
    }

    /** Whether its throat can be reached: stuck in a gap or yawning. */
    public boolean isOpen() {
        return state() == State.STUCK || state() == State.YAWN;
    }

    /** Whether {@code entity} holds its piece of gold. Works on both sides. */
    public boolean isRobbedBy(Entity entity) {
        return entityData.get(THIEF) == entity.getId();
    }

    public boolean isPieceOut() {
        return entityData.get(THIEF) != NOBODY;
    }

    @Override
    public Optional<ResourceLocation> element() {
        return Optional.of(CuelebreBalance.current().element());
    }

    // --- The theft -------------------------------------------------------------------------------------------------------

    /** Whether {@code at} is on the heap: a place too, so digging the gold away does not hide it. */
    public boolean isOnHeap(Vec3 at) {
        Vec3 from = at.subtract(heap());
        double radius = CuelebreBalance.current().theft().heapRadius();
        return from.horizontalDistanceSqr() <= radius * radius && from.y >= -1.0 && from.y <= REST_HEIGHT + 1.0;
    }

    /** {@code player} takes a piece of the heap, if they can. The piece is only a mark on the player: it never is an item. */
    public Robbery rob(Player player) {
        if (!canBeThief(player)) {
            return Robbery.NOT_A_THIEF;
        }
        if (isPieceOut()) {
            return Robbery.PIECE_OUT;
        }
        if (!isAlive() || !state().robbable) {
            return Robbery.HEAD_AWAY;
        }
        CuelebreBalance.Theft theft = CuelebreBalance.current().theft();
        thief = player;
        thiefWas = player.position();
        pieceTicks = theft.pieceSeconds() * 20;
        ticksSinceTheft = 0;
        ticksSinceHurt = 0;
        trap = null;
        entityData.set(THIEF, player.getId());
        setState(State.ALERT, theft.warningTicks());
        playSound(SoundEvents.CHAIN_BREAK, 1.0f, 1.6f);
        playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f);
        return Robbery.TAKEN;
    }

    /** A click on the heap or on the head over it: takes a piece, or says why not. */
    public void robAndTell(Player player) {
        String refusal = switch (rob(player)) {
            case TAKEN -> null;
            case NOT_A_THIEF -> "message.mitofus.cuelebre_ignores";
            case PIECE_OUT -> "message.mitofus.cuelebre_piece_out";
            case HEAD_AWAY -> "message.mitofus.cuelebre_head_away";
        };
        if (refusal != null) {
            player.displayClientMessage(Component.translatable(refusal, getDisplayName()), true);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        double reach = CuelebreBalance.current().theft().heapRadius() + player.entityInteractionRange();
        if (hand != InteractionHand.MAIN_HAND || !isAlive() || player.position().subtract(heap()).horizontalDistanceSqr() > reach * reach) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            robAndTell(player);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private boolean canBeThief(Player player) {
        return isPrey(player) && level().getDifficulty() != Difficulty.PEACEFUL;
    }

    private boolean isPrey(Player player) {
        return player.isAlive() && !player.isRemoved() && player.level() == level() && !player.isCreative() && !player.isSpectator();
    }

    private boolean hasLeft(Player player) {
        double leave = CuelebreBalance.current().theft().leaveRange();
        return !canBeThief(player) || player.position().distanceToSqr(heap()) > leave * leave;
    }

    private void pieceBack() {
        thief = null;
        entityData.set(THIEF, NOBODY);
        playSound(SoundEvents.CHAIN_PLACE, 1.0f, 1.6f);
    }

    // --- The fight -------------------------------------------------------------------------------------------------------

    private void setState(State state, int ticks) {
        entityData.set(STATE, state.ordinal());
        stateTicks = ticks;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        fight(((ServerLevel) level()).players());
        CuelebreBalance balance = CuelebreBalance.current();
        if (tickCount % 20 == 0) {
            BossSupport.healIfLeftAlone(this, ticksSinceHurt, balance.outOfCombatTicks(), balance.regenPercent());
            BossSupport.showBarNear(this, bossEvent);
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    /** One tick of the fight among {@code players} (the level's, or a test's). */
    public void fight(List<? extends Player> players) {
        if (!heapSet) {
            settle(BlockPos.containing(getX() + 0.5, getY(), getZ() + 0.5));
        }
        CuelebreBalance balance = CuelebreBalance.current();
        ticksSinceHurt++;
        ticksSinceTheft++;
        followThief();
        switch (state()) {
            case REST -> rest(balance, players);
            case BITE, SWEEP -> {
                goTo(home(), balance.lunge().returnSpeed(), false);
                face(aim());
                if (--stateTicks <= 0) {
                    boolean bite = state() == State.BITE;
                    blowAmong(bite ? balance.bite() : balance.sweep(), players);
                    setState(bite ? State.SNAP : State.SWING, BLOW_TICKS);
                    playSound(bite ? SoundEvents.EVOKER_FANGS_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
                }
            }
            case SNAP, SWING -> {
                if (--stateTicks <= 0) {
                    setState(State.REST, 0);
                }
            }
            case YAWN -> {
                if (--stateTicks <= 0) {
                    ticksSinceTheft = 0;
                    setState(State.REST, 0);
                }
            }
            case ALERT -> {
                goTo(home(), balance.lunge().returnSpeed(), false);
                faceTo(thief.getEyePosition());
                if (--stateTicks <= 0) {
                    setState(State.LUNGE, 0);
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.0f, 1.4f);
                }
            }
            case LUNGE -> lunge(balance);
            case STUCK -> {
                setPos(trap.center().add(0, GAP_HEIGHT, 0));
                if (tickCount % 10 == 0 && level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.3, getZ(), 3, 0.3, 0.1, 0.3, 0.0);
                }
                if (--stateTicks <= 0) {
                    trap = null;
                    setState(State.RETURN, 0);
                }
            }
            case RETURN -> {
                faceTo(getEyePosition().add(position().subtract(heap()).multiply(1, 0, 1)));
                if (goTo(home(), balance.lunge().returnSpeed(), false)) {
                    setState(State.REST, 0);
                }
            }
        }
    }

    /** Takes the piece back from a thief who is gone or too slow, and sees which gap they go through. */
    private void followThief() {
        if (thief == null) {
            return;
        }
        if (hasLeft(thief) || --pieceTicks <= 0) {
            pieceBack();
            trap = null;
            setState(State.RETURN, 0);
            return;
        }
        Vec3 now = thief.position();
        for (Gap gap : gaps()) {
            if (gap.crossed(thiefWas, now)) {
                // The head is behind when it is still on the side the thief came from.
                trap = gap.side(position()) < 0 == gap.side(thiefWas) < 0 ? gap : null;
            }
        }
        thiefWas = now;
    }

    private void rest(CuelebreBalance balance, List<? extends Player> players) {
        goTo(home(), balance.lunge().returnSpeed(), false);
        biteCooldown--;
        sweepCooldown--;
        if (ticksSinceTheft >= balance.yawn().afterSeconds() * 20) {
            setState(State.YAWN, balance.yawn().seconds() * 20);
            playSound(SoundEvents.RAVAGER_AMBIENT, 1.5f, 0.5f);
            return;
        }
        Player near = players.stream().filter(this::canBeThief).min(Comparator.comparingDouble(this::fromHeap)).orElse(null);
        if (near == null || fromHeap(near) > BossSupport.BAR_RANGE) {
            return;
        }
        faceTo(near.getEyePosition());
        if (sweepCooldown <= 0 && fromHeap(near) <= balance.sweep().range()) {
            startBlow(State.SWEEP, balance.sweep(), near);
            sweepCooldown = balance.sweep().everySeconds() * 20;
        } else if (biteCooldown <= 0 && fromHeap(near) <= balance.bite().range()) {
            startBlow(State.BITE, balance.bite(), near);
            biteCooldown = balance.bite().everySeconds() * 20;
        }
    }

    private double fromHeap(Player player) {
        return player.position().subtract(heap()).horizontalDistance();
    }

    /** Its mouth opens, or the tip of its tail rises: the player's warning. Where it aims no longer changes. */
    private void startBlow(State state, CuelebreBalance.Blow blow, Player target) {
        entityData.set(AIM, yawTo(heap(), target.position()));
        setState(state, blow.warningTicks());
        playSound(state == State.BITE ? SoundEvents.RAVAGER_STUNNED : SoundEvents.SKELETON_AMBIENT, 1.5f, 0.6f);
    }

    /** A bite or a sweep lands on the {@code players} in its range and arc, around the heap. */
    private void blowAmong(CuelebreBalance.Blow blow, List<? extends Player> players) {
        Map<Player, Float> caught = BossSupport.hitWhere(this, players, player -> fromHeap(player) <= blow.range()
                && Math.abs(player.getY() - heap().y) <= REST_HEIGHT + 1.0
                && Mth.degreesDifferenceAbs(yawTo(heap(), player.position()), aim()) <= blow.arc() / 2, blow.damage(), blowElement());
        if (blow.push() > 0) {
            caught.keySet().forEach(player -> {
                Vec3 in = heap().subtract(player.position());
                player.knockback(blow.push(), in.x, in.z);
                player.hurtMarked = true;
            });
        }
    }

    private static ResourceLocation blowElement() {
        return CuelebreBalance.current().element();
    }

    private void lunge(CuelebreBalance balance) {
        if (trap != null) {
            Vec3 gap = trap.center().add(0, GAP_HEIGHT, 0);
            Vec3 off = position().subtract(gap);
            double across = Math.abs(off.x * trap.out().z - off.z * trap.out().x);
            boolean lined = across < 0.3 || off.horizontalDistance() < 0.3;
            // Back from the middle on the side it is on, so it goes in straight.
            Vec3 goal = lined ? gap : gap.add(trap.out().scale(Math.copySign(LINE_UP, trap.side(position()))));
            faceTo(goal.add(0, getEyeHeight(), 0));
            if (goTo(goal, balance.lunge().speed(), true) && lined) {
                turnTo(yawTo(Vec3.ZERO, trap.out().scale(getLookAngle().dot(trap.out()) < 0 ? -1 : 1)));
                pieceBack();
                setState(State.STUCK, balance.lunge().stuckSeconds() * 20);
                playSound(SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
                playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 0.8f);
            }
            return;
        }
        faceTo(thief.getEyePosition());
        goTo(new Vec3(thief.getX(), Math.max(heap().y, thief.getY() + 0.2), thief.getZ()), balance.lunge().speed(), false);
        if (getBoundingBox().inflate(TOUCH).intersects(thief.getBoundingBox())) {
            BossSupport.hitWhere(this, List.of(thief), player -> true, balance.lunge().damage(), blowElement());
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.5f, 0.6f);
            pieceBack();
            setState(State.RETURN, 0);
        }
    }

    /**
     * Moves the head towards {@code goal}, never further than its neck reaches. Rock in the way makes it go over, unless it
     * goes {@code through} a gap: a gap is a place, so nothing built there stops it. Returns whether it is there.
     */
    private boolean goTo(Vec3 goal, double speed, boolean through) {
        Vec3 way = goal.subtract(position());
        Vec3 step = way.length() <= speed ? way : way.normalize().scale(speed);
        if (!through && isBlocked(step)) {
            Vec3 level = step.multiply(1, 0, 1);
            double top = heap().y + CuelebreBalance.current().gaps().height() + 1.0;
            if (level.lengthSqr() > 1.0E-4 && !isBlocked(level)) {
                step = level;
            } else if (getY() + speed <= top) {
                step = new Vec3(0, speed, 0);
            }
        }
        Vec3 stretched = position().add(step).subtract(heap());
        double reach = CuelebreBalance.current().neckReach();
        if (stretched.length() > reach) {
            stretched = stretched.normalize().scale(reach);
        }
        setPos(heap().add(stretched));
        return position().distanceToSqr(goal) < 1.0E-4;
    }

    /** Whether rock is in the way of {@code step}. Its own heap never is. */
    private boolean isBlocked(Vec3 step) {
        Vec3 to = position().add(step);
        double own = CuelebreBalance.current().theft().heapRadius() + getBbWidth();
        return to.subtract(heap()).horizontalDistance() > own
                && level().getBlockCollisions(this, getBoundingBox().move(step).deflate(0.05)).iterator().hasNext();
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
    }

    private void faceTo(Vec3 at) {
        Vec3 way = at.subtract(getEyePosition());
        if (way.horizontalDistanceSqr() > 0.01) {
            face(yawTo(getEyePosition(), at));
        }
        setXRot((float) Mth.clamp(-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG, -45.0, 45.0));
    }

    private void face(float yaw) {
        turnTo(Mth.approachDegrees(getYRot(), yaw, TURN));
    }

    private void turnTo(float yaw) {
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            CuelebreBalance balance = CuelebreBalance.current();
            amount *= (float) (isOpen() ? balance.openDamageTaken() : balance.damageTaken());
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            ticksSinceHurt = 0;
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        if (thief != null) {
            pieceBack();
        }
        super.die(source);
    }

    // --- A head on a neck: nothing else moves it -------------------------------------------------------------------------

    /** It never falls, drifts or is carried along: {@link #fight} alone moves it. */
    @Override
    public void travel(Vec3 input) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /** The coils and the neck are drawn with the head, so it is drawn while any of them is on screen. */
    @Override
    public AABB getBoundingBoxForCulling() {
        double coils = CuelebreBalance.current().sweep().range();
        return getBoundingBox().inflate(1.0).minmax(new AABB(heap(), heap()).inflate(coils, REST_HEIGHT + 2.0, coils));
    }

    // --- Bar, saving and sounds ------------------------------------------------------------------------------------------

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossEvent.setName(BossSupport.barName(this));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (heapSet) {
            tag.put("Heap", NbtUtils.writeBlockPos(entityData.get(HEAP)));
        }
    }

    /** Whatever it was doing, it wakes at rest on its heap. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "Heap").ifPresent(this::settle);
        if (hasCustomName()) {
            bossEvent.setName(BossSupport.barName(this));
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isOpen() ? SoundEvents.RAVAGER_HURT : SoundEvents.NETHERITE_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }
}
