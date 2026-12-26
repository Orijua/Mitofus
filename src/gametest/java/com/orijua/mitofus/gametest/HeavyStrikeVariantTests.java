package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.SkillBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.skill.CounterWindow;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.talent.SkillVariants;
import com.orijua.mitofus.feature.talent.TalentEffects;
import com.orijua.mitofus.feature.talent.TalentRules;
import com.orijua.mitofus.feature.talent.TalentService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.google.gson.JsonElement;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.minecraft.world.damagesource.DamageSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Heavy Strike pilot: two Blade nodes turn the swordsman's Heavy Strike into a wide frontal sweep or a counter after a
 * real shield block. Both can be owned, one is used at a time, and both share the base skill's cost and cooldown.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class HeavyStrikeVariantTests {
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation ARCHER = Mitofus.id("archer");
    private static final ResourceLocation HEAVY = Mitofus.id("heavy_strike");
    private static final ResourceLocation SWEEP_SKILL = Mitofus.id("heavy_strike_sweep");
    private static final ResourceLocation COUNTER_SKILL = Mitofus.id("heavy_strike_counter");
    private static final ResourceLocation SWEEP = Mitofus.id("sweeping_strike");
    private static final ResourceLocation COUNTER = Mitofus.id("counterblow");
    private static final float MANA = 1000f;

    private HeavyStrikeVariantTests() {
    }

    /** A swordsman with both Heavy Strike nodes before the variants, a sword, Heavy Strike in slot 1 and plenty of mana. */
    private static ServerPlayer swordsman(GameTestHelper helper, ServerPlayer player) {
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.setClassLevel(player, 0, 20);
        for (String node : new String[]{"sharp_edge", "heavy_strike_1", "heavy_strike_2"}) {
            helper.assertTrue(TalentService.buy(player, 0, Mitofus.id(node)) == TalentRules.Buy.OK, node + " is bought");
        }
        SkillService.learn(player, HEAVY);
        SkillService.assign(player, 0, Optional.of(HEAVY));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.setData(ModAttachments.MANA, MANA);
        return player;
    }

    private static ServerPlayer swordsman(GameTestHelper helper) {
        return swordsman(helper, TestSupport.armedPlayer(helper));
    }

    private static ClassSlot slot(ServerPlayer player) {
        return ClassService.classes(player).slot(0).orElseThrow();
    }

    private static Zombie still(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new Vec3(x, 1, z));
        zombie.setNoAi(true);
        return zombie;
    }

    private static float lost(LivingEntity entity) {
        return entity.getMaxHealth() - entity.getHealth();
    }

    private static float manaCost(ServerPlayer player) {
        return TalentEffects.tuning(player, HEAVY).mana(SkillService.definition(player, HEAVY).orElseThrow().manaCost());
    }

    /** Lets the next cast go: no pause between skills and no Heavy Strike cooldown left. */
    private static void ready(ServerPlayer player) {
        player.setData(ModAttachments.PLAYER_SKILLS, SkillService.get(player).withCooldown(HEAVY, 0));
    }

    private static SkillService.Result cast(ServerPlayer player) {
        SkillService.Result[] result = new SkillService.Result[1];
        SkillBalance.withOverride(new SkillBalance(0), () -> result[0] = SkillService.use(player, 0));
        return result[0];
    }

    /** A swordsman with a shield in the off hand, raised long enough to block, looking towards +Z. */
    private static ServerPlayer blocker(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        // A shield blocks only after 5 ticks raised; the server counts them down each tick, which a fake player does not do.
        int raised = player.getUseItem().getUseDuration(player) - 10;
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, raised, "useItemRemaining");
        helper.assertTrue(player.isBlocking(), "the shield is raised");
        return player;
    }

    /**
     * {@code attacker} hits {@code player} with {@code source}, through the same block step LivingEntity.hurt runs: the vanilla
     * check (raised shield, blow from the front, not bypassing shields) and the real shield-block event with every listener.
     * A fake player cannot be hurt, so the call stops there. @return whether the blow was blocked.
     */
    private static boolean hit(ServerPlayer player, DamageSource source) {
        return CommonHooks.onDamageBlock(player, new DamageContainer(source, 3f), player.isDamageSourceBlocked(source)).getBlocked();
    }

    private static boolean hit(ServerPlayer player, LivingEntity attacker) {
        return hit(player, player.damageSources().mobAttack(attacker));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void plainHeavyStrikeIsUnchangedUntilAVariantIsChosen(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        Zombie front = still(helper, 0.5, 2.5);
        Zombie side = still(helper, 2.5, 1.5);
        helper.assertTrue(SkillVariants.active(player, HEAVY).isEmpty(), "no variant without opting in");
        helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "plain Heavy Strike casts");
        helper.assertTrue(lost(front) > 0 && lost(side) == 0, "it hits only the target in front");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void bothVariantsCanBeOwnedButOnlyOneIsUsedAndSwitchingKeepsUnlocks(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        helper.assertTrue(TalentService.buy(player, 0, SWEEP) == TalentRules.Buy.OK, "the sweep is bought");
        helper.assertTrue(SkillVariants.active(player, HEAVY).equals(Optional.of(SWEEP_SKILL)), "buying a variant chooses it");
        helper.assertTrue(TalentService.buy(player, 0, COUNTER) == TalentRules.Buy.OK, "the counter is bought too");
        helper.assertTrue(SkillVariants.active(player, HEAVY).equals(Optional.of(COUNTER_SKILL)), "the newest choice wins");
        int points = TalentRules.pointsAvailable(TalentService.all(player.level()), slot(player));

        TalentService.click(player, 0, SWEEP);
        helper.assertTrue(SkillVariants.active(player, HEAVY).equals(Optional.of(SWEEP_SKILL)), "a click switches to the sweep");
        TalentService.click(player, 0, SWEEP);
        helper.assertTrue(SkillVariants.active(player, HEAVY).isEmpty(), "a click on the one in use goes back to plain Heavy Strike");
        helper.assertTrue(slot(player).talents().contains(SWEEP) && slot(player).talents().contains(COUNTER), "both stay owned");
        helper.assertTrue(TalentRules.pointsAvailable(TalentService.all(player.level()), slot(player)) == points, "switching is free");
        helper.assertFalse(TalentService.toggleVariant(player, 0, Mitofus.id("heavy_strike_1")), "a plain node is not a variant");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void sweepHitsTheGroupInFrontOnceEachButNotBehind(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        Zombie single = still(helper, 0.5, 2.5);
        helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "plain Heavy Strike for comparison");
        float plainHit = lost(single);
        single.discard();

        TalentService.buy(player, 0, SWEEP);
        ready(player);
        Zombie front = still(helper, 0.5, 2.5);
        Zombie side = still(helper, 2.5, 1.5);
        Zombie behind = still(helper, 0.5, -1.5);
        float before = player.getData(ModAttachments.MANA);
        helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "the sweep casts");
        helper.assertTrue(lost(front) > 0 && lost(side) > 0, "it hits the whole group in front, the side one included");
        helper.assertTrue(lost(front) == lost(side), "each enemy is hit once, for the same amount: " + lost(front) + " / " + lost(side));
        helper.assertTrue(lost(behind) == 0, "the one behind is not hit");
        helper.assertTrue(lost(front) < plainHit, "each target takes less than the plain single blow: " + lost(front) + " < " + plainHit);
        helper.assertTrue(before - player.getData(ModAttachments.MANA) == manaCost(player), "it costs what Heavy Strike costs");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void counterWithoutABlockIsRefusedAndCostsNothing(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        TalentService.buy(player, 0, COUNTER);
        Zombie front = still(helper, 0.5, 2.5);
        List<VfxPayload> sent = new ArrayList<>();
        VfxEvents.recording(sent::add, () -> helper.assertTrue(cast(player) == SkillService.Result.CONDITION_UNMET, "no block, no counter"));
        helper.assertTrue(sent.isEmpty(), "a refused counter sends no cue, so no trail and no pose: " + sent);
        helper.assertTrue(player.getData(ModAttachments.MANA) == MANA, "no mana spent");
        helper.assertTrue(SkillService.get(player).cooldownRemaining(HEAVY, player.level().getGameTime()) == 0, "no cooldown started");
        helper.assertTrue(lost(front) == 0, "nobody is hit");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRealBlockedBlowOpensOneCounter(GameTestHelper helper) {
        ServerPlayer player = blocker(helper);
        try {
            TalentService.buy(player, 0, COUNTER);
            Zombie attacker = still(helper, 0.5, 2.0);
            helper.assertTrue(hit(player, attacker), "the shield stopped the blow");
            helper.assertTrue(CounterWindow.attacker(player).filter(attacker::equals).isPresent(), "the block opened a window against the attacker");
            helper.assertTrue(lost(attacker) == 0, "blocking itself never attacks");

            float before = player.getData(ModAttachments.MANA);
            helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "the counter answers the block");
            helper.assertTrue(lost(attacker) > 0, "the attacker is struck");
            helper.assertTrue(before - player.getData(ModAttachments.MANA) == manaCost(player), "it costs what Heavy Strike costs");
            helper.assertTrue(CounterWindow.attacker(player).isEmpty(), "the window is used up");

            ready(player);
            float afterFirst = player.getData(ModAttachments.MANA);
            helper.assertTrue(cast(player) == SkillService.Result.CONDITION_UNMET, "one counter per block, even with the cooldown over");
            helper.assertTrue(player.getData(ModAttachments.MANA) == afterFirst, "the refused second counter costs nothing");
            helper.succeed();
        } finally {
            CounterWindow.close(player);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void blowsTheShieldDoesNotStopOpenNoWindow(GameTestHelper helper) {
        ServerPlayer player = blocker(helper);
        try {
            TalentService.buy(player, 0, COUNTER);
            Zombie behind = still(helper, 0.5, -1.5);
            helper.assertFalse(hit(player, behind), "a plain shield does not stop a blow from behind");
            helper.assertTrue(CounterWindow.attacker(player).isEmpty(), "a blow from behind is not blocked and opens nothing");

            Zombie front = still(helper, 0.5, 2.5);
            Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
            arrow.setOwner(front);
            arrow.setPos(front.getX(), front.getY() + 1, front.getZ());
            helper.assertTrue(hit(player, player.damageSources().arrow(arrow, front)), "the arrow is blocked");
            helper.assertTrue(CounterWindow.attacker(player).isEmpty(), "a blocked arrow is not a melee blow and opens nothing");

            TalentService.click(player, 0, COUNTER); // back to plain Heavy Strike
            hit(player, front);
            helper.assertTrue(CounterWindow.attacker(player).isEmpty(), "without the counter variant a block opens nothing");
            helper.succeed();
        } finally {
            CounterWindow.close(player);
        }
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 100)
    public static void theCounterWindowExpiresAndAnExpiredCounterCostsNothing(GameTestHelper helper) {
        ServerPlayer player = blocker(helper);
        TalentService.buy(player, 0, COUNTER);
        Zombie attacker = still(helper, 0.5, 2.0);
        hit(player, attacker);
        helper.assertTrue(CounterWindow.attacker(player).isPresent(), "the window is open");
        helper.runAfterDelay(31, () -> {
            try {
                helper.assertTrue(CounterWindow.attacker(player).isEmpty(), "after its 30 ticks it is closed");
                helper.assertTrue(cast(player) == SkillService.Result.CONDITION_UNMET, "an expired counter is refused");
                helper.assertTrue(player.getData(ModAttachments.MANA) == MANA, "and costs nothing");
                helper.assertTrue(SkillService.get(player).cooldownRemaining(HEAVY, player.level().getGameTime()) == 0, "nor starts the cooldown");
                helper.succeed();
            } finally {
                CounterWindow.close(player);
            }
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCounterWithNoValidTargetKeepsItsWindow(GameTestHelper helper) {
        TestSupport.loadAround(helper, new BlockPos(0, 1, 2), 7); // the attacker steps 6 blocks away and back
        ServerPlayer player = blocker(helper);
        try {
            TalentService.buy(player, 0, COUNTER);
            Zombie attacker = still(helper, 0.5, 2.0);
            hit(player, attacker);
            attacker.moveTo(attacker.getX(), attacker.getY(), attacker.getZ() + 6); // out of reach
            helper.assertTrue(cast(player) == SkillService.Result.CONDITION_UNMET, "an attacker out of reach cannot be countered");
            helper.assertTrue(player.getData(ModAttachments.MANA) == MANA, "nothing is spent");
            helper.assertTrue(CounterWindow.attacker(player).isPresent(), "and the window stays open until it expires");
            attacker.moveTo(attacker.getX(), attacker.getY(), attacker.getZ() - 6);
            helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "back in reach, the counter lands");
            helper.succeed();
        } finally {
            CounterWindow.close(player);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theCounterHitsOnlyTheBlockedAttackerNotTheEnemyBesideIt(GameTestHelper helper) {
        ServerPlayer player = blocker(helper);
        try {
            TalentService.buy(player, 0, COUNTER);
            Zombie attacker = still(helper, 0.5, 2.0);
            Zombie beside = still(helper, 0.9, 2.6);
            helper.assertTrue(hit(player, attacker), "the attacker's blow is blocked");
            helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "the counter lands");
            helper.assertTrue(lost(attacker) > 0, "the attacker is struck");
            helper.assertTrue(lost(beside) == 0, "the enemy beside it is not");
            helper.succeed();
        } finally {
            CounterWindow.close(player);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCounterOnAnAttackerBehindAWallIsRefusedAndCostsNothing(GameTestHelper helper) {
        ServerPlayer player = blocker(helper);
        try {
            TalentService.buy(player, 0, COUNTER);
            Zombie attacker = still(helper, 0.5, 2.5);
            helper.assertTrue(hit(player, attacker), "the attacker's blow is blocked");
            helper.setBlock(new BlockPos(0, 1, 1), Blocks.STONE);
            helper.setBlock(new BlockPos(0, 2, 1), Blocks.STONE);
            helper.setBlock(new BlockPos(0, 3, 1), Blocks.STONE);
            helper.assertTrue(cast(player) == SkillService.Result.CONDITION_UNMET, "an attacker out of sight cannot be countered");
            helper.assertTrue(player.getData(ModAttachments.MANA) == MANA, "no mana is spent");
            helper.assertTrue(SkillService.get(player).cooldownRemaining(HEAVY, player.level().getGameTime()) == 0, "no cooldown starts");
            helper.assertTrue(lost(attacker) == 0, "the attacker is not hit");
            helper.assertTrue(CounterWindow.attacker(player).isPresent(), "the window stays open until it expires");
            helper.succeed();
        } finally {
            CounterWindow.close(player);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void variantsShareHeavyStrikesCooldownSoSwitchingDoesNotResetIt(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        TalentService.buy(player, 0, SWEEP);
        TalentService.buy(player, 0, COUNTER);
        TalentService.click(player, 0, SWEEP);
        still(helper, 0.5, 2.5);
        helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "the sweep casts");
        long now = player.level().getGameTime();
        long cooldown = SkillService.get(player).cooldownRemaining(HEAVY, now);
        helper.assertTrue(cooldown > 0, "the cooldown is Heavy Strike's");
        TalentService.click(player, 0, SWEEP);
        helper.assertTrue(cast(player) == SkillService.Result.ON_COOLDOWN, "plain Heavy Strike waits for the same cooldown");
        TalentService.click(player, 0, COUNTER);
        helper.assertTrue(cast(player) == SkillService.Result.ON_COOLDOWN, "so does the counter");
        helper.assertTrue(SkillService.get(player).cooldownRemaining(HEAVY, now) == cooldown, "switching did not change it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRefundOrARemovedVariantFallsBackToPlainHeavyStrike(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        TalentService.buy(player, 0, SWEEP);
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
            ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager())
                    .forEach((key, map) -> files.put(key, new HashMap<>(map)));
            files.get(ModDatapackRegistries.SKILL).remove(SWEEP_SKILL);
            ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
            ReloadableDefinitions.reconcile(player);
            helper.assertTrue(SkillVariants.active(player, HEAVY).isEmpty(), "a variant whose skill is gone is not used");
            Zombie side = still(helper, 2.5, 1.5);
            Zombie front = still(helper, 0.5, 2.5);
            helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "Heavy Strike still casts");
            helper.assertTrue(lost(front) > 0 && lost(side) == 0, "as the plain single blow");
            helper.assertTrue(slot(player).variant().equals(Optional.of(SWEEP)), "the choice is kept for when the skill is back");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.assertTrue(SkillVariants.active(player, HEAVY).equals(Optional.of(SWEEP_SKILL)), "with the skill back, the sweep is used again");

        TalentService.refundAll(player);
        helper.assertTrue(slot(player).variant().isEmpty() && SkillVariants.active(player, HEAVY).isEmpty(), "a refund clears the choice");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theChoiceSleepsWithItsBranchAndComesBack(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        TalentService.buy(player, 0, COUNTER);
        ClassService.changeBranch(player, 0, ARCHER);
        helper.assertTrue(SkillVariants.active(player, HEAVY).isEmpty(), "a sleeping branch gives no variant");
        Wallet.add(player, Money.iron(5));
        helper.assertTrue(ClassService.changeBranch(player, 0, SWORD), "the swordsman comes back");
        helper.assertTrue(SkillVariants.active(player, HEAVY).equals(Optional.of(COUNTER_SKILL)), "with its chosen variant");
        helper.assertTrue(slot(player).talents().contains(COUNTER), "and its unlocks");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void oneCountersWindowDoesNotOpenAnothers(GameTestHelper helper) {
        ServerPlayer blocking = blocker(helper);
        try {
            ServerPlayer other = swordsman(helper);
            TalentService.buy(blocking, 0, COUNTER);
            TalentService.buy(other, 0, SWEEP);
            Zombie attacker = still(helper, 0.5, 2.0);
            hit(blocking, attacker);
            helper.assertTrue(CounterWindow.attacker(blocking).isPresent(), "the blocker has a window");
            helper.assertTrue(CounterWindow.attacker(other).isEmpty(), "the other player has none");
            helper.assertTrue(SkillVariants.active(other, HEAVY).equals(Optional.of(SWEEP_SKILL)), "and keeps their own variant");
            TalentService.click(other, 0, SWEEP);
            helper.assertTrue(CounterWindow.attacker(blocking).isPresent(), "another player's switch does not touch the window");
            helper.succeed();
        } finally {
            CounterWindow.close(blocking);
        }
    }

    /** A still zombie about 80 degrees to the right of a caster looking +Z: outside the 140 degree sweep, inside 180. */
    private static Zombie wideSide(GameTestHelper helper) {
        return still(helper, 3.0, 0.95);
    }

    /** Sweeps once with {@code mainHand} and {@code offHand} against a fresh front, wide-side and rear zombie. */
    private static float[] sweep(GameTestHelper helper, ServerPlayer player, ItemStack mainHand, ItemStack offHand) {
        player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        player.setItemInHand(InteractionHand.OFF_HAND, offHand);
        ready(player);
        player.setData(ModAttachments.MANA, MANA);
        Zombie front = still(helper, 0.5, 2.5);
        Zombie wide = wideSide(helper);
        Zombie behind = still(helper, 0.5, -1.5);
        helper.assertTrue(cast(player) == SkillService.Result.SUCCESS, "the cast goes off with " + mainHand);
        float[] result = {lost(front), lost(wide), lost(behind), MANA - player.getData(ModAttachments.MANA),
                SkillService.get(player).cooldownRemaining(HEAVY, player.level().getGameTime())};
        front.discard();
        wide.discard();
        behind.discard();
        return result;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theGreatswordWidensOnlyTheSweepAndOnlyInTheMainHand(GameTestHelper helper) {
        ServerPlayer player = swordsman(helper);
        TalentService.buy(player, 0, SWEEP);
        ItemStack greatsword = new ItemStack(ModItems.MESNADERO_GREATSWORD.get());

        float[] sword = sweep(helper, player, new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY);
        helper.assertTrue(sword[0] > 0 && sword[1] == 0, "a normal sword keeps the 140 degree arc");

        float[] wide = sweep(helper, player, greatsword.copy(), ItemStack.EMPTY);
        helper.assertTrue(wide[0] > 0 && wide[1] > 0, "the greatsword's sweep reaches the wide side too");
        helper.assertTrue(wide[2] == 0, "but never behind");
        helper.assertTrue(wide[0] == sword[0] && wide[1] == wide[0], "no extra damage, each target once: " + wide[0] + " / " + wide[1] + " / " + sword[0]);
        helper.assertTrue(wide[3] == sword[3] && wide[3] == manaCost(player), "same mana: " + wide[3] + " / " + sword[3]);
        helper.assertTrue(wide[4] == sword[4], "same cooldown: " + wide[4] + " / " + sword[4]);

        float[] offHand = sweep(helper, player, new ItemStack(Items.IRON_SWORD), greatsword.copy());
        helper.assertTrue(offHand[0] > 0 && offHand[1] == 0, "in the off hand the greatsword widens nothing");

        TalentService.click(player, 0, SWEEP); // back to plain Heavy Strike
        float[] plain = sweep(helper, player, greatsword.copy(), ItemStack.EMPTY);
        helper.assertTrue(plain[0] > 0 && plain[1] == 0, "plain Heavy Strike is not widened by the greatsword");
        helper.succeed();
    }
}
