/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.effect.status.StatusService;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** The small cues of passives and statuses: sent once, and only when the healing or the status really happened. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ProcFeedbackTests {
    private static final List<String> SOUNDING = List.of("shock", "bleed", "curse", "slow", "weaken");

    private ProcFeedbackTests() {
    }

    private static List<VfxPayload> record(Runnable body) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        return sent;
    }

    private static Zombie zombie(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
        zombie.setNoAi(true);
        return zombie;
    }

    /**
     * A high-level player with one kill already behind them, so that no level-up and no first-kill title changes their
     * maximum health during the test.
     */
    private static ServerPlayer blessed(GameTestHelper helper, String passive) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 100);
        zombie(helper).hurt(player.damageSources().playerAttack(player), 1000f);
        player.setData(ModAttachments.PASSIVE_OVERRIDES,
                player.getData(ModAttachments.PASSIVE_OVERRIDES).give(Mitofus.id(passive)));
        return player;
    }

    /** Kills {@code count} zombies at once and returns how many healing cues that sent. */
    private static long healCues(GameTestHelper helper, ServerPlayer player, int count) {
        List<Zombie> targets = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            targets.add(zombie(helper));
        }
        List<VfxPayload> sent = record(() -> targets.forEach(target -> target.hurt(player.damageSources().playerAttack(player), 1000f)));
        for (Zombie target : targets) {
            helper.assertTrue(target.isDeadOrDying(), "the zombie died");
        }
        List<VfxPayload> heals = sent.stream().filter(payload -> payload.cue().equals(VfxEvents.HEAL_ON_KILL)).toList();
        helper.assertTrue(heals.stream().allMatch(payload -> payload.source() == player.getId()), "on the killer");
        return heals.size();
    }

    private static boolean give(LivingEntity source, LivingEntity target, String status) {
        return StatusService.applyGuaranteed(source, target, Mitofus.id(status), Optional.empty(), Optional.empty(), false);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void healingOnAKillShowsOnlyWhenHealthGoesUp(GameTestHelper helper) {
        for (String passive : List.of("dawn_blessing", "steadfast")) {
            ServerPlayer player = blessed(helper, passive);
            float amount = passive.equals("dawn_blessing") ? 2 : 1;
            player.setHealth(player.getMaxHealth());
            helper.assertValueEqual(healCues(helper, player, 1), 0L, passive + " at full health");
            player.setHealth(5);
            helper.assertValueEqual(healCues(helper, player, 1), 1L, passive + " when hurt");
            helper.assertValueEqual(player.getHealth(), 5 + amount, passive + " heals as before");
        }
        ServerPlayer plain = TestSupport.fakePlayer(helper);
        plain.setHealth(5);
        helper.assertValueEqual(healCues(helper, plain, 1), 0L, "without a healing passive");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBlowThatKillsSeveralShowsItsHealingOnce(GameTestHelper helper) {
        ServerPlayer player = blessed(helper, "dawn_blessing");
        player.setHealth(5);
        helper.assertValueEqual(healCues(helper, player, 3), 1L, "three kills in one tick");
        helper.assertValueEqual(player.getHealth(), 11f, "each kill still heals");
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(healCues(helper, player, 1), 1L, "a later kill shows again");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRefusedHealingShowsNothing(GameTestHelper helper) {
        ServerPlayer player = blessed(helper, "dawn_blessing");
        player.setHealth(5);
        Consumer<LivingHealEvent> refuse = event -> {
            if (event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingHealEvent.class, refuse);
        try {
            helper.assertValueEqual(healCues(helper, player, 1), 0L, "healing refused");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.assertValueEqual(player.getHealth(), 5f, "no health gained");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aStatusSoundsWhenItNewlyLandsAndNotWhenRenewed(GameTestHelper helper) {
        for (String status : SOUNDING) {
            Zombie target = zombie(helper);
            ServerPlayer first = TestSupport.fakePlayer(helper);
            ServerPlayer second = TestSupport.fakePlayer(helper);
            List<VfxPayload> sent = record(() -> helper.assertTrue(give(first, target, status), status + " lands"));
            helper.assertValueEqual(sent.stream().map(VfxPayload::cue).toList(), List.of(Mitofus.id("status/" + status)), status + " cue");
            helper.assertTrue(sent.get(0).source() == first.getId() && (sent.get(0).flags() & VfxPayload.FLAG_HIT) != 0, "a hit cue of the attacker");
            helper.assertTrue(sent.get(0).x() == target.getBoundingBox().getCenter().x, "on the target");
            // Another attacker, so the once-per-blow rule cannot be what keeps the renewal quiet.
            helper.assertTrue(record(() -> give(second, target, status)).isEmpty(), status + " renewed or immune is quiet");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFailedImmuneBurningOrOwnCueStatusIsQuiet(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Zombie target = zombie(helper);
        helper.assertTrue(record(() -> StatusService.apply(player, target, Mitofus.id("curse"), 0, Optional.empty(), Optional.empty()))
                .isEmpty(), "a failed roll");
        helper.assertTrue(record(() -> helper.assertTrue(give(player, target, "burn"), "burning")).isEmpty(), "burn keeps its own feedback");
        helper.assertTrue(record(() -> helper.assertTrue(StatusService.applyGuaranteed(player, target, Mitofus.id("slow"),
                Optional.empty(), Optional.empty(), true), "slowed")).isEmpty(), "the source has its own cue");
        helper.assertTrue(give(TestSupport.fakePlayer(helper), target, "shock"), "stunned");
        target.removeEffect(ModEffects.STUNNED);
        helper.assertTrue(record(() -> helper.assertFalse(give(player, target, "shock"), "immune")).isEmpty(), "an immune target");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBlowThatGivesAStatusToSeveralTargetsSoundsOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        List<Zombie> targets = List.of(zombie(helper), zombie(helper), zombie(helper));
        List<VfxPayload> sent = record(() -> targets.forEach(target -> helper.assertTrue(give(player, target, "bleed"), "bleeding")));
        helper.assertValueEqual(sent.size(), 1, "one sound for three targets");
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(record(() -> give(player, zombie(helper), "bleed")).size(), 1, "a later blow sounds again");
            helper.succeed();
        });
    }

    /** The shipped cues decode and name sounds the game has; the status cues are sound only, as their particles already exist. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theCuesDecodeAndTheirSoundsExist(GameTestHelper helper) {
        List<String> paths = new ArrayList<>(List.of("heal_on_kill"));
        SOUNDING.forEach(status -> paths.add("status/" + status));
        for (String path : paths) {
            VfxCue cue = cue(path);
            helper.assertValueEqual(cue.sounds().size(), 1, path + " sounds");
            ResourceLocation event = cue.sounds().get(0).event();
            helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(event), path + ": unknown sound " + event);
            helper.assertTrue(path.equals("heal_on_kill") || cue.layers().isEmpty(), path + " draws nothing more");
        }
        helper.succeed();
    }

    private static VfxCue cue(String path) {
        try (InputStreamReader reader = new InputStreamReader(
                ProcFeedbackTests.class.getResourceAsStream("/assets/mitofus/vfx/" + path + ".json"), StandardCharsets.UTF_8)) {
            return VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(IllegalStateException::new);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
