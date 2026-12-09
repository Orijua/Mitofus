package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectEngine;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.StoneSkinEffect;
import com.orijua.mitofus.feature.form.FormDefinition;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Stone Skin effect of the #305 pilot. Its form and skill live in the optional test pack (tools/stone-skin-pilot), which
 * the game tests do not load, so here the effect runs on an Arcane Duelist wearing Ember Blade, cast as Flame Slash: only a
 * form that lists the casting skill can arm it. Armed for 3 seconds, the first direct enemy melee or projectile hit takes 30%
 * less and spends it; blocked, periodic and environmental damage leave it armed. The cooldown and mana cost come from the
 * pack's skill file and the usual skill rules (StoneSkinPilotDataTest).
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class StoneSkinPilotTests {
    private static final ResourceLocation STONEWARDEN = Mitofus.id("stonewarden");
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final ResourceLocation FLAME_SLASH = Mitofus.id("flame_slash");
    private static final ResourceLocation ACTIVATE_CUE = Mitofus.id("stone_skin");
    private static final ResourceLocation BREAK_CUE = Mitofus.id("stone_skin_break");
    private static final ResourceLocation FADE_CUE = Mitofus.id("stone_skin_fade");
    /** The pilot values: 3 seconds, 30%. */
    private static final StoneSkinEffect STONE_SKIN = new StoneSkinEffect(60, 0.3f, Optional.empty(), Optional.empty());

    private StoneSkinPilotTests() {
    }

    private static ServerPlayer duelist(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.OK, "a form is worn");
        return player;
    }

    private static void arm(ServerPlayer player, ResourceLocation skill) {
        EffectEngine.apply(STONE_SKIN, EffectContext.of(player, EffectSource.skill(skill, Component.literal("test")),
                PlayerStats.DEFAULT));
    }

    private static void arm(ServerPlayer player) {
        arm(player, FLAME_SLASH);
    }

    private static List<ResourceLocation> cues(Runnable body) {
        List<ResourceLocation> cues = new ArrayList<>();
        VfxEvents.recording(payload -> cues.add(payload.cue()), body);
        return cues;
    }

    /**
     * Posts the damage hook for a hit of {@code amount} that shields and armour already brought down to {@code afterMitigation},
     * and returns what is left after it (a fake player cannot be hurt for real).
     */
    private static float hit(ServerPlayer player, DamageSource source, float amount, float afterMitigation) {
        DamageContainer container = new DamageContainer(source, amount);
        container.setNewDamage(afterMitigation);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Pre(player, container));
        return container.getNewDamage();
    }

    private static float hit(ServerPlayer player, DamageSource source, float amount) {
        return hit(player, source, amount, amount);
    }

    private static Zombie zombie(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, 1, 1, 2);
        zombie.setNoAi(true);
        return zombie;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyAFormThatListsTheSkillCanArmIt(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        FormService.forceUnequip(player);
        arm(player);
        helper.assertFalse(StoneSkinEffect.armed(player), "no form, no Stone Skin");
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.OK, "Ember Blade is worn");
        arm(player, Mitofus.id("heavy_strike"));
        helper.assertFalse(StoneSkinEffect.armed(player), "a skill the form does not list cannot arm it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theFirstMeleeHitIsReducedOnceAndTheSecondIsNot(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie zombie = zombie(helper);
        List<ResourceLocation> activation = cues(() -> arm(player));
        helper.assertTrue(activation.contains(ACTIVATE_CUE), "the activation cue plays: " + activation);
        helper.assertTrue(StoneSkinEffect.armed(player), "armed");
        float[] first = new float[1];
        List<ResourceLocation> spent = cues(() -> first[0] = hit(player, player.damageSources().mobAttack(zombie), 10f));
        TestSupport.assertClose(helper, 7.0, first[0], "the first melee hit takes 30% less");
        helper.assertTrue(spent.contains(BREAK_CUE), "the consumption cue plays: " + spent);
        helper.assertFalse(StoneSkinEffect.armed(player), "spent");
        TestSupport.assertClose(helper, 10.0, hit(player, player.damageSources().mobAttack(zombie), 10f), "the second hit is not protected");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anEnemyProjectileSpendsIt(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Skeleton skeleton = helper.spawn(EntityType.SKELETON, 1, 1, 2);
        skeleton.setNoAi(true);
        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        arrow.setOwner(skeleton);
        arm(player);
        TestSupport.assertClose(helper, 4.2, hit(player, player.damageSources().arrow(arrow, skeleton), 6f), "the arrow takes 30% less");
        helper.assertFalse(StoneSkinEffect.armed(player), "spent by the projectile");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void blockedPeriodicAndEnvironmentalDamageLeaveItArmed(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie zombie = zombie(helper);
        arm(player);
        TestSupport.assertClose(helper, 0.0, hit(player, player.damageSources().mobAttack(zombie), 10f, 0f), "a full block lets nothing through");
        helper.assertTrue(StoneSkinEffect.armed(player), "a full block does not spend it");
        TestSupport.assertClose(helper, 2.0, hit(player, player.damageSources().onFire(), 2f), "burning is not reduced");
        TestSupport.assertClose(helper, 3.0, hit(player, player.damageSources().fall(), 3f), "falling is not reduced");
        TestSupport.assertClose(helper, 4.0, hit(player, player.damageSources().lava(), 4f), "lava is not reduced");
        TestSupport.assertClose(helper, 1.0, hit(player, player.damageSources().magic(), 1f), "periodic magic is not reduced");
        helper.assertTrue(StoneSkinEffect.armed(player), "still armed after blocked, periodic and environmental damage");
        TestSupport.assertClose(helper, 2.8, hit(player, player.damageSources().mobAttack(zombie), 10f, 4f),
                "a partial block: 30% off what the shield let through");
        helper.assertFalse(StoneSkinEffect.armed(player), "the partially blocked hit spends it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void itDoesNotStackWithItself(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie zombie = zombie(helper);
        arm(player);
        arm(player);
        TestSupport.assertClose(helper, 7.0, hit(player, player.damageSources().mobAttack(zombie), 10f), "one 30% reduction, not two");
        TestSupport.assertClose(helper, 10.0, hit(player, player.damageSources().mobAttack(zombie), 10f), "and only one protected hit");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200)
    public static void itRunsOutUnusedAfterThreeSeconds(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie zombie = zombie(helper);
        arm(player);
        helper.runAfterDelay(59, () -> helper.assertTrue(StoneSkinEffect.armed(player), "still armed just before 3 seconds"));
        helper.runAfterDelay(61, () -> {
            helper.assertFalse(StoneSkinEffect.armed(player), "the window has ended");
            List<ResourceLocation> fade = cues(() -> NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player)));
            helper.assertTrue(fade.contains(FADE_CUE), "the end cue plays when it runs out unused: " + fade);
            helper.assertTrue(cues(() -> NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player))).isEmpty(), "the end cue plays once");
            TestSupport.assertClose(helper, 10.0, hit(player, player.damageSources().mobAttack(zombie), 10f), "no protection after the window");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void takingTheFormOffClearsItAndPuttingItBackDoesNotRearmIt(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie zombie = zombie(helper);
        arm(player);
        FormService.forceUnequip(player);
        helper.assertFalse(StoneSkinEffect.armed(player), "removing the form clears the armed protection");
        TestSupport.assertClose(helper, 10.0, hit(player, player.damageSources().mobAttack(zombie), 10f), "no reduction without the form");
        FormService.forceEquip(player, EMBER_BLADE);
        helper.assertFalse(StoneSkinEffect.armed(player), "putting the form back does not re-arm it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLegacyStonewardenIsUnchanged(GameTestHelper helper) {
        FormDefinition legacy = Definitions.get(helper.getLevel(), ModDatapackRegistries.FORM, STONEWARDEN)
                .orElseThrow(() -> new GameTestAssertException("legacy Stonewarden is missing"));
        helper.assertTrue(legacy.source() == com.orijua.mitofus.feature.form.FormSource.FINAL_CLASS, "Stonewarden is now the Marchwarden's first form (#386)");
        helper.assertTrue(legacy.passive().equals(Optional.of(Mitofus.id("stone_skin"))), "and its Stone Skin passive");
        helper.assertFalse(legacy.activeSkills().contains(Mitofus.id("stone_skin_active")), "the active Stone Skin is not on it");
        helper.assertTrue(Definitions.get(helper.getLevel(), ModDatapackRegistries.FORM, Mitofus.id("stonewarden_pilot")).isEmpty(),
                "without the test pack there is no pilot form");
        helper.succeed();
    }
}
