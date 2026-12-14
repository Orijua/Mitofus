package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.mob.CampMobs;
import com.orijua.mitofus.feature.mob.CovadongaBandit;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.world.CovadongaCamp;
import com.orijua.mitofus.feature.world.CovadongaCampSite;
import com.orijua.mitofus.feature.world.MitofusSites;
import com.orijua.mitofus.feature.world.StartingVillage;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Covadonga's smoke camp (#437): where it may stand, that it never replaces a block or stands half built, and its bandit's
 * readable strike, reward and respawn. Each test lays its own floor around the 3x3 test area, so each runs in its own batch.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CovadongaCampTests {
    /** The fire's place in a test: in the middle of a floor 13 blocks wide. */
    private static final BlockPos FIRE = new BlockPos(6, 0, 6);
    private static final int AREA = 12;

    private CovadongaCampTests() {
    }

    /** A stone floor at y 0 with air above it, the chunks kept loaded, and no camp recorded in the world. */
    private static void floor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= AREA; x++) {
            for (int z = 0; z <= AREA; z++) {
                level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState());
                for (int y = 1; y <= 8; y++) {
                    level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }
        forceChunks(helper, true);
        CovadongaCamp.forget(level.getServer());
    }

    private static void leave(GameTestHelper helper) {
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(AREA * 2);
        helper.getLevel().getEntitiesOfClass(Mob.class, area).forEach(Mob::discard);
        CovadongaCamp.forget(helper.getLevel().getServer());
        CovadongaCamp.testPlayers(null);
        forceChunks(helper, false);
    }

    private static void forceChunks(GameTestHelper helper, boolean force) {
        BlockPos from = helper.absolutePos(BlockPos.ZERO);
        BlockPos to = helper.absolutePos(new BlockPos(AREA, 0, AREA));
        for (int x = Math.min(from.getX(), to.getX()) >> 4; x <= Math.max(from.getX(), to.getX()) >> 4; x++) {
            for (int z = Math.min(from.getZ(), to.getZ()) >> 4; z <= Math.max(from.getZ(), to.getZ()) >> 4; z++) {
                helper.getLevel().setChunkForced(x, z, force);
            }
        }
    }

    /** A test site (x and z matter) at {@code local} in the test area. */
    private static BlockPos site(GameTestHelper helper, BlockPos local) {
        return helper.absolutePos(local);
    }

    private static BlockPos fireAbove(GameTestHelper helper) {
        return helper.absolutePos(FIRE.above());
    }

    private static void assertNoCampAt(GameTestHelper helper, BlockPos fire) {
        for (CovadongaCampSite.Part part : CovadongaCampSite.PARTS) {
            BlockPos pos = fire.offset(part.local());
            helper.assertFalse(helper.getLevel().getBlockState(pos).is(Blocks.HAY_BLOCK) || helper.getLevel().getBlockState(pos).is(Blocks.CAMPFIRE),
                    "no block of the camp at " + pos);
        }
    }

    /** Every new Covadonga has at least one camp site clear of the village, a short detour from the street's far end. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 2400, batch = "covadonga_camp_layout")
    public static void everyCovadongaHasACampSiteClearOfTheVillageNearTheStreetsEnd(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var generator = MitofusDimensionTests.generator(helper);
        var templates = helper.getLevel().getStructureManager();
        ChunkPos chunk = MitofusSites.west().all().get(WorldSites.COVADONGA);
        List<String> failures = new ArrayList<>();
        for (long seed : MitofusFixedWorldTests.SEEDS) {
            RandomState random = MitofusDimensionTests.random(registries, seed);
            var start = StartingVillage.startAt(registries, generator, random, templates, seed, MitofusDimensionTests.HEIGHT, chunk);
            if (start.isEmpty()) {
                failures.add("no village, seed " + seed);
                continue;
            }
            List<BlockPos> sites = CovadongaCampSite.sites(start.get());
            if (sites.size() != CovadongaCampSite.SITES.size()) {
                failures.add("no main street, seed " + seed);
                continue;
            }
            var street = CovadongaCampSite.street(start.get()).orElseThrow();
            BlockPos end = com.orijua.mitofus.feature.world.CovadongaFixtures.world(new BlockPos(2, 0, 0), street.getPosition(), street.getRotation());
            long clear = sites.stream().filter(site -> CovadongaCampSite.clearOfVillage(start.get(), site)).count();
            if (clear == 0) {
                failures.add("every camp site overlaps the village, seed " + seed);
            }
            for (BlockPos site : sites) {
                double detour = Math.sqrt(Math.pow(site.getX() - end.getX(), 2) + Math.pow(site.getZ() - end.getZ(), 2));
                if (detour > 40.0) {
                    failures.add("a site is " + Math.round(detour) + " blocks from the street's end, seed " + seed);
                }
            }
        }
        helper.assertTrue(failures.isEmpty(), failures.size() + " camp layout checks failed: " + failures);
        helper.succeed();
    }

    /** On free, flat ground the camp goes up whole, with its signal fire and bandit, once: a second try changes nothing. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_1")
    public static void theCampGoesUpWholeOnceWithItsBandit(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(CovadongaCamp.putUp(level, List.of(site(helper, FIRE))), "the camp is decided");
        CovadongaCamp camp = CovadongaCamp.get(level.getServer());
        helper.assertTrue(camp.status() == CovadongaCamp.Status.PLACED, "the camp is up");
        BlockPos fire = fireAbove(helper);
        helper.assertTrue(camp.fire().orElseThrow().equals(fire), "the fire stands on the floor: " + camp.fire());
        helper.assertTrue(level.getBlockState(fire.above()).is(Blocks.CAMPFIRE), "a campfire over the hay");
        helper.assertTrue(level.getBlockState(fire).is(Blocks.HAY_BLOCK), "the hay bale makes the smoke tall");
        CovadongaBandit bandit = CovadongaCamp.liveBandit(level).orElseThrow();
        helper.assertTrue(bandit.home() != null && bandit.home().equals(fire), "the bandit belongs to the fire");
        helper.assertTrue(bandit.getMainHandItem().is(Items.IRON_AXE), "an iron axe");
        helper.assertFalse(MobLevelService.get(bandit).elite(), "never an elite");
        helper.assertTrue(MobLevelService.get(bandit).isLeveled(), "a level like any mob");
        helper.assertFalse(bandit.getTags().contains(CampMobs.CAMP), "outside the ordinary camps' rules");
        helper.assertFalse(bandit.canJoinRaid(), "never in a raid");
        helper.assertFalse(bandit.canDisableShield(), "his axe does not disable shields");
        // A second try, and a reload of the record, change nothing.
        helper.assertTrue(CovadongaCamp.putUp(level, List.of(site(helper, new BlockPos(6, 0, 3)))), "already decided");
        helper.assertTrue(CovadongaCamp.roundTrip(level.getServer()).fire().orElseThrow().equals(fire), "the record survives a restart");
        helper.assertTrue(level.getEntitiesOfClass(CovadongaBandit.class, bandit.getBoundingBox().inflate(16)).size() == 1, "one bandit");
        bandit.discard();
        leave(helper);
        helper.succeed();
    }

    /** A block in the way at the first site sends the camp to the next; the block stays. Loose grass counts as room. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_2")
    public static void anOccupiedSiteIsSkippedAndItsBlockKeptWhileGrassIsRoom(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos firstSite = new BlockPos(3, 0, 6);
        BlockPos sentinel = helper.absolutePos(firstSite.above().offset(2, 0, 0));
        level.setBlockAndUpdate(sentinel, Blocks.COBBLESTONE.defaultBlockState());
        BlockPos grass = helper.absolutePos(new BlockPos(9, 1, 6));
        level.setBlockAndUpdate(grass, Blocks.SHORT_GRASS.defaultBlockState());
        helper.assertTrue(CovadongaCamp.putUp(level, List.of(site(helper, firstSite), site(helper, new BlockPos(9, 0, 6)))), "decided");
        helper.assertTrue(level.getBlockState(sentinel).is(Blocks.COBBLESTONE), "the block in the way is kept");
        helper.assertTrue(CovadongaCamp.get(level.getServer()).fire().orElseThrow().equals(grass), "the camp is at the second site");
        helper.assertTrue(level.getBlockState(grass).is(Blocks.HAY_BLOCK), "the grass gave way to the hay");
        CovadongaCamp.liveBandit(level).ifPresent(LivingEntity::discard);
        leave(helper);
        helper.succeed();
    }

    /** With every site blocked (a flower, water, a wall), nothing is placed and the world is recorded as having no camp. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_3")
    public static void everySiteBlockedMeansNoCampAndNoBlockChanged(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos a = new BlockPos(3, 0, 3);
        BlockPos b = new BlockPos(9, 0, 9);
        BlockPos flower = helper.absolutePos(a.above());
        level.setBlockAndUpdate(flower, Blocks.POPPY.defaultBlockState());
        BlockPos water = helper.absolutePos(b.offset(-2, 0, 0));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        helper.assertTrue(CovadongaCamp.putUp(level, List.of(site(helper, a), site(helper, b))), "decided");
        helper.assertTrue(CovadongaCamp.get(level.getServer()).status() == CovadongaCamp.Status.SKIPPED, "no camp in this world");
        helper.assertTrue(level.getBlockState(flower).is(Blocks.POPPY), "the flower is kept");
        helper.assertTrue(level.getBlockState(water).is(Blocks.WATER), "the water is kept");
        assertNoCampAt(helper, helper.absolutePos(a.above()));
        assertNoCampAt(helper, helper.absolutePos(b.above()));
        helper.assertTrue(CovadongaCamp.liveBandit(level).isEmpty(), "no bandit");
        helper.assertTrue(CovadongaCamp.roundTrip(level.getServer()).status() == CovadongaCamp.Status.SKIPPED, "kept after a restart");
        level.setBlockAndUpdate(water, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(flower, Blocks.AIR.defaultBlockState());
        leave(helper);
        helper.succeed();
    }

    /** A step or a pit in the clearing is no place for the fight. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_4")
    public static void unevenGroundIsNoSite(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        for (int y = 1; y <= 2; y++) {
            level.setBlockAndUpdate(helper.absolutePos(new BlockPos(8, y, 6)), Blocks.STONE.defaultBlockState());
        }
        helper.assertTrue(CovadongaCampSite.fits(level, site(helper, FIRE)).isEmpty(), "a two-block step in the clearing");
        leave(helper);
        helper.succeed();
    }

    /** A bandit with his home where he stands, and a still zombie to strike at {@code distance} blocks in front of him. */
    private static CovadongaBandit bandit(GameTestHelper helper) {
        floor(helper);
        CovadongaBandit bandit = helper.spawn(ModEntities.COVADONGA_BANDIT.get(), new Vec3(6.5, 1, 6.5));
        bandit.prepare(helper.absolutePos(new BlockPos(6, 1, 6)));
        return bandit;
    }

    private static Zombie target(GameTestHelper helper, double z) {
        Zombie zombie = helper.spawn(EntityType.HUSK, new Vec3(6.5, 1, z)); // a husk does not burn in the sun
        zombie.setNoAi(true);
        return zombie;
    }

    /**
     * The strike: he stops and holds the axe up for the whole wind-up without dealing damage, then hits once; then he stands
     * for his recovery.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "covadonga_camp_5")
    public static void theWindupDealsNoDamageThenTheStrikeHitsOnce(GameTestHelper helper) {
        CovadongaBandit bandit = bandit(helper);
        Zombie zombie = target(helper, 8.5);
        bandit.setTarget(zombie);
        int windup = CovadongaBalance.current().camp().windupTicks();
        long[] started = {-1};
        helper.onEachTick(() -> {
            if (started[0] < 0 && bandit.isWindingUp()) {
                started[0] = helper.getTick();
            }
            if (started[0] >= 0 && helper.getTick() < started[0] + windup - 1) {
                helper.assertTrue(zombie.getHealth() == zombie.getMaxHealth(), "no damage during the wind-up");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] >= 0, "the wind-up started");
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the strike landed");
            helper.assertTrue(bandit.strikePhase() == CovadongaBandit.StrikeGoal.Phase.RECOVERY, "he stands after it");
            helper.assertFalse(bandit.isWindingUp(), "the axe is down");
            leave(helper);
        });
    }

    /** Out of reach when the axe comes down: no damage. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_6")
    public static void aStrikeOutOfReachDealsNoDamage(GameTestHelper helper) {
        CovadongaBandit bandit = bandit(helper);
        Zombie near = target(helper, 8.0);
        Zombie far = target(helper, 11.5);
        helper.assertFalse(bandit.strikeAt(far), "not blocked");
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "out of reach, unhurt");
        bandit.strikeAt(near);
        helper.assertTrue(near.getHealth() < near.getMaxHealth(), "in reach, hurt");
        leave(helper);
        helper.succeed();
    }

    /** A raised shield facing him takes the blow, keeps working and makes the blocker a participant. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_7")
    public static void aShieldBlocksTheStrikeAndCountsAsParticipation(GameTestHelper helper) {
        CovadongaBandit bandit = bandit(helper);
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(6.5, 1, 8.5)).x, helper.absoluteVec(new Vec3(6.5, 1, 8.5)).y,
                helper.absoluteVec(new Vec3(6.5, 1, 8.5)).z, 180.0f, 0.0f);
        player.setYHeadRot(180.0f);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        int raised = player.getUseItem().getUseDuration(player) - 10;
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, raised, "useItemRemaining");
        helper.assertTrue(player.isBlocking(), "the shield is raised");
        bandit.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
        helper.assertTrue(bandit.strikeAt(player), "the shield blocks the strike");
        helper.assertTrue(bandit.participants().contains(player.getUUID()), "the blocker took part");
        helper.assertFalse(player.getCooldowns().isOnCooldown(Items.SHIELD), "the shield still works");
        int recovery = CovadongaBalance.current().camp().recoveryTicks();
        helper.assertTrue(CovadongaBalance.current().camp().blockedRecoveryTicks() > recovery, "a block leaves a longer window to answer");
        leave(helper);
        helper.succeed();
    }

    /**
     * The defeat: each participant still in the clearing gets one Rare iron chestplate; a bystander gets nothing. A new
     * bandit comes only after the quiet time with nobody in the clearing; a rewarded player gets no second chestplate.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_8")
    public static void participantsAreRewardedOnceAndTheBanditReturnsAfterTheQuietTime(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        CovadongaCamp.putUp(level, List.of(site(helper, FIRE)));
        CovadongaBandit bandit = CovadongaCamp.liveBandit(level).orElseThrow();
        ServerPlayer fighter = TestSupport.fakePlayer(helper);
        ServerPlayer helperPlayer = TestSupport.fakePlayer(helper);
        ServerPlayer bystander = TestSupport.fakePlayer(helper);
        CovadongaCamp.testPlayers(Map.of(fighter.getUUID(), fighter, helperPlayer.getUUID(), helperPlayer, bystander.getUUID(), bystander));
        bandit.hurt(level.damageSources().playerAttack(helperPlayer), 1.0f);
        bandit.hurt(level.damageSources().playerAttack(fighter), 1000.0f);
        helper.assertFalse(bandit.isAlive(), "the bandit fell");
        helper.assertTrue(chestplates(fighter) == 1 && chestplates(helperPlayer) == 1, "each participant has their own chestplate");
        helper.assertTrue(chestplates(bystander) == 0, "a bystander gets none");
        ItemStack reward = firstChestplate(fighter);
        helper.assertTrue(reward.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE, "rated Rare");
        CovadongaCamp camp = CovadongaCamp.get(level.getServer());
        helper.assertTrue(camp.resting() && CovadongaCamp.roundTrip(level.getServer()).rewarded(fighter.getUUID()), "the payment is saved");
        // Fake players are not in the level's player list, so the clearing counts as empty here.
        long quiet = CovadongaBalance.current().camp().respawnQuietTicks();
        CovadongaCamp.agePast(level, quiet - 40);
        CovadongaCamp.tick(level);
        helper.assertTrue(CovadongaCamp.liveBandit(level).isEmpty(), "not before the quiet time");
        CovadongaCamp.agePast(level, quiet + 20);
        CovadongaCamp.tick(level);
        CovadongaBandit next = CovadongaCamp.liveBandit(level).orElseThrow();
        helper.assertTrue(next != bandit && !camp.resting(), "a new bandit after the quiet time");
        next.hurt(level.damageSources().playerAttack(fighter), 1000.0f);
        helper.assertTrue(chestplates(fighter) == 1, "no second chestplate for a rewarded player");
        leave(helper);
        helper.succeed();
    }

    /** The quiet time counts from the defeat and from the last visit, and an occupied clearing keeps the bandit away. */
    @GameTest(template = TestSupport.EMPTY, batch = "covadonga_camp_9")
    public static void theQuietTimeCountsFromTheLastVisitAndNeedsAnEmptyClearing(GameTestHelper helper) {
        long quiet = CovadongaBalance.current().camp().respawnQuietTicks();
        helper.assertTrue(quiet == 600 * 20L, "the shipped quiet time is ten minutes");
        helper.assertFalse(CovadongaCamp.returnsNow(CovadongaCamp.NONE, -1, 1_000_000, quiet, false), "never while a bandit stands");
        helper.assertFalse(CovadongaCamp.returnsNow(1000, 1000, 1000 + quiet - 1, quiet, false), "not a tick early");
        helper.assertTrue(CovadongaCamp.returnsNow(1000, 1000, 1000 + quiet, quiet, false), "on time");
        helper.assertFalse(CovadongaCamp.returnsNow(1000, 1000, 1000 + quiet, quiet, true), "not with someone in the clearing");
        helper.assertFalse(CovadongaCamp.returnsNow(1000, 5000, 1000 + quiet, quiet, false), "a later visit restarts the count");
        helper.assertTrue(CovadongaCamp.returnsNow(1000, 5000, 5000 + quiet, quiet, false), "counted from the last visit");
        helper.succeed();
    }

    private static int chestplates(ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.IRON_CHESTPLATE)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static ItemStack firstChestplate(ServerPlayer player) {
        return player.getInventory().items.stream().filter(stack -> stack.is(Items.IRON_CHESTPLATE)).findFirst().orElse(ItemStack.EMPTY);
    }
}
