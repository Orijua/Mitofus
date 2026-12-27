package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.effect.ArrowShotEffect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.ProjectileEffect;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.mob.Cuelebre;
import com.orijua.mitofus.feature.mob.CuelebreHeap;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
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
import net.minecraft.world.entity.projectile.Projectile;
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

    /** From the second phase a hiss or a wing beat that is due comes before the theft: waits for it to end. */
    private static void robAfterItsBlow(GameTestHelper helper, Cuelebre boss, Player thief) {
        Cuelebre.Robbery robbery = boss.rob(thief);
        for (int i = 0; i < 200 && robbery == Cuelebre.Robbery.STRIKING; i++) {
            fight(boss, 1, thief);
            robbery = boss.rob(thief);
        }
        helper.assertValueEqual(robbery, Cuelebre.Robbery.TAKEN, "the theft");
    }

    private static void assertState(GameTestHelper helper, Cuelebre boss, Cuelebre.State state, String when) {
        helper.assertTrue(boss.state() == state, when + ": expected " + state + ", got " + boss.state());
    }

    /** A thief who robs, waits for the lunge and goes out through the gap to {@code out}, with the head behind. */
    private static Player stickIn(GameTestHelper helper, Cuelebre boss, Direction out) {
        Player thief = player(helper, boss, out.getStepX() * 3, out.getStepZ() * 3);
        robAfterItsBlow(helper, boss, thief);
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
            List<Float> taken = new ArrayList<>();
            for (int side : new int[]{-1, 1}) {
                boss.setHealth(boss.getMaxHealth());
                boss.invulnerableTime = 0;
                blow.accept(boss, boss.heap().add(C.gaps().distance() + side * 2.6, 0, 0));
                helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), side < 0 ? "from the heap's side" : "from outside");
                taken.add(boss.getMaxHealth() - boss.getHealth());
            }
            TestSupport.assertClose(helper, taken.get(1), taken.get(0), "the neck in the gap does not protect the throat");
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

    // --- Its coils and its neck ------------------------------------------------------------------------------------------

    /** Whatever the crosshair of {@code player} finds within {@code reach}, as the game looks for it. */
    private static Entity underTheCrosshair(ServerPlayer player, double reach) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(reach));
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1.0),
                entity -> !entity.isSpectator() && entity.isPickable(), reach * reach);
        return hit == null ? null : hit.getEntity();
    }

    private static ServerPlayer lookingAt(GameTestHelper helper, Cuelebre boss, Vec3 from, Vec3 at) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.setPos(boss.heap().add(from));
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.heap().add(at));
        return player;
    }

    /** What a sword, an arrow and an area skill take from it, from {@code from} towards {@code at}. */
    private static List<Float> threeBlows(GameTestHelper helper, Cuelebre boss, Vec3 from, Vec3 at, String where) {
        List<Consumer<ServerPlayer>> blows = List.of(
                player -> {
                    Entity found = underTheCrosshair(player, player.entityInteractionRange());
                    helper.assertTrue(found != null && found != boss, "the crosshair finds " + where + ": " + found);
                    player.attack(found);
                },
                player -> {
                    Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
                    arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 3.0f, 0.0f);
                    helper.getLevel().addFreshEntity(arrow);
                    for (int i = 0; i < 5 && !arrow.isRemoved(); i++) {
                        arrow.tick();
                    }
                    arrow.discard();
                },
                player -> helper.assertTrue(new AreaDamageEffect(4.0, 60.0, 1.0, 0.0, 0.0, List.of())
                        .apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)), "the skill finds " + where));
        List<Float> taken = new ArrayList<>();
        for (Consumer<ServerPlayer> blow : blows) {
            boss.setHealth(boss.getMaxHealth());
            boss.invulnerableTime = 0;
            blow.accept(lookingAt(helper, boss, from, at));
            helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), "blow " + taken.size() + " on " + where);
            taken.add(boss.getMaxHealth() - boss.getHealth());
        }
        boss.setHealth(boss.getMaxHealth());
        boss.invulnerableTime = 0;
        return taken;
    }

    /** Sword, arrow and skill hurt it on the coils and on the neck, always through its scales, also while its throat is open. */
    @GameTest(template = TestSupport.EMPTY)
    public static void itsCoilsAndItsNeckTakeBlowsThroughTheScales(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Vec3 west = new Vec3(-5, 0, 0);
        Vec3 coil = new Vec3(-3, 0.6, 0);
        List<Float> atRest = threeBlows(helper, boss, west, coil, "the coils at rest");
        stickIn(helper, boss, Direction.EAST);
        List<Float> stuck = threeBlows(helper, boss, west, coil, "the coils while it is stuck");
        List<Float> neck = threeBlows(helper, boss, new Vec3(6, 0, 2.6), new Vec3(6, 1.1, 0), "the neck while it is stuck");
        for (int i = 0; i < atRest.size(); i++) {
            TestSupport.assertClose(helper, atRest.get(i), stuck.get(i), "blow " + i + " on the coils, stuck");
            TestSupport.assertClose(helper, atRest.get(i), neck.get(i), "blow " + i + " on the neck, stuck");
        }
        for (Entity part : partsAround(boss)) {
            boss.setHealth(boss.getMaxHealth());
            boss.invulnerableTime = 0;
            part.hurt(boss.damageSources().generic(), 10.0f);
            TestSupport.assertClose(helper, 4.0, boss.getMaxHealth() - boss.getHealth(), "40 % on every part, stuck");
        }
        TestSupport.assertClose(helper, 13.0, damageOfTen(boss), "130 % on the head");
        boss.discard();
        helper.succeed();
    }

    private static List<Entity> partsAround(Cuelebre boss) {
        return boss.level().getEntities((Entity) null, new AABB(boss.heap(), boss.heap()).inflate(12.0),
                entity -> entity instanceof net.neoforged.neoforge.entity.PartEntity<?> part && part.getParent() == boss);
    }

    /** The sweep of the same swing or an arrow that goes through hurts once; the next blow hurts again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void oneBlowOnTwoPartsCountsOnce(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer player = (ServerPlayer) TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        stickIn(helper, boss, Direction.EAST);
        stand(player, boss, -5, 0); // looks at neither
        player.setXRot(90.0f);
        List<Entity> parts = partsAround(boss);
        helper.assertTrue(parts.size() > 2, "it has parts: " + parts.size());
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        for (var source : List.of(boss.damageSources().playerAttack(player), boss.damageSources().arrow(arrow, player))) {
            boss.setHealth(boss.getMaxHealth());
            boss.invulnerableTime = 0;
            helper.assertTrue(parts.getFirst().hurt(source, 10.0f), "the first part is hurt");
            float once = boss.getHealth();
            helper.assertFalse(parts.get(1).hurt(source, 20.0f), "not another part");
            helper.assertFalse(boss.hurt(source, 20.0f), "nor the head");
            TestSupport.assertClose(helper, once, boss.getHealth(), "one blow");
            boss.invulnerableTime = 0;
            helper.assertTrue(boss.hurt(source, 10.0f) && boss.getHealth() < once, "the next blow counts");
        }
        boss.discard();
        helper.succeed();
    }

    /** Nobody is stopped or trapped by its body, and through it the gold can still be taken. */
    @GameTest(template = TestSupport.EMPTY)
    public static void itsBodyStopsNobodyAndTheHeapIsUsedThroughIt(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer player = lookingAt(helper, boss, new Vec3(-4.6, 0, 0), new Vec3(-3, 0.6, 0));
        Entity coil = underTheCrosshair(player, player.entityInteractionRange());
        helper.assertTrue(coil != null && coil != boss, "a coil in front: " + coil);
        helper.assertTrue(helper.getLevel().getEntityOrPart(coil.getId()) == coil, "the client's click finds it by its number");
        for (Entity part : partsAround(boss)) {
            helper.assertFalse(part.canBeCollidedWith() || part.isPushable(), "it stops and pushes nobody");
        }
        player.setPos(coil.position());
        helper.assertTrue(helper.getLevel().noCollision(player), "a player fits inside the coils");
        stand(player, boss, -4.6, 0);
        helper.assertTrue(coil.interact(player, InteractionHand.MAIN_HAND).consumesAction() && boss.isRobbedBy(player), "a click on the coils takes the gold");
        boss.discard();
        helper.succeed();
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

    // --- The second and third phases -------------------------------------------------------------------------------------

    private static final CuelebreBalance.Phases P = C.phases();

    /** One blow that leaves it at {@code fraction} of its health. */
    private static void hitTo(Cuelebre boss, double fraction) {
        boss.invulnerableTime = 0;
        boss.setHealth((float) (boss.getMaxHealth() * fraction));
        boss.hurt(boss.damageSources().generic(), 0.0f);
    }

    /** Runs the fight with {@code player} beside the heap until it starts {@code warning}. */
    private static void until(GameTestHelper helper, Cuelebre boss, Cuelebre.State warning, Player player) {
        for (int i = 0; i < 800 && boss.state() != warning; i++) {
            player.setHealth(player.getMaxHealth());
            fight(boss, 1, player);
        }
        assertState(helper, boss, warning, "with a player in front");
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void itsPhasesGoUpAreSavedAndCalmDownOnceItIsWhole(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        hitTo(boss, P.twoHealth() + 0.01);
        helper.assertValueEqual(boss.phase(), 1, "the phase above 66 %");
        hitTo(boss, P.twoHealth());
        helper.assertValueEqual(boss.phase(), 2, "the phase at 66 %");
        hitTo(boss, P.threeHealth());
        helper.assertValueEqual(boss.phase(), 3, "the phase at 33 %");
        hitTo(boss, 0.9);
        helper.assertValueEqual(boss.phase(), 3, "the phase after healing a little");
        CompoundTag saved = new CompoundTag();
        boss.save(saved);
        Cuelebre loaded = (Cuelebre) net.minecraft.world.entity.EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.assertValueEqual(loaded.phase(), 3, "the saved phase");

        CuelebreBalance quick = with(new CuelebreBalance.LeftAlone(100.0, 0.0), C.rising());
        boss.setNoAi(false);
        CuelebreBalance.withOverride(quick, () -> {
            for (int i = 0; i < 25; i++) {
                boss.tick();
            }
        });
        TestSupport.assertClose(helper, boss.getMaxHealth(), boss.getHealth(), "left alone it heals");
        helper.assertValueEqual(boss.phase(), 1, "whole, it is calm again");
        boss.discard();
        helper.succeed();
    }

    static CuelebreBalance with(CuelebreBalance.LeftAlone leftAlone, com.orijua.mitofus.core.config.BossBalance.Rising rising) {
        return new CuelebreBalance(C.element(), C.health(), C.armor(), C.neckReach(), C.damageTaken(), C.openDamageTaken(), C.theft(), C.lunge(),
                C.gaps(), C.yawn(), C.bite(), C.sweep(), C.phases(), leftAlone, rising, C.defeat());
    }

    /** Nothing during the warning, 2 a second for 3 s inside the cone, nothing beside it, and none of it in the first phase. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHissHurtsOnlyInItsConeAfterTheWarning(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player player = player(helper, boss, 7, 0); // out of the bite and the sweep
        Player beside = player(helper, boss, 0, 7);
        fight(boss, 400, player);
        assertState(helper, boss, Cuelebre.State.REST, "no hiss in the first phase");
        hitTo(boss, P.twoHealth());
        until(helper, boss, Cuelebre.State.HISS, player);
        fight(boss, P.hiss().warningTicks(), player, beside);
        assertState(helper, boss, Cuelebre.State.BREATH, "after the warning");
        TestSupport.assertClose(helper, player.getMaxHealth(), player.getHealth(), "nothing during the warning");
        for (int second = 1; second <= P.hiss().seconds(); second++) {
            player.invulnerableTime = 0;
            fight(boss, 20, player, beside);
            TestSupport.assertClose(helper, player.getMaxHealth() - 2.0 * second, player.getHealth(), "after second " + second);
        }
        assertState(helper, boss, Cuelebre.State.REST, "then it stops");
        TestSupport.assertClose(helper, beside.getMaxHealth(), beside.getHealth(), "beside the cone");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHissNeverKills(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player player = player(helper, boss, 7, 0);
        hitTo(boss, P.twoHealth());
        until(helper, boss, Cuelebre.State.HISS, player);
        player.setHealth(1.5f);
        fight(boss, P.hiss().warningTicks(), player);
        for (int i = 0; i < P.hiss().seconds(); i++) {
            player.invulnerableTime = 0;
            fight(boss, 20, player);
            helper.assertTrue(player.isAlive() && player.getHealth() >= 1.0f, "at least half a heart is left: " + player.getHealth());
        }
        TestSupport.assertClose(helper, 1.0, player.getHealth(), "but it hurts down to there");
        boss.discard();
        helper.succeed();
    }

    /** Robbed in the middle of its warning or of its breath, the hiss and the wing beat still land; right after, the gold can be taken. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aTheftNeverStopsTheHissOrTheWingBeat(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player player = player(helper, boss, 3, 0);
        hitTo(boss, P.twoHealth());
        until(helper, boss, Cuelebre.State.HISS, player);
        int whole = P.hiss().warningTicks() + P.hiss().seconds() * 20;
        for (int i = 0; i < whole; i++) {
            helper.assertFalse(boss.rob(player) == Cuelebre.Robbery.TAKEN, "no gold during the hiss, tick " + i);
            fight(boss, 1, player);
        }
        helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the hiss landed");
        rob(helper, boss, player);
        fight(boss, WARNING + 2 * LONG_ENOUGH, player);

        hitTo(boss, P.threeHealth());
        until(helper, boss, Cuelebre.State.WINGS, player);
        player.setDeltaMovement(Vec3.ZERO);
        for (int i = 0; i < P.wingBeat().warningTicks(); i++) {
            helper.assertFalse(boss.rob(player) == Cuelebre.Robbery.TAKEN, "no gold during the warning of the wings, tick " + i);
            fight(boss, 1, player);
        }
        TestSupport.assertClose(helper, 6.0, player.getMaxHealth() - player.getHealth(), "the beat");
        helper.assertTrue(player.getDeltaMovement().x > 0.5, "and its push: " + player.getDeltaMovement());
        while (boss.rob(player) != Cuelebre.Robbery.TAKEN) { // the hiss may be due too, once
            helper.assertTrue(boss.state() == Cuelebre.State.HISS || boss.state() == Cuelebre.State.BREATH, "only a hiss may come first: " + boss.state());
            fight(boss, 1, player);
        }
        boss.discard();
        helper.succeed();
    }

    /** Whoever takes the gold again and again, as soon as it can be taken, still meets the hiss and the wing beat. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aThiefWithoutRestStillMeetsTheHissAndTheWingBeat(GameTestHelper helper) {
        for (int phase = 2; phase <= 3; phase++) {
            Cuelebre boss = boss(helper);
            Player thief = player(helper, boss, 3, 0);
            hitTo(boss, phase == 2 ? P.twoHealth() : P.threeHealth());
            int thefts = 0;
            int hisses = 0;
            int beats = 0;
            Cuelebre.State before = boss.state();
            for (int i = 0; i < 60 * 20; i++) {
                thief.setHealth(thief.getMaxHealth());
                thefts += boss.rob(thief) == Cuelebre.Robbery.TAKEN ? 1 : 0;
                fight(boss, 1, thief);
                hisses += boss.state() == Cuelebre.State.BREATH && before != Cuelebre.State.BREATH ? 1 : 0;
                beats += boss.state() == Cuelebre.State.BEAT && before != Cuelebre.State.BEAT ? 1 : 0;
                before = boss.state();
            }
            String seen = "in phase " + phase + ", in a minute: " + thefts + " thefts, " + hisses + " hisses, " + beats + " beats";
            helper.assertTrue(hisses >= 3 && thefts >= 5, seen);
            helper.assertTrue(phase == 2 ? beats == 0 : beats >= 4, seen);
            boss.discard();
        }
        helper.succeed();
    }

    /** From the second phase a gap that held it is closed for 20 s: it traps nothing and pushes back. The first phase closes none. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theGapThatHeldItClosesForAWhile(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        int east = Direction.Plane.HORIZONTAL.stream().toList().indexOf(Direction.EAST);
        stickIn(helper, boss, Direction.EAST);
        fight(boss, STUCK + LONG_ENOUGH);
        helper.assertFalse(boss.isClosed(east), "open in the first phase");

        hitTo(boss, P.twoHealth());
        stickIn(helper, boss, Direction.EAST);
        helper.assertFalse(boss.isClosed(east), "not while the neck is in it");
        fight(boss, STUCK);
        helper.assertTrue(boss.isClosed(east), "closed when it gets free");
        BlockPos inTheGap = BlockPos.containing(boss.gaps().get(east).center().add(0.5, 0.5, 0.5));
        helper.assertTrue(helper.getLevel().getBlockState(inTheGap).isAir(), "the rubble is no block");

        Player walker = player(helper, boss, C.gaps().distance() + 0.5, 0);
        walker.setDeltaMovement(Vec3.ZERO);
        fight(boss, 1, walker);
        helper.assertTrue(walker.getDeltaMovement().x > 0.2, "pushed back out: " + walker.getDeltaMovement());
        stand(walker, boss, C.gaps().distance() - 0.5, 0);
        walker.setDeltaMovement(Vec3.ZERO);
        fight(boss, 1, walker);
        helper.assertTrue(walker.getDeltaMovement().x < -0.2, "pushed back in: " + walker.getDeltaMovement());

        fight(boss, LONG_ENOUGH);
        Player thief = player(helper, boss, 3, 0);
        robAfterItsBlow(helper, boss, thief);
        fight(boss, 5, thief);
        stand(thief, boss, 11, 0);
        for (int i = 0; i < WARNING + LONG_ENOUGH && boss.isPieceOut(); i++) {
            fight(boss, 1, thief);
            helper.assertFalse(boss.state() == Cuelebre.State.STUCK, "a closed gap does not hold it");
        }
        fight(boss, P.rubbleSeconds() * 20);
        helper.assertFalse(boss.isClosed(east), "open again after 20 s");
        boss.discard();
        helper.succeed();
    }

    /** Led into the four gaps one after another, as fast as it can be, there is always one open. */
    @GameTest(template = TestSupport.EMPTY)
    public static void oneGapIsAlwaysOpen(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        CuelebreBalance.Phases slow = new CuelebreBalance.Phases(P.twoHealth(), P.threeHealth(), P.hiss(), 600, P.lungeSpeed(), P.wingBeat());
        CuelebreBalance balance = new CuelebreBalance(C.element(), C.health(), C.armor(), C.neckReach(), C.damageTaken(), C.openDamageTaken(), C.theft(),
                C.lunge(), C.gaps(), C.yawn(), C.bite(), C.sweep(), slow, C.leftAlone(), C.rising(), C.defeat());
        CuelebreBalance.withOverride(balance, () -> {
            hitTo(boss, P.twoHealth());
            List<Direction> ways = Direction.Plane.HORIZONTAL.stream().toList();
            for (int i = 0; i < ways.size(); i++) {
                stickIn(helper, boss, ways.get(i));
                fight(boss, STUCK + LONG_ENOUGH);
                helper.assertTrue(boss.isClosed(i), "the last one is closed: " + ways.get(i));
            }
            helper.assertFalse(boss.isClosed(0), "the first to close opens when the last does");
            helper.assertTrue(boss.isClosed(1) && boss.isClosed(2), "the others stay closed");
        });
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWingBeatPushesWhoeverIsInFrontAndTheLungeIsFaster(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        hitTo(boss, P.threeHealth());
        Player player = player(helper, boss, 6, 0); // out of the bite and the sweep
        Player behind = player(helper, boss, -6, 0);
        until(helper, boss, Cuelebre.State.WINGS, player);
        fight(boss, P.wingBeat().warningTicks() - 1, player, behind);
        assertState(helper, boss, Cuelebre.State.WINGS, "until the warning ends");
        TestSupport.assertClose(helper, player.getMaxHealth(), player.getHealth(), "nothing during the warning");
        player.setDeltaMovement(Vec3.ZERO);
        fight(boss, 1, player, behind);
        TestSupport.assertClose(helper, 6.0, player.getMaxHealth() - player.getHealth(), "the beat");
        helper.assertTrue(player.getDeltaMovement().x > 0.5, "pushed away: " + player.getDeltaMovement());
        TestSupport.assertClose(helper, behind.getMaxHealth(), behind.getHealth(), "nothing behind it");

        fight(boss, 10);
        Player thief = player(helper, boss, 9, 9);
        rob(helper, boss, thief);
        fight(boss, WARNING - 1, thief);
        assertState(helper, boss, Cuelebre.State.ALERT, "still one second of warning");
        fight(boss, 1, thief);
        Vec3 before = boss.position();
        fight(boss, 1, thief);
        TestSupport.assertClose(helper, P.lungeSpeed(), boss.position().distanceTo(before), "a faster lunge");
        boss.discard();
        helper.succeed();
    }

    // --- The shots -------------------------------------------------------------------------------------------------------

    /** A bow, a crossbow whose bolt goes through, a skill that shoots arrows and one that shoots a bolt of fire. */
    private static final List<Consumer<ServerPlayer>> SHOTS = List.of(
            player -> arrow(player, new ItemStack(Items.BOW), 0),
            player -> arrow(player, new ItemStack(Items.CROSSBOW), 2),
            player -> new ArrowShotEffect(1, 1.0, 0.0, 0.0, 0, 3.0, List.of(), Optional.empty(), 0, 1.0)
                    .apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)),
            player -> new ProjectileEffect(1, 1.0).apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));

    private static void arrow(ServerPlayer player, ItemStack weapon, int pierce) {
        Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), weapon);
        arrow.setPierceLevel((byte) pierce);
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 3.0f, 0.0f);
        player.level().addFreshEntity(arrow);
    }

    /** {@code player} shoots at the head from where they are and the shot flies there; returns the health it took. */
    private static float shoot(Cuelebre boss, ServerPlayer player, Consumer<ServerPlayer> shot) {
        boss.invulnerableTime = 0;
        float before = boss.getHealth();
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
        shot.accept(player);
        for (Projectile flying : boss.level().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(4.0), found -> found.getOwner() == player)) {
            for (int i = 0; i < 60 && !flying.isRemoved() && boss.getHealth() == before; i++) {
                flying.tick();
            }
            flying.discard();
        }
        return before - boss.getHealth();
    }

    private static float shoot(Cuelebre boss, ServerPlayer player) {
        return shoot(boss, player, SHOTS.getFirst());
    }

    private static ServerPlayer archer(GameTestHelper helper, Cuelebre boss, double x, double z) {
        ServerPlayer archer = woundable(helper);
        stand(archer, boss, x, z);
        return archer;
    }

    /** A real player past the moment after joining in which nothing hurts them (nothing ever hurts a fake one). */
    private static ServerPlayer woundable(GameTestHelper helper) {
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, player, 0, "spawnInvulnerableTime");
        return player;
    }

    /** The same second of warning as a theft, then the lunge, without any gold; and the next answer waits its time. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aShotFromBeyondItsBlowsMakesItLungeAtTheShooter(GameTestHelper helper) {
        for (Consumer<ServerPlayer> shot : SHOTS) {
            String kind = "shot " + SHOTS.indexOf(shot);
            Cuelebre boss = boss(helper);
            ServerPlayer archer = archer(helper, boss, 7, 7);
            float full = archer.getHealth();
            helper.assertTrue(shoot(boss, archer, shot) > 0, kind + " hurts it");
            int since = 0;
            fight(boss, 1, archer);
            assertState(helper, boss, Cuelebre.State.ALERT, kind);
            helper.assertFalse(boss.isPieceOut(), "no gold in it");
            fight(boss, WARNING - 1, archer);
            assertState(helper, boss, Cuelebre.State.ALERT, "during the warning");
            fight(boss, 1, archer);
            assertState(helper, boss, Cuelebre.State.LUNGE, "one second after the shot");
            for (; since < LONG_ENOUGH && boss.state() == Cuelebre.State.LUNGE; since++) {
                fight(boss, 1, archer);
            }
            TestSupport.assertClose(helper, C.lunge().damage(), full - archer.getHealth(), "the lunge's damage, " + kind);
            assertState(helper, boss, Cuelebre.State.RETURN, "after the hit");
            for (since += WARNING + 1; since < C.lunge().shots().everySeconds() * 20 - 1; since++) {
                if (since % 10 == 0) {
                    shoot(boss, archer);
                }
                fight(boss, 1, archer);
                helper.assertFalse(boss.state() == Cuelebre.State.ALERT, "no second answer so soon, tick " + since);
            }
            fight(boss, 2, archer);
            shoot(boss, archer);
            fight(boss, 1, archer);
            assertState(helper, boss, Cuelebre.State.ALERT, "but later there is");
            boss.discard();
        }
        helper.succeed();
    }

    /** From the reach of a blow of its phase there is no answer; just beyond it, or above its blows, there is. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyShotsFromBeyondItsOtherBlowsAreAnswered(GameTestHelper helper) {
        record Case(double health, double far, double up, boolean answered) {
        }
        for (Case shot : List.of(new Case(1.0, C.sweep().range() - 0.1, 0, false), new Case(1.0, C.sweep().range() + 0.1, 0, true),
                new Case(1.0, 3, 6, true), new Case(P.twoHealth(), P.hiss().range() - 0.1, 0, false), new Case(P.twoHealth(), P.hiss().range() + 0.1, 0, true),
                new Case(P.threeHealth(), P.hiss().range() + 0.1, 0, true))) {
            Cuelebre boss = boss(helper);
            hitTo(boss, shot.health());
            ServerPlayer archer = archer(helper, boss, 0, 0);
            archer.setPos(boss.heap().add(shot.far(), shot.up(), 0));
            helper.assertTrue(shoot(boss, archer) > 0, "it hurts: " + shot);
            fight(boss, 1, archer);
            helper.assertTrue((boss.state() == Cuelebre.State.ALERT) == shot.answered(), shot + ": " + boss.state());
            boss.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aGapTrapsItWhenItLungesAtAShooter(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer archer = archer(helper, boss, 6, 0);
        shoot(boss, archer);
        for (int step = 0; step < WARNING + LONG_ENOUGH && boss.state() != Cuelebre.State.STUCK; step++) {
            stand(archer, boss, Math.min(6 + step * 0.28, 11), 0);
            fight(boss, 1, archer);
        }
        assertState(helper, boss, Cuelebre.State.STUCK, "led through the gap by a shooter");
        TestSupport.assertClose(helper, archer.getMaxHealth(), archer.getHealth(), "who got away unhurt");
        TestSupport.assertClose(helper, 13.0, damageOfTen(boss), "with its throat open");
        for (int i = 0; i < STUCK + LONG_ENOUGH; i++) { // shooting at the open throat is what the trick is for
            if (boss.state() == Cuelebre.State.STUCK && i % 10 == 0) {
                helper.assertTrue(shoot(boss, archer) > 0, "it hurts, stuck");
                boss.setHealth(boss.getMaxHealth());
            }
            fight(boss, 1, archer);
            helper.assertFalse(boss.state() == Cuelebre.State.ALERT, "no answer to that");
        }
        boss.discard();
        helper.succeed();
    }

    /** From the mouth of its cave every shot bounces off with a spark, also into its open throat, and none is answered. */
    @GameTest(template = TestSupport.EMPTY)
    public static void shotsFromWhereItsNeckCannotReachBounceOff(GameTestHelper helper) {
        for (boolean stuck : new boolean[]{false, true}) {
            Cuelebre boss = boss(helper);
            if (stuck) {
                stickIn(helper, boss, Direction.SOUTH);
            }
            ServerPlayer archer = archer(helper, boss, 0, 0);
            archer.setPos(boss.inLair(0.5, 0, 16.5));
            for (Consumer<ServerPlayer> shot : SHOTS) {
                List<com.orijua.mitofus.feature.vfx.VfxPayload> shown = new ArrayList<>();
                com.orijua.mitofus.feature.vfx.VfxEvents.recording(shown::add,
                        () -> TestSupport.assertClose(helper, 0.0, shoot(boss, archer, shot), "shot " + SHOTS.indexOf(shot) + (stuck ? ", stuck" : "")));
                helper.assertTrue(shown.stream().anyMatch(cue -> cue.cue().equals(Cuelebre.BOUNCE_CUE)), "a spark shows it");
            }
            Cuelebre.State before = boss.state();
            fight(boss, 1, archer);
            helper.assertTrue(boss.state() == before, "no answer: " + boss.state());
            archer.setPos(boss.inLair(0.5, 0, 12.5));
            helper.assertTrue(shoot(boss, archer) > 0, "closer they hurt");
            boss.discard();
        }
        helper.succeed();
    }

    /** One player with the gold and one shooting: it goes after the thief, also when it was already warning the shooter. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aStolenPieceComesBeforeAShot(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer archer = archer(helper, boss, -7, -7);
        Player thief = player(helper, boss, 3, 3);
        shoot(boss, archer);
        fight(boss, 5, archer);
        assertState(helper, boss, Cuelebre.State.ALERT, "at the shooter");
        rob(helper, boss, thief);
        stand(thief, boss, 6, 6);
        fight(boss, WARNING - 1, archer, thief);
        assertState(helper, boss, Cuelebre.State.ALERT, "a whole warning for the thief");
        for (int i = 0; i < LONG_ENOUGH && boss.isPieceOut(); i++) {
            shoot(boss, archer);
            fight(boss, 1, archer, thief);
        }
        TestSupport.assertClose(helper, C.lunge().damage(), thief.getMaxHealth() - thief.getHealth(), "the thief is hit");
        TestSupport.assertClose(helper, archer.getMaxHealth(), archer.getHealth(), "the shooter is not");
        boss.discard();
        helper.succeed();
    }

    /** With somebody beside the heap and somebody shooting without rest, the hiss and the wing beat still come. */
    @GameTest(template = TestSupport.EMPTY)
    public static void shotsWithoutRestNeverHoldBackTheHissOrTheWingBeat(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer archer = archer(helper, boss, -7, -7);
        Player near = player(helper, boss, 5, 0);
        hitTo(boss, P.threeHealth());
        int answers = 0;
        int hisses = 0;
        int beats = 0;
        int lastAnswer = -1000;
        Cuelebre.State before = boss.state();
        for (int i = 0; i < 60 * 20; i++) {
            archer.setHealth(archer.getMaxHealth());
            near.setHealth(near.getMaxHealth());
            if (i % 10 == 0) {
                shoot(boss, archer);
                boss.setHealth(boss.getMaxHealth() * 0.3f);
            }
            fight(boss, 1, archer, near);
            hisses += boss.state() == Cuelebre.State.BREATH && before != Cuelebre.State.BREATH ? 1 : 0;
            beats += boss.state() == Cuelebre.State.BEAT && before != Cuelebre.State.BEAT ? 1 : 0;
            if (boss.state() == Cuelebre.State.ALERT && before != Cuelebre.State.ALERT) {
                helper.assertTrue(i - lastAnswer >= C.lunge().shots().everySeconds() * 20, "answers too close: " + lastAnswer + ", " + i);
                lastAnswer = i;
                answers++;
            }
            before = boss.state();
        }
        String seen = "in a minute: " + answers + " answers, " + hisses + " hisses, " + beats + " beats";
        helper.assertTrue(answers >= 3 && hisses >= 3 && beats >= 4, seen);
        boss.discard();
        helper.succeed();
    }

    // --- Shields ---------------------------------------------------------------------------------------------------------

    /** A shield held up long enough to block, towards the heap. */
    private static void raise(Player player, Cuelebre boss) {
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.heap().add(0, 1.5, 0));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        int remaining = net.neoforged.fml.util.ObfuscationReflectionHelper.getPrivateValue(LivingEntity.class, player, "useItemRemaining");
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, remaining - 10, "useItemRemaining");
    }

    private static void assertShield(GameTestHelper helper, Player player, boolean down, String blow) {
        TestSupport.assertClose(helper, player.getMaxHealth(), player.getHealth(), "the shield stops " + blow);
        helper.assertTrue(player.isBlocking() != down, (down ? "down after " : "still up after ") + blow);
        helper.assertTrue(player.getCooldowns().isOnCooldown(Items.SHIELD) == down, (down ? "it rests after " : "no rest after ") + blow);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLungeKnocksAShieldDownForAWhile(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Player thief = player(helper, boss, 5, 5);
        rob(helper, boss, thief);
        fight(boss, WARNING, thief);
        raise(thief, boss);
        helper.assertTrue(thief.isBlocking(), "the shield is raised");
        for (int i = 0; i < LONG_ENOUGH && boss.state() == Cuelebre.State.LUNGE; i++) {
            fight(boss, 1, thief);
        }
        assertShield(helper, thief, true, "the lunge");
        for (int i = 0; i < C.lunge().shieldDownSeconds() * 20 - 1; i++) {
            thief.getCooldowns().tick();
        }
        helper.assertTrue(thief.getCooldowns().isOnCooldown(Items.SHIELD), "until its time is over");
        thief.getCooldowns().tick();
        helper.assertFalse(thief.getCooldowns().isOnCooldown(Items.SHIELD), "then it is ready");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWingBeatKnocksAShieldDownAndTheOtherBlowsDoNot(GameTestHelper helper) {
        record Case(double health, double far, Cuelebre.State warning, int ticks, boolean down) {
        }
        for (Case blow : List.of(new Case(1.0, 3, Cuelebre.State.BITE, C.bite().warningTicks(), false),
                new Case(1.0, 5, Cuelebre.State.SWEEP, C.sweep().warningTicks(), false),
                new Case(P.twoHealth(), 7, Cuelebre.State.HISS, P.hiss().warningTicks() + P.hiss().seconds() * 20, false),
                new Case(P.threeHealth(), 6, Cuelebre.State.WINGS, P.wingBeat().warningTicks(), true))) {
            Cuelebre boss = boss(helper);
            Player player = player(helper, boss, blow.far(), 0);
            hitTo(boss, blow.health());
            until(helper, boss, blow.warning(), player);
            raise(player, boss);
            player.setDeltaMovement(Vec3.ZERO);
            fight(boss, blow.ticks(), player);
            assertShield(helper, player, blow.down(), "the blow of " + blow.warning());
            if (blow.down()) {
                helper.assertTrue(player.getDeltaMovement().x > 0.5, "the push is as before: " + player.getDeltaMovement());
            }
            boss.discard();
        }
        helper.succeed();
    }

    /** The shield is down, but the block still opened the cleric's Shield Bash, and it hits. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aShieldBashAnswersTheLungeThatKnockedTheShieldDown(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer thief = woundable(helper);
        ProgressionService.set(thief, ProgressionService.get(thief).withProgress(TestSupport.IRON_LEVEL, 0, 0));
        ClericTests.cleric(helper, thief);
        try {
            com.orijua.mitofus.feature.skill.SkillService.assign(thief, 0, Optional.of(Mitofus.id("shield_bash")));
            thief.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
            stand(thief, boss, 5, 5);
            boss.rob(thief);
            fight(boss, WARNING, thief);
            raise(thief, boss);
            for (int i = 0; i < LONG_ENOUGH && boss.state() == Cuelebre.State.LUNGE; i++) {
                fight(boss, 1, thief);
            }
            assertShield(helper, thief, true, "the lunge");
            thief.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
            float before = boss.getHealth();
            var cast = ClericTests.cast(thief, 0);
            helper.assertTrue(cast == com.orijua.mitofus.feature.skill.SkillService.Result.SUCCESS, "the bash: " + cast);
            helper.assertTrue(boss.getHealth() < before, "it hits the serpent");
        } finally {
            com.orijua.mitofus.feature.skill.CounterWindow.close(thief);
            boss.discard();
        }
        helper.succeed();
    }

    // --- Its ending ------------------------------------------------------------------------------------------------------

    private static List<ItemStack> onTheHeap(Cuelebre boss) {
        return boss.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(boss.home(), boss.home()).inflate(2.0)).stream()
                .map(net.minecraft.world.entity.item.ItemEntity::getItem).toList();
    }

    private static void assertReward(GameTestHelper helper, List<ItemStack> left) {
        int stones = left.stream().filter(stack -> stack.is(ModItems.CUELEBRE_STONE.get())).mapToInt(ItemStack::getCount).sum();
        int gold = left.stream().filter(stack -> stack.is(ModItems.GOLD_COIN.get())).mapToInt(ItemStack::getCount).sum();
        List<ItemStack> pieces = left.stream().filter(EquipmentService::isEquipment).toList();
        helper.assertTrue(stones == 1 && gold == 3 && pieces.size() == 1 && left.stream().noneMatch(stack -> stack.is(ModItems.DIAMOND_COIN.get())),
                "one stone, 3 gold coins and one piece: " + left);
        ItemRating rating = pieces.getFirst().get(ModDataComponents.ITEM_RATING);
        helper.assertTrue(rating != null && rating.ordinal() >= ItemRating.RARE.ordinal(), "rare or better: " + rating);
    }

    /** Each piece on the top step of the heap, and none on another. */
    private static void assertApart(GameTestHelper helper, Cuelebre boss) {
        List<Vec3> places = boss.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(boss.home(), boss.home()).inflate(2.0))
                .stream().map(item -> item.position().subtract(boss.heap())).toList();
        helper.assertValueEqual(places.size(), 3, "pieces in sight");
        for (int i = 0; i < places.size(); i++) {
            helper.assertTrue(Math.abs(places.get(i).x) < 1.0 && Math.abs(places.get(i).z) < 1.0, "on the top of the heap: " + places);
            for (int j = 0; j < i; j++) {
                helper.assertTrue(places.get(i).distanceTo(places.get(j)) > 1.0, "apart: " + places);
                Vec3 between = places.get(i).subtract(places.get(j));
                helper.assertTrue(Math.abs(between.x) > 0.25 && Math.abs(between.z) > 0.25, "none hides another from a gap: " + places);
            }
        }
    }

    private static void clearHeap(Cuelebre boss) {
        boss.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(boss.home(), boss.home()).inflate(4.0)).forEach(Entity::discard);
        boss.level().getEntitiesOfClass(com.orijua.mitofus.feature.mob.Xana.class, new AABB(boss.home(), boss.home()).inflate(20.0)).forEach(Entity::discard);
    }

    /** Beaten in a gap or outside, by a blow of a player: four seconds that hurt nobody, and the reward only at the end, once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theRewardIsLeftOnTheHeapAtTheEndOfTheEnding(GameTestHelper helper) {
        for (boolean stuck : new boolean[]{true, false}) {
            Cuelebre boss = boss(helper);
            Player killer = stuck ? stickIn(helper, boss, Direction.EAST) : player(helper, boss, 3, 0);
            boss.setHealth(1.0f);
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().playerAttack(killer), 100.0f);
            assertState(helper, boss, Cuelebre.State.ENDING, "beaten");
            helper.assertFalse(boss.hurt(boss.damageSources().playerAttack(killer), 100.0f), "it cannot be beaten twice");
            stand(killer, boss, 3, 0);
            float health = killer.getHealth();
            for (int i = 0; i < C.defeat().endingTicks() - 1; i++) {
                boss.tick();
                helper.assertTrue(!boss.isRemoved() && onTheHeap(boss).isEmpty(), "no reward before the end, tick " + i);
            }
            helper.assertTrue(boss.position().distanceTo(boss.home()) < 0.01, "curled up on its heap");
            helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(com.orijua.mitofus.feature.mob.Xana.class,
                    new AABB(boss.home(), boss.home()).inflate(20.0)).size(), 1, "the xana, free");
            boss.tick();
            helper.assertTrue(boss.isRemoved(), "gone at the end");
            assertReward(helper, onTheHeap(boss));
            assertApart(helper, boss);
            TestSupport.assertClose(helper, health, killer.getHealth(), "nobody is hurt");
            clearHeap(boss);
        }
        helper.succeed();
    }

    /** Saved and loaded in the middle of its ending: it goes on, and the reward is the one it owed, once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRestartInTheEndingPaysTheRewardOnce(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        boss.kill();
        for (int i = 0; i < C.defeat().endingTicks() / 2; i++) {
            boss.tick();
        }
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(boss.save(saved), "it is saved in its ending");
        boss.discard();
        helper.assertTrue(onTheHeap(boss).isEmpty(), "nothing paid yet");
        Cuelebre loaded = (Cuelebre) net.minecraft.world.entity.EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.getLevel().addFreshEntity(loaded);
        assertState(helper, loaded, Cuelebre.State.ENDING, "loaded again");
        for (int i = 0; i < C.defeat().endingTicks() && !loaded.isRemoved(); i++) {
            loaded.tick();
        }
        helper.assertTrue(loaded.isRemoved(), "the ending goes on to its end");
        assertReward(helper, onTheHeap(loaded));
        clearHeap(loaded);
        helper.succeed();
    }

    /** Whichever way the cave faces, she stops off a corner of the heap, on the side of the pool and away from the serpent's neck. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theXanaWalksToTheHeapAndBackIntoTheWater(GameTestHelper helper) {
        for (Direction mouth : Direction.Plane.HORIZONTAL) {
            Cuelebre boss = boss(helper);
            boss.setLair(mouth);
            boss.kill();
            Player watcher = player(helper, boss, 5, 5);
            com.orijua.mitofus.feature.mob.Xana xana = null;
            for (int i = 0; i < C.defeat().endingTicks(); i++) {
                helper.assertTrue(Cuelebre.isEndingNear(watcher), "notices wait, tick " + i);
                boss.tick();
                if (xana == null) {
                    xana = helper.getLevel().getEntitiesOfClass(com.orijua.mitofus.feature.mob.Xana.class, new AABB(boss.home(), boss.home()).inflate(20.0))
                            .stream().findFirst().orElse(null);
                } else {
                    xana.tick();
                }
            }
            helper.assertTrue(boss.isRemoved() && xana != null, "she comes out");
            Vec3 from = xana.position().subtract(boss.heap());
            helper.assertTrue(Math.abs(Math.abs(from.x) - 3.4) < 0.3 && Math.abs(Math.abs(from.z) - 3.4) < 0.3, "at a corner of the heap for the reward: " + from);
            helper.assertTrue(from.dot(Vec3.atLowerCornerOf(mouth.getNormal())) < 0, "on the side of the pool: " + from);
            helper.assertFalse(from.x < 0 && from.z < 0, "not behind the neck: " + from);
            helper.assertFalse(xana.hurt(xana.damageSources().generic(), 10.0f), "nothing touches her");
            for (int i = 0; i < 200 && !xana.isRemoved(); i++) {
                helper.assertTrue(Cuelebre.isEndingNear(watcher), "notices wait for her too");
                xana.tick();
            }
            helper.assertTrue(xana.isRemoved(), "gone into the water");
            helper.assertTrue(xana.position().distanceTo(boss.inLair(0.5, 0, -15.5)) < 1.0, "where the pool is");
            helper.assertFalse(Cuelebre.isEndingNear(watcher), "then the notices show");
            clearHeap(boss);
        }
        helper.succeed();
    }

    /** She thanks whoever is in the cave, once, as she arrives at the heap with the reward. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theXanaThanksThePlayersInTheCaveOnce(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        Listener inside = new Listener(helper.getLevel(), boss.heap().add(5, 0, 5));
        Listener outside = new Listener(helper.getLevel(), boss.heap().add(26, 0, 0));
        helper.getLevel().addNewPlayer(inside);
        helper.getLevel().addNewPlayer(outside);
        try {
            boss.kill();
            com.orijua.mitofus.feature.mob.Xana xana = null;
            for (int i = 0; i < C.defeat().endingTicks() + 200; i++) {
                if (!boss.isRemoved()) {
                    boss.tick();
                }
                if (xana == null) {
                    xana = helper.getLevel().getEntitiesOfClass(com.orijua.mitofus.feature.mob.Xana.class, new AABB(boss.home(), boss.home()).inflate(20.0))
                            .stream().findFirst().orElse(null);
                } else if (!xana.isRemoved()) {
                    xana.tick();
                }
                helper.assertTrue(i < C.defeat().endingTicks() - 5 || i > C.defeat().endingTicks() + 5 || inside.heard("xana_thanks") <= 1, "once");
                helper.assertTrue(i >= C.defeat().endingTicks() - 5 || inside.heard("xana_thanks") == 0, "not before the reward, tick " + i);
            }
            helper.assertValueEqual(inside.heard("xana_thanks"), 1, "thanks heard in the cave");
            helper.assertValueEqual(outside.heard("xana_thanks"), 0, "thanks heard outside");
        } finally {
            helper.getLevel().removePlayerImmediately(inside, Entity.RemovalReason.DISCARDED);
            helper.getLevel().removePlayerImmediately(outside, Entity.RemovalReason.DISCARDED);
            boss.discard();
            clearHeap(boss);
        }
        helper.succeed();
    }

    /** A player who remembers the lines above their hotbar. */
    static final class Listener extends net.neoforged.neoforge.common.util.FakePlayer {
        private final List<Component> lines = new ArrayList<>();

        Listener(ServerLevel level, Vec3 at) {
            super(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mitofus-listener"));
            setPos(at);
        }

        @Override
        public void displayClientMessage(Component message, boolean overlay) {
            if (overlay) {
                lines.add(message);
            }
        }

        /** How many times the line {@code message.mitofus.<key>} was shown. */
        int heard(String key) {
            return (int) lines.stream().filter(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                    && text.getKey().equals("message.mitofus." + key)).count();
        }
    }

    /** The experience is paid at the death, when the ending is already on, and neither its end nor a restart pays it again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theExperienceIsPaidOnceAndItsNoticesComeDuringTheEnding(GameTestHelper helper) {
        Cuelebre boss = boss(helper);
        ServerPlayer killer = TestSupport.fakePlayer(helper);
        stand(killer, boss, 3, 0);
        helper.assertFalse(Cuelebre.isEndingNear(killer), "no ending yet");
        boss.setHealth(1.0f);
        List<SystemNotification.Kind> notices = new ArrayList<>();
        NotificationEvents.recording(notice -> {
            helper.assertTrue(Cuelebre.isEndingNear(killer), "the ending is on before the notice of " + notice.kind());
            notices.add(notice.kind());
        }, () -> boss.hurt(boss.damageSources().playerAttack(killer), 100.0f));
        helper.assertTrue(notices.contains(SystemNotification.Kind.LEVEL_UP), "a level up: " + notices);
        var paid = ProgressionService.get(killer);
        for (int i = 0; i < C.defeat().endingTicks() / 2; i++) {
            boss.tick();
        }
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(boss.save(saved), "it is saved in its ending");
        boss.discard();
        Cuelebre loaded = (Cuelebre) net.minecraft.world.entity.EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.getLevel().addFreshEntity(loaded);
        for (int i = 0; i < C.defeat().endingTicks() && !loaded.isRemoved(); i++) {
            loaded.tick();
        }
        helper.assertTrue(loaded.isRemoved(), "the ending goes on to its end");
        helper.assertTrue(paid.equals(ProgressionService.get(killer)), "nothing more is paid: " + paid + " and " + ProgressionService.get(killer));
        clearHeap(loaded);
        helper.succeed();
    }

    // --- Its stone -------------------------------------------------------------------------------------------------------

    @GameTest(template = TestSupport.EMPTY)
    public static void theStoneHealsCleansRestsAndIsNotUsedUp(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stone = new ItemStack(ModItems.CUELEBRE_STONE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stone);
        helper.assertFalse(stone.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "nothing to heal");
        helper.assertFalse(player.getCooldowns().isOnCooldown(stone.getItem()), "so it does not rest");

        player.setHealth(10.0f);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.orijua.mitofus.core.registry.ModEffects.BLEEDING, 200));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 200));
        helper.assertTrue(stone.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "used");
        TestSupport.assertClose(helper, 16.0, player.getHealth(), "3 hearts");
        helper.assertTrue(player.getActiveEffects().size() == 1 && player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "only the good effect stays");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "stones left");
        helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.CUELEBRE_STONE.get()), "any other stone rests too");
        for (int i = 0; i < C.defeat().stoneRestSeconds() * 20 - 1; i++) {
            player.getCooldowns().tick();
        }
        helper.assertTrue(player.getCooldowns().isOnCooldown(stone.getItem()), "for two minutes");
        player.getCooldowns().tick();
        helper.assertFalse(player.getCooldowns().isOnCooldown(stone.getItem()), "then it is ready");

        player.setHealth(player.getMaxHealth());
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        helper.assertTrue(stone.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "at full health it still cleans");
        helper.assertTrue(player.getActiveEffects().size() == 1, "clean");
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
            helper.assertTrue(level.getBlockState(heap).is(com.orijua.mitofus.core.registry.ModBlocks.CUELEBRE_GOLD), "gold in the middle");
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
