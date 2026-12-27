package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.world.CuelebreCave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * The Cuélebre, a serpent coiled on its gold (numbers in {@code cuelebre/default.json}, see {@link CuelebreBalance}). This
 * entity is its <b>head</b>, so blows, arrows and skills reach it like any other creature. The coils, the neck and the tail are
 * {@link CuelebrePart}s, laid from the heap (the {@link #heap anchor}) to the head: they take blows too, always through the
 * scales, but stop nobody.
 * <ul>
 *   <li>Using the heap takes one piece of gold, which is never an item. A moment later the head lunges at the thief.</li>
 *   <li>A thief who crosses one of the four gaps with the head behind leads its neck into it: it is stuck, with its throat open.</li>
 *   <li>Not robbed for a while, it yawns with its throat open. The rest of the time its scales stop most of a blow.</li>
 *   <li>A shot from beyond the reach of its other blows makes it lunge at the shooter in the same way, now and then. From where
 *   its neck cannot reach, shots bounce off.</li>
 *   <li>It bites and sweeps its tail at whoever stays near the heap.</li>
 *   <li>Second phase: it also hisses a cone of bad breath that never kills, and a gap that held it stays closed with rubble for
 *   a while. The rubble is no block: it is drawn, and pushes players back. One gap is always open.</li>
 *   <li>Third phase: its wings are open. It lunges faster and beats them at whoever is in front. It never flies.</li>
 *   <li>A shield stops any of its blows, but the lunge and the wing beat put it out of use for a while.</li>
 *   <li>A theft cancels the warning of a bite or a sweep. It never cancels a hiss or a wing beat: while one goes on, or if one is
 *   due, the gold cannot be taken. A theft also comes before a shot it was about to answer.</li>
 *   <li>In its cave, the {@link Xana} it keeps tells the players the trick when it wakes.</li>
 *   <li>Beaten, it plays its {@link #tickDeath ending}, which hurts nobody, and only then leaves its reward on the heap.</li>
 * </ul>
 * In its cave ({@link CuelebreRising}) it lies asleep until a player comes near. Saved are its heap, its phase and, during the
 * ending, the reward it still owes: loaded again, it is at rest or asleep on its heap with every piece in place.
 */
public class Cuelebre extends Monster implements BossMob, BossRising.Sleeper {
    /**
     * What it is doing, synced so the client can pose it. {@code SNAP}, {@code SWING} and {@code BEAT} are the blows just dealt by
     * {@code BITE}, {@code SWEEP} and {@code WINGS}, their warnings; {@code HISS} is the warning of {@code BREATH}.
     */
    public enum State {
        REST(true), BITE(true), SNAP(true), SWEEP(true), SWING(true), YAWN(true), HISS(false), BREATH(false),
        WINGS(false), BEAT(true), ALERT(false), LUNGE(false), STUCK(false), RETURN(false), SLEEP(false), STIR(false), ENDING(false);

        private final boolean robbable;

        State(boolean robbable) {
            this.robbable = robbable;
        }
    }

    /** What came of trying to take a piece. */
    public enum Robbery { TAKEN, NOT_A_THIEF, PIECE_OUT, HEAD_AWAY, STRIKING, ASLEEP }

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
    /** How often its breath hurts, and how often it is drawn. */
    private static final int BREATH_TICKS = 20;
    private static final int BREATH_CUE_TICKS = 5;
    /** What its breath leaves at least: half a heart. */
    private static final float LEAST_HEALTH = 1.0f;
    /** A new phase starts with a moment to see it before its first blow. */
    private static final int NEW_BLOW_TICKS = 60;
    /** How far to each side of a closed gap its rubble pushes, and how hard. */
    private static final double RUBBLE_DEPTH = 1.4;
    private static final double RUBBLE_PUSH = 0.5;
    private static final int STARS_TICKS = 10;
    /** After it wakes, and after the notice of it, its captive speaks: first who she is, then the trick. */
    private static final int CAPTIVE_LINE_TICKS = 50;
    private static final int HINT_LINE_TICKS = 115;
    private static final int SAID = -1;
    /** The game's own entity event for a shield that is knocked down: its sound. */
    private static final byte SHIELD_DOWN_EVENT = 30;
    /** Tells the clients at once that its ending began; no entity event of the game has this number. */
    private static final byte ENDING_EVENT = 90;
    /** Whoever is this close to its ending is watching it. */
    private static final double ENDING_RANGE = 32.0;
    /** How far from the middle of the heap each piece of the reward lies: still on its top step. */
    private static final double REWARD_APART = 0.7;
    private static final float REWARD_TURNED = 15.0f;

    public static final ResourceLocation BREATH_CUE = Mitofus.id("cuelebre/breath");
    public static final ResourceLocation WING_BEAT_CUE = Mitofus.id("cuelebre/wing_beat");
    /** Stars over the head: only while it is stuck, never in a yawn, so the long opening is told apart. */
    public static final ResourceLocation STUCK_CUE = Mitofus.id("cuelebre/stuck");
    /** Rubble falls into a gap, or is gone from it. */
    public static final ResourceLocation RUBBLE_CUE = Mitofus.id("cuelebre/rubble");
    /** A shot from too far bounces off its scales. */
    public static final ResourceLocation BOUNCE_CUE = Mitofus.id("cuelebre/bounce");
    public static final ResourceLocation PETRIFIED_CUE = Mitofus.id("cuelebre/petrified");

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> HEAP = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> THIEF = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> AIM = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.INT);
    /** One bit for each of the {@link #gaps} that is closed with rubble. */
    private static final EntityDataAccessor<Integer> CLOSED = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.INT);
    /** Where the mouth of its cave is from the heap: the rest of the cave is laid out from there. */
    private static final EntityDataAccessor<Direction> LAIR = SynchedEntityData.defineId(Cuelebre.class, EntityDataSerializers.DIRECTION);

    private final ServerBossEvent bossEvent = new ServerBossEvent(BossSupport.barName(this), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.NOTCHED_10);
    private final BossPhases phases = new BossPhases(bossEvent, BossEvent.BossBarColor.YELLOW);
    private boolean heapSet;
    /** Ticks left in the current state. */
    private int stateTicks;
    /** On the client: when the current state began, in the entity's age. */
    private int stateSince;
    private int ticksSinceHurt;
    private int ticksSinceTheft;
    private int biteCooldown;
    private int sweepCooldown;
    private int hissCooldown;
    private int beatCooldown;
    private int answerCooldown;
    /** Ticks awake in this fight, only until its captive has said her lines. */
    private int awakeFor = SAID;
    /** Ticks each of the {@link #gaps} stays closed; 0 is open. */
    private final int[] closedFor = new int[Direction.Plane.HORIZONTAL.length()];
    /** Whether the damage it deals now may not kill. */
    private boolean sparing;
    /** The xana it keeps, only while both are loaded. */
    @Nullable
    private Xana captive;
    /** What it leaves on the heap at the end of its ending. */
    private final List<ItemStack> reward = new ArrayList<>();
    /** Who it warns or lunges at now: the thief while the piece is out, or whoever shot it. */
    @Nullable
    private Player chased;
    private Vec3 chasedWas = Vec3.ZERO;
    private int chaseTicks;
    /** Who shot it from afar and gets its answer as soon as it is at rest. */
    @Nullable
    private Player shooter;
    /** Whose shield stopped the blow being dealt now. */
    private final List<Player> blockers = new ArrayList<>();
    /** The gap they led it into, until the neck gets there and while it is stuck. */
    @Nullable
    private Gap trap;
    /** The coils, the neck and the tail. Null only while the game builds the head. */
    private final CuelebrePart[] body;
    /** What the blow being dealt now struck, itself or one of its parts, only while it is dealt. */
    @Nullable
    private Entity struck;
    /** What the last blow struck, who or what dealt it, and when. */
    @Nullable
    private Entity lastStruck;
    private int lastStriker = NOBODY;
    private long lastStruckAt;

    public Cuelebre(EntityType<? extends Cuelebre> type, Level level) {
        super(type, level);
        xpReward = 40;
        noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
        CuelebreBalance balance = CuelebreBalance.current();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health());
        getAttribute(Attributes.ARMOR).setBaseValue(balance.armor());
        setHealth(getMaxHealth());
        biteCooldown = balance.bite().everySeconds() * 20;
        sweepCooldown = balance.sweep().everySeconds() * 20;
        body = IntStream.range(0, CuelebreBody.PARTS).mapToObj(i -> new CuelebrePart(this, i < CuelebreBody.COIL_PARTS)).toArray(CuelebrePart[]::new);
        setId(ENTITY_COUNTER.getAndAdd(body.length + 1) + 1); // its parts take the numbers after its own, on both sides
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, Cuelebre::onDrops);
        gameBus.addListener(EventPriority.LOWEST, Cuelebre::onDamage);
    }

    /** Its reward is rolled at its death, with everything that adds to it, but waits for the end of the ending. */
    private static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Cuelebre boss) {
            event.getDrops().forEach(drop -> boss.reward.add(drop.getItem().copy()));
            event.setCanceled(true);
        }
    }

    /** After armor and every bonus: its breath leaves at least half a heart. */
    private static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getSource().getEntity() instanceof Cuelebre boss && boss.sparing) {
            LivingEntity hurt = event.getEntity();
            float most = Math.max(0.0f, hurt.getHealth() + hurt.getAbsorptionAmount() - LEAST_HEALTH);
            event.setNewDamage(Math.min(event.getNewDamage(), most));
        }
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
        builder.define(PHASE, 1);
        builder.define(CLOSED, 0);
        builder.define(LAIR, Direction.SOUTH);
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
        layBody();
    }

    /** Its cave opens to {@code mouth} from the heap. */
    public void setLair(Direction mouth) {
        entityData.set(LAIR, mouth);
    }

    /** A spot of its cave: {@code x} to the side and {@code z} towards the mouth of the cave, from the middle of the heap. */
    public Vec3 inLair(double x, double y, double z) {
        return heap().add(CuelebreCave.turned(entityData.get(LAIR), new Vec3(x, y, z)));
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

    /** Whether the gap at {@code index} of {@link #gaps} is closed with rubble. Works on both sides. */
    public boolean isClosed(int index) {
        return (entityData.get(CLOSED) & 1 << index) != 0;
    }

    /** Rubble falls into a gap for a while. If that left none open, the one that was going to open first does it now. */
    private void close(int index) {
        closedFor[index] = CuelebreBalance.current().phases().rubbleSeconds() * 20;
        if (closedFor[index] > 0) {
            rubbleCue(index);
        }
        if (Arrays.stream(closedFor).allMatch(ticks -> ticks > 0)) {
            IntStream.range(0, closedFor.length).filter(other -> other != index).boxed()
                    .min(Comparator.comparingInt(other -> closedFor[other])).ifPresent(this::open);
        }
        syncClosed();
    }

    private void open(int index) {
        closedFor[index] = 0;
        rubbleCue(index);
    }

    private void openAll() {
        Arrays.fill(closedFor, 0);
        syncClosed();
    }

    private void syncClosed() {
        entityData.set(CLOSED, IntStream.range(0, closedFor.length).filter(index -> closedFor[index] > 0).map(index -> 1 << index).sum());
    }

    private void rubbleCue(int index) {
        Gap gap = gaps().get(index);
        cue(RUBBLE_CUE, gap.center().add(0, 1.0, 0), gap.out(), 1.0, 0.0);
    }

    /** The rubble of the closed gaps clears with time, and pushes whoever walks into it back to their side. */
    private void tickRubble(List<? extends Player> players) {
        if (entityData.get(CLOSED) == 0) {
            return;
        }
        List<Gap> gaps = gaps();
        for (int i = 0; i < closedFor.length; i++) {
            if (closedFor[i] == 0) {
                continue;
            }
            if (--closedFor[i] == 0) {
                open(i);
                continue;
            }
            Gap gap = gaps.get(i);
            for (Player player : players) {
                double side = gap.side(player.position());
                if (isPrey(player) && Math.abs(side) < RUBBLE_DEPTH && gap.crossed(player.position().add(gap.out().scale(-side - 1)),
                        player.position().add(gap.out().scale(-side + 1)))) {
                    Vec3 back = gap.out().scale(side < 0 ? -RUBBLE_PUSH : RUBBLE_PUSH);
                    player.setDeltaMovement(back.x, player.getDeltaMovement().y, back.z);
                    player.hurtMarked = true;
                }
            }
        }
        syncClosed();
    }

    // --- Its body --------------------------------------------------------------------------------------------------------

    @Override
    public void setId(int id) {
        super.setId(id);
        if (body != null) {
            for (int i = 0; i < body.length; i++) {
                body[i].setId(id + i + 1);
            }
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public CuelebrePart[] getParts() {
        return body;
    }

    private void layBody() {
        List<AABB> boxes = CuelebreBody.boxes(this);
        for (int i = 0; i < body.length; i++) {
            body[i].lie(boxes.get(i));
        }
    }

    /** The server lays its body in {@link #fight}; the client does it here, so the crosshair finds it. */
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            layBody();
        }
    }

    /** Where the blow being dealt landed, or the middle of the head. */
    public Vec3 struckAt() {
        return (struck == null ? this : struck).getBoundingBox().getCenter();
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
    public int phase() {
        return entityData.get(PHASE);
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
        if (isAsleep()) {
            return Robbery.ASLEEP;
        }
        if (!canBeRobbedNow()) {
            return state() == State.HISS || state() == State.BREATH || state() == State.WINGS ? Robbery.STRIKING : Robbery.HEAD_AWAY;
        }
        letGo(); // of a shooter it was only warning
        if (startDueBlow(player)) {
            return Robbery.STRIKING;
        }
        ticksSinceTheft = 0;
        ticksSinceHurt = 0;
        entityData.set(THIEF, player.getId());
        playSound(SoundEvents.CHAIN_BREAK, 1.0f, 1.6f);
        chase(player);
        return Robbery.TAKEN;
    }

    /** It warns {@code player}, a thief or a shooter, and then lunges at them. */
    private void chase(Player player) {
        CuelebreBalance.Theft theft = CuelebreBalance.current().theft();
        chased = player;
        chasedWas = player.position();
        chaseTicks = theft.pieceSeconds() * 20;
        shooter = null;
        trap = null;
        setState(State.ALERT, theft.warningTicks());
        playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f);
    }

    /** Also while it only warns a shooter: a theft comes first. */
    boolean canBeRobbedNow() {
        return isAlive() && (state().robbable || state() == State.ALERT && !isPieceOut());
    }

    /** A click on the heap or on the head over it: takes a piece, or says why not. */
    public void robAndTell(Player player) {
        String refusal = switch (rob(player)) {
            case TAKEN -> null;
            case NOT_A_THIEF -> "message.mitofus.cuelebre_ignores";
            case PIECE_OUT -> "message.mitofus.cuelebre_piece_out";
            case HEAD_AWAY -> "message.mitofus.cuelebre_head_away";
            case STRIKING -> "message.mitofus.cuelebre_striking";
            case ASLEEP -> "message.mitofus.cuelebre_asleep";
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

    /** It chases nobody any more, and the piece, if it was out, is back. */
    private void letGo() {
        chased = null;
        if (isPieceOut()) {
            entityData.set(THIEF, NOBODY);
            playSound(SoundEvents.CHAIN_PLACE, 1.0f, 1.6f);
        }
    }

    // --- The shots -------------------------------------------------------------------------------------------------------

    /** Whether none of the blows it has in this phase gets to {@code player}, too far or too high. */
    private boolean isBeyondBlows(Player player) {
        CuelebreBalance balance = CuelebreBalance.current();
        double reach = Math.max(balance.bite().range(), balance.sweep().range());
        if (phases.now() >= 2) {
            reach = Math.max(reach, balance.phases().hiss().range());
        }
        if (phases.now() >= 3) {
            reach = Math.max(reach, balance.phases().wingBeat().range());
        }
        return fromHeap(player) > reach + balance.lunge().shots().beyondBlows() || !isAtItsHeight(player);
    }

    /** Whether its lunge can touch {@code player} where they are now, with its neck stretched. */
    private boolean neckReaches(Player player) {
        return player.level() == level() && getDimensions(getPose()).makeBoundingBox(withinReach(lungeGoal(player))).inflate(TOUCH)
                .intersects(player.getBoundingBox());
    }

    private Vec3 lungeGoal(Player player) {
        return new Vec3(player.getX(), Math.max(heap().y, player.getY() + 0.2), player.getZ());
    }

    private boolean isWorthAnAnswer(Player player) {
        return canBeThief(player) && isBeyondBlows(player) && neckReaches(player);
    }

    /** {@code player}'s shot hurt it. A shot at its open throat, or while it is already after somebody, gets no answer. */
    private void shotBy(Player player) {
        if (answerCooldown <= 0 && chased == null && !isOpen() && state() != State.RETURN && isWorthAnAnswer(player)) {
            shooter = player;
        }
    }

    /** At rest: warns whoever shot it and then lunges at them, if they are still there. */
    private boolean answerShot() {
        Player player = shooter;
        shooter = null;
        if (player == null || !isWorthAnAnswer(player)) {
            return false;
        }
        answerCooldown = CuelebreBalance.current().lunge().shots().everySeconds() * 20;
        chase(player);
        return true;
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
        if (tickCount % 20 == 0 && getTags().contains(BossRising.RISEN_TAG)) {
            captive((ServerLevel) level());
        }
        if (tickCount % 20 == 0 && !isAsleep()) {
            if (BossSupport.healIfLeftAlone(this, ticksSinceHurt, balance.outOfCombatTicks(), balance.leftAlone().regenPercent())) {
                calmDown();
            }
            if (BossRising.isLeft(CuelebreRising.SITE, this, ticksSinceHurt)) {
                fallAsleep();
                return;
            }
            BossSupport.showBarNear(this, bossEvent);
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    /** One tick of the fight among {@code players} (the level's, or a test's). */
    public void fight(List<? extends Player> players) {
        if (!heapSet) {
            settle(BlockPos.containing(getX() + 0.5, getY(), getZ() + 0.5));
        }
        if (isAsleep()) {
            return;
        }
        CuelebreBalance balance = CuelebreBalance.current();
        ticksSinceHurt++;
        ticksSinceTheft++;
        // In every state, so a player who robs without rest meets each blow as often as one who does not.
        biteCooldown--;
        sweepCooldown--;
        hissCooldown--;
        beatCooldown--;
        answerCooldown--;
        followChased();
        captiveSpeaks(players);
        tickRubble(players);
        switch (state()) {
            case REST -> rest(balance, players);
            case BITE -> warned(players, balance.bite(), State.SNAP, SoundEvents.EVOKER_FANGS_ATTACK);
            case SWEEP -> warned(players, balance.sweep(), State.SWING, SoundEvents.PLAYER_ATTACK_SWEEP);
            case WINGS -> {
                CuelebreBalance.Blow beat = balance.phases().wingBeat();
                if (warned(players, beat, State.BEAT, SoundEvents.ENDER_DRAGON_FLAP)) {
                    knockShieldsDown();
                    cue(WING_BEAT_CUE, heap().add(0, 0.6, 0), Vec3.directionFromRotation(0, aim()), beat.range(), beat.arc());
                }
            }
            case SNAP, SWING, BEAT -> {
                if (--stateTicks <= 0) {
                    setState(State.REST, 0);
                }
            }
            case HISS -> {
                goTo(home(), balance.lunge().returnSpeed(), false);
                face(aim());
                if (--stateTicks <= 0) {
                    setState(State.BREATH, balance.phases().hiss().seconds() * 20);
                    playSound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.5f);
                }
            }
            case BREATH -> {
                face(aim());
                stateTicks--;
                breathe(balance.phases().hiss(), players);
                if (stateTicks <= 0) {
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
                faceTo(chased.getEyePosition());
                if (--stateTicks <= 0) {
                    setState(State.LUNGE, 0);
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.0f, 1.4f);
                }
            }
            case LUNGE -> lunge(balance);
            case STUCK -> {
                setPos(trap.center().add(0, GAP_HEIGHT, 0));
                if (stateTicks % STARS_TICKS == 0) {
                    cue(STUCK_CUE, position().add(0, getBbHeight() + 0.7, 0), getLookAngle(), 1.0, 360.0);
                }
                if (--stateTicks <= 0) {
                    int held = gaps().indexOf(trap);
                    if (phases.now() >= 2 && held >= 0) { // a /reload may have moved the gaps
                        close(held);
                    }
                    trap = null;
                    setState(State.RETURN, 0);
                }
            }
            case SLEEP, STIR, ENDING -> {
            }
            case RETURN -> {
                faceTo(getEyePosition().add(position().subtract(heap()).multiply(1, 0, 1)));
                if (goTo(home(), balance.lunge().returnSpeed(), false)) {
                    setState(State.REST, 0);
                }
            }
        }
        layBody();
    }

    /** Gives up on a thief or a shooter who is gone or after too long, and sees which gap they go through. */
    private void followChased() {
        if (chased == null) {
            return;
        }
        if (hasLeft(chased) || --chaseTicks <= 0) {
            letGo();
            trap = null;
            setState(State.RETURN, 0);
            return;
        }
        Vec3 now = chased.position();
        List<Gap> gaps = gaps();
        for (int i = 0; i < gaps.size(); i++) {
            Gap gap = gaps.get(i);
            if (closedFor[i] == 0 && gap.crossed(chasedWas, now)) {
                // The head is behind when it is still on the side they came from.
                trap = gap.side(position()) < 0 == gap.side(chasedWas) < 0 ? gap : null;
            }
        }
        chasedWas = now;
    }

    private void rest(CuelebreBalance balance, List<? extends Player> players) {
        goTo(home(), balance.lunge().returnSpeed(), false);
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
        if (startDueBlow(near) || answerShot()) {
            return;
        }
        if (sweepCooldown <= 0 && fromHeap(near) <= balance.sweep().range()) {
            startBlow(State.SWEEP, balance.sweep().warningTicks(), near, SoundEvents.SKELETON_AMBIENT);
            sweepCooldown = balance.sweep().everySeconds() * 20;
        } else if (biteCooldown <= 0 && fromHeap(near) <= balance.bite().range()) {
            startBlow(State.BITE, balance.bite().warningTicks(), near, SoundEvents.RAVAGER_STUNNED);
            biteCooldown = balance.bite().everySeconds() * 20;
        }
    }

    /** Starts the wing beat or the hiss at {@code target}, if its phase has it, its rest is over and it reaches them. */
    private boolean startDueBlow(Player target) {
        CuelebreBalance.Phases added = CuelebreBalance.current().phases();
        if (phases.now() >= 3 && beatCooldown <= 0 && fromHeap(target) <= added.wingBeat().range()) {
            startBlow(State.WINGS, added.wingBeat().warningTicks(), target, SoundEvents.PHANTOM_FLAP);
            beatCooldown = added.wingBeat().everySeconds() * 20;
            return true;
        }
        if (phases.now() >= 2 && hissCooldown <= 0 && fromHeap(target) <= added.hiss().range()) {
            startBlow(State.HISS, added.hiss().warningTicks(), target, SoundEvents.CAT_HISS);
            hissCooldown = added.hiss().everySeconds() * 20;
            return true;
        }
        return false;
    }

    private double fromHeap(Player player) {
        return player.position().subtract(heap()).horizontalDistance();
    }

    /** Its mouth opens, the tip of its tail rises, its throat swells or its wings spread: the warning. Where it aims no longer changes. */
    private void startBlow(State state, int warningTicks, Player target, SoundEvent sound) {
        entityData.set(AIM, yawTo(heap(), target.position()));
        setState(state, warningTicks);
        playSound(sound, 1.5f, 0.6f);
    }

    /** One tick of the warning of {@code blow}. At its end the blow lands and shows as {@code dealt}; returns whether it did. */
    private boolean warned(List<? extends Player> players, CuelebreBalance.Blow blow, State dealt, SoundEvent sound) {
        goTo(home(), CuelebreBalance.current().lunge().returnSpeed(), false);
        face(aim());
        if (--stateTicks > 0) {
            return false;
        }
        blowAmong(blow, players);
        setState(dealt, BLOW_TICKS);
        playSound(sound, 1.5f, 0.6f);
        return true;
    }

    /** One tick of its breath: drawn over the whole cone, it hurts once a second and never kills. */
    private void breathe(CuelebreBalance.Hiss hiss, List<? extends Player> players) {
        if (stateTicks % BREATH_CUE_TICKS == 0) {
            Vec3 aimed = Vec3.directionFromRotation(0, aim());
            for (double part = 1; part <= 3; part++) {
                cue(BREATH_CUE, heap().add(0, 0.5, 0), aimed, hiss.range() * part / 3, hiss.arc());
            }
        }
        if (stateTicks % BREATH_TICKS != 0) {
            return;
        }
        sparing = true;
        try {
            BossSupport.hitWhere(this, players, player -> isInFront(player, hiss.range(), hiss.arc()) && player.getHealth() > LEAST_HEALTH,
                    hiss.damagePerSecond(), blowElement());
        } finally {
            sparing = false;
        }
    }

    private boolean isInFront(Player player, double range, double arc) {
        return fromHeap(player) <= range && isAtItsHeight(player)
                && Mth.degreesDifferenceAbs(yawTo(heap(), player.position()), aim()) <= arc / 2;
    }

    private boolean isAtItsHeight(Player player) {
        return Math.abs(player.getY() - heap().y) <= REST_HEIGHT + 1.0;
    }

    private void cue(ResourceLocation cue, Vec3 at, Vec3 direction, double reach, double arc) {
        VfxEvents.cast(this, Optional.empty(), cue, at, direction, reach, arc, Optional.empty(), phases.now());
    }

    /** A bite or a sweep lands on the {@code players} in its range and arc, around the heap. */
    private void blowAmong(CuelebreBalance.Blow blow, List<? extends Player> players) {
        blockers.clear();
        Map<Player, Float> caught = BossSupport.hitWhere(this, players, player -> isInFront(player, blow.range(), blow.arc()),
                blow.damage(), blowElement());
        if (blow.push() > 0) {
            caught.keySet().forEach(player -> {
                Vec3 in = heap().subtract(player.position());
                player.knockback(blow.push(), in.x, in.z);
                player.hurtMarked = true;
            });
        }
    }

    @Override
    protected void blockedByShield(LivingEntity defender) {
        super.blockedByShield(defender);
        if (defender instanceof Player player) {
            blockers.add(player);
        }
    }

    /**
     * The shields that stopped the blow just dealt are out of use for a while, as after an axe. It comes after the push of the
     * blow, so a shield that keeps its holder in place still does.
     */
    private void knockShieldsDown() {
        int ticks = CuelebreBalance.current().lunge().shieldDownSeconds() * 20;
        for (Player player : blockers) {
            if (ticks > 0 && player.isUsingItem()) {
                player.getCooldowns().addCooldown(player.getUseItem().getItem(), ticks);
                player.stopUsingItem();
                level().broadcastEntityEvent(player, SHIELD_DOWN_EVENT);
            }
        }
        blockers.clear();
    }

    private static ResourceLocation blowElement() {
        return CuelebreBalance.current().element();
    }

    private void lunge(CuelebreBalance balance) {
        double speed = phases.now() >= 3 ? balance.phases().lungeSpeed() : balance.lunge().speed();
        if (trap != null) {
            Vec3 gap = trap.center().add(0, GAP_HEIGHT, 0);
            Vec3 off = position().subtract(gap);
            double across = Math.abs(off.x * trap.out().z - off.z * trap.out().x);
            boolean lined = across < 0.3 || off.horizontalDistance() < 0.3;
            // Back from the middle on the side it is on, so it goes in straight.
            Vec3 goal = lined ? gap : gap.add(trap.out().scale(Math.copySign(LINE_UP, trap.side(position()))));
            faceTo(goal.add(0, getEyeHeight(), 0));
            if (goTo(goal, speed, true) && lined) {
                turnTo(yawTo(Vec3.ZERO, trap.out().scale(getLookAngle().dot(trap.out()) < 0 ? -1 : 1)));
                letGo();
                setState(State.STUCK, balance.lunge().stuckSeconds() * 20);
                playSound(SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
                playSound(SoundEvents.RAVAGER_STUNNED, 1.5f, 0.8f);
            }
            return;
        }
        faceTo(chased.getEyePosition());
        goTo(lungeGoal(chased), speed, false);
        if (getBoundingBox().inflate(TOUCH).intersects(chased.getBoundingBox())) {
            blockers.clear();
            BossSupport.hitWhere(this, List.of(chased), player -> true, balance.lunge().damage(), blowElement());
            knockShieldsDown();
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.5f, 0.6f);
            letGo();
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
        setPos(withinReach(position().add(step)));
        return position().distanceToSqr(goal) < 1.0E-4;
    }

    /** {@code at}, or as near to it as its neck gets. */
    private Vec3 withinReach(Vec3 at) {
        Vec3 stretched = at.subtract(heap());
        double reach = CuelebreBalance.current().neckReach();
        return stretched.length() > reach ? heap().add(stretched.normalize().scale(reach)) : at;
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
        return hurtOn(this, source, amount);
    }

    /** A blow on {@code on}, its head or one of its parts. */
    boolean hurtOn(Entity on, DamageSource source, float amount) {
        if (level().isClientSide || isSameBlow(on, source)) {
            return false;
        }
        Player marksman = source.getDirectEntity() instanceof Projectile && source.getEntity() instanceof Player player ? player : null;
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (isAsleep()) {
                return false; // nothing gets through its scales until it wakes
            }
            if (marksman != null && isAlive() && !neckReaches(marksman)) {
                cue(BOUNCE_CUE, source.getDirectEntity().position(), marksman.getEyePosition().subtract(position()), 0.0, 0.0);
                playSound(SoundEvents.SHIELD_BLOCK, 1.5f, 0.6f);
                return false;
            }
            CuelebreBalance balance = CuelebreBalance.current();
            amount *= (float) (isOpen() && (on == this || goesToTheHead(source)) ? balance.openDamageTaken() : balance.damageTaken());
        }
        struck = on;
        boolean hurt = super.hurt(source, amount);
        struck = null;
        if (hurt) {
            ticksSinceHurt = 0;
            lastStruck = on;
            lastStriker = source.getDirectEntity() == null ? NOBODY : source.getDirectEntity().getId();
            lastStruckAt = level().getGameTime();
        }
        if (hurt && isAlive()) {
            phases.reach(CuelebreBalance.current().phases().at(getHealth() / getMaxHealth()), this::enterPhase);
            if (marksman != null) {
                shotBy(marksman);
            }
        }
        return hurt;
    }

    /**
     * Whether this is the last blow again, on another part of it: the sweep of the same swing, a blast, or an arrow that went
     * through. Without this the bigger of the two would count.
     */
    private boolean isSameBlow(Entity on, DamageSource source) {
        Entity striker = source.getDirectEntity();
        return striker != null && striker.getId() == lastStriker && on != lastStruck && invulnerableTime > 10
                && (level().getGameTime() == lastStruckAt || striker instanceof Projectile);
    }

    /**
     * Whether a blow that met its neck was on its way to the head, with no rock between. Inside a gap the neck fills the way to
     * the throat, which must be reached from both sides.
     */
    private boolean goesToTheHead(DamageSource source) {
        Entity striker = source.getDirectEntity();
        if (striker == null) {
            return false;
        }
        boolean flying = striker instanceof Projectile;
        Vec3 from = flying ? striker.position() : striker.getEyePosition();
        Vec3 way = flying ? striker.getDeltaMovement().normalize() : striker.getLookAngle();
        double reach = striker instanceof Player player ? player.entityInteractionRange() : CuelebreBalance.current().neckReach();
        Optional<Vec3> met = getBoundingBox().contains(from) ? Optional.of(from) : getBoundingBox().clip(from, from.add(way.scale(reach)));
        return met.isPresent() && level().clip(new ClipContext(from, met.get(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, striker))
                .getType() == HitResult.Type.MISS;
    }

    private void enterPhase(int phase) {
        entityData.set(PHASE, phase);
        if (phase == 2) {
            hissCooldown = NEW_BLOW_TICKS;
        } else {
            beatCooldown = NEW_BLOW_TICKS;
        }
        playSound(SoundEvents.RAVAGER_ROAR, 2.0f, phase == 2 ? 0.7f : 0.5f);
        BossSupport.announce(this, bossEvent, phase == 2 ? "message.mitofus.cuelebre_phase_two" : "message.mitofus.cuelebre_phase_three");
    }

    /** Whole again after being left alone: the next fight starts from the first phase, with every gap open. */
    private void calmDown() {
        phases.calm();
        entityData.set(PHASE, phases.now());
        openAll();
    }

    // --- Asleep in its cave ----------------------------------------------------------------------------------------------

    @Override
    public void layDown(Marker stone) {
        Direction mouth = Direction.fromYRot(stone.getYRot());
        setLair(mouth);
        settle(BlockPos.containing(CuelebreCave.heapOf(stone.position(), mouth).add(0.5, 0.5, 0.5)));
        fallAsleep();
    }

    private void fallAsleep() {
        calmDown();
        shooter = null;
        awakeFor = SAID;
        setPos(home());
        setState(State.SLEEP, 0);
        bossEvent.removeAllPlayers();
    }

    @Override
    public boolean isAsleep() {
        return state() == State.SLEEP || state() == State.STIR;
    }

    @Override
    public void stir() {
        setState(State.STIR, 0);
    }

    @Override
    public void wakeUp() {
        if (isAsleep()) {
            awakeFor = 0;
        }
        ticksSinceHurt = 0;
        ticksSinceTheft = 0;
        setState(State.REST, 0);
    }

    /** Soon after it wakes in its cave, the xana tells the {@code players} there who she is and then the trick: each line once. */
    private void captiveSpeaks(List<? extends Player> players) {
        if (awakeFor == SAID) {
            return;
        }
        awakeFor++;
        if (awakeFor != CAPTIVE_LINE_TICKS && awakeFor != HINT_LINE_TICKS) {
            return;
        }
        boolean last = awakeFor == HINT_LINE_TICKS;
        Xana xana = captive((ServerLevel) level());
        if (xana != null) {
            xana.say(players, last ? "message.mitofus.xana_hint" : "message.mitofus.xana_captive");
        }
        if (last) {
            awakeFor = SAID;
        }
    }

    // --- The ending ------------------------------------------------------------------------------------------------------

    /** What it owes is settled here (experience, the rest of its cave, the milestone); the reward itself waits for the ending. */
    @Override
    public void die(DamageSource source) {
        letGo();
        trap = null;
        openAll();
        setState(State.ENDING, 0);
        // Ahead of the notices of what the death pays, which would otherwise reach the client before the new state.
        level().broadcastEntityEvent(this, ENDING_EVENT);
        super.die(source);
        bossEvent.setProgress(0.0f);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == ENDING_EVENT) {
            setState(State.ENDING, 0);
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Whether an ending is going on around {@code player}, until the xana is back in the water. Works on both sides. */
    public static boolean isEndingNear(Player player) {
        AABB around = player.getBoundingBox().inflate(ENDING_RANGE);
        return !player.level().getEntitiesOfClass(Cuelebre.class, around, boss -> boss.state() == State.ENDING).isEmpty()
                || !player.level().getEntitiesOfClass(Xana.class, around, xana -> !xana.isCaptive()).isEmpty();
    }

    /**
     * The ending, a tick at a time: a red-hot stone rolls down its throat, it curls up on its heap and turns to rock, and the
     * xana, free, comes to the heap and leaves the reward. It goes on where it was after a restart, and the reward is paid by the
     * tick that removes it, so never twice.
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        CuelebreBalance balance = CuelebreBalance.current();
        int whole = balance.defeat().endingTicks();
        if (deathTime == whole / 4) {
            playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 1.5f, 0.6f);
            Xana xana = captive(server);
            if (xana != null) {
                xana.free(whole - deathTime);
            }
        }
        if (deathTime > whole / 4) {
            goTo(home(), balance.lunge().returnSpeed(), true);
        }
        if (deathTime == whole * 3 / 4) {
            cue(PETRIFIED_CUE, heap().add(0, 1.0, 0), new Vec3(0, 0, 1), 3.0, 360.0);
        }
        if (deathTime >= whole) {
            payReward(server);
            cue(RUBBLE_CUE, heap().add(0, 1.0, 0), new Vec3(0, 0, 1), 3.0, 360.0);
            remove(RemovalReason.KILLED);
        }
    }

    /** The xana in the pool of its cave; she is there from the first time somebody asks. */
    private @Nullable Xana captive(ServerLevel server) {
        if (captive == null || captive.isRemoved()) {
            captive = Xana.captive(server, this);
        }
        return captive;
    }

    private void payReward(ServerLevel server) {
        for (int i = 0; i < reward.size(); i++) {
            // Apart on the top of the heap, and turned a little so that none hides another from any of the gaps.
            Vec3 at = home().add(CuelebreBody.onRing(REWARD_TURNED + 360.0f * i / reward.size(), REWARD_APART));
            ItemEntity left = new ItemEntity(server, at.x, at.y, at.z, reward.get(i), 0.0, 0.1, 0.0);
            left.setExtendedLifetime();
            server.addFreshEntity(left);
        }
        reward.clear();
    }

    /** On Peaceful it goes like any monster, but not in the middle of its ending. */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return isAlive();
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
        tag.putInt("Lair", entityData.get(LAIR).get2DDataValue());
        tag.putBoolean("Asleep", isAsleep());
        phases.save(tag);
        ListTag owed = new ListTag();
        reward.forEach(stack -> owed.add(stack.save(registryAccess())));
        tag.put("Reward", owed);
    }

    /** Whatever it was doing, it is at rest or asleep on its heap; only its ending goes on. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "Heap").ifPresent(this::settle);
        setLair(Direction.from2DDataValue(tag.getInt("Lair")));
        phases.load(tag, 1);
        entityData.set(PHASE, phases.now());
        reward.clear();
        for (Tag owed : tag.getList("Reward", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registryAccess(), owed).ifPresent(reward::add);
        }
        if (isDeadOrDying()) {
            setState(State.ENDING, 0);
        } else if (tag.getBoolean("Asleep")) {
            setState(State.SLEEP, 0);
        }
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
