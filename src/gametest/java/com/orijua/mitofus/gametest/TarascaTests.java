package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.TarascaBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.mob.BossRising;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.mob.Tarasca;
import com.orijua.mitofus.feature.mob.TarascaRising;
import com.orijua.mitofus.feature.world.TarascaHollow;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** La Tarasca (#403): her phases, shell, charge, rubble, hollow and reward. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class TarascaTests {
    private static final TarascaBalance T = TarascaBalance.DEFAULT;

    private TarascaTests() {
    }

    private static Tarasca spawnBoss(GameTestHelper helper) {
        Tarasca boss = ModEntities.TARASCA.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), MobSpawnType.SPAWN_EGG);
        helper.assertTrue(boss != null, "La Tarasca should spawn");
        return boss;
    }

    private static void hitTo(Tarasca boss, double fraction) {
        boss.invulnerableTime = 0;
        boss.setHealth((float) (boss.getMaxHealth() * fraction));
        boss.hurt(boss.damageSources().generic(), 0.0f);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void tarascaKeepsHerFixedStrength(GameTestHelper helper) {
        Tarasca boss = spawnBoss(helper);
        helper.assertFalse(MobLevelService.get(boss).isLeveled(), "a boss never gets a random mob level");
        helper.assertTrue(boss.getMaxHealth() == 220.0f, "220 max health, got " + boss.getMaxHealth());
        TestSupport.assertClose(helper, 12.0, boss.getAttributeValue(Attributes.ARMOR), "12 armor");
        helper.assertTrue(boss.element().equals(Optional.of(Mitofus.id("earth"))), "her fixed type is Earth");
        helper.assertTrue(boss.phase() == 1 && boss.state() == Tarasca.State.WALK, "starts walking, phase one");
        boss.discard();
        helper.succeed();
    }

    /** Phase two at 66 %, phase three at 33 % with more speed; a full heal calms her back to phase one. */
    @GameTest(template = TestSupport.EMPTY)
    public static void phasesChangeAndPhaseThreeIsFaster(GameTestHelper helper) {
        Tarasca boss = spawnBoss(helper);
        double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        hitTo(boss, T.phaseTwoHealth() + 0.01);
        helper.assertTrue(boss.phase() == 1, "above 66 % she stays in phase one");
        hitTo(boss, T.phaseTwoHealth());
        helper.assertTrue(boss.phase() == 2, "phase two at 66 %");
        TestSupport.assertClose(helper, speed, boss.getAttributeValue(Attributes.MOVEMENT_SPEED), "no extra speed in phase two");
        hitTo(boss, T.phaseThreeHealth());
        helper.assertTrue(boss.phase() == 3, "phase three at 33 %");
        TestSupport.assertClose(helper, speed * (1 + T.phaseThreeSpeedBonus()), boss.getAttributeValue(Attributes.MOVEMENT_SPEED), "faster when enraged");
        CompoundTag saved = boss.saveWithoutId(new CompoundTag());
        Tarasca reloaded = ModEntities.TARASCA.get().create(helper.getLevel());
        reloaded.load(saved);
        helper.assertTrue(reloaded.phase() == 3, "the phase is saved");
        TestSupport.assertClose(helper, speed * (1 + T.phaseThreeSpeedBonus()), reloaded.getAttributeValue(Attributes.MOVEMENT_SPEED), "and her speed");
        boss.discard();
        helper.succeed();
    }

    /** Rolling in her shell she takes no damage; dazed after a charge she takes 150 %. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShellBlocksAndTheDazeOpensHerUp(GameTestHelper helper) {
        Tarasca boss = spawnBoss(helper);
        boss.startRoll(T);
        helper.assertTrue(boss.inShell(), "rolling in her shell");
        float full = boss.getHealth();
        helper.assertFalse(boss.hurt(boss.damageSources().magic(), 10.0f), "a blow on the shell does nothing");
        TestSupport.assertClose(helper, full, boss.getHealth(), "no damage in the shell");

        boss.endMove(T);
        helper.assertTrue(boss.isDazed(), "dazed once the roll ends");
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().magic(), 10.0f);
        TestSupport.assertClose(helper, full - 10.0f * T.dazedDamageTaken(), boss.getHealth(), "150 % while dazed");
        boss.discard();
        helper.succeed();
    }

    /** She paws for the windup, charges, and once the charge ends she is dazed. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200)
    public static void theChargeIsWarnedAndEndsInADaze(GameTestHelper helper) {
        Tarasca boss = spawnBoss(helper);
        boss.setNoAi(false);
        boss.startWindup(T);
        helper.assertTrue(boss.state() == Tarasca.State.WINDUP, "pawing first");
        helper.runAfterDelay(T.charge().windupTicks() + 2, () -> {
            helper.assertTrue(boss.state() == Tarasca.State.CHARGE || boss.state() == Tarasca.State.DAZED,
                    "then she charges (or already hit the wall): " + boss.state());
            helper.succeedWhen(() -> {
                helper.assertTrue(boss.isDazed(), "the charge ends in a daze: " + boss.state());
                boss.discard();
            });
        });
    }

    private static void raise(ServerPlayer player, Item shield) {
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(shield));
        player.startUsingItem(InteractionHand.OFF_HAND);
        int remaining = ObfuscationReflectionHelper.getPrivateValue(LivingEntity.class, player, "useItemRemaining");
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, remaining - 10, "useItemRemaining");
    }

    /** A charge throws a player back, even behind a plain shield; behind the Tarasca Shell they stand firm. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theChargeThrowsBackButTheShellStandsFirm(GameTestHelper helper) {
        Tarasca boss = spawnBoss(helper);
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.moveTo(boss.getX() + 3, boss.getY(), boss.getZ());
        boss.startCharge(T, player);
        boss.strike(player, T.charge().damage(), T.charge().knockback());
        helper.assertTrue(player.getDeltaMovement().x > 0.3, "thrown back away from her: " + player.getDeltaMovement());

        player.setDeltaMovement(Vec3.ZERO);
        raise(player, Items.SHIELD);
        helper.assertTrue(player.isBlocking(), "a plain shield raised");
        boss.strike(player, T.charge().damage(), T.charge().knockback());
        helper.assertTrue(player.getDeltaMovement().x > 0.3, "a plain shield does not stop the throw: " + player.getDeltaMovement());

        player.setDeltaMovement(Vec3.ZERO);
        raise(player, ModItems.TARASCA_SHELL.get());
        helper.assertTrue(player.isBlocking(), "the Tarasca Shell raised");
        boss.strike(player, T.charge().damage(), T.charge().knockback());
        TestSupport.assertClose(helper, 0.0, player.getDeltaMovement().length(), "the Tarasca Shell keeps its holder in place");
        player.stopUsingItem();
        boss.discard();
        helper.succeed();
    }

    /** In phase three a charge ends in a ring of rubble: damage and slowness near her, nothing beyond. */
    @GameTest(template = TestSupport.EMPTY)
    public static void rubbleHitsAndSlowsPlayersNearHer(GameTestHelper helper) {
        Tarasca boss = spawnBoss(helper);
        ServerPlayer near = TestSupport.fakePlayer(helper);
        ServerPlayer far = TestSupport.fakePlayer(helper);
        near.moveTo(boss.getX() + 1, boss.getY(), boss.getZ());
        far.moveTo(boss.getX() + T.rubble().radius() + 2, boss.getY(), boss.getZ());
        Map<Player, Float> caught = boss.rubbleAmong(List.of(near, far));
        helper.assertFalse(caught.containsKey(far), "a player beyond the ring is not caught");
        TestSupport.assertClose(helper, T.rubble().damage(), caught.get(near), "rubble damage on a player without form");
        helper.assertTrue(near.hasEffect(ModEffects.SLOWED), "and slowed (Mitofus's slowed, not vanilla Slowness)");
        helper.assertFalse(far.hasEffect(ModEffects.SLOWED), "the far player is not");
        boss.discard();
        helper.succeed();
    }

    private static Marker hollowStone(GameTestHelper helper) {
        Marker stone = EntityType.MARKER.create(helper.getLevel());
        Vec3 middle = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
        stone.moveTo(middle.x, middle.y, middle.z);
        stone.addTag(TarascaHollow.STONE_TAG);
        helper.getLevel().addFreshEntity(stone);
        return stone;
    }

    private static List<Tarasca> bossesNear(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Tarasca.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16));
    }

    private static TarascaBalance withRising(BossBalance.Rising rising) {
        return new TarascaBalance(T.element(), T.phaseTwoHealth(), T.phaseThreeHealth(), T.charge(), T.roll(), T.rubble(),
                T.dazedDamageTaken(), T.phaseThreeSpeedBonus(), T.regenPercent(), T.outOfCombatSeconds(), rising);
    }

    /** By day too, near the hollow's stone: a tremble, then she digs out once, never below level 25; after a defeat the stone rests. */
    @GameTest(template = TestSupport.EMPTY)
    public static void sheDigsOutOfTheHollowByDayAndRestsAfterADefeat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Marker stone = hollowStone(helper);
        TarascaBalance.withOverride(withRising(new BossBalance.Rising(10.0, 0, 1200, 30, 25, 2)), () -> {
            BossRising.tick(TarascaRising.SITE, level, List.of(), false);
            BossRising.tick(TarascaRising.SITE, level, List.of(), false);
            helper.assertTrue(bossesNear(helper).isEmpty(), "no player near: nothing digs out");
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            helper.assertTrue(bossesNear(helper).isEmpty(), "the first check only makes the ground rumble");
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            List<Tarasca> risen = bossesNear(helper);
            helper.assertTrue(risen.size() == 1, "then she digs out by day, once: " + risen.size());
            Tarasca boss = risen.getFirst();
            helper.assertTrue(MobLevelService.get(boss).level() == 25, "never below level 25: " + MobLevelService.get(boss));
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            helper.assertTrue(bossesNear(helper).size() == 1, "one at a time");
            BossRising.defeated(TarascaRising.SITE, level, boss);
            boss.discard();
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            helper.assertTrue(bossesNear(helper).isEmpty(), "the stone rests after a defeat");
        });
        stone.discard();
        helper.succeed();
    }

    /** A risen Tarasca left alone and healed digs back in; one from a spawn egg stays. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRisenTarascaLeftAloneDigsBackIn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Marker stone = hollowStone(helper);
        TarascaBalance.withOverride(withRising(new BossBalance.Rising(10.0, 0, 1200, 30, 25, 2)), () -> {
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            BossRising.tick(TarascaRising.SITE, level, List.of(player), false);
            Tarasca boss = bossesNear(helper).getFirst();
            helper.assertFalse(TarascaRising.sinkIfLeft(boss, 20), "not before the sink time");
            helper.assertTrue(TarascaRising.sinkIfLeft(boss, 30 * 20), "she digs back in after it");
            helper.assertTrue(boss.isRemoved() && BossRising.bossOf(level, stone).isEmpty(), "gone, and the stone is free");
        });
        Tarasca summoned = spawnBoss(helper);
        helper.assertFalse(TarascaRising.sinkIfLeft(summoned, 30 * 20), "a summoned Tarasca stays");
        summoned.discard();
        stone.discard();
        helper.succeed();
    }

    /** Every kill: the Tarasca Shell, one Rare-or-better piece and 3 gold coins. The shell's signature is Steady Guard. */
    @GameTest(template = TestSupport.EMPTY)
    public static void sheAlwaysDropsHerShellARarePieceAndGold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Tarasca boss = spawnBoss(helper);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(boss.getLootTable());
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, boss)
                .withParameter(LootContextParams.ORIGIN, boss.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        for (int i = 0; i < 20; i++) {
            int shells = 0;
            int pieces = 0;
            int gold = 0;
            for (ItemStack stack : table.getRandomItems(params, i)) {
                if (stack.is(ModItems.TARASCA_SHELL.get())) {
                    shells += stack.getCount();
                } else if (stack.is(ModItems.GOLD_COIN.get())) {
                    gold += stack.getCount();
                } else if (EquipmentService.isEquipment(stack)) {
                    pieces++;
                    ItemRating rating = stack.get(ModDataComponents.ITEM_RATING);
                    helper.assertTrue(rating != null && rating.ordinal() >= ItemRating.RARE.ordinal(), "expected Rare or better, got " + rating);
                }
            }
            helper.assertTrue(shells == 1 && pieces == 1 && gold == 3, "shell " + shells + ", pieces " + pieces + ", gold " + gold);
        }
        helper.assertTrue(SignatureDefinition.optionsOf(new ItemStack(ModItems.TARASCA_SHELL.get()))
                .equals(List.of(new RolledOption(Mitofus.id("steady_guard"), 1f))), "the shell's signature is Steady Guard");
        boss.discard();
        helper.succeed();
    }
}
