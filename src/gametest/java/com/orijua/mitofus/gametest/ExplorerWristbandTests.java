package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ExplorerWristbandBalance;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.accessory.ExplorerWristband;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.Set;

/**
 * The explorer's wristband (Mitofus-docs#562): worn in the Curios bracelet slot, the first hit on an enemy just separated from its
 * group gives Speed II for 3 s. The tests use the approved numbers with a 1.5-block ally radius, so the whole scene fits the 3x3
 * test area and mobs of the tests next to it never count as a group. Each test runs within one tick: the separation window holds.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ExplorerWristbandTests {
    private static final ExplorerWristbandBalance SMALL = new ExplorerWristbandBalance(2, 3, 10, 1.5, 5);
    private static final ExplorerWristbandBalance SMALL_NO_COOLDOWN = new ExplorerWristbandBalance(2, 3, 0, 1.5, 5);

    private ExplorerWristbandTests() {
    }

    private static Zombie zombie(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 1, z));
        zombie.setSilent(true);
        return zombie;
    }

    private static ServerPlayer wearer(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ExplorerWristband.reset(player);
        CuriosApi.getCuriosInventory(player).orElseThrow()
                .setEquippedCurio("bracelet", 0, new ItemStack(ModItems.EXPLORER_WRISTBAND.get()));
        helper.assertTrue(ExplorerWristband.wears(player), "the wristband should be worn in the bracelet slot");
        return player;
    }

    private static void hit(ServerPlayer player, Zombie victim, float damage) {
        victim.invulnerableTime = 0;
        victim.hurt(player.damageSources().playerAttack(player), damage);
    }

    private static boolean burst(ServerPlayer player) {
        MobEffectInstance speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
        return speed != null && speed.getAmplifier() == 1 && speed.getDuration() == 60;
    }

    private static void run(GameTestHelper helper, ExplorerWristbandBalance balance, Runnable body) {
        ExplorerWristbandBalance.withOverride(balance, body);
        helper.killAllEntitiesOfClass(Zombie.class);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWristbandGoesOnlyInTheBraceletSlot(GameTestHelper helper) {
        ItemStack wristband = new ItemStack(ModItems.EXPLORER_WRISTBAND.get());
        helper.assertTrue(CuriosApi.getItemStackSlots(wristband, helper.getLevel()).keySet().equals(Set.of("bracelet")),
                "the wristband's slots: " + CuriosApi.getItemStackSlots(wristband, helper.getLevel()).keySet());
        helper.assertTrue(CuriosApi.getPlayerSlots(helper.getLevel()).containsKey("bracelet"), "players should have a bracelet slot");
        helper.assertTrue(wristband.getMaxStackSize() == 1, "the wristband should not stack");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hittingAnEnemyJustSeparatedFromItsGroupGivesSpeedTwoForThreeSeconds(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            ServerPlayer plain = TestSupport.fakePlayer(helper);
            Zombie separated = zombie(helper, 0.5, 0.5);
            Zombie ally = zombie(helper, 1.5, 0.5);
            Zombie control = zombie(helper, 2.5, 2.5);
            ExplorerWristband.observeAround(player);
            ally.discard(); // the group breaks up: the enemy now stands alone
            hit(player, separated, 4f);
            helper.assertTrue(burst(player), "the first hit after the separation should give Speed II for 3 s");
            hit(plain, control, 4f);
            helper.assertTrue(separated.getHealth() == control.getHealth(),
                    "damage is unchanged: " + separated.getHealth() + " vs " + control.getHealth());
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anEnemyThatWasAlwaysAloneGivesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie alone = zombie(helper, 0.5, 0.5);
            ExplorerWristband.observeAround(player);
            hit(player, alone, 4f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "an enemy that was always alone gives nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hittingAnEnemyStillInItsGroupGivesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie grouped = zombie(helper, 0.5, 0.5);
            zombie(helper, 1.5, 0.5);
            ExplorerWristband.observeAround(player);
            hit(player, grouped, 4f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "an enemy with an ally near it gives nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aKillGivesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie separated = zombie(helper, 0.5, 0.5);
            Zombie ally = zombie(helper, 1.5, 0.5);
            ExplorerWristband.observeAround(player);
            ally.discard();
            hit(player, separated, 1_000f);
            helper.assertTrue(separated.isDeadOrDying(), "the hit should kill");
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "a kill gives nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWristbandInTheHotbarDoesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            ExplorerWristband.reset(player);
            player.getInventory().setItem(0, new ItemStack(ModItems.EXPLORER_WRISTBAND.get()));
            helper.assertFalse(ExplorerWristband.wears(player), "in the hotbar the wristband is not worn");
            Zombie separated = zombie(helper, 0.5, 0.5);
            Zombie ally = zombie(helper, 1.5, 0.5);
            ExplorerWristband.observeAround(player);
            ally.discard();
            hit(player, separated, 4f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "in the hotbar the wristband does nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSecondHitOnTheSameSeparatedEnemyDoesNotRetrigger(GameTestHelper helper) {
        run(helper, SMALL_NO_COOLDOWN, () -> {
            ServerPlayer player = wearer(helper);
            Zombie separated = zombie(helper, 0.5, 0.5);
            Zombie ally = zombie(helper, 1.5, 0.5);
            ExplorerWristband.observeAround(player);
            ally.discard();
            hit(player, separated, 2f);
            helper.assertTrue(burst(player), "the first hit gives the burst");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            ExplorerWristband.observeAround(player);
            hit(player, separated, 2f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "the same enemy does not retrigger, even with no cooldown");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hitsInsideTheCooldownDoNotRetrigger(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie first = zombie(helper, 0.5, 0.5);
            Zombie firstAlly = zombie(helper, 1.5, 0.5);
            Zombie second = zombie(helper, 2.5, 2.5);
            Zombie secondAlly = zombie(helper, 2.5, 1.5);
            ExplorerWristband.observeAround(player);
            firstAlly.discard();
            secondAlly.discard();
            hit(player, first, 2f);
            helper.assertTrue(burst(player), "the first separation gives the burst");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            hit(player, second, 2f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "another separated enemy inside the 10 s cooldown gives nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anEnemyRetriggersAfterRejoiningAGroupAndSeparatingAgain(GameTestHelper helper) {
        run(helper, SMALL_NO_COOLDOWN, () -> {
            ServerPlayer player = wearer(helper);
            Zombie separated = zombie(helper, 0.5, 0.5);
            Zombie ally = zombie(helper, 1.5, 0.5);
            ExplorerWristband.observeAround(player);
            ally.discard();
            hit(player, separated, 2f);
            helper.assertTrue(burst(player), "the first separation gives the burst");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            Zombie rejoined = zombie(helper, 0.5, 1.5); // it rejoins a group
            ExplorerWristband.observeAround(player);
            rejoined.discard(); // and is separated again
            hit(player, separated, 2f);
            helper.assertTrue(burst(player), "after rejoining a group and separating again, the enemy retriggers");
        });
    }
}
