package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ReadableAttackBalance;
import com.orijua.mitofus.feature.mob.ReadableAttacks;
import com.orijua.mitofus.feature.mob.ReadableAttacks.WarnedStrikeGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * How often a warned strike lands on a player who moves as people do (#832): zombies and wolves must press whoever circles or
 * walks back without thinking, and miss whoever answers the warning. Each test repeats one way of moving against fresh mobs
 * and checks the share of hits, so a change of numbers or aim that makes the fights easy again fails here.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MeleePressureTests {
    /** Blocks a player moves in a tick: walking, and sprinting. */
    private static final double WALK = 0.216;
    private static final double SPRINT = 0.281;
    private static final int HALF = 14;
    private static final int TRIALS = 40;
    /** A mob that never strikes (it cannot reach) counts as a miss after this many ticks. */
    private static final int GIVE_UP = 160;

    private MeleePressureTests() {
    }

    /** How the player moves. Each trial draws its own distance, side and reaction from the seed. */
    enum Moves {
        /** Stands and waits. */
        STAND,
        /** Circles the mob without a pause, as one does with a sword. */
        CIRCLE,
        /** Walks straight back, starting some moment in the first 0.4 s of the warning, and does not stop. */
        BACK,
        /** The same, turning round to run. */
        RUN,
        /** Reads the warning: waits, and steps aside about when the mob stops turning. */
        DODGE,
        /** Circles, and turns back the other way about when the mob stops turning. */
        TURN
    }

    /** Runs the trials one after another and hands over the percentage of strikes that landed. */
    private static final class Trials {
        final GameTestHelper helper;
        final EntityType<? extends PathfinderMob> type;
        final Moves moves;
        final RandomSource random = RandomSource.create(832);
        final Vec3 centre;
        int done;
        int hits;
        PathfinderMob mob;
        Player player;
        WarnedStrikeGoal goal;
        int age;
        int warned;
        int committed;
        int reaction;
        int side;
        double keep;
        float health;

        Trials(GameTestHelper helper, EntityType<? extends PathfinderMob> type, Moves moves) {
            this.helper = helper;
            this.type = type;
            this.moves = moves;
            this.centre = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        }

        void begin() {
            player = helper.makeMockPlayer(GameType.SURVIVAL);
            side = random.nextBoolean() ? 1 : -1;
            keep = 1.6 + random.nextDouble() * 1.4; // circles are walked at 1.6 to 3 blocks, sword range
            boolean circles = moves == Moves.CIRCLE || moves == Moves.TURN;
            reaction = moves == Moves.DODGE || moves == Moves.TURN ? random.nextInt(3) : random.nextInt(9);
            player.moveTo(centre.x, centre.y, centre.z, 0, 0);
            mob = type.create(helper.getLevel());
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            mob.getRandom().setSeed(random.nextLong());
            mob.moveTo(centre.x, centre.y, centre.z - (circles ? keep : 4.5 + random.nextDouble()), 0, 0);
            helper.getLevel().addFreshEntity(mob);
            goal = ReadableAttacks.strikeGoal(mob).orElseThrow();
            mob.goalSelector.removeAllGoals(other -> other != goal);
            mob.setTarget(player);
            health = player.getHealth();
            age = 0;
            warned = -1;
            committed = -1;
        }

        /** Whether every trial is over. */
        boolean tick() {
            if (mob == null) {
                begin();
                return false;
            }
            age++;
            if (warned < 0 && goal.phase() == WarnedStrikeGoal.Phase.WINDUP) {
                warned = age;
            }
            if (committed < 0 && goal.committed()) {
                committed = age;
            }
            boolean hit = player.getHealth() < health;
            if (hit || goal.phase() == WarnedStrikeGoal.Phase.RECOVERY || age > GIVE_UP) {
                hits += hit ? 1 : 0;
                mob.discard();
                mob = null;
                return ++done == TRIALS;
            }
            Vec3 away = player.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
            Vec3 aside = new Vec3(-away.z * side, 0, away.x * side);
            boolean reacted = warned >= 0 && age - warned >= reaction;
            boolean answers = committed >= 0 && age - committed >= reaction;
            switch (moves) {
                case STAND -> { }
                case CIRCLE -> step(circle(away, aside), WALK);
                case BACK -> step(reacted ? away : Vec3.ZERO, WALK);
                case RUN -> step(reacted ? away : Vec3.ZERO, SPRINT);
                case DODGE -> step(answers ? aside : Vec3.ZERO, WALK);
                case TURN -> step(circle(away, answers ? aside.reverse() : aside), WALK);
            }
            return false;
        }

        /** Sideways, drifting back to the distance this player likes to keep. */
        private Vec3 circle(Vec3 away, Vec3 aside) {
            double off = keep - Math.sqrt(mob.distanceToSqr(player));
            return aside.add(away.scale(Math.clamp(off, -0.7, 0.7))).normalize();
        }

        private void step(Vec3 way, double pace) {
            player.setPos(player.position().add(way.scale(pace)));
        }

        int percent() {
            return Math.round(100f * hits / done);
        }
    }

    private static void floor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = helper.absolutePos(new BlockPos(-HALF, 0, -HALF));
        BlockPos to = helper.absolutePos(new BlockPos(HALF, 0, HALF));
        ChunkPos.rangeClosed(new ChunkPos(from), new ChunkPos(to)).forEach(chunk -> {
            level.setChunkForced(chunk.x, chunk.z, true);
            BoardTestSupport.waitUntilTicking(helper, chunk);
        });
        BlockPos.betweenClosed(from, to).forEach(pos -> {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            for (int y = 1; y <= 4; y++) {
                level.setBlockAndUpdate(pos.above(y), Blocks.AIR.defaultBlockState());
            }
        });
    }

    /** The share of hits each way of moving may take, from {@code least} to {@code most} percent. */
    private record Expected(Moves moves, int least, int most) {
    }

    private static void check(GameTestHelper helper, EntityType<? extends PathfinderMob> type, Expected... expected) {
        floor(helper);
        int[] at = {0};
        Trials[] now = {new Trials(helper, type, expected[0].moves())};
        StringBuilder shares = new StringBuilder();
        boolean[] wrong = {false};
        helper.onEachTick(() -> {
            if (at[0] == expected.length || !now[0].tick()) {
                return;
            }
            Expected wanted = expected[at[0]];
            int percent = now[0].percent();
            wrong[0] |= percent < wanted.least() || percent > wanted.most();
            shares.append(' ').append(wanted.moves()).append(' ').append(percent).append(" % (").append(wanted.least()).append('-').append(wanted.most()).append(')');
            if (++at[0] < expected.length) {
                now[0] = new Trials(helper, type, expected[at[0]].moves());
                return;
            }
            Mitofus.LOGGER.info("Hits landed by {}:{}", type.toShortString(), shares);
            helper.assertFalse(wrong[0], "hits landed by " + type.toShortString() + ":" + shares);
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 20000, batch = "melee_pressure_1")
    public static void aZombieHitsWhoeverMovesWithoutReadingIt(GameTestHelper helper) {
        check(helper, EntityType.ZOMBIE, new Expected(Moves.STAND, 100, 100), new Expected(Moves.CIRCLE, 70, 100), new Expected(Moves.BACK, 45, 100),
                new Expected(Moves.RUN, 0, 40), new Expected(Moves.DODGE, 0, 40), new Expected(Moves.TURN, 0, 45));
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 20000, batch = "melee_pressure_2")
    public static void aWolfHitsWhoeverMovesWithoutReadingIt(GameTestHelper helper) {
        check(helper, EntityType.WOLF, new Expected(Moves.STAND, 100, 100), new Expected(Moves.CIRCLE, 70, 100), new Expected(Moves.BACK, 45, 100),
                new Expected(Moves.RUN, 0, 40), new Expected(Moves.DODGE, 0, 40), new Expected(Moves.TURN, 0, 45));
    }
}
