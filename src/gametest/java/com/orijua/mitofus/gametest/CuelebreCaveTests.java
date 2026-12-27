package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.mob.BossRising;
import com.orijua.mitofus.feature.mob.Cuelebre;
import com.orijua.mitofus.feature.mob.CuelebreRising;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.world.CuelebreCave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The Cuélebre in its cave: asleep, waking, its rest and its return to sleep; and the cave as the world places it, turned. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CuelebreCaveTests {
    private static final CuelebreBalance C = CuelebreBalance.DEFAULT;
    /** No warning, so two checks are enough to wake it. */
    private static final CuelebreBalance AT_ONCE = CuelebreTests.with(C.leftAlone(), new BossBalance.Rising(10.0, 0, 1200, 30, 24, 2));
    private static final int UP = 70;

    private CuelebreCaveTests() {
    }

    private static Marker stone(GameTestHelper helper, float yaw) {
        TestSupport.loadAround(helper, new BlockPos(1, 1, 1), 48);
        Marker stone = EntityType.MARKER.create(helper.getLevel());
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, UP, 1)));
        stone.moveTo(at.x, at.y, at.z, yaw, 0);
        stone.addTag(CuelebreCave.STONE_TAG);
        helper.getLevel().addFreshEntity(stone);
        return stone;
    }

    /** Runs {@code body} once the entities around the stone are loaded: before that nothing is laid down there. */
    private static void whenLoaded(GameTestHelper helper, Marker stone, Runnable body) {
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ChunkPos.rangeClosed(stone.chunkPosition(), 1)
                .allMatch(chunk -> helper.getLevel().areEntitiesLoaded(chunk.toLong())), "loaded")).thenExecute(body);
    }

    private static List<Cuelebre> near(Marker stone) {
        return stone.level().getEntitiesOfClass(Cuelebre.class, stone.getBoundingBox().inflate(16), Entity::isAlive);
    }

    private static void check(Marker stone, ServerPlayer... players) {
        BossRising.tick(CuelebreRising.SITE, (ServerLevel) stone.level(), List.of(players), false);
    }

    /** From afar it is there asleep, one at a time; near the heap it wakes by day, above the player's level and never below 24. */
    @GameTest(template = TestSupport.EMPTY)
    public static void itSleepsOnItsHeapAndWakesWhenSomebodyComesNear(GameTestHelper helper) {
        Marker stone = stone(helper, 0);
        whenLoaded(helper, stone, () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.setPos(stone.position().add(20, 0, 0));
            CuelebreBalance.withOverride(AT_ONCE, () -> {
                check(stone);
                helper.assertTrue(near(stone).isEmpty(), "nobody near: nothing there");
                check(stone, player);
                check(stone, player);
                helper.assertValueEqual(near(stone).size(), 1, "one Cuélebre");
                Cuelebre boss = near(stone).getFirst();
                helper.assertTrue(boss.state() == Cuelebre.State.SLEEP, "asleep from afar: " + boss.state());
                helper.assertTrue(boss.heap().equals(stone.position().subtract(0.5, 0, 0.5)), "on its heap");
                helper.assertFalse(boss.hurt(boss.damageSources().generic(), 50.0f), "nothing hurts it asleep");
                helper.assertValueEqual(boss.rob(player), Cuelebre.Robbery.ASLEEP, "a theft while it sleeps");

                player.setPos(stone.position().add(9, 0, 0));
                check(stone, player);
                helper.assertTrue(boss.state() == Cuelebre.State.STIR, "one eye opens first: " + boss.state());
                check(stone, player);
                helper.assertTrue(boss.state() == Cuelebre.State.REST, "then it wakes: " + boss.state());
                helper.assertValueEqual(MobLevelService.get(boss).level(), 24, "its level");
                check(stone, player);
                helper.assertValueEqual(near(stone).size(), 1, "still one");
                boss.discard();
            });
            stone.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theEyeStaysOpenForThreeSecondsAndItsLevelIsAboveThePlayers(GameTestHelper helper) {
        Marker stone = stone(helper, 0);
        whenLoaded(helper, stone, () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.setPos(stone.position().add(5, 0, 0));
            ProgressionService.set(player, ProgressionService.get(player).withProgress(40, 0, 0));
            check(stone, player);
            check(stone, player);
            Cuelebre boss = near(stone).getFirst();
            helper.runAfterDelay(C.rising().warningSeconds() * 20L - 5, () -> {
                check(stone, player);
                helper.assertTrue(boss.state() == Cuelebre.State.STIR, "still stirring: " + boss.state());
            });
            helper.runAfterDelay(C.rising().warningSeconds() * 20L + 5, () -> {
                check(stone, player);
                helper.assertFalse(boss.isAsleep(), "awake after 3 s");
                helper.assertValueEqual(MobLevelService.get(boss).level(), 42, "the player's level plus 2");
                boss.discard();
                stone.discard();
                helper.succeed();
            });
        });
    }

    /** When it wakes, its captive tells the players in the cave who she is and then the trick: once in each fight, and never of one that did not wake. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theXanaTellsTheTrickOnceWhenItWakes(GameTestHelper helper) {
        Marker stone = stone(helper, 0);
        whenLoaded(helper, stone, () -> {
            CuelebreTests.Listener inside = new CuelebreTests.Listener(helper.getLevel(), stone.position().add(5, 0, 0));
            CuelebreTests.Listener outside = new CuelebreTests.Listener(helper.getLevel(), stone.position().add(28, 0, 0));
            CuelebreBalance.withOverride(AT_ONCE, () -> {
                for (int i = 0; i < 3; i++) {
                    check(stone, inside, outside);
                }
                Cuelebre boss = near(stone).getFirst();
                helper.assertFalse(boss.isAsleep(), "awake");
                for (int fight = 1; fight <= 2; fight++) {
                    int captive = 0;
                    int hint = 0;
                    for (int i = 1; i <= 600; i++) {
                        inside.setHealth(inside.getMaxHealth());
                        boss.fight(List.of(inside, outside));
                        captive = captive == 0 && inside.heard("xana_captive") == fight ? i : captive;
                        hint = hint == 0 && inside.heard("xana_hint") == fight ? i : hint;
                    }
                    helper.assertTrue(captive > 0 && hint >= captive + 60 && hint <= 160, "first who she is, then the trick: " + captive + ", " + hint);
                    helper.assertTrue(inside.heard("xana_captive") == fight && inside.heard("xana_hint") == fight, "each line once in a fight");
                    boss.layDown(stone);
                    boss.stir();
                    boss.wakeUp();
                }
                helper.assertTrue(outside.heard("xana_captive") == 0 && outside.heard("xana_hint") == 0, "not heard outside");
                boss.discard();
            });
            helper.getLevel().getEntitiesOfClass(com.orijua.mitofus.feature.mob.Xana.class, stone.getBoundingBox().inflate(24)).forEach(Entity::discard);
            stone.discard();
            helper.succeed();
        });
    }

    /** Beaten, its cave rests from that moment, also while the ending plays, and it does not come back that day. */
    @GameTest(template = TestSupport.EMPTY)
    public static void itsCaveRestsAfterADefeat(GameTestHelper helper) {
        Marker stone = stone(helper, 0);
        whenLoaded(helper, stone, () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.setPos(stone.position().add(5, 0, 0));
            CuelebreBalance.withOverride(AT_ONCE, () -> {
                check(stone, player);
                check(stone, player);
                check(stone, player);
                Cuelebre boss = near(stone).getFirst();
                boss.kill();
                check(stone, player);
                helper.assertTrue(near(stone).isEmpty(), "no second one during the ending");
                boss.discard();
                check(stone, player);
                helper.assertTrue(near(stone).isEmpty(), "nor after it");
            });
            stone.discard();
            helper.succeed();
        });
    }

    /** Left alone and whole it goes back to sleep in the same place; saved asleep, it is loaded asleep. One of the test arena stays awake. */
    @GameTest(template = TestSupport.EMPTY)
    public static void leftAloneItSleepsAgain(GameTestHelper helper) {
        Marker stone = stone(helper, 90);
        whenLoaded(helper, stone, () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.setPos(stone.position().add(5, 0, 0));
            CuelebreBalance quick = CuelebreTests.with(new CuelebreBalance.LeftAlone(100.0, 0.0), new BossBalance.Rising(10.0, 0, 1200, 1, 24, 2));
            CuelebreBalance.withOverride(quick, () -> {
                check(stone, player);
                check(stone, player);
                check(stone, player);
                Cuelebre boss = near(stone).getFirst();
                boss.setHealth(boss.getMaxHealth() * 0.3f);
                boss.hurt(boss.damageSources().generic(), 0.1f);
                helper.assertValueEqual(boss.phase(), 3, "in its last phase");
                for (int i = 0; i < 60; i++) {
                    boss.tick();
                }
                helper.assertTrue(boss.state() == Cuelebre.State.SLEEP && !boss.isRemoved(), "asleep again: " + boss.state());
                helper.assertValueEqual(boss.phase(), 1, "calm");
                CompoundTag saved = new CompoundTag();
                boss.save(saved);
                Cuelebre loaded = (Cuelebre) EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
                helper.assertTrue(loaded.isAsleep() && loaded.heap().equals(boss.heap()), "loaded asleep on its heap");
                check(stone, player);
                check(stone, player);
                helper.assertFalse(boss.isAsleep(), "and it wakes again");
                boss.discard();
            });
            stone.discard();
            helper.succeed();
        });
    }

    /**
     * The cave placed as the world does it, turned each way: the heap, the gaps and the pool are where the boss looks for them, and
     * the water stays in its pool. Alone in its batch: each one fills about 40 by 40 blocks.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "cuelebre_cave", timeoutTicks = 400)
    public static void theCaveFitsTheFightWhicheverWayItIsTurned(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(1, 1, 1), 64);
        ServerLevel level = helper.getLevel();
        StructureTemplate template = level.getStructureManager().get(Mitofus.id(CuelebreCave.CAVE)).orElseThrow();
        BlockPos origin = helper.absolutePos(new BlockPos(1, UP, 1));
        turn(helper, level, template, origin, 0);
    }

    private static void turn(GameTestHelper helper, ServerLevel level, StructureTemplate template, BlockPos origin, int index) {
        if (index == Rotation.values().length) {
            helper.succeed();
            return;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(Rotation.values()[index]);
        BoundingBox box = template.getBoundingBox(settings, origin);
        template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_ALL);
        helper.runAfterDelay(40, () -> {
            try {
                assertFits(helper, level, box, settings.getRotation());
            } finally {
                level.getEntitiesOfClass(Marker.class, AABB.of(box)).forEach(Entity::discard);
                BlockPos.betweenClosed(box.minX() - 8, box.minY() - 2, box.minZ() - 8, box.maxX() + 8, box.maxY(), box.maxZ() + 8)
                        .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
            }
            turn(helper, level, template, origin, index + 1);
        });
    }

    private static void assertFits(GameTestHelper helper, ServerLevel level, BoundingBox box, Rotation rotation) {
        List<Marker> stones = level.getEntitiesOfClass(Marker.class, AABB.of(box), marker -> marker.getTags().contains(CuelebreCave.STONE_TAG));
        helper.assertValueEqual(stones.size(), 1, "one marker, " + rotation);
        Cuelebre boss = com.orijua.mitofus.core.registry.ModEntities.CUELEBRE.get().create(level);
        boss.layDown(stones.getFirst());
        Vec3 heap = boss.heap();
        for (int[] corner : new int[][]{{0, 0}, {-1, 0}, {0, -1}, {-1, -1}}) {
            BlockPos top = BlockPos.containing(heap.add(corner[0] + 0.5, 1.5, corner[1] + 0.5));
            helper.assertTrue(level.getBlockState(top).is(ModBlocks.CUELEBRE_GOLD.get()) && level.getBlockState(top.above()).isAir(), "the heap's top at " + top + ", " + rotation);
        }
        for (Cuelebre.Gap gap : boss.gaps()) {
            Vec3 across = new Vec3(-gap.out().z, 0, gap.out().x);
            for (double along : new double[]{-0.5, 0.5}) {
                for (double side : new double[]{-0.5, 0.5}) {
                    BlockPos open = BlockPos.containing(gap.center().add(across.scale(side)).add(gap.out().scale(along)).add(0, 0.5, 0));
                    for (int y = 0; y < (int) C.gaps().height(); y++) {
                        helper.assertTrue(level.getBlockState(open.above(y)).isAir(), "an open gap at " + open.above(y) + ", " + rotation);
                    }
                    helper.assertTrue(level.getBlockState(open.below()).isSolidRender(level, open.below()), "with a floor");
                }
                for (double side : new double[]{-1.5, 1.5}) {
                    helper.assertFalse(level.getBlockState(BlockPos.containing(gap.center().add(across.scale(side)).add(gap.out().scale(along)).add(0, 0.5, 0))).isAir(),
                            "a pillar on each side of " + gap + ", " + rotation);
                }
            }
        }
        BlockPos pool = BlockPos.containing(boss.inLair(CuelebreCave.POOL.x, -0.5, CuelebreCave.POOL.z));
        helper.assertTrue(level.getFluidState(pool).isSource(), "the pool at " + pool + ", " + rotation);
        BlockPos fire = BlockPos.containing(boss.inLair(CuelebreCave.FIRE.x, 0.5, CuelebreCave.FIRE.z));
        helper.assertTrue(level.getBlockState(fire).is(Blocks.CAMPFIRE), "the fire at " + fire + ", " + rotation);
        BlockPos mouth = BlockPos.containing(boss.inLair(0.5, 0.5, 16.5));
        helper.assertTrue(level.getBlockState(mouth).isAir() && level.getBlockState(mouth.above()).isAir(), "the way in, " + rotation);
        Direction back = Direction.fromYRot(stones.getFirst().getYRot()).getOpposite();
        int wet = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 8, box.minY() - 2, box.minZ() - 8, box.maxX() + 8, box.maxY(), box.maxZ() + 8)) {
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) {
                wet++;
                double behind = Vec3.atCenterOf(pos).subtract(heap).dot(Vec3.atLowerCornerOf(back.getNormal()));
                helper.assertTrue(behind > 13 && behind < 18, "loose water at " + pos + ", " + rotation);
            }
        }
        helper.assertValueEqual(wet, 6 * 5 - 2 + 3 * 6, "blocks of water, " + rotation);
    }
}
