package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.talent.TalentScrollItem;
import com.orijua.mitofus.feature.talent.TalentService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The one free attribute respec (K, Profile), the paid respec scroll after it, and the Talent Scroll refunding one equipped branch. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class RespecTests {
    private static final ResourceLocation SWORD = Mitofus.id("swordsman");
    private static final ResourceLocation ARCHER = Mitofus.id("archer");
    private static final ResourceLocation MAGE = Mitofus.id("mage");
    private static final ResourceLocation CLERIC = Mitofus.id("cleric");

    private RespecTests() {
    }

    /** Level 10 with 13 XP, 6 points spent (3 strength, 2 agility, 1 dexterity) and a swordsman with one talent bought. */
    private static ServerPlayer invested(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ProgressionService.set(player, ProgressionService.get(player).withProgress(10, 13, 10));
        ProgressionService.allocatePoints(player, List.of(3, 0, 2, 0, 1));
        ClassService.chooseClass(player, 0, SWORD);
        TalentService.buy(player, 0, Mitofus.id("sharp_edge"));
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theFreeRespecReturnsEveryAttributePointOnceAndKeepsTheRest(GameTestHelper helper) {
        ServerPlayer player = invested(helper);
        PlayerStats before = ProgressionService.get(player);
        helper.assertTrue(before.investedPoints() == 6 && before.freePoints() == 4, "6 invested, 4 free: " + before);
        PlayerClasses classes = player.getData(ModAttachments.PLAYER_CLASSES);
        helper.assertTrue(ProgressionService.freeRespec(player) == ProgressionService.FreeRespec.DONE, "the first free respec works");
        PlayerStats after = ProgressionService.get(player);
        helper.assertTrue(after.investedPoints() == 0 && after.freePoints() == 10, "every point is free again: " + after);
        helper.assertTrue(after.level() == 10 && after.xp() == 13 && after.smithingXp() == before.smithingXp(), "level and XP are kept: " + after);
        helper.assertTrue(after.freeRespecUsed(), "the free respec is spent");
        helper.assertTrue(player.getData(ModAttachments.PLAYER_CLASSES).equals(classes), "talents, branches and grades are untouched");

        ProgressionService.allocatePoints(player, List.of(5, 0, 0, 0, 0));
        PlayerStats spentAgain = ProgressionService.get(player);
        helper.assertTrue(ProgressionService.freeRespec(player) == ProgressionService.FreeRespec.ALREADY_USED, "a repeated request is refused");
        helper.assertTrue(ProgressionService.get(player).equals(spentAgain), "and changes nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anEmptyFreeRespecIsNotSpent(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        PlayerStats before = ProgressionService.get(player);
        helper.assertTrue(ProgressionService.freeRespec(player) == ProgressionService.FreeRespec.NOTHING_INVESTED, "nothing to refund");
        helper.assertTrue(ProgressionService.get(player).equals(before) && !before.freeRespecUsed(), "the free respec is still there");
        ProgressionService.allocatePoints(player, List.of(1, 0, 0, 0, 0));
        helper.assertTrue(ProgressionService.freeRespec(player) == ProgressionService.FreeRespec.DONE, "it works once points are invested");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void afterTheFreeRespecThePaidRespecUsesOneInventoryScroll(GameTestHelper helper) {
        ServerPlayer player = invested(helper);
        ProgressionService.freeRespec(player);
        helper.assertTrue(ProgressionService.paidRespec(player) == ProgressionService.PaidRespec.NOTHING_INVESTED, "nothing invested: refused");
        ProgressionService.allocatePoints(player, List.of(0, 4, 0, 0, 0));
        helper.assertTrue(ProgressionService.paidRespec(player) == ProgressionService.PaidRespec.NO_SCROLL, "no scroll: refused");
        helper.assertTrue(ProgressionService.get(player).investedPoints() == 4, "and nothing is refunded");
        player.getInventory().add(new ItemStack(ModItems.RESPEC_SCROLL.get(), 2));
        helper.assertTrue(ProgressionService.paidRespec(player) == ProgressionService.PaidRespec.DONE, "a scroll in the inventory pays");
        helper.assertTrue(player.getInventory().countItem(ModItems.RESPEC_SCROLL.get()) == 1, "one scroll is used");
        helper.assertTrue(ProgressionService.get(player).investedPoints() == 0 && ProgressionService.get(player).freePoints() == 10,
                "and returns the points: " + ProgressionService.get(player));
        helper.assertTrue(ProgressionService.get(player).freeRespecUsed(), "the free respec stays spent");
        helper.assertTrue(ProgressionService.paidRespec(player) == ProgressionService.PaidRespec.NOTHING_INVESTED && player.getInventory().countItem(ModItems.RESPEC_SCROLL.get()) == 1,
                "an empty paid request keeps the scroll");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void thePaidRespecDoesNotSpendTheFreeRespecAndRightClickDoesNothing(GameTestHelper helper) {
        ServerPlayer player = invested(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RESPEC_SCROLL.get(), 2));
        ModItems.RESPEC_SCROLL.get().use(player.level(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().getCount() == 2 && ProgressionService.get(player).investedPoints() > 0, "right-click changes nothing");
        helper.assertTrue(ProgressionService.paidRespec(player) == ProgressionService.PaidRespec.DONE, "the paid respec works");
        helper.assertFalse(ProgressionService.get(player).freeRespecUsed(), "the free respec is a separate action and stays available");
        helper.succeed();
    }

    /**
     * Level 50: swordsman, archer and cleric equipped with one talent each, and a sleeping mage that kept its talent. The main hand holds
     * three Talent Scrolls.
     */
    private static ServerPlayer threeBranchesAndOneAsleep(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 50);
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.chooseClass(player, 1, ARCHER);
        ClassService.chooseClass(player, 2, MAGE);
        TalentService.buy(player, 0, Mitofus.id("sharp_edge"));
        TalentService.buy(player, 1, Mitofus.id("archer_light_step"));
        TalentService.buy(player, 2, Mitofus.id("mage_sharp_will"));
        ClassService.changeBranch(player, 2, CLERIC);
        TalentService.buy(player, 2, Mitofus.id("cleric_gentle_light"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TALENT_SCROLL.get(), 3));
        return player;
    }

    private static PlayerClasses classes(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_CLASSES);
    }

    private static ClassSlot held(ServerPlayer player, ResourceLocation branch) {
        return classes(player).slots().stream().filter(slot -> slot.classId().equals(branch)).findFirst().orElseThrow();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTalentScrollRefundsOnlyTheChosenEquippedBranch(GameTestHelper helper) {
        ServerPlayer player = threeBranchesAndOneAsleep(helper);
        helper.assertTrue(classes(player).dormant(MAGE).orElseThrow().talents().size() == 1, "the mage sleeps with its talent");
        PlayerStats stats = ProgressionService.get(player);
        ClassSlot sword = held(player, SWORD);
        ClassSlot cleric = held(player, CLERIC);
        ClassSlot archer = held(player, ARCHER);
        List<TalentService.BranchRefund> offered = TalentService.branchRefunds(player);
        helper.assertTrue(offered.size() == 3 && offered.stream().noneMatch(b -> b.branch().equals(MAGE)), "three equipped branches, no dormant one: " + offered);

        int token = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        helper.assertTrue(player.getMainHandItem().getCount() == 3, "opening the chooser costs nothing");
        helper.assertTrue(TalentScrollItem.confirm(player, token, ARCHER) == 1, "the archer's point comes back");
        helper.assertTrue(held(player, ARCHER).talents().isEmpty(), "the archer has nothing bought");
        helper.assertTrue(held(player, ARCHER).classLevel() == archer.classLevel() && held(player, ARCHER).grade() == archer.grade(), "level and grade kept");
        helper.assertTrue(held(player, SWORD).equals(sword) && held(player, CLERIC).equals(cleric), "the other equipped branches are untouched");
        helper.assertTrue(classes(player).dormant(MAGE).orElseThrow().talents().size() == 1, "the dormant mage is untouched");
        helper.assertTrue(ProgressionService.get(player).equals(stats), "attribute points are untouched");
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "one scroll is used");

        helper.assertTrue(TalentScrollItem.confirm(player, token, SWORD) == 0, "a replayed confirmation does nothing");
        helper.assertTrue(held(player, SWORD).equals(sword) && player.getMainHandItem().getCount() == 2, "and costs nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void refusedTalentScrollChoicesChangeAndCostNothing(GameTestHelper helper) {
        ServerPlayer player = threeBranchesAndOneAsleep(helper);
        PlayerClasses before = classes(player);

        int stale = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        int fresh = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        helper.assertTrue(TalentScrollItem.confirm(player, stale, SWORD) == 0, "an older chooser is stale");
        helper.assertTrue(TalentScrollItem.confirm(player, fresh, MAGE) == 0, "a dormant branch is not a choice");
        int unknown = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        helper.assertTrue(TalentScrollItem.confirm(player, unknown, Mitofus.id("no_such_branch")) == 0, "an unknown branch is refused");

        int swapped = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 3));
        helper.assertTrue(TalentScrollItem.confirm(player, swapped, SWORD) == 0, "the scroll is no longer in that hand");
        helper.assertTrue(player.getMainHandItem().is(Items.PAPER) && player.getMainHandItem().getCount() == 3, "the other item is untouched");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TALENT_SCROLL.get(), 3));
        helper.assertTrue(TalentScrollItem.confirm(player, swapped, SWORD) == 0, "putting it back does not revive the old choice");
        helper.assertTrue(classes(player).equals(before), "no branch changed: " + classes(player));
        helper.assertTrue(player.getMainHandItem().getCount() == 3, "no scroll was used");

        int token = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        TalentScrollItem.confirm(player, token, SWORD);
        int empty = TalentScrollItem.open(player, InteractionHand.MAIN_HAND).orElseThrow();
        helper.assertTrue(TalentScrollItem.confirm(player, empty, SWORD) == 0, "a branch with nothing bought is refused");
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "only the real refund used a scroll");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTalentScrollDoesNothingWithoutBoughtTalents(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(player, 0, SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TALENT_SCROLL.get()));
        helper.assertTrue(TalentScrollItem.open(player, InteractionHand.MAIN_HAND).isEmpty(), "no chooser when nothing is bought");
        ModItems.TALENT_SCROLL.get().use(player.level(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "the scroll is kept");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBranchRefundForgetsOnlyItsOwnGrantedSkills(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 50);
        ClassService.chooseClass(player, 0, SWORD);
        ClassService.chooseClass(player, 1, ARCHER);
        ClassService.setClassLevel(player, 0, 10);
        for (String node : new String[]{"sharp_edge", "quick_recovery", "nimble_wrists", "rending_slash"}) {
            TalentService.buy(player, 0, Mitofus.id(node));
        }
        TalentService.buy(player, 1, Mitofus.id("archer_light_step"));
        ResourceLocation slash = Mitofus.id("rending_slash");
        helper.assertTrue(com.orijua.mitofus.feature.skill.SkillService.get(player).knows(slash), "the node taught the skill");
        helper.assertTrue(TalentService.refundBranch(player, ARCHER) == 1, "the archer is refunded");
        helper.assertTrue(com.orijua.mitofus.feature.skill.SkillService.get(player).knows(slash), "the swordsman's skill stays");
        helper.assertTrue(TalentService.refundBranch(player, SWORD) > 0, "the swordsman is refunded");
        helper.assertFalse(com.orijua.mitofus.feature.skill.SkillService.get(player).knows(slash), "now its granted skill is forgotten");
        helper.assertTrue(com.orijua.mitofus.feature.skill.SkillService.get(player).knows(Mitofus.id("heavy_strike")), "the class skill stays");
        helper.succeed();
    }
}
