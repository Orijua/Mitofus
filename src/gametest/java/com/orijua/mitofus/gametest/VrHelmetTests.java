package com.orijua.mitofus.gametest;

import com.orijua.mitofus.core.config.GuideBalance;
import com.orijua.mitofus.feature.guide.FirstStepsGuide;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetRules;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
import com.orijua.mitofus.feature.vrhelmet.LevelProbe;
import com.orijua.mitofus.feature.vrhelmet.SafeSpot;
import com.orijua.mitofus.feature.vrhelmet.WorldSeparation;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Rarity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The VR helmet: lying down, the "Connecting…" wait and its cancellations, where a connection lands and where a
 * disconnection leaves you. The test server has no Mitofus dimension, so its overworld plays it ({@link MitofusWorld#standIn});
 * a fake player ignores teleport packets, so what moves is checked through the saved state, not the player's position,
 * and a real dimension crossing cannot be tried with one (its connection has no channel): that is left to a manual test.
 * The tests that clear the global connection tables ({@code forgetAllConnections}) are only safe because their bodies
 * are synchronous: no other test can run in the middle of one.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class VrHelmetTests {
    private VrHelmetTests() {
    }

    /** Runs {@code body} with the test level playing Mitofus and a saved Covadonga landing, then puts everything back. */
    static void inMitofus(GameTestHelper helper, BlockPos landing, Runnable body) {
        ServerLevel level = helper.getLevel();
        long seed = level.getSeed();
        Optional<BlockPos> landingBefore = WorldSites.landingFor(seed);
        try {
            MitofusWorld.standIn(level);
            WorldSites.rememberLanding(seed, landing);
            body.run();
        } finally {
            MitofusWorld.restoreStandIn();
            landingBefore.ifPresentOrElse(pos -> WorldSites.rememberLanding(seed, pos), () -> WorldSites.forgetLanding(seed));
        }
    }

    /** Runs {@code body} with no level playing Mitofus (whatever another test left), and puts the test default back (the overworld plays Mitofus) afterwards. */
    static void outsideMitofus(GameTestHelper helper, Runnable body) {
        try {
            MitofusWorld.standIn(null);
            helper.assertFalse(MitofusWorld.is(helper.getLevel()), "the test level is the real world here");
            body.run();
        } finally {
            MitofusWorld.restoreStandIn();
        }
    }

    /** Checks that {@code body} sends exactly these cues, in order, all on {@code player}. */
    private static void assertCues(GameTestHelper helper, ServerPlayer player, String what, Runnable body, ResourceLocation... expected) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        List<ResourceLocation> cues = sent.stream().map(VfxPayload::cue).toList();
        helper.assertTrue(cues.equals(List.of(expected)), what + ": " + cues);
        helper.assertTrue(sent.stream().allMatch(payload -> payload.source() == player.getId()), what + ": on the traveller");
    }

    static GlobalPos at(GameTestHelper helper, BlockPos relative) {
        return GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(relative));
    }

    /** A level other than the test's, to play Mitofus while the player stays "in the real world". Null if there is none. */
    static ServerLevel otherLevel(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        if (nether != null && nether != helper.getLevel()) {
            return nether;
        }
        for (ServerLevel candidate : helper.getLevel().getServer().getAllLevels()) {
            if (candidate != helper.getLevel()) {
                return candidate;
            }
        }
        return null;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void firstConnectionLandsInCovadongaAndRemembersTheExit(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlockPos covadonga = helper.absolutePos(new BlockPos(1, 1, 1));
        inMitofus(helper, covadonga, () -> {
            helper.assertTrue(VrHelmetService.state(player).equals(VrHelmetState.EMPTY), "a new player has no helmet state");
            VrHelmetRules.Spawn spawn = VrHelmetService.spawnFor(player, helper.getLevel()).orElseThrow();
            helper.assertTrue(spawn.source() == VrHelmetRules.Source.COVADONGA && spawn.pos().equals(covadonga), "the first time: Covadonga's plaza");

            GlobalPos lyingAt = GlobalPos.of(helper.getLevel().dimension(), player.blockPosition());
            helper.assertTrue(VrHelmetService.connect(player), "it connects");
            VrHelmetState state = VrHelmetService.state(player);
            helper.assertTrue(state.exit().equals(Optional.of(lyingAt)), "the spot to step back to is where they were");
            helper.assertTrue(state.lastSave().isEmpty(), "nothing saved yet");
        });
        helper.succeed();
    }

    /** Mitofus-docs#1000: one line and no helmet. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFirstJoinWelcomesOnceAndGivesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        helper.assertTrue(FirstStepsGuide.welcomeIfFirstTime(player), "a new player is welcomed");
        helper.assertFalse(FirstStepsGuide.welcomeIfFirstTime(player), "never again");
        helper.assertTrue(player.getInventory().isEmpty(), "with nothing given");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theKHintShowsUntilTheCharacterWindowIsOpened(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.tickCount = GuideBalance.DEFAULT.kHintIntervalSeconds() * 20;
        helper.assertTrue(FirstStepsGuide.tickHint(player), "a new player gets the hint");
        helper.assertTrue(FirstStepsGuide.state(player).kHintsShown() == 1, "it is counted");
        FirstStepsGuide.statusOpened(player);
        helper.assertTrue(FirstStepsGuide.state(player).statusOpened(), "opening K is saved");
        helper.assertFalse(FirstStepsGuide.tickHint(player), "no hint once K was opened");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void disconnectingSavesTheSpotAndTheNextConnectionStartsThere(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlockPos covadonga = helper.absolutePos(new BlockPos(1, 1, 1));
        inMitofus(helper, covadonga, () -> {
            BlockPos lyingAt = player.blockPosition();
            helper.assertTrue(VrHelmetService.connect(player), "it connects");
            BlockPos exit = VrHelmetService.state(player).exit().orElseThrow().pos();
            helper.assertTrue(exit.equals(lyingAt), "they will step back where they came in");

            BlockPos wandered = helper.absolutePos(new BlockPos(2, 1, 2));
            player.setPos(wandered.getX() + 0.5, wandered.getY(), wandered.getZ() + 0.5);
            helper.assertTrue(VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL), "in Mitofus: it disconnects");

            VrHelmetState state = VrHelmetService.state(player);
            helper.assertTrue(state.exit().isEmpty(), "no exit is kept once they are out");
            helper.assertTrue(state.lastSave().equals(Optional.of(wandered)), "the spot where they left is saved");

            VrHelmetRules.Spawn next = VrHelmetService.spawnFor(player, helper.getLevel()).orElseThrow();
            helper.assertTrue(next.source() == VrHelmetRules.Source.LAST_SAVE && next.pos().equals(wandered),
                    "the next time they appear where they left, not in Covadonga");
        });
        helper.succeed();
    }

    /** The helmet in hand: out of Mitofus when inside it, in from the overworld when outside, keeping the inventory. */
    @GameTest(template = TestSupport.EMPTY)
    public static void usingTheHelmetGoesInAndOutKeepingTheInventory(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
        player.getInventory().setItem(1, new ItemStack(ModItems.HELMET.get()));
        inMitofus(helper, helper.absolutePos(new BlockPos(1, 1, 1)), () -> {
            helper.assertTrue(VrHelmetService.use(player, false) == VrHelmetService.Result.LEFT, "inside Mitofus the helmet takes you out");
            helper.assertTrue(VrHelmetService.state(player).lastSave().isPresent(), "and remembers where");
        });
        outsideMitofus(helper, () -> {
            helper.assertTrue(VrHelmetService.use(player, false) == VrHelmetService.Result.NO_MITOFUS, "without a Mitofus dimension it says so");
        });
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3, "the inventory is untouched");
        helper.assertTrue(player.getInventory().countItem(ModItems.HELMET.get()) == 1, "and the helmet is not used up");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void disconnectingWhenNotInMitofusDoesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        outsideMitofus(helper, () -> {
            helper.assertFalse(VrHelmetService.disconnect(player, VrHelmetService.Reason.DEBUG), "the real world: nothing to disconnect from");
            helper.assertTrue(VrHelmetService.state(player).equals(VrHelmetState.EMPTY), "and nothing is saved");
        });
        helper.succeed();
    }

    /** Without an exit point (they came in some other way) the player goes to the respawn point and the spot is still saved. */
    @GameTest(template = TestSupport.EMPTY)
    public static void disconnectingWithoutAnExitPointFallsBackToTheRespawn(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        inMitofus(helper, helper.absolutePos(new BlockPos(1, 1, 1)), () -> {
            helper.assertTrue(VrHelmetService.state(player).exit().isEmpty(), "no exit point");
            BlockPos where = player.blockPosition();
            helper.assertTrue(VrHelmetService.disconnect(player, VrHelmetService.Reason.DEBUG), "in Mitofus: it disconnects");
            helper.assertTrue(VrHelmetService.state(player).lastSave().equals(Optional.of(where)), "the spot is saved");
        });
        helper.succeed();
    }

    /** Own design: the Nether and the End are the real world too, but the helmet only goes in from the overworld. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHelmetOnlyGoesInFromTheOverworld(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "the test server has a Nether");
        ServerPlayer inNether = TestSupport.fakePlayerIn(nether);
        outsideMitofus(helper, () -> {
            helper.assertTrue(VrHelmetService.use(inNether, false) == VrHelmetService.Result.NOT_OVERWORLD, "in the Nether the helmet does nothing");
            ServerLevel end = server.getLevel(Level.END);
            if (end != null) {
                helper.assertTrue(VrHelmetService.use(TestSupport.fakePlayerIn(end), false) == VrHelmetService.Result.NOT_OVERWORLD, "nor in the End");
            }
            ServerPlayer inOverworld = TestSupport.fakePlayer(helper);
            helper.assertTrue(VrHelmetService.use(inOverworld, false) != VrHelmetService.Result.NOT_OVERWORLD, "the overworld is still allowed");
        });
        helper.succeed();
    }

    /** Mitofus-docs#331: the attuned helmet also goes in from the Nether and the End. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theAttunedHelmetGoesInFromAnyDimension(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "the test server has a Nether");
        helper.assertTrue(ModItems.ATTUNED_HELMET.get().attuned() && !ModItems.HELMET.get().attuned(), "only the attuned helmet is attuned");
        outsideMitofus(helper, () -> {
            // Past the dimension check, the test world has no Mitofus dimension: that is the next answer.
            helper.assertTrue(VrHelmetService.use(TestSupport.fakePlayerIn(nether), true) == VrHelmetService.Result.NO_MITOFUS,
                    "in the Nether the attuned helmet tries to connect");
            ServerLevel end = server.getLevel(Level.END);
            if (end != null) {
                helper.assertTrue(VrHelmetService.use(TestSupport.fakePlayerIn(end), true) == VrHelmetService.Result.NO_MITOFUS,
                        "and in the End");
            }
        });
        helper.succeed();
    }

    /** The Ender Lens and an ender pearl make the attuned helm from a diamond helmet, or from the old Crossing Helm. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theEnderLensMakesTheHelmOnTheSmithingTable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (ItemStack base : List.of(new ItemStack(Items.DIAMOND_HELMET), new ItemStack(ModItems.HELMET.get()))) {
            SmithingRecipeInput input = new SmithingRecipeInput(new ItemStack(ModItems.ENDER_LENS.get()), base, new ItemStack(Items.ENDER_PEARL));
            ItemStack result = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level)
                    .map(holder -> holder.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(result.is(ModItems.ATTUNED_HELMET.get()), "from " + base + ": the attuned helmet, got " + result);
        }
        helper.assertTrue(level.getRecipeManager().byKey(Mitofus.id("helmet")).isEmpty(), "the basic helmet has no recipe");
        helper.succeed();
    }

    /** What the smithing table copies from the diamond helmet does not stay on the helm, except a name given to it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theCraftedHelmKeepsOnlyTheName(GameTestHelper helper) {
        ItemStack helm = new ItemStack(ModItems.ATTUNED_HELMET.get());
        helm.set(DataComponents.DAMAGE, 12);
        helm.set(DataComponents.RARITY, Rarity.EPIC);
        helm.set(DataComponents.CUSTOM_NAME, Component.literal("Old friend"));
        ItemStack clean = new ItemStack(ModItems.ATTUNED_HELMET.get());
        clean.set(DataComponents.CUSTOM_NAME, Component.literal("Old friend"));
        helm.onCraftedBy(helper.getLevel(), TestSupport.fakePlayer(helper), 1);
        helper.assertTrue(ItemStack.isSameItemSameComponents(helm, clean), "a clean, named helm: " + helm.getComponentsPatch());
        helper.succeed();
    }

    /** Holding it is what crosses; where it cannot, it does not even start. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHelmetIsHeldToCross(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ItemStack helmet = new ItemStack(ModItems.HELMET.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, helmet);
        inMitofus(helper, helper.absolutePos(new BlockPos(1, 1, 1)), () -> {
            helmet.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.isUsingItem(), "it starts to charge");
            helper.assertTrue(VrHelmetService.state(player).lastSave().isEmpty(), "nothing has happened yet");
            helmet.finishUsingItem(helper.getLevel(), player);
            helper.assertTrue(VrHelmetService.state(player).lastSave().isPresent(), "held to the end: out of Mitofus");
        });
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ServerPlayer inNether = TestSupport.fakePlayerIn(nether);
        inNether.setItemInHand(InteractionHand.MAIN_HAND, helmet);
        outsideMitofus(helper, () -> {
            helmet.use(nether, inNether, InteractionHand.MAIN_HAND);
            helper.assertFalse(inNether.isUsingItem(), "the basic one does not charge in the Nether");
        });
        helper.succeed();
    }

    /** The table added to End City treasure chests gives the Ender Lens and nothing else. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theEndCityTableHoldsTheEnderLens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Mitofus.id("chests/end_city_ender_lens")));
        helper.assertTrue(table != LootTable.EMPTY, "the table exists");
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO))
                .create(LootContextParamSets.CHEST);
        int lenses = 0;
        for (int i = 0; i < 200; i++) {
            for (ItemStack stack : table.getRandomItems(params)) {
                helper.assertTrue(stack.is(ModItems.ENDER_LENS.get()), "only the lens, got " + stack);
                lenses += stack.getCount();
            }
        }
        helper.assertTrue(lenses > 20 && lenses < 140, "about 35 % of 200 rolls, got " + lenses);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void withoutMitofusOrLandingThereIsNowhereToConnect(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        outsideMitofus(helper, () -> {
            helper.assertTrue(MitofusWorld.of(helper.getLevel().getServer()).isEmpty(), "an old world has no Mitofus dimension");
            helper.assertTrue(VrHelmetService.use(player, false) == VrHelmetService.Result.NO_MITOFUS,
                    "so the helmet has nowhere to go");
        });

        ServerLevel level = helper.getLevel();
        long seed = level.getSeed();
        Optional<BlockPos> landingBefore = WorldSites.landingFor(seed);
        try {
            MitofusWorld.standIn(level);
            WorldSites.forgetLanding(seed);
            helper.assertTrue(VrHelmetService.spawnFor(player, level).isEmpty(), "no saved spot and no Covadonga: nowhere to appear");
            helper.assertFalse(VrHelmetService.connect(player), "so it does not connect");
            helper.assertTrue(VrHelmetService.state(player).exit().isEmpty(), "and no exit is left behind");
        } finally {
            MitofusWorld.restoreStandIn();
            landingBefore.ifPresent(pos -> WorldSites.rememberLanding(seed, pos));
        }
        helper.succeed();
    }

    // ---- Separate worlds: the real world and Mitofus ----

    private static boolean travelCancelled(Entity entity, ResourceKey<Level> to) {
        return NeoForge.EVENT_BUS.post(new EntityTravelToDimensionEvent(entity, to)).isCanceled();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPlayerCannotCrossBetweenTheRealWorldAndMitofusOnItsOwn(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        outsideMitofus(helper, () -> {
            helper.assertTrue(travelCancelled(player, MitofusWorld.LEVEL), "real world to Mitofus: cancelled");
            helper.assertFalse(travelCancelled(player, Level.NETHER), "real world to the Nether: not touched");
        });
        try {
            MitofusWorld.standIn(helper.getLevel());
            helper.assertTrue(travelCancelled(player, Level.NETHER), "Mitofus to the real world: cancelled");
            helper.assertFalse(travelCancelled(player, MitofusWorld.LEVEL), "Mitofus to Mitofus: not touched");
        } finally {
            MitofusWorld.restoreStandIn();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void otherEntitiesCannotCrossEitherAndTheCrossingFlagLetsThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Entity zombie = EntityType.ZOMBIE.create(level);
        Entity item = new ItemEntity(level, 0, 0, 0, new ItemStack(Items.STICK));
        try {
            MitofusWorld.standIn(level);
            helper.assertTrue(travelCancelled(zombie, Level.NETHER), "a zombie from Mitofus to the Nether: cancelled");
            helper.assertTrue(travelCancelled(item, Level.NETHER), "an item too");
            WorldSeparation.crossing(() -> {
                helper.assertFalse(travelCancelled(zombie, Level.NETHER), "inside crossing(...): allowed");
                helper.assertFalse(travelCancelled(item, Level.NETHER), "also for an item");
            });
            helper.assertTrue(travelCancelled(zombie, Level.NETHER), "and cancelled again afterwards");
        } finally {
            MitofusWorld.restoreStandIn();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theCrossingFlagIsOnlyOnInsideAndAlwaysCleared(GameTestHelper helper) {
        helper.assertFalse(WorldSeparation.crossingAllowed(), "off by default");
        WorldSeparation.crossing(() -> helper.assertTrue(WorldSeparation.crossingAllowed(), "on inside"));
        helper.assertFalse(WorldSeparation.crossingAllowed(), "off after");
        boolean thrown = false;
        try {
            WorldSeparation.crossing(() -> {
                throw new IllegalStateException("boom");
            });
        } catch (IllegalStateException expected) {
            thrown = true;
        }
        helper.assertTrue(thrown, "the exception comes out");
        helper.assertFalse(WorldSeparation.crossingAllowed(), "off even if the body throws");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void mitofusIsAgreesForLevelsAndKeys(GameTestHelper helper) {
        try {
            for (ServerLevel candidate : helper.getLevel().getServer().getAllLevels()) {
                MitofusWorld.standIn(null);
                helper.assertTrue(MitofusWorld.is(candidate) == MitofusWorld.is(candidate.dimension()), "without a stand-in: " + candidate.dimension().location());
                MitofusWorld.standIn(helper.getLevel());
                helper.assertTrue(MitofusWorld.is(candidate) == MitofusWorld.is(candidate.dimension()), "with a stand-in: " + candidate.dimension().location());
            }
            helper.assertTrue(MitofusWorld.is(MitofusWorld.LEVEL), "the real key is Mitofus");
            helper.assertTrue(MitofusWorld.is(helper.getLevel().dimension()), "and so is the stand-in's key");
            MitofusWorld.standIn(null);
            helper.assertFalse(MitofusWorld.is(helper.getLevel().dimension()), "not without the stand-in");
        } finally {
            MitofusWorld.restoreStandIn();
        }
        helper.succeed();
    }

    // ---- Dying costs no class XP ----

    @GameTest(template = TestSupport.EMPTY)
    public static void dyingCostsNoXpAnywhere(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        outsideMitofus(helper, () -> {
            ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(12, 50, 0));
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
            helper.assertTrue(ProgressionService.get(player).xp() == 50, "the real world: XP untouched");
        });
        inMitofus(helper, helper.absolutePos(new BlockPos(1, 1, 1)), () -> {
            ProgressionService.set(player, PlayerStats.DEFAULT.withProgress(12, 50, 0));
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
            helper.assertTrue(ProgressionService.get(player).xp() == 50, "Mitofus: vanilla death, XP untouched too");
        });
        helper.succeed();
    }

    // ---- Free spot (LevelProbe) ----

    /**
     * Lava and fire have no collision, so they are never a floor for that reason alone (there is no separate branch for
     * them in {@link LevelProbe#isSafeFloor}); magma has collision, so it is the one block its own check rejects.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theLevelProbeTellsAirStoneAndFluidsApart(GameTestHelper helper) {
        LevelProbe probe = new LevelProbe(helper.getLevel());
        BlockPos at = new BlockPos(1, 1, 1);
        BlockPos pos = helper.absolutePos(at);
        try {
            helper.setBlock(at, Blocks.AIR);
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.AIR);
            helper.assertTrue(probe.isOpen(pos) && !probe.isSafeFloor(pos), "air: open, not a floor");
            helper.setBlock(at, Blocks.STONE);
            helper.assertTrue(!probe.isOpen(pos) && probe.isSafeFloor(pos), "stone: not open, a floor");
            helper.setBlock(at, Blocks.WATER);
            helper.assertTrue(!probe.isOpen(pos) && !probe.isSafeFloor(pos), "water: neither");
            helper.setBlock(at, Blocks.LAVA);
            helper.assertTrue(!probe.isOpen(pos) && !probe.isSafeFloor(pos), "lava: neither (no collision, and a fluid)");
            helper.setBlock(at, Blocks.MAGMA_BLOCK);
            helper.assertTrue(!probe.isOpen(pos) && !probe.isSafeFloor(pos), "magma has collision but is not a safe floor (its own check)");
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.NETHERRACK); // fire needs something to burn on (the box floor is air)
            helper.setBlock(at, Blocks.FIRE);
            helper.assertTrue(!probe.isOpen(pos) && !probe.isSafeFloor(pos), "fire: neither");
        } finally {
            helper.setBlock(at, Blocks.AIR);
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.AIR);
        }
        helper.succeed();
    }

    /** Blocks with no collision that hurt, trap or move you are not free to stand in. */
    @GameTest(template = TestSupport.EMPTY)
    public static void harmfulBlocksWithoutCollisionAreNotOpen(GameTestHelper helper) {
        LevelProbe probe = new LevelProbe(helper.getLevel());
        BlockPos at = new BlockPos(1, 1, 1);
        BlockPos pos = helper.absolutePos(at);
        try {
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.NETHERRACK);
            helper.setBlock(at, Blocks.TORCH);
            helper.assertTrue(probe.isOpen(pos), "control: a torch has no collision and is harmless: open");
            for (net.minecraft.world.level.block.Block block : new net.minecraft.world.level.block.Block[]{
                    Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.COBWEB, Blocks.SWEET_BERRY_BUSH, Blocks.POWDER_SNOW,
                    Blocks.NETHER_PORTAL, Blocks.END_PORTAL, ModBlocks.PORTAL.get()}) {
                helper.setBlock(new BlockPos(1, 0, 1), block == Blocks.SOUL_FIRE ? Blocks.SOUL_SOIL : Blocks.NETHERRACK);
                helper.setBlock(at, block);
                helper.assertFalse(probe.isOpen(pos), block + " is not open");
                helper.assertFalse(probe.isSafeFloor(pos), block + " is not a floor either");
            }
        } finally {
            helper.setBlock(at, Blocks.AIR);
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.AIR);
        }
        helper.succeed();
    }

    /** A saved spot whose feet are inside stone resolves to a free spot nearby, valid for the probe. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aLastSaveInsideStoneResolvesToAFreeSpot(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        LevelProbe probe = new LevelProbe(helper.getLevel());
        BlockPos[] stone = {new BlockPos(1, 0, 1), new BlockPos(1, 1, 1), new BlockPos(1, 2, 1)};
        BlockPos wanted = helper.absolutePos(new BlockPos(1, 1, 1));
        inMitofus(helper, helper.absolutePos(new BlockPos(2, 1, 2)), () -> {
            try {
                for (BlockPos block : stone) {
                    helper.setBlock(block, Blocks.STONE);
                }
                player.setData(ModAttachments.VR_HELMET.get(), VrHelmetState.EMPTY.left(wanted));
                VrHelmetRules.Spawn spawn = VrHelmetService.spawnFor(player, helper.getLevel()).orElseThrow();
                helper.assertTrue(spawn.source() == VrHelmetRules.Source.LAST_SAVE && spawn.pos().equals(wanted), "the last save is the wanted spot");
                helper.assertFalse(probe.isOpen(wanted), "whose feet are inside stone");
                BlockPos free = VrHelmetService.freeSpot(helper.getLevel(), spawn.pos(), "test", player);
                helper.assertFalse(free.equals(wanted), "so it is not used as it is: " + free);
                helper.assertTrue(probe.isOpen(free) && probe.isOpen(free.above()) && probe.isSafeFloor(free.below()),
                        "the spot found fits a player: " + free);
            } finally {
                for (BlockPos block : stone) {
                    helper.setBlock(block, Blocks.AIR);
                }
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aValidOriginIsKeptByTheSearch(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 0, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertTrue(SafeSpot.find(new LevelProbe(helper.getLevel()), origin).equals(Optional.of(origin)),
                "feet and head free over stone: the origin itself");
        helper.setBlock(new BlockPos(1, 0, 1), Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHelmetStateIsSavedWithThePlayer(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VrHelmetState state = VrHelmetState.EMPTY.left(helper.absolutePos(new BlockPos(2, 1, 2))).entered(at(helper, new BlockPos(1, 1, 0)));
        player.setData(ModAttachments.VR_HELMET.get(), state);
        CompoundTag tag = player.saveWithoutId(new CompoundTag());
        ServerPlayer other = TestSupport.fakePlayer(helper);
        other.load(tag);
        helper.assertTrue(VrHelmetService.state(other).equals(state), "the state is read back from the saved player");
        helper.succeed();
    }

    // ---- Where a disconnection leads ----

    private static ServerLevel levelOtherThanTheOverworld(GameTestHelper helper) {
        for (ServerLevel candidate : helper.getLevel().getServer().getAllLevels()) {
            if (candidate != helper.getLevel().getServer().overworld()) {
                return candidate;
            }
        }
        return null;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDisconnectionWithoutAnExitGoesToTheRespawnOrTheSpawn(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        BlockPos respawn = helper.absolutePos(new BlockPos(2, 1, 2));
        ResourceKey<Level> nowhere = ResourceKey.create(Registries.DIMENSION, Mitofus.id("nowhere"));
        outsideMitofus(helper, () -> {
            VrHelmetService.Destination bed = VrHelmetService.destination(server, Optional.empty(), Level.OVERWORLD, respawn);
            helper.assertTrue(bed.level() == overworld && bed.pos().equals(respawn), "a bed in the overworld: there");
            VrHelmetService.Destination noBed = VrHelmetService.destination(server, Optional.empty(), Level.OVERWORLD, null);
            helper.assertTrue(noBed.level() == overworld && noBed.pos().equals(overworld.getSharedSpawnPos()), "no bed: the world's spawn");
            VrHelmetService.Destination gone = VrHelmetService.destination(server, Optional.empty(), nowhere, respawn);
            helper.assertTrue(gone.level() == overworld && gone.pos().equals(overworld.getSharedSpawnPos()),
                    "a respawn dimension that does not exist: the overworld's spawn, not the bed position");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDisconnectionWithAnExitGoesBackWhereTheyCameIn(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        BlockPos exitPos = helper.absolutePos(new BlockPos(1, 1, 0));
        BlockPos respawn = helper.absolutePos(new BlockPos(2, 1, 2));
        ResourceKey<Level> nowhere = ResourceKey.create(Registries.DIMENSION, Mitofus.id("nowhere"));
        outsideMitofus(helper, () -> {
            VrHelmetService.Destination there = VrHelmetService.destination(server,
                    Optional.of(GlobalPos.of(Level.OVERWORLD, exitPos)), Level.OVERWORLD, respawn);
            helper.assertTrue(there.level() == overworld && there.pos().equals(exitPos), "the exit point, not the respawn");
            VrHelmetService.Destination missing = VrHelmetService.destination(server,
                    Optional.of(GlobalPos.of(nowhere, exitPos)), Level.OVERWORLD, respawn);
            helper.assertTrue(missing.level() == overworld && missing.pos().equals(respawn),
                    "an exit in a dimension that no longer exists: falls back to the respawn");
        });
        helper.succeed();
    }

    /** A bed slept in Mitofus must not send a disconnection from Mitofus to Mitofus. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRespawnInMitofusLeadsToTheRealWorld(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        ServerLevel notOverworld = levelOtherThanTheOverworld(helper);
        if (notOverworld == null) {
            helper.fail("BLOCKED: no level besides the overworld to play Mitofus");
            return;
        }
        BlockPos bed = helper.absolutePos(new BlockPos(2, 1, 2));
        try {
            MitofusWorld.standIn(notOverworld);
            VrHelmetService.Destination destination = VrHelmetService.destination(server, Optional.empty(), notOverworld.dimension(), bed);
            helper.assertFalse(MitofusWorld.is(destination.level()), "never Mitofus");
            helper.assertTrue(destination.level() == overworld, "the overworld");
            helper.assertTrue(destination.pos().equals(overworld.getSharedSpawnPos()), "at its spawn, not at the bed of Mitofus");
        } finally {
            MitofusWorld.restoreStandIn();
        }
        helper.succeed();
    }

    // ---- Beds in Mitofus and trips that do not happen ----

    private static boolean spawnSetCancelled(GameTestHelper helper, ServerPlayer player, ResourceKey<Level> dimension) {
        return NeoForge.EVENT_BUS.post(new PlayerSetSpawnEvent(player, dimension, helper.absolutePos(new BlockPos(1, 1, 1)), false)).isCanceled();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBedInMitofusDoesNotSetTheRespawn(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ResourceKey<Level> real = helper.getLevel().dimension() == Level.OVERWORLD ? Level.NETHER : Level.OVERWORLD;
        try {
            MitofusWorld.standIn(null);
            helper.assertTrue(spawnSetCancelled(helper, player, MitofusWorld.LEVEL), "the real Mitofus key: cancelled");
            helper.assertFalse(spawnSetCancelled(helper, player, Level.OVERWORLD), "the overworld: not touched");
            MitofusWorld.standIn(helper.getLevel());
            helper.assertTrue(spawnSetCancelled(helper, player, helper.getLevel().dimension()), "the stand-in's key: cancelled");
            helper.assertFalse(spawnSetCancelled(helper, player, real), "another real dimension: not touched");
        } finally {
            MitofusWorld.restoreStandIn();
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHelmetSoundsOncePerRealCrossing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        outsideMitofus(helper, () -> {
            assertCues(helper, player, "there is no Mitofus", () -> VrHelmetService.use(player, false));
            assertCues(helper, player, "not in Mitofus", () -> VrHelmetService.disconnect(player, VrHelmetService.Reason.MANUAL));
        });
        inMitofus(helper, helper.absolutePos(new BlockPos(1, 1, 1)), () -> {
            assertCues(helper, player, "the first way in", () -> VrHelmetService.connect(player), VrHelmetService.ENTERED_CUE);
            assertCues(helper, player, "the way out", () -> VrHelmetService.use(player, false), VrHelmetService.LEFT_CUE);
            assertCues(helper, player, "the way back in", () -> VrHelmetService.connect(player), VrHelmetService.ENTERED_CUE);
        });
        helper.succeed();
    }

    /** Another mod cancels the trip (simulated): the player stays in the real world and so must the saved state. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aTripAnotherModCancelsIsUndone(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerLevel other = otherLevel(helper);
        if (other == null) {
            helper.fail("BLOCKED: no second level to play Mitofus");
            return;
        }
        Consumer<EntityTravelToDimensionEvent> canceller = event -> event.setCanceled(true);
        inMitofus(helper, helper.absolutePos(new BlockPos(1, 1, 1)), () -> {
            try {
                MitofusWorld.standIn(other);
                NeoForge.EVENT_BUS.addListener(canceller);
                VrHelmetState before = VrHelmetService.state(player);
                assertCues(helper, player, "a cancelled trip is silent",
                        () -> helper.assertFalse(VrHelmetService.connect(player), "the trip did not happen: not connected"));
                helper.assertTrue(VrHelmetService.state(player).equals(before), "and the saved state is back as it was");
            } finally {
                NeoForge.EVENT_BUS.unregister(canceller);
                MitofusWorld.standIn(helper.getLevel());
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void nestedCrossingsKeepTheOuterFlagOn(GameTestHelper helper) {
        WorldSeparation.crossing(() -> {
            WorldSeparation.crossing(() -> helper.assertTrue(WorldSeparation.crossingAllowed(), "on in the inner one"));
            helper.assertTrue(WorldSeparation.crossingAllowed(), "the inner one does not turn the outer flag off");
        });
        helper.assertFalse(WorldSeparation.crossingAllowed(), "off after the outer one");
        helper.succeed();
    }
}
