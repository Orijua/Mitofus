package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.ExplorerWristbandBalance;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.accessory.ExplorerWristband;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.Set;

/**
 * The explorer's wristband: worn in the Curios bracelet slot, an enemy's hit on a surrounded wearer gives
 * Speed II for 3 s. The tests use the approved numbers with a 1.5-block radius, so the whole scene fits the 3x3 test area and
 * mobs of the tests next to it are never counted; the shipped 6 blocks are covered by the unit test. The wearer stands at
 * (0.5, 0.5). Each test runs within one tick.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ExplorerWristbandTests {
    private static final ExplorerWristbandBalance SMALL = new ExplorerWristbandBalance(2, 3, 10, 1.5, 2);
    private static final ExplorerWristbandBalance SMALL_NO_COOLDOWN = new ExplorerWristbandBalance(2, 3, 0, 1.5, 2);

    private ExplorerWristbandTests() {
    }

    private static Zombie zombie(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 1, z));
        zombie.setSilent(true);
        return zombie;
    }

    private static ServerPlayer wearer(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        CuriosApi.getCuriosInventory(player).orElseThrow()
                .setEquippedCurio("bracelet", 0, new ItemStack(ModItems.EXPLORER_WRISTBAND.get()));
        helper.assertTrue(ExplorerWristband.wears(player), "the wristband should be worn in the bracelet slot");
        return player;
    }

    /** Posts the "damage applied" event (a fake player cannot really be hurt) and returns the damage after every listener. */
    private static float hurt(ServerPlayer player, DamageSource source, float amount) {
        DamageContainer damage = new DamageContainer(source, amount);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, damage));
        return damage.getNewDamage();
    }

    private static float hurtBy(ServerPlayer player, Zombie attacker, float amount) {
        return hurt(player, player.damageSources().mobAttack(attacker), amount);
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
    public static void anEnemyHurtingASurroundedWearerGivesSpeedTwoForThreeSeconds(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 0.5, 1.5);
            hurtBy(player, attacker, 2f);
            helper.assertTrue(burst(player), "hurt with 2 hostile mobs near, the wearer should get Speed II for 3 s");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void damageIsUnchangedInBothDirections(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            ServerPlayer plain = TestSupport.fakePlayer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            Zombie other = zombie(helper, 0.5, 1.5);
            float health = player.getHealth();
            helper.assertTrue(hurtBy(player, attacker, 2f) == 2f && player.getHealth() == health, "the wearer takes the same damage");
            helper.assertTrue(burst(player), "the burst is active");
            attacker.hurt(player.damageSources().playerAttack(player), 4f);
            other.hurt(plain.damageSources().playerAttack(plain), 4f);
            helper.assertTrue(attacker.getHealth() < attacker.getMaxHealth() && attacker.getHealth() == other.getHealth(),
                    "the wearer deals the same damage: " + attacker.getHealth() + " vs " + other.getHealth());
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void oneHostileMobIsNotEnough(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 2.5, 2.5); // outside the radius
            hurtBy(player, attacker, 2f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "a second hostile mob out of the radius does not count");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void peacefulMobsDoNotCount(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(0.5, 1, 1.5));
            hurtBy(player, attacker, 2f);
            helper.killAllEntitiesOfClass(Pig.class);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "a peaceful animal does not count as hostile");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void damageThatNoEnemyDealsGivesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 0.5, 1.5);
            hurt(player, player.damageSources().fall(), 2f);
            hurt(player, player.damageSources().playerAttack(TestSupport.fakePlayer(helper)), 2f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "a fall or another player gives nothing");
            hurtBy(player, attacker, 0f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "a hit that deals no damage gives nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hittingEnemiesGivesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 0.5, 1.5);
            attacker.hurt(player.damageSources().playerAttack(player), 4f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "the wearer's own hits give nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theWristbandInTheHotbarDoesNothing(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.getInventory().setItem(0, new ItemStack(ModItems.EXPLORER_WRISTBAND.get()));
            helper.assertFalse(ExplorerWristband.wears(player), "in the hotbar the wristband is not worn");
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 0.5, 1.5);
            hurtBy(player, attacker, 2f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "in the hotbar the wristband does nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hitsInsideTheCooldownDoNotRetrigger(GameTestHelper helper) {
        run(helper, SMALL, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 0.5, 1.5);
            hurtBy(player, attacker, 2f);
            helper.assertTrue(burst(player), "the first hit gives the burst");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            hurtBy(player, attacker, 2f);
            helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "another hit inside the 10 s cooldown gives nothing");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aHitAfterTheCooldownRetriggers(GameTestHelper helper) {
        run(helper, SMALL_NO_COOLDOWN, () -> {
            ServerPlayer player = wearer(helper);
            Zombie attacker = zombie(helper, 1.5, 0.5);
            zombie(helper, 0.5, 1.5);
            hurtBy(player, attacker, 2f);
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            hurtBy(player, attacker, 2f);
            helper.assertTrue(burst(player), "with the cooldown over, the next hit gives the burst again");
        });
    }
}
