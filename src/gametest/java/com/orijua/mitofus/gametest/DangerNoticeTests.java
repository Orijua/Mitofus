package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BiomeLevelBalance;
import com.orijua.mitofus.core.config.DangerNoticeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.danger.DangerNotices;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The notice about land above the player's level: who gets it, where, and what the window says. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class DangerNoticeTests {
    private static final int SECOND = 20;

    private DangerNoticeTests() {
    }

    /** A player in survival whose only class has {@code level}; no class at 0. */
    private static ServerPlayer player(GameTestHelper helper, int level) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        if (level > 0) {
            player.setData(ModAttachments.PLAYER_CLASSES, new PlayerClasses(
                    List.of(ClassSlot.fresh(0, Mitofus.id("swordsman")).withProgress(level, 0)), Optional.empty(), List.of(), List.of(), false));
        }
        return player;
    }

    /** Runs {@code body} in Mitofus or not, with the test biome in {@code tier}, in Normal difficulty. */
    private static void inLand(GameTestHelper helper, boolean mitofus, String tier, Runnable body) {
        BiomeLevelBalance d = BiomeLevelBalance.DEFAULT;
        String here = helper.getLevel().getBiome(TestSupport.fakePlayer(helper).blockPosition()).unwrapKey().map(ResourceKey::location).orElseThrow().toString();
        BiomeLevelBalance table = new BiomeLevelBalance(d.tiers(), d.defaultTier(), Map.of(here, tier), d.eliteHeadroomPercent(), d.eliteHeadroomMinLevels());
        withDifficulty(helper, Difficulty.NORMAL, () -> TestSupport.inWorld(helper, mitofus, () -> BiomeLevelBalance.withOverride(table,
                () -> DangerNoticeBalance.withOverride(DangerNoticeBalance.DEFAULT, body))));
    }

    private static void withDifficulty(GameTestHelper helper, Difficulty difficulty, Runnable body) {
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty before = helper.getLevel().getDifficulty();
        server.setDifficulty(difficulty, true);
        try {
            body.run();
        } finally {
            server.setDifficulty(before, true);
        }
    }

    /** What the player is sent in {@code seconds} seconds of checks from second {@code from}. */
    private static List<SystemNotification> stay(ServerPlayer player, int from, int seconds) {
        List<SystemNotification> sent = new ArrayList<>();
        NotificationEvents.recording(sent::add, () -> {
            for (int second = from; second <= from + seconds; second++) {
                DangerNotices.check(player, (long) second * SECOND);
            }
        });
        return sent;
    }

    private static void assertWarned(GameTestHelper helper, List<SystemNotification> sent, Kind kind, Object... numbers) {
        helper.assertTrue(sent.size() == 1 && sent.getFirst().kind() == kind, "one " + kind + " window: " + sent);
        helper.assertTrue(sent.getFirst().lines().size() == 1
                && sent.getFirst().lines().getFirst().getContents() instanceof TranslatableContents text
                && text.getKey().equals("notification.mitofus.dangerous_land.body") && List.of(text.getArgs()).equals(List.of(numbers)),
                "the line says the range and the player's level: " + sent);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachPlayerGetsTheirOwnNoticeInMitofus(GameTestHelper helper) {
        inLand(helper, true, "ordinary", () -> {
            helper.assertTrue(stay(player(helper, 1), 0, 2).isEmpty(), "nothing before three seconds");
            assertWarned(helper, stay(player(helper, 0), 0, 10), Kind.VERY_DANGEROUS_LAND, 6, 12, 1);
            assertWarned(helper, stay(player(helper, 4), 0, 10), Kind.DANGEROUS_LAND, 6, 12, 4);
            helper.assertTrue(stay(player(helper, 6), 0, 10).isEmpty(), "level 6 is up to that land");
        });
        inLand(helper, true, "starter", () -> helper.assertTrue(stay(player(helper, 0), 0, 10).isEmpty(), "starter land never warns"));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void neverOutsideMitofus(GameTestHelper helper) {
        inLand(helper, false, "rough", () -> helper.assertTrue(stay(player(helper, 1), 0, 10).isEmpty(), "outside Mitofus there is no notice"));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void neverInCreativeSpectatorOrPeaceful(GameTestHelper helper) {
        inLand(helper, true, "rough", () -> {
            ServerPlayer player = player(helper, 1);
            player.setGameMode(GameType.CREATIVE);
            helper.assertTrue(stay(player, 0, 10).isEmpty(), "never in Creative");
            player.setGameMode(GameType.SPECTATOR);
            helper.assertTrue(stay(player, 20, 10).isEmpty(), "never in Spectator");
            player.setGameMode(GameType.SURVIVAL);
            withDifficulty(helper, Difficulty.PEACEFUL, () -> helper.assertTrue(stay(player, 40, 10).isEmpty(), "never in Peaceful"));
            helper.assertTrue(stay(player, 60, 2).isEmpty(), "back in Survival the three seconds start again");
            assertWarned(helper, stay(player, 63, 1), Kind.VERY_DANGEROUS_LAND, 13, 20, 1);
        });
        helper.succeed();
    }

    /** Arriving counts as entering but keeps the five minutes; logging out forgets them. */
    @GameTest(template = TestSupport.EMPTY)
    public static void arrivingKeepsTheMemoryAndLoggingOutDropsIt(GameTestHelper helper) {
        inLand(helper, true, "rough", () -> {
            ServerPlayer player = player(helper, 10);
            assertWarned(helper, stay(player, 0, 10), Kind.DANGEROUS_LAND, 13, 20, 10);
            DangerNotices.arrived(player.getUUID());
            helper.assertTrue(stay(player, 20, 10).isEmpty(), "the same land within five minutes");
            DangerNotices.arrived(player.getUUID());
            assertWarned(helper, stay(player, 400, 10), Kind.DANGEROUS_LAND, 13, 20, 10);
            DangerNotices.forget(player.getUUID());
            assertWarned(helper, stay(player, 420, 10), Kind.DANGEROUS_LAND, 13, 20, 10);
        });
        helper.succeed();
    }

    /** The real path: the game's own player tick runs the check. */
    @GameTest(template = TestSupport.EMPTY)
    public static void thePlayerTickRunsTheCheck(GameTestHelper helper) {
        inLand(helper, true, "rough", () -> DangerNoticeBalance.withOverride(new DangerNoticeBalance(3, 5, 6, 20, 0, 300), () -> {
            ServerPlayer player = player(helper, 1);
            List<SystemNotification> sent = new ArrayList<>();
            NotificationEvents.recording(sent::add, () -> {
                player.tickCount = SECOND + 1;
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
                helper.assertTrue(sent.isEmpty(), "checked once a second only: " + sent);
                player.tickCount = 2 * SECOND;
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
            });
            assertWarned(helper, sent, Kind.VERY_DANGEROUS_LAND, 13, 20, 1);
            DangerNotices.forget(player.getUUID());
        }));
        helper.succeed();
    }
}
