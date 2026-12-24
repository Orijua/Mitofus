package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ReadableAttackBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.CovadongaBandit;
import com.orijua.mitofus.feature.mob.ReadableAttacks;
import com.orijua.mitofus.feature.mob.ReadableAttacks.WarnedStrikeGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.List;

/**
 * Common mobs warn before they strike (#575): the warning deals nothing, the vanilla hit lands once at its end on a target
 * still in reach, the recovery after it is the window to answer, and leaving the reach, a shield or a lost target means no
 * hit. Only the listed vanilla types change; the Keeper, the bandit, tamed wolves and other worlds in a narrowed list do not.
 * Each test lays its own floor, so each runs in its own batch.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ReadableAttackTests {
    private static final int AREA = 7;
    /** Where the attacker stands, and its target one block in front of it (+Z). */
    private static final Vec3 ATTACKER = new Vec3(3.5, 1, 2.5);
    private static final Vec3 IN_REACH = new Vec3(3.5, 1, 3.5);
    /** Too far to bite, near enough for a wolf to leap. */
    private static final Vec3 LEAP_AWAY = new Vec3(3.5, 1, 6.4);
    private static final Vec3 OUT_OF_REACH = new Vec3(3.5, 1, 7.5);

    private ReadableAttackTests() {
    }

    /**
     * A stone floor at y 0 with air above it. Its chunks keep ticking: a mob that walks into the next chunk would freeze there
     * (the test world is thrown away, so nothing releases them).
     */
    private static void floor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos first = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        ChunkPos last = new ChunkPos(helper.absolutePos(new BlockPos(AREA, 0, AREA + 1)));
        ChunkPos.rangeClosed(first, last).forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        for (int x = 0; x <= AREA; x++) {
            for (int z = 0; z <= AREA + 1; z++) {
                level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState());
                for (int y = 1; y <= 4; y++) {
                    level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /**
     * Sends {@code mob} after {@code target} once every chunk of the floor ticks (they load on their own time, and a mob that
     * walked into one too soon would stand frozen in it). It only has its strike, so it does not stroll before that.
     */
    private static void sendAfter(GameTestHelper helper, Mob mob, LivingEntity target) {
        WarnedStrikeGoal goal = strike(helper, mob);
        mob.goalSelector.removeAllGoals(other -> other != goal);
        boolean[] sent = {false};
        helper.onEachTick(() -> {
            if (!sent[0] && List.of(new BlockPos(0, 0, 0), new BlockPos(AREA, 0, 0), new BlockPos(0, 0, AREA + 1), new BlockPos(AREA, 0, AREA + 1))
                    .stream().allMatch(corner -> helper.getLevel().isPositionEntityTicking(helper.absolutePos(corner)))) {
                sent[0] = true;
                mob.setTarget(target);
            }
        });
    }

    /** Removes this test's own mobs (only them: the tests of other batches may stand close by). */
    private static void leave(Mob... mobs) {
        for (Mob mob : mobs) {
            mob.discard();
        }
    }

    /** A zombie with a helmet (no burning in the test's daylight), standing at {@link #ATTACKER} facing +Z. */
    private static Zombie zombie(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, ATTACKER);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        return zombie;
    }

    /** A survival player standing at {@code local}, facing the attacker (-Z). It does not tick, so its hurt cooldown is reset by hand. */
    private static Player player(GameTestHelper helper, Vec3 local) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        moveTo(helper, player, local);
        return player;
    }

    private static void moveTo(GameTestHelper helper, LivingEntity entity, Vec3 local) {
        Vec3 at = helper.absoluteVec(local);
        entity.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
        entity.setYHeadRot(180.0f);
    }

    private static WarnedStrikeGoal strike(GameTestHelper helper, Mob mob) {
        return ReadableAttacks.strikeGoal(mob).orElseThrow(() -> new AssertionError(mob.getType() + " has no readable strike"));
    }

    /** The numbers in force for {@code mob}. */
    private static ReadableAttackBalance.Melee profile(Mob mob) {
        return ReadableAttackBalance.current().meleeFor(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())).orElseThrow();
    }

    private static void raiseShield(GameTestHelper helper, Player player) {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        int raised = player.getUseItem().getUseDuration(player) - 10;
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, raised, "useItemRemaining");
        helper.assertTrue(player.isBlocking(), "the shield is raised");
    }

    /** What the attacker is doing, for failure messages. */
    private static String state(Mob mob, WarnedStrikeGoal goal) {
        LivingEntity target = mob.getTarget();
        return " [" + goal.phase() + ", strikes " + goal.strikes() + ", removed " + mob.isRemoved() + ", target " + (target != null)
                + (target != null ? ", distance " + String.format("%.2f", mob.distanceTo(target)) : "") + ", at " + mob.position()
                + ", running " + mob.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).map(g -> g.getGoal().getClass().getSimpleName()).toList() + "]";
    }

    /** Counts the hits that landed on {@code player}: every drop of its health. */
    private static final class Hits {
        private final Player player;
        private float health;
        int count;

        Hits(Player player) {
            this.player = player;
            this.health = player.getHealth();
        }

        void tick() {
            if (player.getHealth() < health) {
                count++;
            }
            health = player.getHealth();
            player.invulnerableTime = 0; // a mock player never ticks its hurt cooldown down: every hit must count
        }
    }

    /**
     * The zombie stops, raises its arms and deals nothing for the whole warning; the one hit lands when it ends, with the
     * damage of a plain vanilla hit; no second hit during the recovery; the next warning starts after it (the cadence).
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "readable_attack_1")
    public static void theZombieWarnsThenHitsOnceWithItsVanillaDamage(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Player control = player(helper, IN_REACH);
        zombie.doHurtTarget(control);
        float vanillaDamage = control.getMaxHealth() - control.getHealth();
        helper.assertTrue(vanillaDamage > 0, "a plain vanilla hit hurts");
        Player player = player(helper, IN_REACH);
        sendAfter(helper, zombie, player);
        WarnedStrikeGoal goal = strike(helper, zombie);
        ReadableAttackBalance.Melee numbers = profile(zombie);
        Hits hits = new Hits(player);
        long[] windups = {-1, -1};
        long[] hitAt = {-1};
        boolean[] armsUp = {false};
        helper.onEachTick(() -> {
            hits.tick();
            if (hitAt[0] < 0 && hits.count > 0) {
                hitAt[0] = helper.getTick();
                helper.assertTrue(Math.abs(player.getMaxHealth() - player.getHealth() - vanillaDamage) < 1e-4, "the vanilla damage");
            }
            if (goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                armsUp[0] |= zombie.isAggressive();
                if (windups[0] < 0) {
                    windups[0] = helper.getTick();
                } else if (windups[1] < 0 && hitAt[0] >= 0) {
                    windups[1] = helper.getTick();
                }
            } else if (goal.phase() == WarnedStrikeGoal.Phase.APPROACH) {
                helper.assertFalse(zombie.isAggressive(), "arms down while it walks up");
            }
            if (windups[0] >= 0 && hitAt[0] < 0) {
                helper.assertTrue(helper.getTick() - windups[0] <= numbers.windupTicks(), "no damage before the warning ends");
            }
            if (windups[1] < 0) {
                helper.assertTrue(hits.count <= 1, "one hit per warning");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(windups[1] >= 0, "a second warning" + state(zombie, goal) + " first " + windups[0] + " hit " + hitAt[0]);
            long toHit = hitAt[0] - windups[0];
            long cycle = windups[1] - windups[0];
            helper.assertTrue(toHit >= numbers.windupTicks() - 1 && toHit <= numbers.windupTicks() + 1,
                    "the hit lands when the warning ends: " + toHit);
            int expected = numbers.windupTicks() + numbers.recoveryTicks();
            helper.assertTrue(cycle >= expected && cycle <= expected + 2, "one warned hit every " + expected + " ticks or so: " + cycle);
            helper.assertTrue(armsUp[0], "the arms go up for the warning");
            helper.assertTrue(goal.strikes() >= 1, "it swung");
            Mitofus.LOGGER.info("Readable attacks: zombie warning-to-hit {} ticks, cycle {} ticks (vanilla 20)", toHit, cycle);
            leave(zombie);
        });
    }

    /** Out of reach when the warning ends: a swing at nothing, then the recovery. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_2")
    public static void steppingOutOfReachDuringTheWarningAvoidsTheHit(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Player player = player(helper, IN_REACH);
        sendAfter(helper, zombie, player);
        WarnedStrikeGoal goal = strike(helper, zombie);
        Hits hits = new Hits(player);
        boolean[] stepped = {false};
        helper.onEachTick(() -> {
            hits.tick();
            if (!stepped[0] && goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                stepped[0] = true;
                moveTo(helper, player, OUT_OF_REACH);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(goal.strikes() == 1 && goal.phase() == WarnedStrikeGoal.Phase.RECOVERY, "the swing came and it stands" + state(zombie, goal));
            helper.assertTrue(hits.count == 0, "nothing landed");
            leave(zombie);
        });
    }

    /** A raised shield facing the zombie takes the hit and keeps working. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_3")
    public static void aShieldTakesTheWarnedHit(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Player player = player(helper, IN_REACH);
        raiseShield(helper, player);
        sendAfter(helper, zombie, player);
        WarnedStrikeGoal goal = strike(helper, zombie);
        Hits hits = new Hits(player);
        helper.onEachTick(hits::tick);
        helper.succeedWhen(() -> {
            helper.assertTrue(goal.strikes() == 1, "the swing came" + state(zombie, goal));
            helper.assertTrue(hits.count == 0, "the shield took it");
            helper.assertFalse(player.getCooldowns().isOnCooldown(Items.SHIELD), "the shield still works");
            leave(zombie);
        });
    }

    /** Losing the target during the warning drops it: no late hit, the arms come down; a new target gets no armed hit either. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_4")
    public static void aLostOrChangedTargetDropsTheWarning(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Player first = player(helper, IN_REACH);
        Player second = player(helper, new Vec3(4.0, 1, 3.5));
        sendAfter(helper, zombie, first);
        WarnedStrikeGoal goal = strike(helper, zombie);
        Hits firstHits = new Hits(first);
        Hits secondHits = new Hits(second);
        long[] switched = {-1};
        long[] dropped = {-1};
        helper.onEachTick(() -> {
            firstHits.tick();
            secondHits.tick();
            if (switched[0] < 0 && goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                switched[0] = helper.getTick();
                zombie.setTarget(second); // the armed hit must not land on another player
            } else if (switched[0] >= 0 && dropped[0] < 0 && helper.getTick() == switched[0] + 3) {
                dropped[0] = helper.getTick();
                zombie.setTarget(null);
            }
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(switched[0] >= 0, "a warning started");
            helper.assertTrue(firstHits.count == 0 && secondHits.count == 0, "no hit on either player");
            helper.assertTrue(goal.strikes() == 0, "no swing came");
            helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.APPROACH, "the warning is gone");
            helper.assertFalse(zombie.isAggressive(), "arms down");
            leave(zombie);
            helper.succeed();
        });
    }

    /** An untamed wolf after a player opens its mouth for the warning and bites once at its end. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_5")
    public static void aHostileWolfWarnsThenBitesOnce(GameTestHelper helper) {
        floor(helper);
        Wolf wolf = helper.spawn(EntityType.WOLF, ATTACKER);
        Player player = player(helper, new Vec3(3.5, 1, 3.3));
        sendAfter(helper, wolf, player);
        WarnedStrikeGoal goal = strike(helper, wolf);
        int windup = profile(wolf).windupTicks();
        Hits hits = new Hits(player);
        long[] started = {-1};
        boolean[] braced = {false};
        helper.onEachTick(() -> {
            hits.tick();
            if (goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                braced[0] |= wolf.isAggressive();
                helper.assertFalse(wolf.isInterested(), "the head stays straight");
                if (started[0] < 0) {
                    started[0] = helper.getTick();
                }
            }
            if (started[0] >= 0 && helper.getTick() - started[0] < windup - 1) {
                helper.assertTrue(hits.count == 0, "no bite during the warning");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.count == 1, "one bite" + state(wolf, goal));
            helper.assertTrue(braced[0], "the mouth opens for the warning");
            helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.RECOVERY, "it stands after the bite");
            helper.assertFalse(wolf.isAggressive(), "the mouth closes with the bite");
            leave(wolf);
        });
    }

    /** From where it can leap, a wolf warns on the ground first, and its bite lands in the air, on contact, not a while after. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_10")
    public static void aLeapingWolfWarnsFirstAndBitesOnContact(GameTestHelper helper) {
        floor(helper);
        Wolf wolf = helper.spawn(EntityType.WOLF, ATTACKER);
        Player player = player(helper, LEAP_AWAY);
        sendAfter(helper, wolf, player);
        WarnedStrikeGoal goal = strike(helper, wolf);
        Hits hits = new Hits(player);
        int[] warned = {0};
        long[] leapt = {-1};
        helper.onEachTick(() -> {
            hits.tick();
            if (hits.count > 0) {
                return;
            }
            switch (goal.phase()) {
                case WINDUP -> {
                    warned[0]++;
                    helper.assertTrue(wolf.onGround() && wolf.isAggressive(), "it warns on the ground, mouth open" + state(wolf, goal));
                }
                case LEAP -> {
                    helper.assertTrue(wolf.isAggressive(), "the mouth stays open in the air");
                    if (leapt[0] < 0) {
                        leapt[0] = helper.getTick();
                    }
                }
                case RECOVERY -> helper.fail("it missed a player who stood still" + state(wolf, goal));
                default -> helper.assertTrue(wolf.getDeltaMovement().y <= 0, "no leap before the warning" + state(wolf, goal));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hits.count == 1, "one bite" + state(wolf, goal));
            helper.assertTrue(warned[0] >= profile(wolf).windupTicks() - 1, "after the whole warning: " + warned[0]);
            helper.assertTrue(leapt[0] >= 0, "with a leap");
            helper.assertTrue(helper.getTick() - leapt[0] <= 10, "the bite lands during the leap: " + (helper.getTick() - leapt[0]));
            helper.assertFalse(wolf.isAggressive(), "the mouth closes with the bite");
            leave(wolf);
        });
    }

    /** A player who steps aside from the leap is not bitten, and the wolf then stands for its recovery. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_9")
    public static void steppingAsideFromTheLeapAvoidsTheBite(GameTestHelper helper) {
        floor(helper);
        Wolf wolf = helper.spawn(EntityType.WOLF, ATTACKER);
        Player player = player(helper, LEAP_AWAY);
        sendAfter(helper, wolf, player);
        WarnedStrikeGoal goal = strike(helper, wolf);
        Hits hits = new Hits(player);
        helper.onEachTick(() -> {
            hits.tick();
            helper.assertTrue(hits.count == 0, "no bite" + state(wolf, goal));
            if (goal.phase() == WarnedStrikeGoal.Phase.LEAP) {
                moveTo(helper, player, new Vec3(0.5, 1, 7.5));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.RECOVERY && goal.strikes() == 1, "one miss, then it stands" + state(wolf, goal));
            helper.assertFalse(wolf.isAggressive(), "mouth closed");
            leave(wolf);
        });
    }

    /**
     * A wolf warns only when it is untamed and after a player: a tamed wolf, or a wild one hunting an animal or a skeleton,
     * bites as in vanilla. (Checked on the rule: a tamed wolf with no owner in a test would sit down instead of fighting.)
     */
    @GameTest(template = TestSupport.EMPTY, batch = "readable_attack_6")
    public static void onlyAWildWolfAfterAPlayerWarns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper, IN_REACH);
        Mob prey = EntityType.SHEEP.create(level);
        Wolf wild = EntityType.WOLF.create(level);
        ReadableAttacks.prepare(wild, level.dimension().location(), ReadableAttackBalance.DEFAULT);
        WarnedStrikeGoal wildBite = strike(helper, wild);
        helper.assertTrue(wildBite.warns(player), "a wild wolf after a player warns");
        helper.assertFalse(wildBite.warns(prey), "a wild wolf hunting a sheep bites as before");
        Wolf tamed = EntityType.WOLF.create(level);
        tamed.setTame(true, false);
        ReadableAttacks.prepare(tamed, level.dimension().location(), ReadableAttackBalance.DEFAULT);
        helper.assertFalse(strike(helper, tamed).warns(player), "a tamed wolf never warns");
        helper.assertFalse(strike(helper, tamed).warns(prey), "nor when it fights for its owner");
        helper.succeed();
    }

    /**
     * Only the listed vanilla types change, once however often they join: zombies, husks, zombie villagers and wolves get
     * the warned strike in place of their vanilla attack; skeletons and strays keep their bow goal and get the draw sound.
     * A drowned, the Keeper, the bandit and a mob whose attack another mod replaced keep their own; a narrowed list leaves
     * the other worlds unchanged.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "readable_attack_7")
    public static void onlyTheListedTypesInTheListedWorldsChange(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ResourceLocation here = level.dimension().location();
        ReadableAttackBalance every = ReadableAttackBalance.DEFAULT;
        for (EntityType<? extends PathfinderMob> type : List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER, EntityType.WOLF)) {
            PathfinderMob mob = type.create(level);
            helper.assertTrue(ReadableAttacks.prepare(mob, here, every), type + " is listed");
            helper.assertTrue(ReadableAttacks.prepare(mob, here, every), type + " again");
            long readable = mob.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof WarnedStrikeGoal).count();
            long vanilla = mob.goalSelector.getAvailableGoals().stream()
                    .filter(g -> g.getGoal().getClass() == ZombieAttackGoal.class || g.getGoal().getClass() == MeleeAttackGoal.class).count();
            helper.assertTrue(readable == 1 && vanilla == 0, type + ": one warned strike, no vanilla attack left");
        }
        for (EntityType<? extends PathfinderMob> type : List.of(EntityType.SKELETON, EntityType.STRAY)) {
            PathfinderMob mob = type.create(level);
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            ReadableAttacks.prepare(mob, here, every);
            ReadableAttacks.prepare(mob, here, every);
            helper.assertTrue(ReadableAttacks.hasDrawSound(mob), type + " gets the draw sound");
            helper.assertTrue(mob.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal().getClass().getSimpleName().equals("DrawSoundGoal")).count() == 1,
                    type + ": once");
            helper.assertTrue(ReadableAttacks.strikeGoal(mob).isEmpty(), type + " keeps its own attack");
        }
        helper.assertFalse(ReadableAttacks.prepare(EntityType.DROWNED.create(level), here, every), "a drowned is not listed");
        PathfinderMob keeper = EntityType.STRAY.create(level);
        keeper.addTag(AltamiraKeeper.TAG);
        helper.assertFalse(ReadableAttacks.prepare(keeper, here, every) || ReadableAttacks.hasDrawSound(keeper), "the Keeper is left alone");
        CovadongaBandit bandit = ModEntities.COVADONGA_BANDIT.get().create(level);
        helper.assertFalse(ReadableAttacks.prepare(bandit, here, every), "the bandit keeps his own strike");
        Zombie modded = EntityType.ZOMBIE.create(level);
        modded.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof ZombieAttackGoal).toList()
                .forEach(g -> modded.goalSelector.removeGoal(g.getGoal()));
        modded.goalSelector.addGoal(2, new MeleeAttackGoal(modded, 1.2, true) { });
        helper.assertFalse(ReadableAttacks.prepare(modded, here, every), "an attack another mod replaced is kept");
        ReadableAttackBalance narrowed = new ReadableAttackBalance(List.of(Mitofus.id("mitofus")), every.melee(), every.archer());
        helper.assertFalse(ReadableAttacks.prepare(EntityType.ZOMBIE.create(level), Level.OVERWORLD.location(), narrowed),
                "not in a world off the list");
        helper.assertTrue(ReadableAttacks.prepare(EntityType.ZOMBIE.create(level), Mitofus.id("mitofus"), narrowed), "in a listed world");
        helper.succeed();
    }

    /** A zombie that joins the world gets its warned strike from the join event; the vanilla bow goal of a skeleton stays. */
    @GameTest(template = TestSupport.EMPTY, batch = "readable_attack_8")
    public static void spawnedMobsGetItOnJoining(GameTestHelper helper) {
        floor(helper);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, ATTACKER);
        helper.assertTrue(ReadableAttacks.strikeGoal(zombie).isPresent(), "the zombie warns");
        Mob skeleton = helper.spawn(EntityType.SKELETON, new Vec3(1.5, 1, 1.5));
        skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW)); // a test spawn has no gear; the bow brings the bow goal
        helper.assertTrue(ReadableAttacks.hasDrawSound(skeleton), "the skeleton has its draw sound");
        helper.assertTrue(skeleton.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof RangedBowAttackGoal),
                "its vanilla bow goal stays");
        leave(zombie, skeleton);
        helper.succeed();
    }

    /** Where a zombie already warns, though it could not hit from there. */
    private static final Vec3 PRESSED = new Vec3(3.5, 1, 4.8);
    /** What a walking player covers in a tick. */
    private static final double WALK = 0.216;

    /** Follows one strike from its warning: when it warned, fixed its direction and landed, and lets the target answer it. */
    private static final class Fight {
        final GameTestHelper helper;
        final Mob mob;
        final Player player;
        final WarnedStrikeGoal goal;
        final Hits hits;
        long warned = -1;
        long committed = -1;
        long landed = -1;
        Vec3 from;
        Vec3 fixedAt;

        Fight(GameTestHelper helper, Mob mob, Vec3 target) {
            this.helper = helper;
            this.mob = mob;
            this.player = ReadableAttackTests.player(helper, target);
            this.goal = strike(helper, mob);
            this.hits = new Hits(player);
            sendAfter(helper, mob, player);
        }

        /** Runs {@code checks} right after the one strike, and ends the test. */
        void whenOver(Runnable checks) {
            helper.onEachTick(() -> {
                if (over() && mob.isAlive()) {
                    tick();
                    checks.run();
                    leave(mob);
                    helper.succeed();
                }
            });
        }

        void tick() {
            hits.tick();
            long now = helper.getTick();
            if (warned < 0 && goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                warned = now;
                from = mob.position();
            }
            if (committed < 0 && goal.committed()) {
                committed = now;
                fixedAt = mob.position();
            }
            if (landed < 0 && hits.count > 0) {
                landed = now;
            }
        }

        /** Ticks since the warning started, or -1 before it. */
        long since() {
            return warned < 0 ? -1 : helper.getTick() - warned;
        }

        /** The target walks this much of a step along X and Z. */
        void walk(double x, double z) {
            player.setPos(player.getX() + x * WALK, player.getY(), player.getZ() + z * WALK);
        }

        boolean over() {
            return goal.strikes() == 1 && goal.phase() == WarnedStrikeGoal.Phase.RECOVERY;
        }
    }

    private static Wolf wolf(GameTestHelper helper) {
        floor(helper);
        return helper.spawn(EntityType.WOLF, ATTACKER);
    }

    /**
     * From out of its reach a zombie warns, walks up for the first part and fixes its direction; its lunge catches a player who
     * took only a short step back, with one vanilla hit.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_11")
    public static void theZombieClosesInFixesItsDirectionAndLunges(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Player control = player(helper, IN_REACH);
        zombie.doHurtTarget(control);
        float vanillaDamage = control.getMaxHealth() - control.getHealth();
        Fight fight = new Fight(helper, zombie, PRESSED);
        ReadableAttackBalance.Melee numbers = profile(zombie);
        boolean[] lunged = {false};
        helper.onEachTick(() -> {
            fight.tick();
            lunged[0] |= zombie.getDeltaMovement().horizontalDistance() > 0.2;
            if (fight.committed >= 0 && helper.getTick() - fight.committed < 4) {
                fight.walk(0, 1);
            }
            if (fight.warned >= 0 && fight.since() == 0) {
                helper.assertFalse(zombie.isWithinMeleeAttackRange(fight.player), "it warns before it can reach");
            }
            if (fight.since() >= 0 && fight.since() < numbers.windupTicks()) {
                helper.assertTrue(fight.hits.count == 0, "no hit during the warning");
                helper.assertFalse(lunged[0], "no lunge during the warning");
            }
        });
        fight.whenOver(() -> {
            float lost = fight.player.getMaxHealth() - fight.player.getHealth();
            helper.assertTrue(fight.hits.count == 1 && Math.abs(lost - vanillaDamage) < 1e-4, "one hit with the vanilla damage: " + lost);
            helper.assertTrue(fight.committed - fight.warned == numbers.advanceTicks() + 1, "it turns for its advance only: " + (fight.committed - fight.warned));
            helper.assertTrue(fight.fixedAt.distanceTo(fight.from) > 0.4, "it closed in: " + fight.fixedAt.distanceTo(fight.from));
            helper.assertTrue(lunged[0], "it lunged" + state(zombie, fight.goal) + ", closed in " + fight.fixedAt.distanceTo(fight.from));
            long toHit = fight.landed - fight.warned;
            helper.assertTrue(toHit >= numbers.windupTicks() && toHit <= numbers.windupTicks() + numbers.strikeTicks(), "the hit lands in the lunge: " + toHit);
            Mitofus.LOGGER.info("Readable attacks: zombie closed in {} blocks, hit after {} ticks", fight.fixedAt.distanceTo(fight.from), toHit);
        });
    }

    /** A player who starts walking back 0.45 s after the warning is out of the lunge's reach. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_12")
    public static void walkingBackInTimeAvoidsTheZombie(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Fight fight = new Fight(helper, zombie, PRESSED);
        helper.onEachTick(() -> {
            fight.tick();
            if (fight.since() >= 9 && !fight.over()) {
                fight.walk(0, 1);
            }
        });
        fight.whenOver(() -> {
            helper.assertTrue(fight.hits.count == 0, "nothing landed");
        });
    }

    /** Once the zombie has fixed its direction, a step to the side leaves it striking past the player, though within its reach. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_13")
    public static void steppingAsideAvoidsTheZombie(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Fight fight = new Fight(helper, zombie, PRESSED);
        boolean[] besideIt = {false};
        helper.onEachTick(() -> {
            fight.tick();
            if (fight.committed >= 0 && !fight.over()) {
                if (helper.getTick() - fight.committed < 6) {
                    fight.walk(1, 0);
                }
                besideIt[0] |= fight.goal.phase() == WarnedStrikeGoal.Phase.LUNGE && zombie.isWithinMeleeAttackRange(fight.player);
            }
        });
        fight.whenOver(() -> {
            helper.assertTrue(fight.hits.count == 0, "nothing landed");
            helper.assertTrue(besideIt[0], "the player was in reach, to its side");
        });
    }

    /** A wolf's leap goes to where the player stood when it stopped turning: walking aside from then on is enough. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_14")
    public static void walkingAsideAvoidsTheWolfsLeap(GameTestHelper helper) {
        Wolf wolf = wolf(helper);
        Fight fight = new Fight(helper, wolf, new Vec3(3.5, 1, 5.5));
        ReadableAttackBalance.Melee numbers = profile(wolf);
        boolean[] leapt = {false};
        helper.onEachTick(() -> {
            fight.tick();
            leapt[0] |= fight.goal.phase() == WarnedStrikeGoal.Phase.LEAP;
            if (fight.committed >= 0 && !fight.over()) {
                fight.walk(1, 0);
            }
        });
        fight.whenOver(() -> {
            helper.assertTrue(leapt[0], "it leapt");
            helper.assertTrue(fight.committed - fight.warned == numbers.advanceTicks() + 1, "it turns for its advance only: " + (fight.committed - fight.warned));
            helper.assertTrue(fight.fixedAt.distanceTo(fight.from) > 0.2, "it closed in: " + fight.fixedAt.distanceTo(fight.from));
            helper.assertTrue(fight.hits.count == 0, "nothing landed");
        });
    }

    /** A player who starts walking back 0.45 s after a wolf's warning is out of its bite. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_15")
    public static void walkingBackInTimeAvoidsTheWolf(GameTestHelper helper) {
        Wolf wolf = wolf(helper);
        Fight fight = new Fight(helper, wolf, new Vec3(3.5, 1, 5.0));
        helper.onEachTick(() -> {
            fight.tick();
            if (fight.since() >= 9 && !fight.over()) {
                fight.walk(0, 1);
            }
        });
        fight.whenOver(() -> {
            helper.assertTrue(fight.hits.count == 0, "nothing landed");
        });
    }

    /** A raised shield takes the wolf's leap too. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_16")
    public static void aShieldTakesTheWolfsLeap(GameTestHelper helper) {
        Wolf wolf = wolf(helper);
        Fight fight = new Fight(helper, wolf, LEAP_AWAY);
        raiseShield(helper, fight.player);
        boolean[] touched = {false};
        helper.onEachTick(() -> {
            fight.tick();
            touched[0] |= wolf.getLastHurtMob() == fight.player || wolf.isWithinMeleeAttackRange(fight.player);
        });
        fight.whenOver(() -> {
            helper.assertTrue(touched[0], "it reached the player");
            helper.assertTrue(fight.hits.count == 0, "the shield took it");
        });
    }

    /** How far one plain blow throws {@code mob} right now: the speed it gains (put back afterwards), after checking it hurts. */
    private static double thrownBy(GameTestHelper helper, Mob mob, Player player) {
        Vec3 before = mob.getDeltaMovement();
        float health = mob.getHealth();
        mob.invulnerableTime = 0;
        mob.hurt(player.damageSources().playerAttack(player), 1.0f);
        helper.assertTrue(mob.getHealth() < health, "the blow hurts");
        double thrown = mob.getDeltaMovement().subtract(before).horizontalDistance();
        mob.setDeltaMovement(before);
        return thrown;
    }

    /** A zombie struck during its warning or lunge takes the damage and stays; before and after, a blow pushes it as always. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_17")
    public static void aZombieStandsFirmOnlyWhileItAttacks(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        zombie.setHealth(zombie.getMaxHealth());
        Fight fight = new Fight(helper, zombie, PRESSED);
        helper.assertTrue(thrownBy(helper, zombie, fight.player) > 0.1, "pushed before the warning");
        EnumSet<WarnedStrikeGoal.Phase> checked = EnumSet.noneOf(WarnedStrikeGoal.Phase.class);
        helper.onEachTick(() -> {
            fight.tick();
            if (fight.warned < 0 || fight.goal.strikes() > 1) {
                return;
            }
            WarnedStrikeGoal.Phase phase = fight.goal.phase();
            if (phase == WarnedStrikeGoal.Phase.LUNGE || phase == WarnedStrikeGoal.Phase.WINDUP) {
                if (checked.add(phase)) {
                    helper.assertTrue(thrownBy(helper, zombie, fight.player) < 1e-6, "firm: " + phase);
                }
                if (fight.committed >= 0) {
                    fight.player.setPos(helper.absoluteVec(OUT_OF_REACH)); // so that the lunge runs its whole time
                }
            } else if (phase == WarnedStrikeGoal.Phase.RECOVERY && checked.add(phase)) {
                helper.assertTrue(thrownBy(helper, zombie, fight.player) > 0.1, "pushed again: " + phase);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(checked.size() == 3, "warning, lunge and recovery checked: " + checked + state(zombie, fight.goal));
            leave(zombie);
        });
    }

    /** No firmness is left on a zombie that lost its target halfway, was killed halfway, or was saved and loaded halfway. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_18")
    public static void noFirmnessIsLeftBehind(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        Fight fight = new Fight(helper, zombie, PRESSED);
        Zombie[] loaded = {null};
        long[] dropped = {-1};
        boolean[] pushed = {false};
        helper.onEachTick(() -> {
            fight.tick();
            if (loaded[0] == null && fight.since() >= 3) {
                CompoundTag saved = new CompoundTag();
                helper.assertTrue(zombie.save(saved), "saved");
                saved.remove("UUID");
                loaded[0] = (Zombie) EntityType.create(saved, helper.getLevel()).orElseThrow();
                helper.getLevel().addFreshEntity(loaded[0]);
                helper.assertTrue(thrownBy(helper, loaded[0], fight.player) > 0.1, "a loaded zombie is pushed");
                loaded[0].discard();
                zombie.setTarget(null);
                dropped[0] = helper.getTick();
            } else if (dropped[0] >= 0 && !pushed[0] && helper.getTick() >= dropped[0] + 3) {
                helper.assertTrue(fight.goal.phase() == WarnedStrikeGoal.Phase.APPROACH, "the warning is gone");
                helper.assertTrue(thrownBy(helper, zombie, fight.player) > 0.1, "pushed after losing its target");
                pushed[0] = true;
                moveTo(helper, zombie, ATTACKER);
                zombie.setTarget(fight.player);
            } else if (pushed[0] && zombie.isAlive() && fight.goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                Vec3 before = zombie.getDeltaMovement();
                zombie.invulnerableTime = 0;
                zombie.hurt(fight.player.damageSources().playerAttack(fight.player), 1000.0f);
                helper.assertTrue(zombie.isDeadOrDying(), "killed");
                helper.assertTrue(zombie.getDeltaMovement().subtract(before).horizontalDistance() > 0.1, "the blow that kills throws it");
                leave(zombie);
                helper.succeed();
            }
        });
    }

    /** A wolf is light: a blow during its warning throws it off. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_19")
    public static void aStruckWolfIsPushed(GameTestHelper helper) {
        Wolf wolf = wolf(helper);
        Fight fight = new Fight(helper, wolf, new Vec3(3.5, 1, 5.0));
        helper.onEachTick(() -> {
            fight.tick();
            if (fight.since() >= 6) {
                helper.assertTrue(fight.goal.phase() == WarnedStrikeGoal.Phase.WINDUP, "in its warning" + state(wolf, fight.goal));
                helper.assertTrue(thrownBy(helper, wolf, fight.player) > 0.1, "pushed");
                leave(wolf);
                helper.succeed();
            }
        });
    }

    /** With a wall between the mob and where it goes, neither the lunge nor the leap leaves it inside the blocks. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_20")
    public static void aLungeStopsAtAWall(GameTestHelper helper) {
        aWallStops(helper, zombie(helper), PRESSED);
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_21")
    public static void aLeapStopsAtAWall(GameTestHelper helper) {
        aWallStops(helper, wolf(helper), new Vec3(3.5, 1, 5.5));
    }

    /** The wall goes up right in front of the mob once it has fixed its direction. */
    private static void aWallStops(GameTestHelper helper, Mob mob, Vec3 target) {
        Fight fight = new Fight(helper, mob, target);
        double[] wall = {0};
        helper.onEachTick(() -> {
            fight.tick();
            if (fight.committed >= 0 && wall[0] == 0) {
                BlockPos front = BlockPos.containing(mob.getX(), mob.getY(), mob.getBoundingBox().maxZ).south();
                for (int x = -3; x <= 3; x++) {
                    for (int y = 0; y < 3; y++) {
                        helper.getLevel().setBlockAndUpdate(front.offset(x, y, 0), Blocks.STONE.defaultBlockState());
                    }
                }
                wall[0] = front.getZ();
            }
            if (wall[0] != 0) {
                helper.assertTrue(helper.getLevel().noCollision(mob), "never inside a block" + state(mob, fight.goal));
                helper.assertTrue(mob.getBoundingBox().maxZ <= wall[0] + 1e-6, "it stays on its side" + state(mob, fight.goal));
            }
        });
        fight.whenOver(() -> {
            helper.assertTrue(fight.hits.count == 0, "nothing lands through the wall" + state(mob, fight.goal) + " wall " + wall[0]);
        });
    }

    /** A player on a two-block pillar is near but out of any hit: the zombie does not warn at its foot. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 240, batch = "readable_attack_22")
    public static void noWarningAtTheFootOfAPillar(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        for (int y = 1; y <= 2; y++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(3, y, 4)), Blocks.STONE.defaultBlockState());
        }
        Fight fight = new Fight(helper, zombie, new Vec3(3.5, 3, 4.5));
        helper.onEachTick(fight::tick);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(zombie.getTarget() == fight.player, "it is after the player");
            helper.assertTrue(fight.warned < 0, "it warned" + state(zombie, fight.goal));
            leave(zombie);
            helper.succeed();
        });
    }

    /**
     * A profile without the new fields keeps the #575 strike: one swing exactly when the warning ends, all round, with no push
     * and no firmness. (The zombie has no AI and the test ticks its goal, so the profile applies to it alone.)
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 60, batch = "readable_attack_23")
    public static void aProfileWithoutTheNewFieldsStrikesAsBefore(GameTestHelper helper) {
        Zombie zombie = zombie(helper);
        zombie.setNoAi(true);
        ReadableAttackBalance.Melee now = profile(zombie);
        ReadableAttackBalance before = new ReadableAttackBalance(List.of(), List.of(new ReadableAttackBalance.Melee(now.entities(), 20, 16,
                now.sound(), now.volume(), now.pitch(), 0, 0, 0, 1, ReadableAttackBalance.ALL_ROUND, 0)), ReadableAttackBalance.current().archer());
        Player player = player(helper, PRESSED);
        zombie.setTarget(player);
        WarnedStrikeGoal goal = strike(helper, zombie);
        ReadableAttackBalance.withOverride(before, () -> {
            goal.start();
            goal.tick();
            helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.APPROACH, "no warning out of its reach");
            moveTo(helper, player, IN_REACH);
            goal.tick();
            helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.WINDUP, "it warns in its reach");
            helper.assertTrue(thrownBy(helper, zombie, player) > 0.1, "a blow pushes it");
            moveTo(helper, player, new Vec3(3.5, 1, 1.5)); // behind it
            for (int tick = 1; tick < 20; tick++) {
                goal.tick();
            }
            helper.assertTrue(goal.strikes() == 0 && !goal.committed(), "still warning, not fixed");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "no hit yet");
            goal.tick();
            helper.assertTrue(goal.strikes() == 1 && player.getHealth() < player.getMaxHealth(), "the hit lands on tick 20, all round");
            helper.assertTrue(zombie.getDeltaMovement().horizontalDistance() < 0.1, "no lunge");
            for (int tick = 0; tick < 16; tick++) {
                helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.RECOVERY, "it stands for 16 ticks");
                goal.tick();
            }
            helper.assertTrue(goal.phase() == WarnedStrikeGoal.Phase.APPROACH, "then it walks up again");
        });
        leave(zombie);
        helper.succeed();
    }
}
