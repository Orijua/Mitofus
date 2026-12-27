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

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.effect.AreaDamageEffect;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.vfx.HitWeight;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Cues of different systems that fall on the same blow: each one is sent as often as its own rule says, and no other. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class VfxCombinationTests {
    private static final EffectSource SOURCE = new EffectSource(EffectSource.Kind.BOSS, Mitofus.id("test"), Component.literal("test"));

    private VfxCombinationTests() {
    }

    private static Map<ResourceLocation, Long> cues(Runnable body) {
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, body);
        return sent.stream().collect(Collectors.groupingBy(VfxPayload::cue, Collectors.counting()));
    }

    private static Zombie still(GameTestHelper helper, double x) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 1, 2.5));
        zombie.setNoAi(true);
        return zombie;
    }

    /** A hurt player who heals on a kill and has a 5 % critical chance, past their first kill, which would change their health. */
    private static ServerPlayer fighter(GameTestHelper helper) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        TestSupport.characterLevel(player, 100);
        still(helper, 0.5).hurt(player.damageSources().playerAttack(player), 1000f);
        for (String passive : List.of("dawn_blessing", "steady_aim")) {
            player.setData(ModAttachments.PASSIVE_OVERRIDES, player.getData(ModAttachments.PASSIVE_OVERRIDES).give(Mitofus.id(passive)));
        }
        player.setHealth(5);
        return player;
    }

    /** The next {@code count} rolls of the player at a 5 % chance are all criticals. */
    private static void criticals(ServerPlayer player, int count) {
        long seed = 0;
        int hits;
        do {
            player.getRandom().setSeed(++seed);
            hits = 0;
            while (hits < count && player.getRandom().nextDouble() < 0.05) {
                hits++;
            }
        } while (hits < count);
        player.getRandom().setSeed(seed);
    }

    /** Three criticals in one cast, two of them kills: per target what is per target, once what confirms the whole blow. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCriticalAreaSkillThatKillsAndHealsSendsEachCueByItsOwnRule(GameTestHelper helper) {
        ServerPlayer player = fighter(helper);
        AreaDamageEffect effect = (AreaDamageEffect) VfxTests.decode("""
                {"type": "area_damage", "range": 5, "cone_degrees": 360, "damage_multiplier": 1.0,
                 "vfx": {"cast": "mitofus:light_sweep", "hit": "mitofus:light_impact"}}""");
        List<Zombie> zombies = List.of(still(helper, 0.5), still(helper, 1.5), still(helper, 2.5));
        zombies.subList(0, 2).forEach(zombie -> zombie.setHealth(0.1f));
        criticals(player, 3);
        Map<ResourceLocation, Long> sent = cues(() -> effect.apply(EffectContext.of(player, SOURCE, PlayerStats.DEFAULT)));
        helper.assertTrue(zombies.get(0).isDeadOrDying() && zombies.get(1).isDeadOrDying() && zombies.get(2).isAlive(), "two die and one lives");
        helper.assertValueEqual(sent, Map.of(Mitofus.id("light_sweep"), 1L, Mitofus.id("light_impact"), 3L, VfxEvents.MELEE_CRIT, 3L,
                VfxEvents.DEFAULT_KILL, 2L, VfxEvents.HEAL_ON_KILL, 1L), "the cues of the cast");
        helper.succeed();
    }

    /** A critical mace blow that kills and heals: critical, weight and healing once each, and no skill finisher. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCriticalWeaponBlowThatKillsAndHealsSendsThreeCues(GameTestHelper helper) {
        ServerPlayer player = fighter(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024);
        Zombie zombie = still(helper, 0.5);
        zombie.setHealth(0.1f);
        criticals(player, 1);
        Map<ResourceLocation, Long> sent = cues(() -> player.attack(zombie));
        helper.assertTrue(zombie.isDeadOrDying(), "the blow kills");
        helper.assertValueEqual(sent, Map.of(VfxEvents.MELEE_CRIT, 1L, HitWeight.HEAVY.cue(), 1L, VfxEvents.HEAL_ON_KILL, 1L), "the cues of the blow");
        helper.succeed();
    }
}
