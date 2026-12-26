package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.talent.TalentService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.LoanGuard;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class QuestTests {
    private static final ResourceLocation ZOMBIE_PLAGUE = Mitofus.id("zombie_plague");

    private QuestTests() {
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyKillsAfterAcceptingCount(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        for (int i = 0; i < 3; i++) {
            TestSupport.killZombie(helper, player); // before accepting: must not count
        }
        helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "quest should be acceptable");
        helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.NOT_DONE, "no kills since accepting yet");

        for (int i = 0; i < 5; i++) {
            TestSupport.killZombie(helper, player);
        }
        TestSupport.withAllDefaults(() -> {
            PlayerStats before = ProgressionService.get(player);
            helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "5 kills complete the quest");
            helper.assertTrue(player.getInventory().countItem(Items.BREAD) == 3, "reward bread should be in the inventory");
            // The 100 XP of zombie_plague.json, added to what the kills already gave, with the balance the service reads.
            PlayerStats expected = ProgressionRules.addXp(Balance.current(), before, 100).stats();
            PlayerStats after = ProgressionService.get(player);
            helper.assertTrue(after.level() == expected.level() && after.xp() == expected.xp(), "the quest's 100 XP: " + after + " vs " + expected);
        });
        helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "zombie_plague is repeatable");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void nonRepeatableQuestCannotBeRetaken(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ResourceLocation path = Mitofus.id("path_of_the_adventurer");
        QuestService.accept(player, path, chief);
        ProgressionService.awardXp(player, 500); // level goal: absolute, not counted from acceptance
        helper.assertTrue(QuestService.claim(player, path, chief) == QuestService.Result.SUCCESS, "reaching level 3 completes it");
        helper.assertTrue(QuestService.accept(player, path, chief) == QuestService.Result.NOT_AVAILABLE, "non-repeatable quest stays done");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void chainedQuestUnlocksWhenThePreviousIsCompleted(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        ResourceLocation commission = Mitofus.id("first_commission");
        ResourceLocation qualityTest = Mitofus.id("quality_test");
        helper.assertTrue(QuestService.accept(player, commission, smith) == QuestService.Result.NOT_AVAILABLE,
                "locked until Smith's Wolfram sword quest is done");
        TestSupport.completed(player, "smith_wolfram_sword");
        helper.assertTrue(QuestService.accept(player, qualityTest, smith) == QuestService.Result.NOT_AVAILABLE,
                "locked until first_commission is done");

        QuestService.accept(player, commission, smith);
        TestSupport.forge(player, ItemRating.COMMON);
        helper.assertTrue(QuestService.accept(player, qualityTest, smith) == QuestService.Result.NOT_AVAILABLE,
                "active is not enough: it must be claimed");
        QuestService.claim(player, commission, smith);
        helper.assertTrue(QuestService.accept(player, qualityTest, smith) == QuestService.Result.SUCCESS,
                "unlocked once first_commission is claimed");

        TestSupport.forge(player, ItemRating.RARE);
        TestSupport.forge(player, ItemRating.EPIC);
        helper.assertTrue(QuestService.claim(player, qualityTest, smith) == QuestService.Result.SUCCESS, "two rare-or-better forges complete it");
        helper.succeed();
    }

    /** The chief's chain: the night watch opens once the zombie plague has been dealt with. */
    @GameTest(template = TestSupport.EMPTY)
    public static void nightWatchFollowsTheZombiePlague(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ResourceLocation nightWatch = Mitofus.id("night_watch");
        helper.assertTrue(QuestService.accept(player, nightWatch, chief) == QuestService.Result.NOT_AVAILABLE, "locked at first");
        QuestService.accept(player, ZOMBIE_PLAGUE, chief);
        for (int i = 0; i < 5; i++) {
            TestSupport.killZombie(helper, player);
        }
        QuestService.claim(player, ZOMBIE_PLAGUE, chief);
        helper.assertTrue(QuestService.accept(player, nightWatch, chief) == QuestService.Result.SUCCESS, "open after the plague");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hiddenQuestAppearsAfterItsSecretGoalAndGrantsTheHiddenClass(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ResourceLocation call = Mitofus.id("call_of_the_night");
        helper.assertTrue(QuestService.accept(player, call) == QuestService.Result.NOT_AVAILABLE, "hidden before its secret goal");

        for (int i = 0; i < 29; i++) {
            TestSupport.kill(helper, player, EntityType.SKELETON);
        }
        helper.assertFalse(QuestService.get(player).isDiscovered(call), "29 skeletons are not enough");
        TestSupport.kill(helper, player, EntityType.SKELETON);
        helper.assertTrue(QuestService.get(player).isDiscovered(call), "the 30th skeleton reveals it");

        // A hidden quest has no giver: it starts on its own when discovered, and is claimed from the Quests tab.
        helper.assertTrue(QuestService.get(player).isActive(call), "a discovered quest starts on its own");
        for (int i = 0; i < 15; i++) {
            TestSupport.kill(helper, player, EntityType.SKELETON);
        }
        helper.assertTrue(QuestService.claim(player, call) == QuestService.Result.SUCCESS, "15 more skeletons complete it");
        helper.assertTrue(player.getData(ModAttachments.PLAYER_CLASSES).slots().isEmpty(), "the quest no longer changes the class");
        helper.succeed();
    }

    /** A chain quest (the plague opens the chief's next quests) keeps its progress when abandoned and goes on from it, at no cost. */
    @GameTest(template = TestSupport.EMPTY)
    public static void abandoningAChainQuestKeepsItsProgress(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        player.setData(ModAttachments.PURSE.get(), new Purse(0, 15));
        QuestService.accept(player, ZOMBIE_PLAGUE, chief);
        TestSupport.killZombie(helper, player);
        TestSupport.killZombie(helper, player);
        var all = Definitions.all(helper.getLevel(), ModDatapackRegistries.QUEST);
        QuestDefinition plague = Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, ZOMBIE_PLAGUE).orElseThrow();
        helper.assertTrue(QuestService.keepsProgress(all, ZOMBIE_PLAGUE, plague), "a chain quest");
        helper.assertFalse(QuestService.losesProgress(player, all, ZOMBIE_PLAGUE, plague), "so no warning");

        helper.assertTrue(QuestService.abandon(player, ZOMBIE_PLAGUE) == QuestService.Result.SUCCESS, "active quest can be abandoned anywhere");
        helper.assertFalse(QuestService.get(player).isActive(ZOMBIE_PLAGUE), "abandoned quest is no longer active");
        helper.assertTrue(QuestService.get(player).keptProgress(ZOMBIE_PLAGUE).isPresent(), "its progress is kept");
        helper.assertTrue(Wallet.purse(player).equals(new Purse(0, 15)), "abandoning costs nothing: " + Wallet.purse(player));
        TestSupport.killZombie(helper, player); // while dropped: doesn't count
        helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "taken again at once");
        int progress = QuestService.progress(player, ZOMBIE_PLAGUE, plague, QuestService.get(player).active().get(ZOMBIE_PLAGUE));
        helper.assertValueEqual(progress, 2, "it goes on from where it was left");
        helper.succeed();
    }

    /**
     * A quest outside any chain starts over when abandoned; the Quests tab asks first, since there is progress to lose. One
     * nobody gives is set aside, and taken up again from the tab.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void abandoningALoneQuestStartsItOver(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ResourceLocation steady = Mitofus.id("steady_hand");
        GoalTracker.milestone(player, Mitofus.id("great_success"));
        helper.assertTrue(QuestService.get(player).isActive(steady), "discovered: it starts on its own");
        var all = Definitions.all(helper.getLevel(), ModDatapackRegistries.QUEST);
        QuestDefinition quest = Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, steady).orElseThrow();
        helper.assertFalse(QuestService.keepsProgress(all, steady, quest), "not in a chain");
        helper.assertFalse(QuestService.losesProgress(player, all, steady, quest), "nothing done yet: no warning");
        TestSupport.forge(player, ItemRating.EPIC);
        helper.assertTrue(QuestService.losesProgress(player, all, steady, quest), "one forge done: the tab warns");

        QuestService.abandon(player, steady);
        helper.assertTrue(QuestService.get(player).keptProgress(steady).isEmpty(), "nothing is kept");
        helper.assertTrue(QuestService.get(player).isSetAside(steady), "set aside, not restarted on its own");
        helper.assertTrue(QuestService.accept(player, steady) == QuestService.Result.SUCCESS, "taken up again at once");
        int progress = QuestService.progress(player, steady, quest, QuestService.get(player).active().get(steady));
        helper.assertValueEqual(progress, 0, "from zero");
        helper.succeed();
    }

    /** restart_on_abandon makes a chain quest start over like any other. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aChainQuestCanAskToStartOver(GameTestHelper helper) {
        var all = Definitions.all(helper.getLevel(), ModDatapackRegistries.QUEST);
        String json = "{\"name\": \"test\", \"goal\": {\"type\": \"kill\", \"entity\": \"minecraft:zombie\", \"count\": 3},"
                + " \"requires_quest\": \"mitofus:zombie_plague\"";
        QuestDefinition keeps = QuestDefinition.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString(json + "}")).getOrThrow();
        QuestDefinition restarts = QuestDefinition.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString(json + ", \"restart_on_abandon\": true}")).getOrThrow();
        ResourceLocation id = Mitofus.id("test_chain_link");
        helper.assertTrue(QuestService.keepsProgress(all, id, keeps), "it needs another quest: a chain quest");
        helper.assertFalse(QuestService.keepsProgress(all, id, restarts), "unless it says to start over");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void followedQuestsOnTheHud(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        helper.assertTrue(QuestService.toggleTracked(player, ZOMBIE_PLAGUE) == QuestService.Result.NOT_ACTIVE,
                "only accepted quests can be followed");
        QuestService.accept(player, ZOMBIE_PLAGUE, chief);
        helper.assertTrue(QuestService.get(player).isTracked(ZOMBIE_PLAGUE), "an accepted quest is followed at once");
        helper.assertTrue(QuestService.toggleTracked(player, ZOMBIE_PLAGUE) == QuestService.Result.SUCCESS, "unfollow");
        helper.assertFalse(QuestService.get(player).isTracked(ZOMBIE_PLAGUE), "no longer on the HUD");

        // Three other quests fill the HUD, so the plague can't be followed again until one is dropped.
        TestSupport.completed(player, "smith_wolfram_sword");
        QuestService.accept(player, Mitofus.id("path_of_the_adventurer"), chief);
        QuestService.accept(player, Mitofus.id("first_commission"), TestSupport.smith(helper));
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).accept(Mitofus.id("night_watch"), 0));
        helper.assertTrue(QuestService.toggleTracked(player, ZOMBIE_PLAGUE) == QuestService.Result.TRACKING_FULL, "the HUD is full");
        QuestService.abandon(player, Mitofus.id("night_watch"));
        helper.assertTrue(QuestService.toggleTracked(player, ZOMBIE_PLAGUE) == QuestService.Result.SUCCESS, "room again");

        for (int i = 0; i < 5; i++) {
            TestSupport.killZombie(helper, player);
        }
        QuestService.claim(player, ZOMBIE_PLAGUE, chief);
        PlayerQuests quests = QuestService.get(player);
        helper.assertFalse(quests.isTracked(ZOMBIE_PLAGUE), "a claimed quest leaves the HUD");
        helper.assertTrue(quests.timesCompleted(ZOMBIE_PLAGUE) == 1, "and its completion is counted");
        helper.succeed();
    }

    private static final ResourceLocation TALENTS = Mitofus.id("covadonga_talents");

    private static ItemStack loan(ResourceLocation quest) {
        ItemStack sword = new ItemStack(ModItems.RULERS_SWORD.get());
        sword.set(ModDataComponents.LOANED_FOR, quest);
        return sword;
    }

    private static VillageChiefNpc talentsChief(GameTestHelper helper, ServerPlayer player) {
        VillageChiefNpc chief = TestSupport.chief(helper);
        player.moveTo(chief.position());
        TestSupport.completed(player, "watch_commander");
        return chief;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLoanInTheEnderChestIsReclaimedOnAbandon(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = talentsChief(helper, player);
        helper.assertTrue(QuestService.accept(player, TALENTS, chief) == QuestService.Result.SUCCESS, "accepted");
        player.getEnderChestInventory().addItem(loan(TALENTS));
        player.containerMenu.setCarried(loan(TALENTS));
        helper.assertTrue(QuestService.abandon(player, TALENTS) == QuestService.Result.SUCCESS, "abandoned");
        helper.assertTrue(player.getEnderChestInventory().countItem(ModItems.RULERS_SWORD.get()) == 0, "none left in the Ender chest");
        helper.assertTrue(player.containerMenu.getCarried().isEmpty(), "none left on the cursor");
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 0, "none left in the inventory");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLoanInsideACarriedShulkerBoxIsReclaimed(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = talentsChief(helper, player);
        QuestService.accept(player, TALENTS, chief);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(loan(TALENTS), new ItemStack(Items.BREAD))));
        player.getInventory().setItem(0, box);
        QuestService.abandon(player, TALENTS);
        helper.assertTrue(box.get(DataComponents.CONTAINER).nonEmptyStream().noneMatch(s -> s.is(ModItems.RULERS_SWORD.get())), "the box holds no loan");
        helper.assertTrue(box.get(DataComponents.CONTAINER).nonEmptyStream().anyMatch(s -> s.is(Items.BREAD)), "the rest of the box stays");
        helper.succeed();
    }

    /** The old sword (left on the ground, in a chest...) picked up again after re-accepting is a duplicate: it goes. */
    @GameTest(template = TestSupport.EMPTY)
    public static void reacceptingDoesNotDuplicateTheLoan(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = talentsChief(helper, player);
        QuestService.accept(player, TALENTS, chief);
        ItemStack old = loan(TALENTS); // the first sword, out of the inventory
        player.getInventory().clearContent();
        QuestService.abandon(player, TALENTS);
        helper.assertTrue(QuestService.accept(player, TALENTS, chief) == QuestService.Result.SUCCESS, "accepted again");
        player.getInventory().add(old);
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 2, "two swords before the purge");
        helper.assertTrue(LoanGuard.purge(player) == 1, "one purged");
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 1, "only one is left");
        helper.succeed();
    }

    /** What the talents quest lends in the split-loan tests: its sword and four arrows, a stackable loan no shipped quest has. */
    private static List<ItemStack> swordAndFourArrows(ResourceLocation quest) {
        return List.of(new ItemStack(ModItems.RULERS_SWORD.get()), new ItemStack(Items.ARROW, 4));
    }

    private static ItemStack loanedArrows(int count) {
        ItemStack arrows = new ItemStack(Items.ARROW, count);
        arrows.set(ModDataComponents.LOANED_FOR, TALENTS);
        return arrows;
    }

    private static int loanedArrowsCarried(ServerPlayer player) {
        return player.getInventory().countItem(Items.ARROW);
    }

    /** Audit Q2: a loan split into two stacks is still the lent amount, so neither half disappears. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSplitLoanKeepsItsFullCount(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        QuestService.accept(player, TALENTS, talentsChief(helper, player));
        player.getInventory().setItem(10, loanedArrows(2));
        player.getInventory().setItem(11, loanedArrows(2));
        helper.assertTrue(LoanGuard.purge(player, QuestTests::swordAndFourArrows) == 0, "nothing purged");
        helper.assertTrue(loanedArrowsCarried(player) == 4, "both halves stay");
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 1, "the sword stays");
        helper.succeed();
    }

    /** Only what goes over the lent amount goes: a split stack is trimmed, a stack too big is cut down to the loan. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyWhatGoesOverTheLoanIsPurged(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        QuestService.accept(player, TALENTS, talentsChief(helper, player));
        player.getInventory().setItem(10, loanedArrows(3));
        player.getInventory().setItem(11, loanedArrows(3));
        helper.assertTrue(LoanGuard.purge(player, QuestTests::swordAndFourArrows) == 1, "one stack trimmed");
        helper.assertTrue(loanedArrowsCarried(player) == 4, "the lent four are left");
        helper.assertTrue(player.getInventory().getItem(10).getCount() == 3 && player.getInventory().getItem(11).getCount() == 1,
                "the first stack is kept whole, the second trimmed");
        player.getInventory().setItem(10, ItemStack.EMPTY);
        player.getInventory().setItem(11, loanedArrows(8)); // an old attempt's copy merged with the current loan
        helper.assertTrue(LoanGuard.purge(player, QuestTests::swordAndFourArrows) == 1, "the big stack trimmed");
        helper.assertTrue(player.getInventory().getItem(11).getCount() == 4, "cut down to the loan, not deleted");
        helper.succeed();
    }

    /** The count runs across the inventory and what a carried shulker box holds; the rest of the box stays. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSplitLoanIsCountedInsideAShulkerBoxToo(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        QuestService.accept(player, TALENTS, talentsChief(helper, player));
        player.getInventory().setItem(10, loanedArrows(3));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.BREAD), loanedArrows(3))));
        player.getInventory().setItem(11, box);
        helper.assertTrue(LoanGuard.purge(player, QuestTests::swordAndFourArrows) == 1, "the stack in the box trimmed");
        List<ItemStack> inside = player.getInventory().getItem(11).get(DataComponents.CONTAINER).stream().toList();
        helper.assertTrue(inside.get(0).is(Items.BREAD) && inside.get(1).is(Items.ARROW) && inside.get(1).getCount() == 1,
                "bread and one arrow stay in their slots: " + inside);
        helper.assertTrue(loanedArrowsCarried(player) == 3, "the stack outside is kept whole");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLoanWithoutItsQuestIsPurged(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().add(loan(TALENTS));
        player.getEnderChestInventory().addItem(loan(TALENTS));
        helper.assertTrue(LoanGuard.purge(player) == 2, "both stacks purged");
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 0, "none in the inventory");
        helper.assertTrue(player.getEnderChestInventory().countItem(ModItems.RULERS_SWORD.get()) == 0, "none in the Ender chest");
        player.getInventory().add(new ItemStack(ModItems.RULERS_SWORD.get())); // not a loan: it is theirs
        helper.assertTrue(LoanGuard.purge(player) == 0, "what is not lent stays");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLoanIsKeptWhileItsQuestIsActive(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = talentsChief(helper, player);
        QuestService.accept(player, TALENTS, chief);
        helper.assertTrue(LoanGuard.purge(player) == 0, "nothing to purge");
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 1, "the lent sword stays");
        helper.succeed();
    }

    /** Quests work in every world (Mitofus-docs#231), so a stray loan is purged outside Mitofus too. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aStrayLoanIsPurgedOutsideMitofusToo(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().add(loan(TALENTS));
        MitofusWorld.standIn(null);
        try {
            helper.assertTrue(LoanGuard.purge(player) == 1, "the purge runs in the real world");
        } finally {
            MitofusWorld.restoreStandIn();
        }
        helper.assertTrue(player.getInventory().countItem(ModItems.RULERS_SWORD.get()) == 0, "the loan is gone");
        helper.succeed();
    }

    private static final ResourceLocation SWORDSMAN = Mitofus.id("swordsman");

    /** A swordsman of class level {@code level} and the given grade that owns every talent node its grade lets it buy. */
    private static void swordsmanWithFullTree(ServerPlayer player, int level, ClassGrade grade) {
        classWithFullTree(player, SWORDSMAN, level, grade);
    }

    /** A {@code classId} in slot 0 of class level {@code level} and the given grade that owns every node its grade lets it buy. */
    private static void classWithFullTree(ServerPlayer player, ResourceLocation classId, int level, ClassGrade grade) {
        ClassService.chooseClass(player, 0, classId);
        ClassSlot placed = ClassService.classes(player).slot(0).orElseThrow().withProgress(level, 0).withGrade(grade);
        List<ResourceLocation> nodes = TalentService.all(player.level()).entrySet().stream()
                .filter(entry -> entry.getValue().playerClass().equals(classId) && entry.getValue().minGrade().ordinal() <= grade.ordinal())
                .map(java.util.Map.Entry::getKey).toList();
        player.setData(ModAttachments.PLAYER_CLASSES, ClassService.classes(player).withSlot(placed.withTalents(nodes)));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aGradeQuestNeedsTheLevelAndTheFullTreeAndRaisesTheGrade(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ResourceLocation adept = Mitofus.id("grade_swordsman_adept");
        ClassService.chooseClass(player, 0, SWORDSMAN);
        helper.assertTrue(QuestService.accept(player, adept, chief) == QuestService.Result.NOT_AVAILABLE, "level 1 is too low");
        ClassService.setClassLevel(player, 0, 100);
        helper.assertTrue(QuestService.accept(player, adept, chief) == QuestService.Result.NOT_AVAILABLE, "level 100 without the full tree is not enough");

        swordsmanWithFullTree(player, 100, ClassGrade.APPRENTICE);
        helper.assertTrue(QuestService.accept(player, adept, chief) == QuestService.Result.SUCCESS, "level 100 and the full tree open it");
        for (int i = 0; i < 30; i++) {
            TestSupport.killZombie(helper, player);
        }
        helper.assertTrue(QuestService.claim(player, adept, chief) == QuestService.Result.SUCCESS, "30 kills complete it");
        helper.assertTrue(ClassService.classes(player).slot(0).orElseThrow().grade() == ClassGrade.ADEPT, "the grade went up");
        helper.assertTrue(QuestService.accept(player, adept, chief) == QuestService.Result.NOT_AVAILABLE, "it cannot be taken twice");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theArcherClericAndMageClimbToAdeptThroughTheirOwnGradeQuest(GameTestHelper helper) {
        VillageChiefNpc chief = TestSupport.chief(helper);
        for (String classId : new String[] {"archer", "cleric", "mage"}) {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            ResourceLocation adept = Mitofus.id("grade_" + classId + "_adept");
            classWithFullTree(player, Mitofus.id(classId), 100, ClassGrade.APPRENTICE);
            helper.assertTrue(QuestService.accept(player, Mitofus.id("grade_swordsman_adept"), chief) == QuestService.Result.NOT_AVAILABLE,
                    classId + " does not get the swordsman's quest");
            helper.assertTrue(QuestService.accept(player, adept, chief) == QuestService.Result.SUCCESS, classId + " opens its own quest");
            for (int i = 0; i < 30; i++) {
                TestSupport.killZombie(helper, player);
            }
            helper.assertTrue(QuestService.claim(player, adept, chief) == QuestService.Result.SUCCESS, classId + " completes it with 30 kills");
            helper.assertTrue(ClassService.classes(player).slot(0).orElseThrow().grade() == ClassGrade.ADEPT, classId + " is now Adept");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theSovereignQuestOpensAtLevel500AndGivesTheLastForm(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ResourceLocation sovereign = Mitofus.id("grade_swordsman_sovereign");
        swordsmanWithFullTree(player, 499, ClassGrade.GRAND_MASTER);
        helper.assertTrue(QuestService.accept(player, sovereign, chief) == QuestService.Result.NOT_AVAILABLE, "level 499 is too low");
        swordsmanWithFullTree(player, 500, ClassGrade.GRAND_MASTER);
        helper.assertTrue(QuestService.accept(player, sovereign, chief) == QuestService.Result.SUCCESS, "level 500 opens it");
        helper.assertTrue(QuestService.claim(player, sovereign, chief) == QuestService.Result.NOT_DONE, "nothing done yet");
        var counters = player.getData(ModAttachments.PLAYER_COUNTERS).increment("kill/mitofus:bone_lord");
        for (int i = 0; i < 100; i++) {
            counters = counters.increment("kill_night");
        }
        player.setData(ModAttachments.PLAYER_COUNTERS, counters);
        helper.assertTrue(QuestService.claim(player, sovereign, chief) == QuestService.Result.SUCCESS, "both parts complete it");
        helper.assertTrue(ClassService.classes(player).slot(0).orElseThrow().grade() == ClassGrade.GRAND_MASTER, "there is no grade above");
        helper.assertTrue(com.orijua.mitofus.feature.form.FormService.forms(player).isGranted(Mitofus.id("dusk_sovereign")), "the form is granted");
        // The forms are cumulative: the earlier grade-quest forms must be owned for the last one to count.
        for (String earlier : new String[] {"tidebreaker", "thunder_edge", "blazing_vanguard", "mountain_heart"}) {
            com.orijua.mitofus.feature.form.FormService.grant(player, Mitofus.id(earlier));
        }
        helper.assertTrue(com.orijua.mitofus.feature.form.FormService.owned(player).stream().anyMatch(o -> o.id().equals(Mitofus.id("dusk_sovereign"))), "and owned");
        helper.succeed();
    }

    /** Each mastery opens its variant beside the generic quest, and only one of them is done for a grade. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aGradeQuestOffersTheVariantOfEitherMasteryOrTheGenericOne(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ResourceLocation generic = Mitofus.id("grade_swordsman_expert");
        ResourceLocation fisher = Mitofus.id("grade_swordsman_expert_fisher");
        ResourceLocation farmer = Mitofus.id("grade_swordsman_expert_farmer");
        ResourceLocation blacksmith = Mitofus.id("grade_swordsman_expert_blacksmith");
        swordsmanWithFullTree(player, 200, ClassGrade.ADEPT);
        helper.assertTrue(available(player, generic) && !available(player, fisher), "with no mastery only the generic one");
        TestSupport.master(player, Mitofus.id("fisher"));
        TestSupport.heir(player);
        helper.assertTrue(available(player, generic) && available(player, fisher) && available(player, blacksmith),
                "the generic one and both variants, the legendary blacksmith's too");
        helper.assertTrue(QuestService.accept(player, farmer, chief) == QuestService.Result.NOT_AVAILABLE, "not the farmer one");
        helper.assertTrue(QuestService.accept(player, fisher, chief) == QuestService.Result.SUCCESS, "the fisher variant opens");
        helper.assertTrue(QuestService.accept(player, generic, chief) == QuestService.Result.NOT_AVAILABLE
                && QuestService.accept(player, blacksmith, chief) == QuestService.Result.NOT_AVAILABLE, "only one at a time for the same grade");
        ProfessionService.resetMasteries(player);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD, 5));
        helper.assertTrue(QuestService.deliver(player, fisher, chief) == QuestService.Result.SUCCESS, "what was taken goes on without the mastery");
        helper.assertTrue(QuestService.claim(player, fisher, chief) == QuestService.Result.SUCCESS, "5 fish complete it");
        helper.assertTrue(ClassService.classes(player).slot(0).orElseThrow().grade() == ClassGrade.EXPERT, "the grade went up");
        helper.assertFalse(available(player, generic), "and the others of that grade are over");
        helper.succeed();
    }

    /** Two quests for the same grade, both taken before only one was allowed, raise the class once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSecondQuestForTheSameGradeDoesNotSkipOne(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        ResourceLocation fisher = Mitofus.id("grade_swordsman_expert_fisher");
        ResourceLocation farmer = Mitofus.id("grade_swordsman_expert_farmer");
        swordsmanWithFullTree(player, 400, ClassGrade.ADEPT);
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).accept(fisher, 0).accept(farmer, 0));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD, 5));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WHEAT, 16));
        for (ResourceLocation quest : java.util.List.of(fisher, farmer)) {
            QuestService.deliver(player, quest, chief);
            helper.assertTrue(QuestService.claim(player, quest, chief) == QuestService.Result.SUCCESS, "claimed: " + quest);
            helper.assertTrue(ClassService.classes(player).slot(0).orElseThrow().grade() == ClassGrade.EXPERT, "Expert, not Master, after " + quest);
        }
        helper.succeed();
    }

    private static boolean available(ServerPlayer player, ResourceLocation quest) {
        return QuestService.canAccept(player, quest, Definitions.get(player.level(), ModDatapackRegistries.QUEST, quest).orElseThrow());
    }

    private static final ResourceLocation GRAND_MASTER = Mitofus.id("grade_swordsman_grand_master");

    /** Saves the quest journal and loads it back, as a reload or reconnect does. */
    private static void reloadQuests(ServerPlayer player) {
        var saved = PlayerQuests.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, QuestService.get(player)).getOrThrow();
        player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow());
    }

    /** The Grand Master rewards were given exactly once: the grade, the form and the three diamond coins. */
    private static void assertGrandMasterRewards(GameTestHelper helper, ServerPlayer player, PlayerStats before) {
        helper.assertTrue(ClassService.classes(player).slot(0).orElseThrow().grade() == ClassGrade.GRAND_MASTER, "the grade went up");
        helper.assertTrue(com.orijua.mitofus.feature.form.FormService.forms(player).isGranted(Mitofus.id("mountain_heart")), "the form is granted");
        helper.assertTrue(player.getInventory().countItem(ModItems.DIAMOND_COIN.get()) == 3, "three diamond coins");
        helper.assertFalse(ProgressionService.get(player).equals(before), "the XP reward is given");
        helper.assertTrue(QuestService.claim(player, GRAND_MASTER, TestSupport.chief(helper)) == QuestService.Result.NOT_ACTIVE, "not claimed twice");
        helper.assertTrue(QuestService.get(player).timesCompleted(GRAND_MASTER) == 1, "completed once");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aGrandMasterDeliveryAcceptedBeforeTheChangeKeepsItsProgressAndFinishes(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        swordsmanWithFullTree(player, ClassGrade.MASTER.levelToRankUp(), ClassGrade.MASTER);
        // A run saved before the change: three ingots delivered, no current-goal mark.
        player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.accept(GRAND_MASTER, 3));
        reloadQuests(player);
        for (int i = 0; i < 40; i++) {
            TestSupport.killZombie(helper, player); // kills never count for a legacy delivery
        }
        helper.assertTrue(QuestService.get(player).active().get(GRAND_MASTER) == 3, "the delivered progress is kept exactly");
        helper.assertTrue(QuestService.claim(player, GRAND_MASTER, chief) == QuestService.Result.NOT_DONE, "3 of 5 ingots is not done");
        PlayerStats before = ProgressionService.get(player);
        player.getInventory().add(new ItemStack(ModItems.WOLFRAM_INGOT.get(), 4));
        helper.assertTrue(QuestService.deliver(player, GRAND_MASTER, chief) == QuestService.Result.SUCCESS, "the ingots are handed over");
        helper.assertTrue(player.getInventory().countItem(ModItems.WOLFRAM_INGOT.get()) == 2, "only the two missing ingots are taken");
        reloadQuests(player);
        helper.assertTrue(QuestService.claim(player, GRAND_MASTER, chief) == QuestService.Result.SUCCESS, "5 of 5 completes it");
        assertGrandMasterRewards(helper, player, before);
        helper.assertTrue(QuestService.accept(player, GRAND_MASTER, chief) == QuestService.Result.NOT_AVAILABLE, "a completed quest is not reopened");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aNewGrandMasterQuestCountsThirtyHostileKillsFromAccepting(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        swordsmanWithFullTree(player, ClassGrade.MASTER.levelToRankUp(), ClassGrade.MASTER);
        for (int i = 0; i < 5; i++) {
            TestSupport.killZombie(helper, player); // before accepting: must not count
        }
        helper.assertTrue(QuestService.accept(player, GRAND_MASTER, chief) == QuestService.Result.SUCCESS, "the quest opens");
        player.getInventory().add(new ItemStack(ModItems.WOLFRAM_INGOT.get(), 5));
        helper.assertTrue(QuestService.deliver(player, GRAND_MASTER, chief) == QuestService.Result.NOT_ACTIVE, "no ingots for a new run");
        for (int i = 0; i < 10; i++) {
            TestSupport.kill(helper, player, EntityType.COW); // peaceful: excluded by the hostile filter
        }
        for (int i = 0; i < 29; i++) {
            TestSupport.killZombie(helper, player);
        }
        reloadQuests(player);
        QuestDefinition quest = Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, GRAND_MASTER).orElseThrow();
        helper.assertTrue(QuestService.progress(player, GRAND_MASTER, quest, QuestService.get(player).active().get(GRAND_MASTER)) == 29,
                "29 hostile kills after the reload");
        helper.assertTrue(QuestService.claim(player, GRAND_MASTER, chief) == QuestService.Result.NOT_DONE, "29 is not enough");
        PlayerStats before = ProgressionService.get(player);
        TestSupport.killZombie(helper, player);
        helper.assertTrue(QuestService.claim(player, GRAND_MASTER, chief) == QuestService.Result.SUCCESS, "30 complete it");
        helper.assertTrue(player.getInventory().countItem(ModItems.WOLFRAM_INGOT.get()) == 5, "no ingots were taken");
        assertGrandMasterRewards(helper, player, before);
        helper.succeed();
    }
}
