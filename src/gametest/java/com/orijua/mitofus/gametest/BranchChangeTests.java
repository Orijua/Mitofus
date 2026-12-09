package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.effect.ActiveTraits;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.vrhelmet.CombatClock;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Changing the branch of a slot at the village chief: dormant branches, the price and what is learned or forgotten. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BranchChangeTests {
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation MAGE = Mitofus.id("mage");
    private static final ResourceLocation ARCHER = Mitofus.id("archer");
    private static final ResourceLocation CLERIC = Mitofus.id("cleric");

    private BranchChangeTests() {
    }

    private static PlayerClasses classes(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_CLASSES);
    }

    private static ServerPlayer playerWithSword(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ProgressionService.set(player, ProgressionService.get(player).withProgress(50, 0, 0));
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.chooseClass(player, 1, MAGE);
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theFirstChangeOfASlotIsFreeAndTheOldBranchSleepsWithItsProgress(GameTestHelper helper) {
        ServerPlayer player = playerWithSword(helper);
        ClassService.setClassLevel(player, 0, 30);
        helper.assertTrue(ClassService.changeBranch(player, 0, ARCHER), "the first change is free: the purse is empty");
        helper.assertTrue(classes(player).slot(0).orElseThrow().classId().equals(ARCHER), "the archer is in slot 1");
        ClassSlot sleeping = classes(player).dormant(SWORD).orElseThrow();
        helper.assertTrue(sleeping.classLevel() == 30, "the swordsman keeps level 30: " + sleeping);
        helper.assertTrue(!classes(player).hasClass(SWORD), "a dormant branch is not held");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDormantBranchGivesNoSkillsOrPassivesAndGetsThemBack(GameTestHelper helper) {
        ServerPlayer player = playerWithSword(helper);
        helper.assertTrue(SkillService.get(player).knows(Mitofus.id("heavy_strike")), "the swordsman skill is known");
        var tough = com.orijua.mitofus.core.registry.Definitions.get(player.level(), com.orijua.mitofus.core.registry.ModDatapackRegistries.PASSIVE,
                Mitofus.id("tough_skin")).orElseThrow();
        ClassService.changeBranch(player, 0, ARCHER);
        helper.assertFalse(SkillService.get(player).knows(Mitofus.id("heavy_strike")), "a sleeping branch teaches nothing");
        helper.assertFalse(ActiveTraits.active(player).stream().anyMatch(p -> p.equals(tough)), "the swordsman passive is off");
        Wallet.add(player, Money.iron(5));
        helper.assertTrue(ClassService.changeBranch(player, 0, SWORD), "the second change costs 1 gold and the purse has 5");
        helper.assertTrue(SkillService.get(player).knows(Mitofus.id("heavy_strike")), "the skill is back");
        helper.assertTrue(classes(player).dormant(ARCHER).isPresent(), "the archer sleeps now");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theSecondChangeOfASlotCostsOneGoldCoin(GameTestHelper helper) {
        ServerPlayer player = playerWithSword(helper);
        helper.assertTrue(ClassService.changeBranch(player, 0, ARCHER), "free");
        helper.assertFalse(ClassService.changeBranch(player, 0, CLERIC), "no coins: refused");
        helper.assertTrue(classes(player).slot(0).orElseThrow().classId().equals(ARCHER), "nothing changed");
        Wallet.add(player, Money.iron(3));
        helper.assertTrue(ClassService.changeBranch(player, 0, CLERIC), "now it can pay");
        helper.assertTrue(Wallet.balance(player) == Money.iron(2), "1 gold was charged: " + Wallet.balance(player));
        helper.assertTrue(ClassService.changeBranch(player, 1, ARCHER), "slot 2 still has its free change (the archer comes back from sleep)");
        helper.assertTrue(Wallet.balance(player) == Money.iron(2), "and it was free");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBranchHeldInAnotherSlotOrAnEmptyOrClosedSlotIsRefused(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(player, 0, SWORD);
        helper.assertFalse(ClassService.changeBranch(player, 1, ARCHER), "slot 2 is closed at level 1");
        ProgressionService.set(player, ProgressionService.get(player).withProgress(20, 0, 0));
        helper.assertFalse(ClassService.changeBranch(player, 1, ARCHER), "slot 2 is empty: choose instead");
        ClassService.chooseClass(player, 1, MAGE);
        helper.assertFalse(ClassService.changeBranch(player, 0, MAGE), "the mage is in slot 2");
        helper.assertFalse(ClassService.changeBranch(player, 0, SWORD), "the same branch");
        helper.assertTrue(classes(player).dormantBranches().isEmpty(), "nothing slept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theGradeStaysWithTheBranchThatLeft(GameTestHelper helper) {
        ServerPlayer player = playerWithSword(helper);
        player.setData(ModAttachments.PLAYER_CLASSES, classes(player).withSlot(classes(player).slot(0).orElseThrow().withGrade(ClassGrade.ADEPT)));
        ClassService.changeBranch(player, 0, ARCHER);
        helper.assertTrue(classes(player).slot(0).orElseThrow().grade() == ClassGrade.APPRENTICE, "the new branch starts as apprentice");
        helper.assertTrue(classes(player).dormant(SWORD).orElseThrow().grade() == ClassGrade.ADEPT, "the sleeping one keeps its grade");
        helper.succeed();
    }

    /** A hit dealt or taken, as LivingEntity.hurt reports it once the damage lands. */
    private static void hit(GameTestHelper helper, ServerPlayer player, boolean dealt) {
        net.minecraft.world.entity.monster.Zombie zombie = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 2, 1, 2);
        net.minecraft.world.entity.LivingEntity victim = dealt ? zombie : player;
        var source = dealt ? player.damageSources().playerAttack(player) : player.damageSources().mobAttack(zombie);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(victim,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(source, 1f)));
        zombie.discard();
    }

    private static void lastHitTicksAgo(ServerPlayer player, int ticks) {
        CombatClock.mark(player, player.server.getTickCount() - ticks);
    }

    /**
     * A change is refused within 3 seconds (60 ticks) of a hit dealt or taken and goes through from 60 ticks on. A refusal keeps the
     * slot, the purse, the free change and the dormant branch; a paid change then charges exactly the 1 gold coin shown.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void aChangeWaitsThreeSecondsAfterCombatAndARefusalChangesNothing(GameTestHelper helper) {
        ServerPlayer player = playerWithSword(helper);
        ClassService.setClassLevel(player, 0, 30);
        try {
            for (boolean dealt : new boolean[] {true, false}) {
                CombatClock.forget(player);
                hit(helper, player, dealt);
                PlayerClasses before = classes(player);
                helper.assertFalse(ClassService.changeBranch(player, 0, ARCHER), (dealt ? "a hit dealt" : "a hit taken") + " just now: refused");
                helper.assertTrue(classes(player).equals(before), "a refusal changes no slot, free change or dormant branch");
            }
            lastHitTicksAgo(player, 59);
            helper.assertFalse(ClassService.changeBranch(player, 0, ARCHER), "59 ticks after the last hit: still refused");
            lastHitTicksAgo(player, 60);
            helper.assertTrue(ClassService.changeBranch(player, 0, ARCHER), "60 ticks after: the first change goes through, free");
            helper.assertTrue(Wallet.balance(player) == 0, "it was free");

            Wallet.add(player, Money.iron(3));
            hit(helper, player, true);
            PlayerClasses paidBefore = classes(player);
            helper.assertFalse(ClassService.changeBranch(player, 0, SWORD), "in combat: the paid change is refused");
            helper.assertTrue(Wallet.balance(player) == Money.iron(3), "and nothing is charged: " + Wallet.balance(player));
            helper.assertTrue(classes(player).equals(paidBefore), "and the archer stays with the swordsman asleep");
            lastHitTicksAgo(player, 60);
            helper.assertTrue(ClassService.changeBranch(player, 0, SWORD), "out of combat it goes through");
            helper.assertTrue(Wallet.balance(player) == Money.iron(2), "exactly 1 gold coin was charged: " + Wallet.balance(player));
            helper.assertTrue(classes(player).slot(0).orElseThrow().classLevel() == 30, "the swordsman comes back at level 30");
        } finally {
            CombatClock.forget(player);
        }
        helper.succeed();
    }
}
