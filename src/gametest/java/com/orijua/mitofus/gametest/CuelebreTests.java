package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.mob.Cuelebre;
import com.orijua.mitofus.feature.mob.CuelebreHeap;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.world.CuelebreArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The Cuélebre: the theft, the lunge, the gaps, its open throat, its two blows and what happens when the fight is cut short. It is
 * placed high in the air, clear of the other tests, and its fight is run tick by tick by hand among the players of the test.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CuelebreTests {
    private static final CuelebreBalance C = CuelebreBalance.DEFAULT;
    private static final int UP = 60;
    private static final EffectSource SOURCE = new EffectSource(EffectSource.Kind.BOSS, Mitofus.id("test"), Component.literal("test"));
    private static final int WARNING = C.theft().warningTicks();
    private static final int STUCK = C.lunge().stuckSeconds() * 20;
    /** Enough for the head to get anywhere its neck reaches. */
    private static final int LONG_ENOUGH = 60;

    private CuelebreTests() {
    }

    // --- Setup -----------------------------------------------------------------------------------------------------------

    private static Cuelebre boss(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(1, 1, 1), 16);
        Cuelebre boss = ModEntities.CUELEBRE.get().create(helper.getLevel());
        boss.settle(helper.absolutePos(new BlockPos(1, UP, 1)));
        boss.setNoAi(true); // only the test runs its fight
        helper.getLevel().addFreshEntity(boss);
        return boss;
    }

    private static Player player(GameTestHelper helper, Cuelebre boss, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        stand(player, boss, x, z);
        return player;
    }

    private static void stand(Player player, Cuelebre boss, double x, double z) {
        player.setPos(boss.heap().add(x, 0, z));
    }

    private static void fight(Cuelebre boss, int ticks, Player... players) {
        for (int i = 0; i < ticks; i++) {
            boss.fight(List.of(players));
        }
    }

    private static void rob(GameTestHelper helper, Cuelebre boss, Player thief) {
        helper.assertValueEqual(boss.rob(thief), Cuelebre.Robbery.TAKEN, "the theft");
    }

    private static void assertState(GameTestHelper helper, Cuelebre boss, Cuelebre.State state, String when) {
        helper.assertTrue(boss.state() == state, when + ": expected " + state + ", got " + boss.state());
    }

    /** A thief who robs, waits for the lunge and goes out through the gap to {@code out}, with the head behind. */
    private static Player stickIn(GameTestHelper helper, Cuelebre boss, Direction out) {
        Player thief = player(helper, boss, out.getStepX() * 3, out.getStepZ() * 3);
        rob(helper, boss, thief);
        for (int step = 0; step < WARNING + 10; step++) {
            double far = Math.min(3 + step * 0.28, 11);
            stand(thief, boss, out.getStepX() * far, out.getStepZ() * far);
            fight(boss, 1, thief);
        }
        for (int i = 0; i < LONG_ENOUGH && boss.state() != Cuelebre.State.STUCK; i++) {
            fight(boss, 1, thief);
        }
        assertState(helper, boss, Cuelebre.State.STUCK, "led through the gap to the " + out);
        return thief;
    }

    /** What 10 damage that ignores armor takes from it now. */
    private static float damageOfTen(Cuelebre boss) {
        boss.setHealth(boss.getMaxHealth());
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().generic(), 10.0f);
        float taken = boss.getMaxHealth() - boss.getHealth();
        boss.setHealth(boss.getMaxHealth());
        boss.invulnerableTime = 0;
        return taken;
    }

    // --- The creature ----------------------------------------------------------------------------------------------------

    @GameTest(template = TestSupport.EMPTY)
    public static void theCuelebreHasItsFixedStrength(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        helper.assertFalse(MobLevelService.get(boss).isLeveled(), "a boss never gets a random mob level");
        TestSupport.assertClose(helper, 200.0, boss.getMaxHealth(), "health");
        TestSupport.assertClose(helper, 200.0, boss.getHealth(), "whole at first");
        TestSupport.assertClose(helper, 10.0, boss.getArmorValue(), "armor");
        helper.assertTrue(boss.element().equals(Optional.of(Mitofus.id("lightning"))), "Lightning");
        assertState(helper, boss, Cuelebre.State.REST, "nobody near");
        helper.assertTrue(boss.position().distanceTo(boss.home()) < 1.0E-6, "its head on its heap");
        boss.discard();
        helper.succeed();
    }

    // --- The theft -------------------------------------------------------------------------------------------------------

    /** Clicking the heap takes one piece whatever is in the hand, and nothing gets into the inventory. */
    @GameTest(template = TestSupport.EMPTY)
    public static void usingTheHeapTakesOnePieceThatIsNoItem(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 3, 0);
        thief.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        List<ItemStack> before = thief.getInventory().items.stream().map(ItemStack::copy).toList();
        Vec3 gold = boss.heap().add(1.5, 0.9, 0);
        helper.assertTrue(CuelebreHeap.at(thief, gold).filter(boss::equals).isPresent(), "the heap is found from the click");
        helper.assertTrue(CuelebreHeap.at(thief, boss.heap().add(5, 0, 0)).isEmpty(), "the floor beside it is not the heap");
        helper.assertTrue(click(thief, gold).isCanceled(), "the click does nothing else");
        helper.assertTrue(boss.isRobbedBy(thief), "the thief holds the piece");
        assertState(helper, boss, Cuelebre.State.ALERT, "robbed");
        helper.assertTrue(ItemStack.listMatches(before, thief.getInventory().items) && thief.getOffhandItem().isEmpty(), "the inventory is as it was");
        helper.assertValueEqual(boss.rob(thief), Cuelebre.Robbery.PIECE_OUT, "a second piece");
        Player other = player(helper, boss, -3, 0);
        helper.assertValueEqual(boss.rob(other), Cuelebre.Robbery.PIECE_OUT, "a piece for another player");
        helper.assertFalse(boss.isRobbedBy(other), "only one thief");
        boss.discard();
        helper.succeed();
    }

    private static PlayerInteractEvent.RightClickBlock click(Player player, Vec3 at) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, BlockPos.containing(at),
                new BlockHitResult(at, Direction.UP, BlockPos.containing(at), false)));
    }

    /** The head waits for the whole warning, then goes for the thief, hits once and takes the piece back. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHeadLungesAfterTheWarningAndTheHitReturnsThePiece(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 5, 5);
        float full = thief.getHealth();
        rob(helper, boss, thief);
        fight(boss, WARNING - 1, thief);
        assertState(helper, boss, Cuelebre.State.ALERT, "during the warning");
        helper.assertTrue(boss.position().distanceTo(boss.home()) < 0.01, "the head has not moved");
        fight(boss, 1, thief);
        assertState(helper, boss, Cuelebre.State.LUNGE, "one second after the theft");
        for (int i = 0; i < LONG_ENOUGH && boss.state() == Cuelebre.State.LUNGE; i++) {
            TestSupport.assertClose(helper, full, thief.getHealth(), "nothing before the head arrives");
            fight(boss, 1, thief);
        }
        assertState(helper, boss, Cuelebre.State.RETURN, "after the hit");
        TestSupport.assertClose(helper, full - C.lunge().damage(), thief.getHealth(), "the lunge's damage");
        helper.assertFalse(boss.isPieceOut(), "the piece is back");
        helper.assertValueEqual(boss.rob(thief), Cuelebre.Robbery.HEAD_AWAY, "no theft while the head is away");
        fight(boss, LONG_ENOUGH, thief);
        helper.assertTrue(boss.position().distanceTo(boss.home()) < 0.01, "the head goes home");
        TestSupport.assertClose(helper, full - C.lunge().damage(), thief.getHealth(), "and hits no more on the way");
        rob(helper, boss, thief);
        boss.discard();
        helper.succeed();
    }

    /** Out of its reach the thief is not hit: the neck stops at its length and the piece goes back after ten seconds. */
    @GameTest(template = TestSupport.EMPTY)
    public static void thePieceReturnsAfterTenSecondsAndTheNeckHasALimit(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 3, 3);
        float full = thief.getHealth();
        rob(helper, boss, thief);
        stand(thief, boss, 14, 14); // past no gap
        int held = C.theft().pieceSeconds() * 20;
        for (int i = 0; i < held - 1; i++) {
            fight(boss, 1, thief);
            helper.assertTrue(boss.position().distanceTo(boss.heap()) <= C.neckReach() + 1.0E-6, "never further than its neck");
        }
        helper.assertTrue(boss.isRobbedBy(thief), "held for ten seconds");
        helper.assertTrue(boss.position().distanceTo(boss.heap()) > C.neckReach() - 0.1, "stretched to its limit");
        fight(boss, 1, thief);
        helper.assertFalse(boss.isPieceOut(), "then it goes back");
        assertState(helper, boss, Cuelebre.State.RETURN, "too late");
        TestSupport.assertClose(helper, full, thief.getHealth(), "unhurt");
        boss.discard();
        helper.succeed();
    }

    // --- The gaps and the open throat ------------------------------------------------------------------------------------

    @GameTest(template = TestSupport.EMPTY)
    public static void anyOfTheFourGapsHoldsTheNeckForFiveSeconds(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        for (Direction out : Direction.Plane.HORIZONTAL) {
            Player thief = stickIn(helper, boss, out);
            TestSupport.assertClose(helper, thief.getMaxHealth(), thief.getHealth(), "the thief got away unhurt");
            helper.assertFalse(boss.isPieceOut(), "the piece is back at once");
            Vec3 at = boss.position().subtract(boss.heap());
            TestSupport.assertClose(helper, C.gaps().distance(), at.dot(Vec3.atLowerCornerOf(out.getNormal())), "in the gap to the " + out);
            fight(boss, STUCK - 1, thief);
            assertState(helper, boss, Cuelebre.State.STUCK, "for five seconds");
            fight(boss, 1, thief);
            assertState(helper, boss, Cuelebre.State.RETURN, "then it gets free");
            fight(boss, LONG_ENOUGH, thief);
            helper.assertTrue(boss.position().distanceTo(boss.home()) < 0.01, "and goes home");
        }
        boss.discard();
        helper.succeed();
    }

    /** Going around the pillars, over them, or back in through the gap with the head inside does not trap it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void nothingButAGapWithTheHeadBehindTrapsIt(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        List<Consumer<Player>> ways = List.of(
                thief -> {
                    stand(thief, boss, 6, C.gaps().width() / 2 + 0.5);
                    fight(boss, 1, thief);
                    stand(thief, boss, 10, C.gaps().width() / 2 + 0.5);
                },
                thief -> {
                    thief.setPos(boss.heap().add(6, C.gaps().height() + 0.5, 0));
                    fight(boss, 1, thief);
                    thief.setPos(boss.heap().add(10, C.gaps().height() + 0.5, 0));
                    fight(boss, 1, thief);
                    stand(thief, boss, 10, 0);
                },
                thief -> {
                    stand(thief, boss, 10, 0);
                    fight(boss, 1, thief);
                    stand(thief, boss, 6, 0);
                });
        for (Consumer<Player> way : ways) {
            Player thief = player(helper, boss, 6, 0);
            rob(helper, boss, thief);
            fight(boss, 5, thief);
            way.accept(thief);
            for (int i = 0; i < WARNING + LONG_ENOUGH && boss.isPieceOut(); i++) {
                fight(boss, 1, thief);
                helper.assertFalse(boss.state() == Cuelebre.State.STUCK, "not stuck by way " + ways.indexOf(way));
            }
            helper.assertTrue(thief.getHealth() < thief.getMaxHealth(), "caught, by way " + ways.indexOf(way));
            fight(boss, LONG_ENOUGH, thief);
        }
        boss.discard();
        helper.succeed();
    }

    /** The scales let 40 % through and the open throat takes 130 %. */
    @GameTest(template = TestSupport.EMPTY)
    public static void itsScalesStopMostOfABlowUnlessItIsStuck(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        TestSupport.assertClose(helper, 4.0, damageOfTen(boss), "at rest");
        Player thief = player(helper, boss, 6, 6);
        rob(helper, boss, thief);
        TestSupport.assertClose(helper, 4.0, damageOfTen(boss), "warning");
        fight(boss, WARNING + 1, thief);
        assertState(helper, boss, Cuelebre.State.LUNGE, "lunging");
        TestSupport.assertClose(helper, 4.0, damageOfTen(boss), "lunging");
        fight(boss, 2 * LONG_ENOUGH, thief);
        thief = stickIn(helper, boss, Direction.EAST);
        TestSupport.assertClose(helper, 13.0, damageOfTen(boss), "stuck");
        fight(boss, STUCK, thief);
        TestSupport.assertClose(helper, 4.0, damageOfTen(boss), "free again");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void itYawnsWithItsThroatOpenAfterTwentyFiveSecondsWithoutATheft(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        int wait = C.yawn().afterSeconds() * 20;
        int yawn = C.yawn().seconds() * 20;
        fight(boss, wait - 1);
        assertState(helper, boss, Cuelebre.State.REST, "just before");
        fight(boss, 1);
        assertState(helper, boss, Cuelebre.State.YAWN, "after 25 s");
        TestSupport.assertClose(helper, 13.0, damageOfTen(boss), "its throat is open");
        fight(boss, yawn - 1);
        assertState(helper, boss, Cuelebre.State.YAWN, "for 3 s");
        fight(boss, 1);
        assertState(helper, boss, Cuelebre.State.REST, "then it closes");
        fight(boss, wait - 10);
        Player thief = player(helper, boss, 6, 6);
        rob(helper, boss, thief); // a theft starts the count again
        thief.setPos(boss.heap().add(100, 0, 0));
        fight(boss, LONG_ENOUGH);
        assertState(helper, boss, Cuelebre.State.REST, "no yawn soon after a theft");
        boss.discard();
        helper.succeed();
    }

    // --- Its throat is reached from both sides of a gap with real pillars ------------------------------------------------

    private static void fromBothSides(GameTestHelper helper, BiConsumer<Cuelebre, Vec3> blow) {
        Cuelebre boss = boss(helper);
        List<BlockPos> rock = new ArrayList<>();
        BlockPos heap = BlockPos.containing(boss.heap());
        for (int x = 7; x <= 8; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z : new int[]{-4, -3, -2, 1, 2, 3}) {
                    rock.add(heap.offset(x, y, z));
                }
            }
        }
        rock.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS));
        try {
            stickIn(helper, boss, Direction.EAST);
            for (int side : new int[]{-1, 1}) {
                boss.setHealth(boss.getMaxHealth());
                boss.invulnerableTime = 0;
                blow.accept(boss, boss.heap().add(C.gaps().distance() + side * 2.6, 0, 0));
                helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), side < 0 ? "from the heap's side" : "from outside");
            }
        } finally {
            rock.forEach(pos -> helper.getLevel().removeBlock(pos, false));
            boss.discard();
        }
        helper.succeed();
    }

    private static ServerPlayer facing(GameTestHelper helper, Cuelebre boss, Vec3 from) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        player.setPos(from);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSwordReachesTheStuckHeadFromBothSides(GameTestHelper helper) {
        fromBothSides(helper, (boss, from) -> {
            ServerPlayer player = facing(helper, boss, from);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(player.canInteractWithEntity(boss, 0.0), "in a sword's reach");
            helper.assertTrue(com.orijua.mitofus.feature.effect.EffectTargets.lookTarget(player, player.entityInteractionRange())
                    .filter(boss::equals).isPresent(), "under the crosshair, with no rock between");
            player.attack(boss);
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anArrowReachesTheStuckHeadFromBothSides(GameTestHelper helper) {
        fromBothSides(helper, (boss, from) -> {
            ServerPlayer player = facing(helper, boss, from.add(from.subtract(boss.position()).multiply(1, 0, 1)));
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
            arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 3.0f, 0.0f);
            helper.getLevel().addFreshEntity(arrow);
            for (int i = 0; i < 10 && !arrow.isRemoved(); i++) {
                arrow.tick();
            }
            arrow.discard();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anAreaSkillReachesTheStuckHeadFromBothSides(GameTestHelper helper) {
        AreaDamageEffect sweep = new AreaDamageEffect(4.0, 120.0, 1.0, 0.0, 0.0, List.of());
        fromBothSides(helper, (boss, from) -> {
            ServerPlayer player = facing(helper, boss, from);
            helper.assertTrue(sweep.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)), "the skill finds the head");
        });
    }

    // --- Bite and sweep --------------------------------------------------------------------------------------------------

    /** Runs the fight until {@code warning} begins, and through it; {@code late} moves the player just before the blow. */
    private static float afterBlow(GameTestHelper helper, Cuelebre boss, Player player, Cuelebre.State warning, CuelebreBalance.Blow blow, Runnable late) {
        for (int i = 0; i < 600 && boss.state() != warning; i++) {
            player.setHealth(player.getMaxHealth());
            fight(boss, 1, player);
        }
        assertState(helper, boss, warning, "with a player beside the heap");
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        fight(boss, blow.warningTicks() - 1, player);
        assertState(helper, boss, warning, "until the warning ends");
        TestSupport.assertClose(helper, player.getMaxHealth(), player.getHealth(), "nothing during the warning");
        late.run();
        fight(boss, 1, player);
        return player.getMaxHealth() - player.getHealth();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theBiteLandsOnlyAfterItsWarningAndCanBeDodged(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player player = player(helper, boss, 3, 0);
        TestSupport.assertClose(helper, 7.0, afterBlow(helper, boss, player, Cuelebre.State.BITE, C.bite(), () -> { }), "a bite");
        TestSupport.assertClose(helper, 0.0, afterBlow(helper, boss, player, Cuelebre.State.BITE, C.bite(),
                () -> stand(player, boss, C.bite().range() + 0.5, 0)), "stepping back");
        stand(player, boss, 3, 0);
        TestSupport.assertClose(helper, 0.0, afterBlow(helper, boss, player, Cuelebre.State.BITE, C.bite(),
                () -> stand(player, boss, 0, 3)), "stepping aside");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTailSweepLandsOnlyAfterItsWarningAndPushesAway(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player player = player(helper, boss, 5, 0); // out of the bite, inside the sweep
        player.setDeltaMovement(Vec3.ZERO);
        TestSupport.assertClose(helper, 5.0, afterBlow(helper, boss, player, Cuelebre.State.SWEEP, C.sweep(), () -> { }), "a sweep");
        helper.assertTrue(player.getDeltaMovement().x > 0.3, "pushed away from the heap: " + player.getDeltaMovement());
        TestSupport.assertClose(helper, 0.0, afterBlow(helper, boss, player, Cuelebre.State.SWEEP, C.sweep(),
                () -> stand(player, boss, -5, 0)), "behind it");
        boss.discard();
        helper.succeed();
    }

    /** A theft in the middle of a warning drops the blow: the thief only has the lunge to think about. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aTheftStopsTheBlowBeingPrepared(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player player = player(helper, boss, 3, 0);
        for (int i = 0; i < 600 && boss.state() != Cuelebre.State.BITE; i++) {
            fight(boss, 1, player);
        }
        player.setHealth(player.getMaxHealth());
        rob(helper, boss, player);
        fight(boss, WARNING - 1, player);
        TestSupport.assertClose(helper, player.getMaxHealth(), player.getHealth(), "no bite");
        assertState(helper, boss, Cuelebre.State.ALERT, "it looks at the thief");
        boss.discard();
        helper.succeed();
    }

    // --- The fight cut short ---------------------------------------------------------------------------------------------

    /** Dead, gone, in another dimension or logged out, warned or already chased: the piece is back and the head goes home. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aThiefWhoIsGoneLeavesThePieceBehind(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        List<Consumer<Player>> exits = List.of(
                thief -> thief.setHealth(0),
                thief -> stand(thief, boss, C.theft().leaveRange() + 1, 0),
                thief -> thief.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER),
                thief -> ((ServerPlayer) thief).setServerLevel(nether));
        for (Consumer<Player> exit : exits) {
            for (int ticks : new int[]{5, WARNING + 4}) {
                String when = "exit " + exits.indexOf(exit) + " after " + ticks + " ticks";
                Player thief = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
                stand(thief, boss, 9, 9);
                rob(helper, boss, thief);
                fight(boss, ticks);
                helper.assertTrue(boss.isRobbedBy(thief), "robbed before " + when);
                exit.accept(thief);
                fight(boss, 1);
                helper.assertFalse(boss.isPieceOut(), "the piece is back: " + when);
                fight(boss, LONG_ENOUGH);
                assertState(helper, boss, Cuelebre.State.REST, when);
                helper.assertTrue(boss.position().distanceTo(boss.home()) < 0.01, "the head is home: " + when);
            }
        }
        boss.discard();
        helper.succeed();
    }

    /** While one player holds the piece, another waits at the gap and hits the stuck head. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anotherPlayerCanWaitAtTheGap(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player waiting = player(helper, boss, 10, 2);
        Player thief = player(helper, boss, 3, 0);
        rob(helper, boss, thief);
        helper.assertValueEqual(boss.rob(waiting), Cuelebre.Robbery.PIECE_OUT, "one piece at a time");
        fight(boss, 5, thief, waiting);
        stand(thief, boss, 11, 0);
        for (int i = 0; i < WARNING + LONG_ENOUGH && boss.state() != Cuelebre.State.STUCK; i++) {
            fight(boss, 1, thief, waiting);
        }
        assertState(helper, boss, Cuelebre.State.STUCK, "with two players");
        TestSupport.assertClose(helper, waiting.getMaxHealth(), waiting.getHealth(), "the one who waits is not its prey");
        float before = boss.getHealth();
        boss.hurt(boss.damageSources().playerAttack(waiting), 10.0f);
        helper.assertTrue(boss.getHealth() < before, "and hits it");
        boss.discard();
        helper.succeed();
    }

    /** Saved while lunging or stuck, it wakes at rest on its heap with every piece in place, and it is one creature. */
    @GameTest(template = TestSupport.EMPTY)
    public static void loadedAgainItWakesOnItsHeap(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 6, 6);
        rob(helper, boss, thief);
        fight(boss, WARNING + 4, thief);
        assertState(helper, boss, Cuelebre.State.LUNGE, "before the first save");
        assertWakesAtHome(helper, boss);
        fight(boss, 2 * LONG_ENOUGH, thief);
        stickIn(helper, boss, Direction.SOUTH);
        boss.setHealth(120.0f);
        TestSupport.assertClose(helper, 120.0, assertWakesAtHome(helper, boss).getHealth(), "its wounds are kept");
        boss.discard();
        helper.succeed();
    }

    private static Cuelebre assertWakesAtHome(GameTestHelper helper, Cuelebre boss) {
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(boss.save(saved), "it is saved");
        Entity loaded = net.minecraft.world.entity.EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        Cuelebre awake = (Cuelebre) loaded;
        assertState(helper, awake, Cuelebre.State.REST, "loaded");
        helper.assertFalse(awake.isPieceOut(), "no piece out");
        helper.assertTrue(awake.heap().equals(boss.heap()), "the same heap");
        helper.assertTrue(awake.position().distanceTo(boss.home()) < 1.0E-6, "the head at home, not where it was left");
        return awake;
    }

    /** With the heap dug away and the gap walled up it is robbed and gets stuck as before; a new hole traps nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void diggingAndBuildingChangeNothing(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerLevel level = helper.getLevel();
        BlockPos heap = BlockPos.containing(boss.heap());
        List<BlockPos> wall = BlockPos.betweenClosedStream(heap.offset(7, 0, -4), heap.offset(8, 3, 3)).map(BlockPos::immutable).toList();
        wall.forEach(pos -> level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS));
        try {
            Player thief = player(helper, boss, 3, 0);
            helper.assertTrue(click(thief, boss.heap().add(1, 0, 1)).isCanceled() && boss.isRobbedBy(thief), "the bare floor of the heap is still the heap");
            stand(thief, boss, 6, 0);
            fight(boss, 5, thief);
            stand(thief, boss, 11, 0);
            for (int i = 0; i < WARNING + LONG_ENOUGH && boss.state() != Cuelebre.State.STUCK; i++) {
                fight(boss, 1, thief);
            }
            assertState(helper, boss, Cuelebre.State.STUCK, "in a gap somebody walled up");
            fight(boss, STUCK + LONG_ENOUGH, thief);

            for (int x = 7; x <= 8; x++) { // a new hole beside the pillar
                level.removeBlock(heap.offset(x, 0, 3), false);
                level.removeBlock(heap.offset(x, 1, 3), false);
            }
            stand(thief, boss, 6, 3.5);
            rob(helper, boss, thief);
            fight(boss, 5, thief);
            stand(thief, boss, 10, 3.5);
            for (int i = 0; i < WARNING + 2 * LONG_ENOUGH && boss.isPieceOut(); i++) {
                fight(boss, 1, thief);
                helper.assertFalse(boss.state() == Cuelebre.State.STUCK, "a hole is not a gap");
            }
            helper.assertTrue(thief.getHealth() < thief.getMaxHealth(), "the head went over the rock and caught the thief");
        } finally {
            wall.forEach(pos -> level.removeBlock(pos, false));
            boss.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void creativeAndSpectatorPlayersAreLeftAlone(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
            ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), mode);
            stand(player, boss, 3, 0);
            helper.assertValueEqual(boss.rob(player), Cuelebre.Robbery.NOT_A_THIEF, "a theft in " + mode);
            fight(boss, 300, player);
            assertState(helper, boss, Cuelebre.State.REST, "nobody to bite in " + mode);

            ServerPlayer thief = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
            stand(thief, boss, 9, 9);
            rob(helper, boss, thief);
            fight(boss, WARNING + 3, thief);
            thief.gameMode.changeGameModeForPlayer(mode);
            fight(boss, 1, thief);
            helper.assertFalse(boss.isPieceOut(), "changing to " + mode + " ends the chase");
            fight(boss, LONG_ENOUGH, thief);
        }
        boss.discard();
        helper.succeed();
    }

    /** On Peaceful nobody can rob it, and a chase that was on ends. Alone in its batch: the difficulty is the whole server's. */
    @GameTest(template = TestSupport.EMPTY, batch = "cuelebre_peaceful")
    public static void onPeacefulItLungesAtNobody(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Difficulty before = helper.getLevel().getDifficulty();
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 9, 9);
        rob(helper, boss, thief);
        fight(boss, WARNING + 3, thief);
        try {
            server.setDifficulty(Difficulty.PEACEFUL, true);
            fight(boss, 1, thief);
            helper.assertFalse(boss.isPieceOut(), "the chase ends");
            fight(boss, LONG_ENOUGH, thief);
            helper.assertValueEqual(boss.rob(thief), Cuelebre.Robbery.NOT_A_THIEF, "a theft on Peaceful");
            TestSupport.assertClose(helper, thief.getMaxHealth(), thief.getHealth(), "unhurt");
        } finally {
            server.setDifficulty(before, true);
            boss.discard();
        }
        helper.succeed();
    }

    /** Its killing blow puts the piece back too. */
    @GameTest(template = TestSupport.EMPTY)
    public static void dyingReturnsThePiece(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 6, 6);
        rob(helper, boss, thief);
        boss.kill();
        helper.assertFalse(boss.isPieceOut(), "no piece out after its death");
        helper.assertValueEqual(boss.rob(thief), Cuelebre.Robbery.HEAD_AWAY, "nothing to rob");
        boss.discard();
        helper.succeed();
    }

    /** It is drawn while its coils or its neck are in view, even with the head out of it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBodyIsDrawnWithTheHeadOutOfView(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        stickIn(helper, boss, Direction.WEST);
        AABB drawn = boss.getBoundingBoxForCulling();
        helper.assertTrue(drawn.contains(boss.heap().add(2.9, 0.5, 2.9)), "the coils");
        helper.assertTrue(drawn.contains(boss.heap().add(-5, 1, 0)), "the neck");
        helper.assertTrue(drawn.contains(boss.getEyePosition()), "the head");
        boss.discard();
        helper.succeed();
    }

    // --- The test arena --------------------------------------------------------------------------------------------------

    /** The operator's command builds the heap and four gaps where the boss expects them. Alone in its batch: it fills 28 by 28 blocks. */
    @GameTest(template = TestSupport.EMPTY, batch = "cuelebre_arena")
    public static void theCommandBuildsTheArena(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(1, 1, 1), 18);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlockPos heap = helper.absolutePos(new BlockPos(1, UP, 1));
        player.setPos(Vec3.atBottomCenterOf(heap));
        AABB area = new AABB(heap).inflate(CuelebreArena.HALF + 2);
        try {
            for (int time = 0; time < 2; time++) { // again on top: still one boss
                player.setPos(Vec3.atBottomCenterOf(heap));
                level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "mitofus spawn cuelebre_arena");
                helper.assertValueEqual(level.getEntitiesOfClass(Cuelebre.class, area, LivingEntity::isAlive).size(), 1, "one Cuélebre");
            }
            Cuelebre boss = level.getEntitiesOfClass(Cuelebre.class, area).getFirst();
            helper.assertTrue(boss.heap().equals(Vec3.atLowerCornerOf(heap)), "on the heap");
            helper.assertTrue(level.getBlockState(heap).is(Blocks.GOLD_BLOCK), "gold in the middle");
            for (Cuelebre.Gap gap : boss.gaps()) {
                Vec3 across = new Vec3(-gap.out().z, 0, gap.out().x);
                for (double side : new double[]{-0.5, 0.5}) {
                    BlockPos open = BlockPos.containing(gap.center().add(across.scale(side)).add(gap.out().scale(0.5)));
                    helper.assertTrue(level.getBlockState(open).isAir() && level.getBlockState(open.below()).is(Blocks.YELLOW_CONCRETE), "an open, marked gap at " + open);
                }
                for (double side : new double[]{-1.5, 1.5}) {
                    helper.assertTrue(level.getBlockState(BlockPos.containing(gap.center().add(across.scale(side)).add(gap.out().scale(0.5)))).is(Blocks.STONE_BRICKS),
                            "a pillar on each side of " + gap);
                }
            }
        } finally {
            level.getEntitiesOfClass(Cuelebre.class, area).forEach(Entity::discard);
            BlockPos.betweenClosed(heap.offset(-CuelebreArena.HALF, -1, -CuelebreArena.HALF), heap.offset(CuelebreArena.HALF, CuelebreArena.CLEAR, CuelebreArena.HALF))
                    .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
        }
        helper.succeed();
    }
}
