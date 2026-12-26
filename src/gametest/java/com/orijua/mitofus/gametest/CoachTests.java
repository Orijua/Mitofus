package com.orijua.mitofus.gametest;

import com.mojang.authlib.GameProfile;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CoachBalance;
import com.orijua.mitofus.core.debug.SiteLanding;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.coach.CoachRules;
import com.orijua.mitofus.feature.coach.CoachService;
import com.orijua.mitofus.feature.coach.CoachmanNpc;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The coachman's rides, from the start to the landing, through the real events. A fake player does not tick, so the tests
 * post the tick. Each test has its own batch: the rides and the world's sites are shared by the whole server.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CoachTests {
    private static final long MONEY = 5000;
    /** How far from the test Covadonga's plaza is. */
    private static final int ROAD = 200;

    private CoachTests() {
    }

    /** A fake player that counts its landings (a fake player's connection ignores teleports). */
    private static final class Passenger extends FakePlayer {
        private int landings;
        private BlockPos landedAt = BlockPos.ZERO;

        private Passenger(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "mitofus-test-coach"));
        }

        @Override
        public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
            landings++;
            landedAt = BlockPos.containing(x, y, z);
        }
    }

    private static Passenger passenger(CoachmanNpc coachman) {
        Passenger player = new Passenger((ServerLevel) coachman.level());
        player.moveTo(coachman.getX(), coachman.getY(), coachman.getZ());
        Wallet.add(player, MONEY);
        return player;
    }

    /** Runs {@code action} in a world where the coachman stands in Eibar and Covadonga is down the road. */
    private static void withRoad(GameTestHelper helper, Runnable action) {
        long seed = helper.getLevel().getSeed();
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        Optional<ChunkPos> eibar = WorldSites.siteFor(seed, WorldSites.EIBAR);
        Optional<BlockPos> landing = WorldSites.landingFor(seed);
        WorldSites.remember(seed, WorldSites.EIBAR, new ChunkPos(here));
        WorldSites.rememberLanding(seed, here.offset(ROAD, 0, 0));
        try {
            action.run();
        } finally {
            eibar.ifPresentOrElse(chunk -> WorldSites.remember(seed, WorldSites.EIBAR, chunk), () -> WorldSites.forget(seed, WorldSites.EIBAR));
            landing.ifPresentOrElse(pos -> WorldSites.rememberLanding(seed, pos), () -> WorldSites.forgetLanding(seed));
        }
    }

    private static BlockPos plaza(GameTestHelper helper) {
        return SiteLanding.find(helper.getLevel(), WorldSites.COVADONGA).orElseThrow();
    }

    private static long fare(GameTestHelper helper, CoachmanNpc coachman) {
        return CoachRules.fareIron(Math.sqrt(coachman.blockPosition().distSqr(plaza(helper))));
    }

    private static boolean ride(GameTestHelper helper, Passenger player, CoachmanNpc coachman) {
        return CoachService.travel(player, coachman, WorldSites.COVADONGA, fare(helper, coachman));
    }

    private static void tick(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    private static void logOut(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
    }

    /** Runs {@code action} when a ride started now has had time to arrive. */
    private static void afterTheRide(GameTestHelper helper, Runnable action) {
        helper.runAfterDelay(CoachBalance.current().travelSeconds() * 20L + 1, () -> withRoad(helper, action));
    }

    /** Checks that {@code body} sends exactly these cues, in order, all on {@code player}. */
    private static void assertCues(GameTestHelper helper, Passenger player, String what, Runnable body, ResourceLocation... expected) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        List<ResourceLocation> cues = sent.stream().map(VfxPayload::cue).toList();
        helper.assertTrue(cues.equals(List.of(expected)), what + ": " + cues);
        helper.assertTrue(sent.stream().allMatch(payload -> payload.source() == player.getId()), what + ": on the traveller");
    }

    private static void assertNotCharged(GameTestHelper helper, Passenger player) {
        helper.assertTrue(player.landings == 0, "a forgotten trip never lands");
        helper.assertTrue(Wallet.purse(player).iron() == MONEY, "a forgotten trip is not charged: " + Wallet.purse(player));
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "coach_1")
    public static void aTripChargesOnceAndLands(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger player = passenger(coachman);
        long[] fare = {0};
        withRoad(helper, () -> {
            fare[0] = fare(helper, coachman);
            helper.assertTrue(ride(helper, player, coachman), "the trip starts");
            helper.assertFalse(ride(helper, player, coachman), "one trip at a time");
            tick(player);
            assertNotCharged(helper, player);
        });
        afterTheRide(helper, () -> {
            tick(player);
            tick(player);
            helper.assertTrue(player.landings == 1, "one landing: " + player.landings);
            helper.assertTrue(player.landedAt.equals(plaza(helper)), "on the plaza: " + player.landedAt);
            helper.assertTrue(Wallet.purse(player).iron() == MONEY - fare[0], "charged once: " + Wallet.purse(player));
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "coach_2")
    public static void loggingOutForgetsOnlyThatPlayersTrip(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger leaver = passenger(coachman);
        Passenger other = passenger(coachman);
        withRoad(helper, () -> {
            helper.assertTrue(ride(helper, leaver, coachman) && ride(helper, other, coachman), "both trips start");
            logOut(leaver);
        });
        afterTheRide(helper, () -> {
            tick(leaver);
            tick(other);
            assertNotCharged(helper, leaver);
            helper.assertTrue(other.landings == 1, "the other player still arrives");
            helper.assertTrue(ride(helper, leaver, coachman), "the player can start another trip");
            logOut(leaver);
            helper.assertTrue(ride(helper, leaver, coachman), "also right after leaving, before the old arrival time");
            logOut(leaver);
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "coach_3")
    public static void stoppingTheServerForgetsEveryTrip(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger first = passenger(coachman);
        Passenger second = passenger(coachman);
        withRoad(helper, () -> {
            helper.assertTrue(ride(helper, first, coachman) && ride(helper, second, coachman), "both trips start");
            NeoForge.EVENT_BUS.post(new ServerStoppingEvent(helper.getLevel().getServer()));
        });
        afterTheRide(helper, () -> {
            for (Passenger player : new Passenger[]{first, second}) {
                tick(player);
                assertNotCharged(helper, player);
                helper.assertTrue(ride(helper, player, coachman), "the player can start another trip");
                logOut(player);
            }
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "coach_4")
    public static void aTripSoundsOnceWhenItStartsAndOnceWhenItLands(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger player = passenger(coachman);
        withRoad(helper, () -> {
            assertCues(helper, player, "the start", () -> ride(helper, player, coachman), CoachService.DEPARTURE_CUE);
            assertCues(helper, player, "a second click on the road", () -> ride(helper, player, coachman));
            assertCues(helper, player, "on the road", () -> tick(player));
        });
        afterTheRide(helper, () -> {
            assertCues(helper, player, "the landing, once", () -> {
                tick(player);
                tick(player);
            }, CoachService.ARRIVAL_CUE);
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY, batch = "coach_5")
    public static void aRefusedTripSoundsOnlyAsARefusal(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger player = passenger(coachman);
        withRoad(helper, () -> {
            long fare = fare(helper, coachman);
            assertCues(helper, player, "to the village they are in",
                    () -> CoachService.travel(player, coachman, WorldSites.EIBAR, fare), CoachService.REFUSED_CUE);
            assertCues(helper, player, "an old fare",
                    () -> CoachService.travel(player, coachman, WorldSites.COVADONGA, fare + 1), CoachService.REFUSED_CUE);
            helper.assertTrue(Wallet.pay(player, MONEY), "the purse is emptied");
            assertCues(helper, player, "no money", () -> ride(helper, player, coachman), CoachService.REFUSED_CUE);
            Wallet.add(player, MONEY);
            player.moveTo(coachman.getX() + 50, coachman.getY(), coachman.getZ());
            assertCues(helper, player, "out of reach, where nothing is said either", () -> ride(helper, player, coachman));
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200, batch = "coach_6")
    public static void aTripThatCannotLandOrIsForgottenNeverSoundsAsAnArrival(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger broke = passenger(coachman);
        Passenger dead = passenger(coachman);
        withRoad(helper, () -> {
            helper.assertTrue(ride(helper, broke, coachman) && ride(helper, dead, coachman), "both trips start");
            helper.assertTrue(Wallet.pay(broke, MONEY), "the fare is spent on the road");
            dead.setHealth(0);
        });
        afterTheRide(helper, () -> {
            assertCues(helper, broke, "the fare is gone at the end", () -> tick(broke), CoachService.REFUSED_CUE);
            assertCues(helper, dead, "died on the road", () -> tick(dead));
            helper.assertTrue(broke.landings == 0 && dead.landings == 0, "nobody lands");
            helper.succeed();
        });
    }

    /** With no travel time there is no ride to hear: only the landing, or the refusal when the coachman says no. */
    @GameTest(template = TestSupport.EMPTY, batch = "coach_7")
    public static void anInstantTripSoundsOnlyAsAnArrival(GameTestHelper helper) {
        CoachmanNpc coachman = helper.spawn(ModEntities.COACHMAN.get(), 1, 1, 1);
        Passenger player = passenger(coachman);
        CoachBalance shipped = CoachBalance.DEFAULT;
        CoachBalance instant = new CoachBalance(shipped.baseIron(), shipped.surchargePer100Blocks(), shipped.maxSurchargeIron(), 0);
        CoachBalance.withOverride(instant, () -> withRoad(helper, () -> {
            assertCues(helper, player, "an instant trip", () -> ride(helper, player, coachman), CoachService.ARRIVAL_CUE);
            helper.assertTrue(player.landings == 1, "landed at once");
        }));
        helper.succeed();
    }

    /** The cue files name sounds the game has: a wrong name would be silent, not an error. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTravelCuesNameSoundsThatExist(GameTestHelper helper) {
        for (ResourceLocation id : List.of(CoachService.DEPARTURE_CUE, CoachService.ARRIVAL_CUE, CoachService.REFUSED_CUE,
                VrHelmetService.ENTERED_CUE, VrHelmetService.LEFT_CUE)) {
            VfxCue cue = VfxTests.cue(id.getPath());
            helper.assertTrue(cue.sounds().size() == 1 && BuiltInRegistries.SOUND_EVENT.containsKey(cue.sounds().getFirst().event()), id + ": " + cue.sounds());
        }
        helper.succeed();
    }
}
