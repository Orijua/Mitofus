package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.feature.mob.BoneLord;
import com.orijua.mitofus.feature.mob.FallenFieldReadiness;
import com.orijua.mitofus.feature.mob.FallenFieldRising;
import com.orijua.mitofus.feature.mob.StoneReadiness;
import com.orijua.mitofus.feature.mob.TarascaRising;
import com.orijua.mitofus.feature.world.FallenField;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What the cracked stone of the Field of the Fallen tells to whom, on a real stone with the real encounter. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FallenFieldReadinessTests {
    /** No warning time and no wait between messages: a whole encounter fits in one tick. */
    private static final BossBalance QUICK = new BossBalance(BossBalance.DEFAULT.element(), 0.66, 0.33, 2, 5.0, 6.0, 8, 8.0, 6, 0.3, 2, 0.4, 15, 2.0,
            10.0, new BossBalance.Rising(8.0, 0, 1200, 30, 50, 2)).withReadiness(new BossBalance.Readiness(12.0, 16.0, 0));

    private FallenFieldReadinessTests() {
    }

    /** A stone in the middle of the test and everything that is told near it. */
    private static final class Scene {
        final GameTestHelper helper;
        final ServerLevel level;
        final Marker stone;
        final List<String> told = new ArrayList<>();
        final FallenFieldReadiness readiness = new FallenFieldReadiness((player, text) ->
                told.add(player.getUUID() + " " + ((TranslatableContents) text.getContents()).getKey()));

        Scene(GameTestHelper helper, String tag) {
            this.helper = helper;
            level = helper.getLevel();
            stone = EntityType.MARKER.create(level);
            Vec3 middle = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
            stone.moveTo(middle.x, middle.y, middle.z);
            stone.addTag(tag);
            level.addFreshEntity(stone);
        }

        ServerPlayer playerAt(double distance) {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            move(player, distance);
            return player;
        }

        void move(Player player, double distance) {
            player.moveTo(stone.getX() + distance, stone.getY(), stone.getZ());
        }

        /** One second of the game: the encounter first, then the notices. */
        void second(boolean night, Player... players) {
            FallenFieldRising.tick(level, List.of(players), night);
            readiness.tick(level, List.of(players), night);
        }

        void expect(String why, String... messages) {
            helper.assertTrue(told.equals(List.of(messages)), why + ": " + told);
            told.clear();
        }

        static String says(Player player, StoneReadiness state) {
            return player.getUUID() + " " + state.messageKey();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aWholeEncounterIsToldOnceToEachPlayer(GameTestHelper helper) {
        Scene scene = new Scene(helper, FallenField.STONE_TAG);
        BossBalance.withOverride(QUICK, () -> {
            ServerPlayer first = scene.playerAt(10);
            scene.second(false, first);
            scene.second(false, first);
            scene.expect("by day it waits, told once", Scene.says(first, StoneReadiness.WAITING_FOR_NIGHT));
            scene.second(true, first);
            scene.second(true, first);
            scene.expect("night falls with the player near", Scene.says(first, StoneReadiness.READY));

            scene.move(first, 3);
            scene.second(true, first);
            helper.assertTrue(StoneReadiness.UNDERWAY == FallenFieldReadiness.read(scene.level, scene.stone, true), "the ground trembles");
            scene.expect("the tremble comes alone");
            ServerPlayer second = scene.playerAt(10);
            scene.second(true, first, second);
            BoneLord boss = FallenFieldRising.bossOf(scene.level, scene.stone).orElseThrow();
            scene.expect("and so does the rising");
            boss.tickCount = 59;
            scene.second(true, first, second);
            scene.expect("nothing covers it while it is on the screen");
            boss.tickCount = 60;
            scene.second(false, first, second);
            scene.expect("then only the one who was not there for the tremble is told, day or night", Scene.says(second, StoneReadiness.UNDERWAY));

            FallenFieldRising.defeated(scene.level, boss);
            BossTests.cleanUp(boss);
            scene.second(true, first, second);
            scene.second(false, first, second);
            scene.expect("after the defeat the stone rests, for both, by night and by day",
                    Scene.says(first, StoneReadiness.RESTING), Scene.says(second, StoneReadiness.RESTING));
            scene.stone.getPersistentData().putLong("mitofus_rest_until", scene.level.getGameTime());
            scene.second(false, first);
            scene.expect("the rest ends with a player near", Scene.says(first, StoneReadiness.WAITING_FOR_NIGHT));
        });
        scene.stone.discard();
        helper.succeed();
    }

    /** A player who reaches the stone at night for the first time at the very moment of the tremble only gets the tremble. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTrembleWinsInTheSameMoment(GameTestHelper helper) {
        Scene scene = new Scene(helper, FallenField.STONE_TAG);
        BossBalance.withOverride(BossBalance.DEFAULT, () -> {
            ServerPlayer player = scene.playerAt(3);
            scene.second(true, player);
            helper.assertTrue(scene.stone.getPersistentData().getLong("mitofus_rising_at") == scene.level.getGameTime() + 60, "the warning lasts as before");
            scene.second(true, player);
            scene.expect("only the tremble");
        });
        scene.stone.discard();
        helper.succeed();
    }

    /** A boss that sank or is far away: the stone never says it is ready, and reading it changes nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBossNobodyCanFindIsUncertain(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(1, 1, 1), 20);
        Scene scene = new Scene(helper, FallenField.STONE_TAG);
        BossBalance.withOverride(QUICK, () -> {
            scene.stone.getPersistentData().putUUID("mitofus_boss", UUID.randomUUID());
            CompoundTag before = scene.stone.getPersistentData().copy();
            ServerPlayer first = scene.playerAt(10);
            ServerPlayer second = scene.playerAt(11);
            scene.second(true, first, second);
            scene.second(false, first, second);
            scene.expect("each player gets their own", Scene.says(first, StoneReadiness.UNCERTAIN), Scene.says(second, StoneReadiness.UNCERTAIN));
            helper.assertTrue(before.equals(scene.stone.getPersistentData()), "the stone is as it was: " + scene.stone.getPersistentData());
        });
        scene.stone.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void leavingEndsTheVisit(GameTestHelper helper) {
        Scene scene = new Scene(helper, FallenField.STONE_TAG);
        BossBalance.withOverride(QUICK, () -> {
            ServerPlayer player = scene.playerAt(13);
            String waiting = Scene.says(player, StoneReadiness.WAITING_FOR_NIGHT);
            scene.second(false, player);
            scene.expect("too far");
            scene.move(player, 11);
            scene.second(false, player);
            scene.expect("near", waiting);
            for (double distance : new double[]{13, 11, 15.5, 11}) {
                scene.move(player, distance);
                scene.second(false, player);
            }
            scene.expect("the edge repeats nothing");
            scene.move(player, 17);
            scene.second(false, player);
            scene.move(player, 11);
            scene.second(false, player);
            scene.expect("a new visit", waiting);
            scene.readiness.forget(player);
            scene.second(false, player);
            scene.expect("back from another game or dimension", waiting);
            player.setGameMode(GameType.SPECTATOR);
            scene.second(false, player);
            scene.readiness.forget(player);
            scene.second(false, player);
            scene.expect("a spectator is told nothing");
        });
        scene.stone.discard();
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void otherStonesTellNothing(GameTestHelper helper) {
        Scene scene = new Scene(helper, TarascaRising.SITE.stoneTag());
        BossBalance.withOverride(QUICK, () -> {
            ServerPlayer player = scene.playerAt(10);
            scene.readiness.tick(scene.level, List.of(player), true);
            scene.expect("only the Field's stone speaks");
        });
        scene.stone.discard();
        helper.succeed();
    }
}
