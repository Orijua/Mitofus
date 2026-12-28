package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.guide.RouteSteps;
import com.orijua.mitofus.feature.portal.CovadongaArch;
import com.orijua.mitofus.feature.portal.PortalBlock;
import com.orijua.mitofus.feature.portal.PortalService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The portal to Mitofus. The arches go up well above the test's own box, in one go, and are taken down before the test ends,
 * so they never meet another test. As in {@link VrHelmetTests}, the overworld plays Mitofus and a real trip is left to a
 * manual test.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class PortalTests {
    private static final int UP = 40;

    private PortalTests() {
    }

    /** The clear air of the test, 13 wide, put back to air afterwards. */
    private static void inClearAir(GameTestHelper helper, Consumer<BlockPos> body) {
        BlockPos middle = helper.absolutePos(new BlockPos(1, UP, 1));
        ServerLevel level = helper.getLevel();
        try {
            body.accept(middle);
        } finally {
            BlockPos.betweenClosed(middle.offset(-6, -2, -6), middle.offset(6, 9, 6))
                    .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
    }

    /** A 2x3 opening whose lower left block is {@code inside}, standing along {@code along}, without corners. */
    private static void smallArch(ServerLevel level, BlockPos inside, Direction along) {
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        for (int i = 0; i < 2; i++) {
            level.setBlockAndUpdate(inside.relative(along, i).below(), stone);
            level.setBlockAndUpdate(inside.relative(along, i).above(3), stone);
        }
        for (int up = 0; up < 3; up++) {
            level.setBlockAndUpdate(inside.relative(along, -1).above(up), stone);
            level.setBlockAndUpdate(inside.relative(along, 2).above(up), stone);
        }
    }

    private static boolean light(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.PORTAL.get());
    }

    private static PlayerInteractEvent.RightClickBlock useOn(ServerPlayer player, BlockPos pos, Direction face) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false)));
    }

    /** The approved way: a closed arch of stone bricks and one blaze rod, whichever way it stands. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBlazeRodLightsAClosedArchAndIsSpent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        AdvancementHolder step = level.getServer().getAdvancements().get(RouteSteps.PORTAL);
        // A fake player never earns advancements, so what is checked is that the step has the criterion the code awards.
        helper.assertTrue(step != null && step.value().criteria().keySet().equals(Set.of(RouteSteps.CRITERION)), "the step of the route is there to award");
        for (Direction along : List.of(Direction.EAST, Direction.SOUTH)) {
            inClearAir(helper, inside -> {
                smallArch(level, inside, along);
                ItemStack rods = new ItemStack(Items.BLAZE_ROD, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, rods);
                helper.assertTrue(useOn(player, inside.below(), Direction.UP).isCanceled(), "it lights");
                helper.assertTrue(rods.getCount() == 1, "one rod is spent");
                helper.assertTrue(light(level, inside) && light(level, inside.relative(along).above(2)), "the opening is full of light");
                helper.assertTrue(level.getBlockState(inside).getValue(PortalBlock.AXIS) == along.getAxis(), "along the arch");
                level.setBlockAndUpdate(inside.above(3), Blocks.AIR.defaultBlockState());
                helper.assertFalse(light(level, inside) || light(level, inside.relative(along).above(2)), "a broken arch goes out");
            });
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anOpenArchOrAnotherWorldKeepsTheRod(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        inClearAir(helper, inside -> {
            smallArch(level, inside, Direction.EAST);
            level.setBlockAndUpdate(inside.above(3), Blocks.AIR.defaultBlockState());
            ItemStack rods = new ItemStack(Items.BLAZE_ROD);
            player.setItemInHand(InteractionHand.MAIN_HAND, rods);
            helper.assertFalse(useOn(player, inside.below(), Direction.UP).isCanceled(), "an open arch does nothing");
            helper.assertTrue(rods.getCount() == 1 && !light(level, inside), "and keeps the rod");
        });
        ServerPlayer inNether = TestSupport.fakePlayerIn(level.getServer().getLevel(Level.NETHER));
        VrHelmetTests.outsideMitofus(helper, () -> helper.assertTrue(
                PortalService.use(inNether, inNether.blockPosition()) == PortalService.Use.WRONG_WORLD, "not from the Nether"));
        helper.succeed();
    }

    /** In through a portal: the way back is remembered, the last spot inside is kept, and out saves it again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void thePortalRemembersTheWayBack(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlockPos landing = helper.absolutePos(new BlockPos(1, 1, 1));
        VrHelmetTests.inMitofus(helper, landing, () -> {
            GlobalPos from = GlobalPos.of(helper.getLevel().dimension(), player.blockPosition());
            helper.assertTrue(VrHelmetService.connectByPortal(player), "it crosses");
            helper.assertTrue(VrHelmetService.state(player).exit().equals(Optional.of(from)), "back to where they stood");
            ModBlocks.PORTAL.get().getPortalDestination(helper.getLevel(), player, player.blockPosition());
            VrHelmetState out = VrHelmetService.state(player);
            helper.assertTrue(out.exit().isEmpty() && out.lastSave().isPresent(), "a portal inside Mitofus leads out");
        });
        helper.succeed();
    }

    /** Covadonga's arch: whole, lit, in free room, repaired without touching what a player put there. */
    @GameTest(template = TestSupport.EMPTY)
    public static void covadongasArchGoesUpOnFreeGroundAndIsRepaired(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Direction front : Direction.Plane.HORIZONTAL) {
            inClearAir(helper, middle -> {
                CovadongaArch.Place place = new CovadongaArch.Place(middle, front);
                helper.assertFalse(CovadongaArch.fits(level, place), "not in mid air");
                BlockPos.betweenClosed(middle.offset(-6, -1, -6), middle.offset(6, -1, 6))
                        .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
                helper.assertTrue(CovadongaArch.fits(level, place), "free ground");
                helper.assertTrue(CovadongaArch.search(level, middle).filter(found -> CovadongaArch.fits(level, found)).isPresent(), "found by the search too");
                helper.assertTrue(CovadongaArch.raise(level, place), "it goes up");
                BlockPos light = middle.above(1);
                helper.assertTrue(light(level, light) && light(level, middle.above(5)), "lit from the sill to the top");
                level.setBlockAndUpdate(middle, Blocks.AIR.defaultBlockState());
                helper.assertFalse(light(level, light), "its sill broken, it goes out");
                helper.assertTrue(CovadongaArch.raise(level, place) && light(level, light), "and is lit again on the next arrival");
                helper.assertTrue(level.getBlockState(middle).is(PortalService.FRAME), "with its stone back");
                level.setBlockAndUpdate(middle, Blocks.CHEST.defaultBlockState());
                helper.assertFalse(CovadongaArch.raise(level, place), "a chest in its place stays");
                helper.assertTrue(level.getBlockState(middle).is(Blocks.CHEST), "untouched");
            });
        }
        helper.succeed();
    }

    /** Every step of the route is loaded and leads to the next. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theRouteIsWhole(GameTestHelper helper) {
        for (String step : List.of("root", "blaze_rod", "portal", "iberia", "chief", "ender_lens", "helm")) {
            helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(Mitofus.id("route/" + step)) != null, "step " + step);
        }
        helper.succeed();
    }
}
