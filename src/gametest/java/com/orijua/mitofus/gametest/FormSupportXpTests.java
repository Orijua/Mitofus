package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FormXpBalance;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.effect.EffectContext;
import com.orijua.mitofus.feature.effect.EffectEngine;
import com.orijua.mitofus.feature.effect.EffectSource;
import com.orijua.mitofus.feature.effect.SelfBuffEffect;
import com.orijua.mitofus.feature.effect.StoneSkinEffect;
import com.orijua.mitofus.feature.effect.status.StatusService;
import com.orijua.mitofus.feature.equipment.option.HealAlliesOptionEffect;
import com.orijua.mitofus.feature.form.FormContributions;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.util.List;
import java.util.Optional;

/**
 * Form use XP from support (#463): an effective heal, damage actually blocked or absorbed and a harmful status that took hold
 * give a credit worth 125 %, 50 % and 75 % of a damage credit ({@code form_xp/default.json}); a player gets one credit per
 * server tick at the best weight among everything they did in it, whatever the order. Ember Blade below level 25 gives 2 XP
 * per damage credit, so four credits are worth 8 (damage), 10 (healing) and 6 (control). Protection pays once until the
 * player's next damaging action.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FormSupportXpTests {
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final SelfBuffEffect INSTANT_HEAL = new SelfBuffEffect(List.of(new MobEffectInstance(MobEffects.HEAL, 1, 0)));

    private FormSupportXpTests() {
    }

    private static ServerPlayer duelist(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        helper.assertTrue(FormService.forceEquip(player, EMBER_BLADE), "a form is worn");
        player.setHealth(player.getMaxHealth());
        return player;
    }

    private static int xp(ServerPlayer player) {
        return FormService.forms(player).xpOf(EMBER_BLADE);
    }

    private static void expect(GameTestHelper helper, ServerPlayer player, int xp, String what) {
        helper.assertTrue(xp(player) == xp, what + ": expected " + xp + " form XP, got " + xp(player));
    }

    private static Zombie zombie(GameTestHelper helper, double x) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(x, 1, 2.0));
        zombie.setNoAi(true);
        return zombie;
    }

    /** Runs {@code action} on {@code times} server ticks in a row, then {@code then}. */
    private static void eachTick(GameTestHelper helper, int times, Runnable action, Runnable then) {
        action.run();
        if (times > 1) {
            helper.runAfterDelay(1, () -> eachTick(helper, times - 1, action, then));
        } else {
            then.run();
        }
    }

    /** The caster's own Instant Health, as a skill casts it. */
    private static void selfHeal(ServerPlayer player) {
        EffectEngine.apply(INSTANT_HEAL, EffectContext.of(player, EffectSource.skill(Mitofus.id("healing_light"), Component.literal("test")),
                PlayerStats.DEFAULT));
    }

    private static void hit(ServerPlayer player, LivingEntity target) {
        target.invulnerableTime = 0;
        target.hurt(player.damageSources().playerAttack(player), 1);
    }

    private static void slow(ServerPlayer player, LivingEntity target) {
        target.removeEffect(ModEffects.SLOWED);
        target.addEffect(new MobEffectInstance(ModEffects.SLOWED, 60, 0), player);
    }

    /** Posts the after-damage hook for a blow on {@code player} that the shield partly blocked and absorption partly took. */
    private static void blow(ServerPlayer player, DamageSource source, float blocked, float absorbed) {
        DamageContainer container = new DamageContainer(source, 6f);
        if (blocked > 0) {
            var block = new net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent(player, container, true);
            block.setBlockedDamage(blocked);
            container.setBlockedDamage(block);
        }
        container.setReduction(DamageContainer.Reduction.ABSORPTION, absorbed);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, container));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWeightsComeFromTheJson(GameTestHelper helper) {
        helper.assertTrue(FormXpBalance.current().equals(FormXpBalance.DEFAULT), "the shipped form_xp file is in force: " + FormXpBalance.current());
        helper.assertTrue(FormService.weight(FormService.Contribution.DAMAGE) == 1.0, "damage stays the baseline");
        helper.assertTrue(FormService.weight(FormService.Contribution.HEALING) == 1.25, "healing 125 %");
        helper.assertTrue(FormService.weight(FormService.Contribution.PROTECTION) == 0.5, "protection 50 %");
        helper.assertTrue(FormService.weight(FormService.Contribution.CONTROL) == 0.75, "control 75 %");
        ServerPlayer player = duelist(helper);
        player.setHealth(4f);
        FormXpBalance.withOverride(new FormXpBalance(2.0, 1.0, 0.75), () -> selfHeal(player));
        expect(helper, player, 4, "a tuned healing weight of 200 % is read");
        helper.runAfterDelay(1, () -> {
            player.setHealth(4f);
            FormXpBalance.withOverride(new FormXpBalance(0, 1.0, 0.75), () -> selfHeal(player));
            expect(helper, player, 4, "a weight of 0 turns healing off");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachKindAgainstADamageHitOverFourTicks(GameTestHelper helper) {
        ServerPlayer damage = duelist(helper);
        ServerPlayer healer = duelist(helper);
        ServerPlayer guard = duelist(helper);
        ServerPlayer controller = duelist(helper);
        Zombie target = zombie(helper, 0.5);
        Zombie slowed = zombie(helper, 2.5);
        Zombie attacker = zombie(helper, 4.5);
        eachTick(helper, 4, () -> {
            hit(damage, target);
            healer.setHealth(4f);
            selfHeal(healer);
            blow(guard, guard.damageSources().mobAttack(attacker), 3f, 0f);
            slow(controller, slowed);
        }, () -> {
            expect(helper, damage, 8, "four damage credits");
            expect(helper, healer, 10, "four heals at 125 %");
            expect(helper, guard, 1, "four blocks in a row, one credit at 50 %");
            expect(helper, controller, 6, "four new slows at 75 %");
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyAHealThatRestoresHealthCounts(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        ServerPlayer ally = duelist(helper);
        selfHeal(player);
        expect(helper, player, 0, "a heal at full health");
        player.setHealth(4f);
        player.heal(4f);
        expect(helper, player, 0, "health that comes back by itself (regeneration, life steal) is no explicit heal");
        new HealAlliesOptionEffect(4, 0).onHit(player, zombie(helper, 2.5), 1f, 4f);
        helper.assertTrue(xp(player) == 2 && xp(ally) == 0, "the weapon's heal reached the injured healer: one credit for the healer only, got "
                + xp(player) + " and " + xp(ally));
        helper.runAfterDelay(1, () -> {
            player.setHealth(player.getMaxHealth());
            ally.setHealth(4f);
            FormContributions.heal(player, ally, () -> ally.heal(4f));
            helper.assertTrue(xp(player) == 5 && xp(ally) == 0, "an ally heal credits the healer, not the healed: got " + xp(player) + " and " + xp(ally));
            FormContributions.heal(player, player, () -> player.heal(4f));
            ally.setHealth(4f);
            FormContributions.heal(player, ally, () -> ally.heal(4f));
            expect(helper, player, 5, "a second heal in the same tick adds nothing");
            helper.runAfterDelay(1, () -> {
                Zombie mob = zombie(helper, 4.5);
                mob.setHealth(4f);
                FormContributions.heal(player, mob, () -> mob.heal(4f));
                expect(helper, player, 5, "healing a mob earns nothing");
                FormService.forceUnequip(ally);
                ally.setHealth(4f);
                FormContributions.heal(ally, ally, () -> ally.heal(4f));
                expect(helper, ally, 0, "no form worn, no form XP");
                helper.succeed();
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aNoOpDoesNotUseTheTicksCredit(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        ServerPlayer ally = duelist(helper);
        FormContributions.heal(player, ally, () -> ally.heal(4f));
        Zombie immune = zombie(helper, 2.5);
        immune.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), player);
        helper.assertFalse(immune.hasEffect(MobEffects.POISON), "the undead refuse poison");
        expect(helper, player, 0, "a full-health heal and a refused status");
        player.setHealth(4f);
        selfHeal(player);
        expect(helper, player, 2, "a valid heal in the same tick still earns (2.5 XP, half carried)");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void protectionNeedsDamageActuallyStopped(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        ServerPlayer bystander = duelist(helper);
        Zombie attacker = zombie(helper, 0.5);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        expect(helper, player, 0, "raising a shield alone");
        // A shield blocks only after 5 ticks raised; the server counts them down each tick, which a fake player does not do.
        int raised = player.getUseItem().getUseDuration(player) - 10;
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, raised, "useItemRemaining");
        DamageSource source = player.damageSources().mobAttack(attacker);
        DamageContainer container = new DamageContainer(source, 4f);
        var block = CommonHooks.onDamageBlock(player, container, player.isDamageSourceBlocked(source));
        helper.assertTrue(block.getBlocked(), "the shield stopped the blow");
        container.setBlockedDamage(block);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, container));
        player.stopUsingItem();
        helper.assertTrue(xp(player) == 1 && xp(bystander) == 0, "a real block credits the blocker only: got " + xp(player) + " and " + xp(bystander));
        helper.runAfterDelay(1, () -> {
            hit(player, attacker);
            expect(helper, player, 3, "a hit of the player's own, so protection can pay again");
        });
        helper.runAfterDelay(2, () -> {
            blow(player, source, 0f, 0f);
            blow(player, player.damageSources().fall(), 0f, 3f);
            expect(helper, player, 3, "a blow nothing stopped, and absorption against a fall");
            blow(player, source, 0f, 2f);
            expect(helper, player, 4, "absorption that took an enemy's blow");
            helper.runAfterDelay(1, () -> hit(player, attacker));
            helper.runAfterDelay(2, () -> {
                StoneSkinEffect skin = new StoneSkinEffect(60, 0.3f, Optional.empty(), Optional.empty());
                EffectEngine.apply(skin, EffectContext.of(player, EffectSource.skill(Mitofus.id("flame_slash"), Component.literal("test")),
                        PlayerStats.DEFAULT));
                helper.assertTrue(StoneSkinEffect.armed(player), "Stone Skin is armed");
                expect(helper, player, 6, "arming a protection earns nothing");
                DamageContainer hit = new DamageContainer(source, 10f);
                NeoForge.EVENT_BUS.post(new LivingDamageEvent.Pre(player, hit));
                TestSupport.assertClose(helper, 7.0, hit.getNewDamage(), "Stone Skin took 30 % off");
                expect(helper, player, 7, "the damage Stone Skin took off");
                helper.succeed();
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void protectionPaysOnceUntilThePlayerStrikes(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie attacker = zombie(helper, 0.5);
        Zombie slowed = zombie(helper, 2.5);
        DamageSource source = player.damageSources().mobAttack(attacker);
        eachTick(helper, 20, () -> blow(player, source, 3f, 0f), () -> {
            expect(helper, player, 1, "twenty blocked blows in a row");
            helper.runAfterDelay(1, () -> {
                slow(player, slowed);
                expect(helper, player, 2, "a slow (1.5 XP, half carried)");
            });
            helper.runAfterDelay(2, () -> {
                blow(player, source, 3f, 0f);
                expect(helper, player, 2, "only damage lets protection pay again");
            });
            helper.runAfterDelay(3, () -> {
                // In the same tick the blow is worth less than the hit and adds nothing, but the hit still counts.
                hit(player, attacker);
                blow(player, source, 3f, 0f);
                expect(helper, player, 4, "a hit and a block in one tick");
            });
            helper.runAfterDelay(4, () -> {
                blow(player, source, 3f, 0f);
                expect(helper, player, 5, "the block after that hit");
                blow(player, source, 3f, 0f);
                hit(player, attacker);
                expect(helper, player, 6, "a hit in the block's tick pays the difference");
            });
            helper.runAfterDelay(5, () -> {
                blow(player, source, 3f, 0f);
                expect(helper, player, 7, "and lets the next block pay");
                helper.succeed();
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyAHarmfulStatusThatTakesHoldIsControl(GameTestHelper helper) {
        ServerPlayer player = duelist(helper);
        Zombie zombie = zombie(helper, 0.5);
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0), player);
        expect(helper, player, 0, "a helpful effect on an enemy");
        zombie.addEffect(new MobEffectInstance(ModEffects.SLOWED, 100, 0), player);
        expect(helper, player, 1, "a new slow (1.5 XP, half carried)");
        helper.runAfterDelay(1, () -> {
            zombie.addEffect(new MobEffectInstance(ModEffects.SLOWED, 100, 0), player);
            StatusService.refresh(zombie, new MobEffectInstance(ModEffects.SLOWED, 120, 0), player);
            expect(helper, player, 1, "renewing the same slow earns nothing");
            zombie.addEffect(new MobEffectInstance(ModEffects.SLOWED, 60, 0));
            expect(helper, player, 1, "a status nobody caused");
            helper.runAfterDelay(1, () -> {
                StatusService.refresh(zombie, new MobEffectInstance(ModEffects.SLOWED, 120, 1), player);
                expect(helper, player, 3, "a stronger slow takes hold (1.5 with the half carried)");
                helper.runAfterDelay(40, () -> {
                    expect(helper, player, 3, "the slow's own ticks earn nothing");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void mixedContributionsGiveOneCreditAtTheBestWeightInEitherOrder(GameTestHelper helper) {
        ServerPlayer first = duelist(helper);
        ServerPlayer second = duelist(helper);
        Zombie a = zombie(helper, 0.5);
        Zombie b = zombie(helper, 2.5);
        hit(first, a);
        slow(first, b);
        slow(second, a);
        hit(second, b);
        expect(helper, first, 2, "damage then slow = 100 %");
        expect(helper, second, 2, "slow then damage = 100 %");
        helper.runAfterDelay(1, () -> {
            first.setHealth(4f);
            hit(first, a);
            selfHeal(first);
            second.setHealth(4f);
            selfHeal(second);
            hit(second, b);
            helper.assertTrue(xp(first) - 2 == xp(second) - 2 && xp(first) == 4,
                    "damage and heal = 125 % once, in either order (2.5 XP, half carried): got " + xp(first) + " and " + xp(second));
            helper.runAfterDelay(1, () -> {
                // An ineligible heal (full health) and a refused status cannot raise a damage hit.
                first.setHealth(first.getMaxHealth());
                hit(first, a);
                selfHeal(first);
                b.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), first);
                Zombie c = zombie(helper, 4.5);
                hit(first, c);
                expect(helper, first, 6, "one damage credit of 2, nothing more");
                helper.succeed();
            });
        });
    }
}
