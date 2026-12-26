package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.mob.CampMobs;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.npc.ExplorerNpc;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.world.CovadongaCampSite;
import com.orijua.mitofus.feature.world.ExplorerTrail;
import com.orijua.mitofus.feature.world.ExplorerTrailSite;
import com.orijua.mitofus.feature.world.MitofusSites;
import com.orijua.mitofus.feature.world.StartingVillage;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The wolf-pack trail beyond Covadonga's smoke camp (#563): where it may lie, that it never replaces a block or stands half
 * built, how the pack notices, calls and lets go, the clear and its co-op credit, the explorer's quest and the new pack after
 * the quiet time. Each test lays its own wide floor, so each runs in its own batch.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ExplorerTrailTests {
    /** The floor: x 0..30, z 0..44; the clearing's centre near the far end, the camp beyond the near end. */
    private static final int WIDTH = 30;
    private static final int LENGTH = 44;
    private static final BlockPos CENTRE = new BlockPos(15, 0, 30);
    private static final BlockPos CAMP = new BlockPos(15, 0, -6);

    private ExplorerTrailTests() {
    }

    /** A stone floor at y 0 with air above it, the chunks kept loaded, and no trail recorded in the world. */
    private static void floor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= WIDTH; x++) {
            for (int z = 0; z <= LENGTH; z++) {
                level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState());
                for (int y = 1; y <= 7; y++) {
                    level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }
        forceChunks(helper, true);
        ExplorerTrail.forget(level.getServer());
    }

    private static void leave(GameTestHelper helper) {
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(LENGTH * 2);
        helper.getLevel().getEntitiesOfClass(Mob.class, area).forEach(Mob::discard);
        ExplorerTrail.forget(helper.getLevel().getServer());
        ExplorerTrail.testPlayers(null);
        forceChunks(helper, false);
    }

    private static void forceChunks(GameTestHelper helper, boolean force) {
        BlockPos from = helper.absolutePos(new BlockPos(-16, 0, -16));
        BlockPos to = helper.absolutePos(new BlockPos(WIDTH + 16, 0, LENGTH + 16));
        for (int x = Math.min(from.getX(), to.getX()) >> 4; x <= Math.max(from.getX(), to.getX()) >> 4; x++) {
            for (int z = Math.min(from.getZ(), to.getZ()) >> 4; z <= Math.max(from.getZ(), to.getZ()) >> 4; z++) {
                helper.getLevel().setChunkForced(x, z, force);
            }
        }
    }

    /** How long to wait at most for the force-loaded chunks to tick their entities. */
    private static final int LOAD_TRIES = 100;

    /**
     * The floor laid, then, once its chunks tick their entities (so the trail's entities are visible and it ticks), the trail
     * put up and {@code body} run with it.
     */
    private static void withTrail(GameTestHelper helper, java.util.function.Consumer<ExplorerTrail> body) {
        floor(helper);
        whenLoaded(helper, () -> body.accept(placed(helper)), 0);
    }

    private static void whenLoaded(GameTestHelper helper, Runnable then, int tries) {
        if (ticking(helper) || tries >= LOAD_TRIES) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> whenLoaded(helper, then, tries + 1));
        }
    }

    private static boolean ticking(GameTestHelper helper) {
        for (int x = -16; x <= WIDTH + 16; x += 8) {
            for (int z = -16; z <= LENGTH + 16; z += 8) {
                if (!helper.getLevel().isPositionEntityTicking(helper.absolutePos(new BlockPos(x, 1, z)))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The trail put up on the (loaded) floor, its clearing's centre at {@link #CENTRE}. */
    private static ExplorerTrail placed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(ExplorerTrail.putUp(level, helper.absolutePos(CAMP), List.of(helper.absolutePos(CENTRE))), "decided");
        ExplorerTrail trail = ExplorerTrail.get(level.getServer());
        helper.assertTrue(trail.status() == ExplorerTrail.Status.PLACED, "the trail is up");
        return trail;
    }

    /** A fake player at local {@code x}, {@code z} on the floor, seen by the trail. */
    private static ServerPlayer player(GameTestHelper helper, List<ServerPlayer> seen, double x, double z) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        move(helper, player, x, z);
        seen.add(player);
        ExplorerTrail.testPlayers(List.copyOf(seen));
        return player;
    }

    private static void move(GameTestHelper helper, ServerPlayer player, double x, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, 1, z));
        player.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
    }

    private static long hunting(List<Wolf> pack, ServerPlayer player) {
        return pack.stream().filter(wolf -> wolf.getTarget() == player).count();
    }

    /** Every new Covadonga has a trail spot clear of the village for each camp site, 40 to 80 blocks beyond it, on its side. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 2400, batch = "explorer_trail_layout")
    public static void everyCovadongaHasTrailSpotsBeyondTheCampClearOfTheVillage(GameTestHelper helper) {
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
            BlockPos village = start.get().getBoundingBox().getCenter();
            for (BlockPos camp : CovadongaCampSite.sites(start.get())) {
                List<BlockPos> spots = ExplorerTrailSite.spots(village, camp);
                if (spots.stream().noneMatch(spot -> ExplorerTrailSite.clearOfVillage(start.get(), spot))) {
                    failures.add("every trail spot overlaps the village, seed " + seed + ", camp " + camp);
                }
                double outX = camp.getX() - village.getX();
                double outZ = camp.getZ() - village.getZ();
                for (BlockPos spot : spots) {
                    double dx = spot.getX() - camp.getX();
                    double dz = spot.getZ() - camp.getZ();
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (distance < 40.0 || distance > 80.0) {
                        failures.add("a spot is " + Math.round(distance) + " blocks from the camp, seed " + seed);
                    }
                    if (dx * outX + dz * outZ <= 0) {
                        failures.add("a spot is back toward the village, seed " + seed);
                    }
                }
            }
        }
        helper.assertTrue(failures.isEmpty(), failures.size() + " trail layout checks failed: " + failures);
        helper.succeed();
    }

    /**
     * On free, flat ground the trail goes up whole, once: the ledge out of a wolf's jump with the explorer on it, cairns with a
     * cloth strip toward the camp, and four levelled den wolves on their spots that hunt nobody on their own.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 300, batch = "explorer_trail_1")
    public static void theTrailGoesUpWholeOnceWithTheExplorerOnTheLedgeAndThePack(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            BlockPos centre = trail.centre().orElseThrow();
            helper.assertTrue(centre.equals(helper.absolutePos(CENTRE.above())), "the centre is on the floor: " + centre);
            BlockPos ledgeTop = trail.world(ExplorerTrailSite.EXPLORER_LEDGE);
            helper.assertTrue(ledgeTop.getY() == centre.getY() + ExplorerTrailSite.LEDGE_TOP, "the ledge is three blocks up");
            helper.assertFalse(level.getBlockState(ledgeTop.below()).isAir(), "the explorer stands on rock");
            helper.assertTrue(level.getBlockState(ledgeTop).isAir() && level.getBlockState(ledgeTop.above()).isAir(), "with room to stand");
            helper.assertTrue(ledgeTop.getZ() > centre.getZ(), "the ledge is on the far side from the camp");
            ExplorerNpc explorer = trail.liveExplorer(level).orElseThrow();
            helper.assertTrue(explorer.blockPosition().equals(ledgeTop), "the explorer is on the ledge: " + explorer.blockPosition());
            int banners = 0;
            BlockPos from = helper.absolutePos(new BlockPos(0, 1, 0));
            BlockPos to = helper.absolutePos(new BlockPos(WIDTH, 3, CENTRE.getZ()));
            for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
                if (level.getBlockState(pos).is(Blocks.LIGHT_GRAY_WALL_BANNER)) {
                    banners++;
                    helper.assertTrue(level.getBlockState(pos.relative(level.getBlockState(pos).getValue(
                            net.minecraft.world.level.block.WallBannerBlock.FACING).getOpposite())).is(Blocks.MOSSY_COBBLESTONE), "on a cairn");
                }
            }
            helper.assertTrue(banners >= 2 && banners <= 3, "two or three cairns lead from the camp: " + banners);
            List<Wolf> pack = trail.livePack(level);
            helper.assertTrue(pack.size() == 4, "four wolves: " + pack.size());
            for (Wolf wolf : pack) {
                helper.assertTrue(wolf.getTags().contains(CampMobs.TRAIL_WOLF) && wolf.getTags().contains(CampMobs.CAMP), "a trail den wolf");
                helper.assertTrue(MobLevelService.get(wolf).isLeveled(), "levelled like the camps' creatures");
                helper.assertFalse(MobLevelService.get(wolf).elite(), "never an elite");
                helper.assertTrue(wolf.getTarget() == null, "no prey yet");
            }
            // A second try, and a reload of the record, change nothing.
            helper.assertTrue(ExplorerTrail.putUp(level, helper.absolutePos(CAMP), List.of(helper.absolutePos(new BlockPos(15, 0, 20)))), "already decided");
            helper.assertTrue(ExplorerTrail.roundTrip(level.getServer()).centre().orElseThrow().equals(centre), "the record survives a restart");
            helper.assertTrue(trail.livePack(level).size() == 4, "still one pack");
            leave(helper);
            helper.succeed();
        });
    }

    /** The camps' creatures roll for elite; a trail wolf never becomes one, however many are levelled. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aTrailWolfIsLevelledButNeverAnElite(GameTestHelper helper) {
        for (int i = 0; i < 500; i++) {
            Wolf wolf = EntityType.WOLF.create(helper.getLevel());
            wolf.setPos(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
            wolf.addTag(CampMobs.CAMP);
            wolf.addTag(CampMobs.TRAIL_WOLF);
            CampMobs.prepare(wolf);
            helper.assertTrue(MobLevelService.get(wolf).isLeveled(), "levelled");
            helper.assertFalse(MobLevelService.get(wolf).elite(), "never an elite, wolf " + i);
        }
        helper.succeed();
    }

    /** A block in the way of the ledge sends the trail to the next spot and is kept; with every spot blocked there is no trail. */
    @GameTest(template = TestSupport.EMPTY, batch = "explorer_trail_2")
    public static void aBlockedSpotIsSkippedAndKeptAndNoSpotMeansNoTrail(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos first = new BlockPos(15, 0, 30);
        BlockPos second = new BlockPos(15, 0, 26);
        BlockPos sentinel = helper.absolutePos(first.offset(0, 2, 8)); // in the ledge's middle column, two up
        level.setBlockAndUpdate(sentinel, Blocks.OAK_PLANKS.defaultBlockState());
        helper.assertTrue(ExplorerTrail.putUp(level, helper.absolutePos(CAMP), List.of(helper.absolutePos(first), helper.absolutePos(second))), "decided");
        helper.assertTrue(level.getBlockState(sentinel).is(Blocks.OAK_PLANKS), "the block in the way is kept");
        helper.assertTrue(ExplorerTrail.get(level.getServer()).centre().orElseThrow().equals(helper.absolutePos(second.above())), "the next spot");
        leave(helper);
        floor(helper);
        BlockPos water = helper.absolutePos(new BlockPos(13, 0, 30));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        helper.assertTrue(ExplorerTrail.putUp(level, helper.absolutePos(CAMP), List.of(helper.absolutePos(first))), "decided");
        ExplorerTrail trail = ExplorerTrail.get(level.getServer());
        helper.assertTrue(trail.status() == ExplorerTrail.Status.SKIPPED, "no trail in this world");
        helper.assertTrue(level.getBlockState(water).is(Blocks.WATER), "the water is kept");
        helper.assertTrue(level.getBlockState(helper.absolutePos(first.offset(0, 1, 8))).isAir(), "no ledge");
        helper.assertTrue(trail.livePack(level).isEmpty() && trail.liveExplorer(level).isEmpty(), "no pack, no explorer");
        helper.assertTrue(ExplorerTrail.roundTrip(level.getServer()).status() == ExplorerTrail.Status.SKIPPED, "kept after a restart");
        level.setBlockAndUpdate(water, Blocks.STONE.defaultBlockState());
        leave(helper);
        helper.succeed();
    }

    /**
     * Positioning: a player who comes near one wolf from the edge brings only the wolves within its call radius; one who walks
     * into the middle brings all four; prey that runs beyond the leash is let go and the wolves head back.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 300, batch = "explorer_trail_3")
    public static void theEdgePullsAPairTheMiddleBringsAllAndLostWolvesReturn(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            List<ServerPlayer> seen = new ArrayList<>();
            trail.livePack(level).forEach(wolf -> wolf.setNoAi(true)); // they keep to their spots
            // The wolf spot at local (-5, -3) is at test x 10, z 27: come within notice of it from the near-left edge.
            ServerPlayer edge = player(helper, seen, 10.5, 22.0);
            ExplorerTrail.tick(level);
            List<Wolf> pack = trail.livePack(level);
            helper.assertTrue(hunting(pack, edge) == 2, "the noticed wolf and its partner: " + hunting(pack, edge));
            helper.assertTrue(trail.participants().contains(edge.getUUID()), "being hunted is taking part");
            // Away past the leash: they let go.
            move(helper, edge, 10.5, -30.0);
            ExplorerTrail.tick(level);
            helper.assertTrue(hunting(pack, edge) == 0, "lost prey is let go");
            helper.assertTrue(pack.stream().allMatch(wolf -> wolf.getTarget() == null), "nobody hunted");
            // Straight into the middle: all four.
            ServerPlayer middle = player(helper, seen, 15.5, 30.5);
            ExplorerTrail.tick(level);
            helper.assertTrue(hunting(pack, middle) == 4, "the whole pack: " + hunting(pack, middle));
            leave(helper);
            helper.succeed();
        });
    }

    /** A hit from afar wakes the wolf and its near partner only, and makes the hitter a participant. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 300, batch = "explorer_trail_4")
    public static void aHitCallsOnlyTheWolvesNearTheOneHit(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            List<ServerPlayer> seen = new ArrayList<>();
            ServerPlayer archer = player(helper, seen, 15.5, 14.5);
            List<Wolf> pack = trail.livePack(level);
            Wolf hit = pack.stream().min(java.util.Comparator.comparingDouble(wolf -> wolf.distanceToSqr(archer))).orElseThrow();
            hit.hurt(level.damageSources().playerAttack(archer), 1.0f);
            helper.assertTrue(hit.getTarget() == archer, "the wolf hit goes for the archer");
            helper.assertTrue(hunting(pack, archer) == 2, "with its partner only: " + hunting(pack, archer));
            helper.assertTrue(trail.participants().contains(archer.getUUID()), "the archer took part");
            leave(helper);
            helper.succeed();
        });
    }

    /**
     * Killing a wolf of the pack starts the explorer's quest for a player who has not talked to them, and the clear then counts.
     * A hit alone starts nothing, and a player who already did the quest does not get it again.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 500, batch = "explorer_trail_8")
    public static void killingAPackWolfStartsTheQuest(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            List<ServerPlayer> seen = new ArrayList<>();
            ServerPlayer killer = player(helper, seen, 15.5, 22.5);
            ServerPlayer hitter = player(helper, seen, 15.5, 23.5);
            ServerPlayer veteran = player(helper, seen, 16.5, 22.5);
            TestSupport.completed(veteran, "explorer_trail");
            List<Wolf> pack = trail.livePack(level);
            pack.get(0).hurt(level.damageSources().playerAttack(hitter), 1.0f);
            pack.get(0).hurt(level.damageSources().playerAttack(veteran), 1000.0f);
            helper.assertFalse(QuestService.get(hitter).isActive(ExplorerTrail.QUEST), "a hit alone starts nothing");
            helper.assertFalse(QuestService.get(veteran).isActive(ExplorerTrail.QUEST), "not twice");
            helper.assertFalse(QuestService.get(killer).isActive(ExplorerTrail.QUEST), "not by another player's kill");
            pack.subList(1, pack.size()).forEach(wolf -> wolf.hurt(level.damageSources().playerAttack(killer), 1000.0f));
            helper.assertTrue(QuestService.get(killer).isActive(ExplorerTrail.QUEST), "the kill starts the quest");
            helper.assertFalse(QuestService.progressDone(killer, ExplorerTrail.QUEST), "the clearing must still stay empty for a moment");
            ExplorerTrail.tick(level);
            helper.runAfterDelay(CovadongaBalance.current().explorer().clearTicks() + 5, () -> {
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.cleared() && QuestService.progressDone(killer, ExplorerTrail.QUEST), "this clear counts");
                leave(helper);
                helper.succeed();
            });
        });
    }

    /**
     * The quest, taken at the explorer (it cannot be accepted from afar). The trail clears when the clearing has had no pack wolf for the clear time
     * (here two are killed and two lured away); each participant with the quest active is credited, by being in the clearing
     * then or coming into it later; one who accepted after the clear, a bystander and one who already completed it get
     * nothing. The explorer climbs down only after the clear and cannot be hurt.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 500, batch = "explorer_trail_5")
    public static void clearingByKillingOrLuringCreditsEachEligiblePlayerOnce(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            ExplorerNpc explorer = trail.liveExplorer(level).orElseThrow();
            List<ServerPlayer> seen = new ArrayList<>();
            ServerPlayer fighter = player(helper, seen, 15.5, 22.5);
            ServerPlayer lurer = player(helper, seen, 15.5, 23.5);
            ServerPlayer late = player(helper, seen, 15.5, 24.5);
            ServerPlayer bystander = player(helper, seen, 14.5, 22.5);
            ServerPlayer veteran = player(helper, seen, 16.5, 22.5);
            helper.assertTrue(QuestService.accept(fighter, ExplorerTrail.QUEST) == QuestService.Result.TALK_TO_GIVER, "only at the explorer");
            for (ServerPlayer player : List.of(fighter, lurer, bystander)) {
                Vec3 below = explorer.position().add(0, -3, -1.5);
                Vec3 back = player.position();
                player.moveTo(below.x, below.y, below.z);
                helper.assertTrue(QuestService.accept(player, ExplorerTrail.QUEST, explorer) == QuestService.Result.SUCCESS,
                        "accepted from below the ledge");
                player.moveTo(back.x, back.y, back.z);
            }
            TestSupport.completed(veteran, "explorer_trail");
            // The explorer cannot be hurt, by a player or a wolf.
            float health = explorer.getHealth();
            explorer.hurt(level.damageSources().playerAttack(fighter), 50.0f);
            explorer.hurt(level.damageSources().mobAttack(trail.livePack(level).get(0)), 50.0f);
            helper.assertTrue(explorer.getHealth() == health && explorer.isAlive(), "the explorer is unhurt");
            BlockPos ledge = trail.world(ExplorerTrailSite.EXPLORER_LEDGE);
            List<Wolf> pack = trail.livePack(level);
            pack.get(0).hurt(level.damageSources().playerAttack(fighter), 1000.0f);
            pack.get(1).hurt(level.damageSources().playerAttack(fighter), 1000.0f);
            pack.get(2).hurt(level.damageSources().playerAttack(lurer), 1.0f);
            pack.get(3).hurt(level.damageSources().playerAttack(late), 1.0f);
            pack.get(3).hurt(level.damageSources().playerAttack(veteran), 1.0f);
            // The lurer draws the last two out along the trail; the explorer stays up while a wolf is in the clearing.
            ExplorerTrail.tick(level);
            helper.assertTrue(explorer.blockPosition().equals(ledge), "still on the ledge");
            helper.assertFalse(trail.cleared(), "not clear with wolves in the clearing");
            Vec3 out = helper.absoluteVec(new Vec3(15.5, 1, 14.5));
            pack.get(2).moveTo(out.x, out.y, out.z);
            pack.get(3).moveTo(out.x + 1, out.y, out.z);
            pack.get(2).setNoAi(true);
            pack.get(3).setNoAi(true);
            move(helper, lurer, 15.5, 12.5);
            ExplorerTrail.tick(level);
            helper.assertFalse(trail.cleared(), "not before the clear time");
            int clearTicks = CovadongaBalance.current().explorer().clearTicks();
            helper.runAfterDelay(clearTicks + 5, () -> {
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.cleared(), "the trail is clear");
                helper.assertTrue(trail.livePack(level).isEmpty(), "the lured wolves scattered");
                helper.assertFalse(explorer.blockPosition().equals(ledge), "the explorer climbed down");
                helper.assertTrue(explorer.getY() < ledge.getY(), "down in the clearing");
                helper.assertTrue(QuestService.progressDone(fighter, ExplorerTrail.QUEST), "the fighter in the clearing is credited");
                helper.assertFalse(QuestService.progressDone(lurer, ExplorerTrail.QUEST), "the lurer is outside the clearing yet");
                helper.assertFalse(QuestService.progressDone(bystander, ExplorerTrail.QUEST), "a bystander with the quest gets nothing");
                // The late player accepts now: the clear before accepting does not count.
                Vec3 at = explorer.position();
                late.moveTo(at.x, at.y, at.z + 1);
                helper.assertTrue(QuestService.accept(late, ExplorerTrail.QUEST, explorer) == QuestService.Result.SUCCESS, "late accept");
                move(helper, lurer, 15.5, 26.5);
                ExplorerTrail.tick(level);
                helper.assertTrue(QuestService.progressDone(lurer, ExplorerTrail.QUEST), "the lurer is credited on coming back");
                helper.assertFalse(QuestService.progressDone(late, ExplorerTrail.QUEST), "the late player is not");
                // The turn-in at the explorer: one wristband each, never a second.
                for (ServerPlayer player : List.of(fighter, lurer)) {
                    player.moveTo(at.x, at.y, at.z + 1);
                    helper.assertTrue(QuestService.claim(player, ExplorerTrail.QUEST, explorer) == QuestService.Result.SUCCESS, "claimed");
                    helper.assertTrue(wristbands(player) == 1, "one wristband");
                    helper.assertFalse(QuestService.canAccept(player, ExplorerTrail.QUEST,
                            com.orijua.mitofus.core.registry.Definitions.get(level, com.orijua.mitofus.core.registry.ModDatapackRegistries.QUEST,
                                    ExplorerTrail.QUEST).orElseThrow()), "once per player");
                }
                helper.assertTrue(wristbands(veteran) == 0 && wristbands(bystander) == 0 && wristbands(late) == 0, "nobody else");
                leave(helper);
                helper.succeed();
            });
        });
    }

    /** After a clear, a new pack (and the explorer back on the ledge) comes only after the quiet time with nobody in the clearing. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400, batch = "explorer_trail_6")
    public static void aNewPackComesOnlyAfterTheQuietTime(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            ExplorerTrail.testPlayers(List.of());
            for (Wolf wolf : trail.livePack(level)) {
                wolf.hurt(level.damageSources().generic(), 10_000.0f);
            }
            helper.assertTrue(trail.livePack(level).isEmpty(), "the whole pack is dead");
            ExplorerTrail.tick(level);
            String before = trail.describe(level);
            int clearTicks = CovadongaBalance.current().explorer().clearTicks();
            helper.runAfterDelay(clearTicks + 5, () -> {
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.cleared(), "clear (before: " + before + "; now: " + trail.describe(level) + ")");
                long quiet = CovadongaBalance.current().explorer().respawnQuietTicks();
                helper.assertTrue(quiet == 600 * 20L, "the shipped quiet time is ten minutes");
                ExplorerTrail.agePast(level, quiet - 40);
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.livePack(level).isEmpty(), "not before the quiet time");
                // Someone in the clearing keeps the pack away and restarts the count.
                List<ServerPlayer> seen = new ArrayList<>();
                ServerPlayer visitor = player(helper, seen, 15.5, 30.5);
                ExplorerTrail.agePast(level, quiet + 20);
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.livePack(level).isEmpty(), "not with someone in the clearing");
                move(helper, visitor, 15.5, -40.0);
                ExplorerTrail.agePast(level, quiet + 20);
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.livePack(level).size() == 4 && !trail.cleared(), "a new pack after the quiet time");
                helper.assertTrue(trail.liveExplorer(level).orElseThrow().blockPosition().equals(trail.world(ExplorerTrailSite.EXPLORER_LEDGE)),
                        "the explorer is back on the ledge");
                leave(helper);
                helper.succeed();
            });
        });
    }

    /** A wolf is never told to hunt the explorer, and pack wolves hunt nothing of their own accord, not even a zombie. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 300, batch = "explorer_trail_7")
    public static void packWolvesPickNoPreyOfTheirOwn(GameTestHelper helper) {
        withTrail(helper, trail -> {
            ServerLevel level = helper.getLevel();
            ExplorerTrail.testPlayers(List.of());
            Zombie zombie = helper.spawn(EntityType.HUSK, new Vec3(10.5, 1, 26.5));
            zombie.setNoAi(true);
            helper.runAfterDelay(60, () -> {
                ExplorerTrail.tick(level);
                helper.assertTrue(trail.livePack(level).stream().allMatch(wolf -> wolf.getTarget() == null), "no prey of their own");
                leave(helper);
                helper.succeed();
            });
        });
    }

    private static int wristbands(ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.EXPLORER_WRISTBAND.get())) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
