package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.region.GuestiaWanderer;
import com.orijua.mitofus.feature.region.Lobishome;
import com.orijua.mitofus.feature.region.RegionSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** The region mobs of the northern plateau (#403). */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class RegionMobTests {
    private RegionMobTests() {
    }

    /** A Güestia Wanderer is always grown, carries a candle, does not burn, slows what it hits and fades leaving nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void guestiaWandererSlowsAndFades(GameTestHelper helper) {
        GuestiaWanderer wanderer = helper.spawnWithNoFreeWill(ModEntities.GUESTIA_WANDERER.get(), 1, 1, 1);
        EventHooks.finalizeMobSpawn(wanderer, helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(wanderer.blockPosition()),
                MobSpawnType.NATURAL, null);
        helper.assertFalse(wanderer.isBaby(), "never a baby");
        helper.assertTrue(wanderer.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.CANDLE), "it carries a candle");
        helper.assertTrue(MobLevelService.get(wanderer).isLeveled(), "a hostile mob: it gets a level");

        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 1, 1, 2);
        helper.assertTrue(wanderer.doHurtTarget(pig), "the hit lands");
        helper.assertTrue(pig.hasEffect(ModEffects.SLOWED), "its hit slows with the Mitofus status, not vanilla Slowness");

        wanderer.setRemainingFireTicks(0);
        helper.assertFalse(wanderer.isOnFire(), "it does not burn");
        wanderer.fade(helper.getLevel());
        helper.assertTrue(wanderer.isRemoved(), "at dawn it fades");
        pig.discard();
        helper.succeed();
    }

    /** A Lobishome is a hostile, levelled and typed wolf that cannot be tamed or fed. */
    @GameTest(template = TestSupport.EMPTY)
    public static void lobishomeIsAnUntameableHunter(GameTestHelper helper) {
        Lobishome wolf = helper.spawnWithNoFreeWill(ModEntities.LOBISHOME.get(), 1, 1, 1);
        helper.assertTrue(wolf instanceof Enemy, "it counts as a hostile mob");
        MobLevelService.assign(wolf, new MobLevel(4, false, Optional.of(Mitofus.id("earth"))), MobBalance.DEFAULT);
        helper.assertTrue(MobLevelService.get(wolf).element().equals(Optional.of(Mitofus.id("earth"))), "it keeps its element");
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 16));
        for (int i = 0; i < 16; i++) {
            wolf.mobInteract(player, InteractionHand.MAIN_HAND);
        }
        helper.assertFalse(wolf.isTame(), "bones do not tame it");
        helper.assertFalse(wolf.isFood(new ItemStack(Items.BEEF)), "it cannot be fed");
        TestSupport.assertClose(helper, 1.3, wolf.getScale(), "1.3 times a wolf");
        wolf.discard();
        helper.succeed();
    }

    /** It roars when it sees a prey, not again at once if it loses it for a moment, and each blow has its sound. */
    @GameTest(template = TestSupport.EMPTY)
    public static void lobishomeRoarsAtItsPreyAndSoundsItsBlows(GameTestHelper helper) {
        Lobishome wolf = helper.spawnWithNoFreeWill(ModEntities.LOBISHOME.get(), 1, 1, 1);
        Pig prey = helper.spawnWithNoFreeWill(EntityType.PIG, 2, 1, 1);
        List<SoundEvent> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() == wolf.level() && event.getPosition().distanceToSqr(wolf.position()) < 0.01 && event.getSound() != null) {
                heard.add(event.getSound().value());
            }
        };
        NeoForge.EVENT_BUS.addListener(listener);
        try {
            wolf.setTarget(prey);
            wolf.tick();
            helper.assertTrue(Collections.frequency(heard, SoundEvents.RAVAGER_ROAR) == 1, "it roars at a new prey");
            wolf.setTarget(null);
            wolf.tick();
            wolf.setTarget(prey);
            wolf.tick();
            helper.assertTrue(Collections.frequency(heard, SoundEvents.RAVAGER_ROAR) == 1, "it does not roar again so soon");
            wolf.swing(InteractionHand.MAIN_HAND);
            wolf.swing(InteractionHand.MAIN_HAND);
            helper.assertTrue(Collections.frequency(heard, SoundEvents.RAVAGER_ATTACK) == 2, "one sound for each blow");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        wolf.discard();
        prey.discard();
        helper.succeed();
    }

    /** Outside Mitofus a region mob never appears by itself; an egg or a command still places it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void regionMobsSpawnOnlyInMitofus(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.assertFalse(RegionSpawns.canSpawn(ModEntities.LOBISHOME.get(), helper.getLevel(), MobSpawnType.NATURAL, pos,
                helper.getLevel().getRandom()), "no natural spawn outside Mitofus");
        helper.assertTrue(RegionSpawns.canSpawn(ModEntities.GUESTIA_WANDERER.get(), helper.getLevel(), MobSpawnType.SPAWN_EGG, pos,
                helper.getLevel().getRandom()), "an egg works anywhere");
        helper.succeed();
    }
}
