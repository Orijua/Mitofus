package com.orijua.mitofus.gametest;

import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.dialogue.NpcDialogue;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.JobInvitations;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/**
 * Ferrán's optional blacksmith trial (#444): accepting it changes nothing else, only a real repair after accepting counts (vanilla
 * anvil or crafting grid, per player), the completed trial is an invitation that waits and teaches the job once through the ordinary
 * job rules, and the Profile no longer opens the blacksmith job without it. Players who already are blacksmiths keep their job.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BlacksmithTrialTests {
    private static final ResourceLocation TRIAL = TestSupport.BLACKSMITH_TRIAL;
    private static final ResourceLocation BLACKSMITH = ClassService.BLACKSMITH;
    private static final ResourceLocation FARMER = Mitofus.id("farmer");
    private static final ResourceLocation LEGENDARY = Mitofus.id("legendary_blacksmith");
    private static final ResourceLocation FIREWOOD = Mitofus.id("smith_firewood");
    private static final String SMITH_GREETING = "dialogue.mitofus.blacksmith.greeting";
    private static final String SMITH_READY = "dialogue.mitofus.blacksmith.quest_ready";
    private static final String SMITH_INVITATION = "dialogue.mitofus.blacksmith.job_invitation";

    private BlacksmithTrialTests() {
    }

    /** A1: the trial is one of Ferrán's quests to take; taking it sets no job, takes no money and leaves his other quests open. */
    @GameTest(template = TestSupport.EMPTY)
    public static void acceptingTheTrialChangesNothingElse(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        Wallet.add(player, Money.iron(5));
        long money = Wallet.totalCopper(player);
        helper.assertFalse(QuestService.get(player).isActive(TRIAL), "nothing starts on its own");
        helper.assertTrue(QuestService.accept(player, TRIAL, smith) == QuestService.Result.SUCCESS, "taken at Ferrán");
        helper.assertTrue(ClassService.currentJob(player).isEmpty(), "no job yet");
        helper.assertValueEqual(Wallet.totalCopper(player), money, "no money taken");
        helper.assertTrue(QuestService.accept(player, FIREWOOD, smith) == QuestService.Result.SUCCESS, "his firewood quest is still there");
        helper.assertTrue(key(player).equals(SMITH_GREETING), "and he greets as usual: " + key(player));
        helper.succeed();
    }

    /**
     * A2: on a real vanilla anvil, a repair before accepting, a rename and another player's repair do not count; the player's own
     * repair after accepting does, once, and the anvil still gives its usual result and takes its usual levels.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyARealRepairAfterAcceptingCounts(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerPlayer other = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        helper.assertTrue(takeAnvilResult(player, worn(), new ItemStack(Items.IRON_INGOT), null).isPresent(), "a repair before accepting");
        QuestService.accept(player, TRIAL, smith);
        QuestService.accept(other, TRIAL, smith);
        helper.assertTrue(progress(player) == 0, "the earlier repair does not count");

        ItemStack renamed = takeAnvilResult(player, worn(), ItemStack.EMPTY, "Old Faithful").orElseThrow();
        helper.assertTrue(renamed.getDamageValue() == worn().getDamageValue(), "a rename keeps the wear");
        helper.assertTrue(progress(player) == 0, "renaming does not count");
        helper.assertTrue(takeAnvilResult(player, new ItemStack(Items.IRON_PICKAXE), ItemStack.EMPTY, "New").isPresent(), "an unworn rename");
        helper.assertTrue(progress(player) == 0, "nor does renaming an unworn item");

        player.experienceLevel = 30;
        ItemStack repaired = takeAnvilResult(player, worn(), new ItemStack(Items.IRON_INGOT), null).orElseThrow();
        helper.assertTrue(repaired.getDamageValue() < worn().getDamageValue(), "the anvil repaired it");
        helper.assertTrue(player.experienceLevel < 30, "and took its levels as usual");
        helper.assertTrue(progress(player) == 1, "a real repair counts");
        helper.assertTrue(QuestService.progressDone(player, TRIAL), "the trial is done");
        helper.assertTrue(progress(other) == 0, "another player's trial does not move");
        helper.assertTrue(key(player).equals(SMITH_READY), "Ferrán asks to see it: " + key(player));
        helper.succeed();
    }

    /** A2: the vanilla crafting-grid repair (two worn items of the same kind) counts too. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theCraftingGridRepairCounts(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        QuestService.accept(player, TRIAL, TestSupport.smith(helper));
        var grid = player.inventoryMenu.getCraftSlots();
        grid.setItem(0, worn());
        grid.setItem(1, worn());
        ItemStack result = player.inventoryMenu.getSlot(0).getItem();
        helper.assertTrue(result.is(Items.IRON_PICKAXE) && result.getDamageValue() < worn().getDamageValue(), "the grid offers the repair: " + result);
        helper.assertTrue(progress(player) == 0, "seeing the result is not repairing");
        player.inventoryMenu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(player.inventoryMenu.getCarried().is(Items.IRON_PICKAXE), "the repaired pickaxe is taken");
        helper.assertTrue(progress(player) == 1, "the grid repair counts");
        helper.succeed();
    }

    /** The rule itself: less wear on the same, worn item; renaming, a different item or an unworn one is no repair. */
    @GameTest(template = TestSupport.EMPTY)
    public static void whatCountsAsARepair(GameTestHelper helper) {
        ItemStack before = worn();
        ItemStack better = before.copy();
        better.setDamageValue(before.getDamageValue() - 10);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        helper.assertTrue(JobActivity.repaired(before, better), "less wear");
        helper.assertFalse(JobActivity.repaired(before, before.copy()), "the same wear");
        helper.assertFalse(JobActivity.repaired(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_PICKAXE)), "not worn");
        helper.assertFalse(JobActivity.repaired(before, sword), "another item");
        helper.assertFalse(JobActivity.repaired(ItemStack.EMPTY, better), "nothing");
        helper.succeed();
    }

    /**
     * A3: the claimed trial invites without teaching; the invitation waits (and survives saving), teaches the job once on
     * confirmation and is then gone. The Profile could not open the job before the trial.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theInvitationWaitsAndTeachesOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        EntityType<?> ferran = ModEntities.BLACKSMITH.get();
        helper.assertFalse(ClassService.chooseJob(player, BLACKSMITH), "the Profile cannot choose it before the trial");
        helper.assertTrue(JobInvitations.offered(player, ferran).isEmpty(), "no invitation yet");
        finishTrial(player, smith);
        helper.assertTrue(QuestService.claim(player, TRIAL, smith) == QuestService.Result.SUCCESS, "claimed at Ferrán");
        helper.assertTrue(ClassService.currentJob(player).isEmpty(), "claiming does not teach the job");
        helper.assertTrue(JobInvitations.offered(player, ferran).map(entry -> entry.id().equals(BLACKSMITH)).orElse(false), "he invites");
        helper.assertTrue(key(player).equals(SMITH_INVITATION), "and says so: " + key(player));

        PlayerQuests saved = PlayerQuests.CODEC.parse(JsonOps.INSTANCE,
                PlayerQuests.CODEC.encodeStart(JsonOps.INSTANCE, QuestService.get(player)).getOrThrow()).getOrThrow();
        helper.assertTrue(saved.isCompleted(TRIAL), "the invitation is saved with the quests");
        helper.assertFalse(QuestService.canAccept(player, TRIAL,
                Definitions.get(player.level(), ModDatapackRegistries.QUEST, TRIAL).orElseThrow()), "the trial is not repeated");

        helper.assertTrue(JobInvitations.learn(player, smith, BLACKSMITH), "confirmed at Ferrán");
        helper.assertTrue(ClassService.currentJob(player).filter(BLACKSMITH::equals).isPresent(), "now a blacksmith");
        helper.assertFalse(JobInvitations.learn(player, smith, BLACKSMITH), "a second click changes nothing");
        helper.assertFalse(player.getData(ModAttachments.PLAYER_CLASSES).jobFreeUsed(), "a first job uses no free change");
        helper.assertTrue(JobInvitations.offered(player, ferran).isEmpty(), "nothing left to offer");
        helper.assertTrue(key(player).equals(SMITH_GREETING), "back to the greeting");
        helper.succeed();
    }

    /** A3: only at Ferrán, in reach, and only for the job he offers. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theInvitationIsAcceptedOnlyAtFerran(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        TestSupport.passBlacksmithTrial(player);
        helper.assertFalse(JobInvitations.learn(player, null, BLACKSMITH), "no NPC");
        helper.assertFalse(JobInvitations.learn(player, TestSupport.chief(helper), BLACKSMITH), "the chief does not teach it");
        helper.assertFalse(JobInvitations.learn(player, smith, FARMER), "Ferrán does not teach farming");
        smith.teleportTo(smith.getX() + 20, smith.getY(), smith.getZ());
        helper.assertFalse(JobInvitations.learn(player, smith, BLACKSMITH), "too far away");
        helper.assertTrue(ClassService.currentJob(player).isEmpty(), "still no job");
        helper.succeed();
    }

    /**
     * A3: a player with another job sees the ordinary change rules: the first change is free; once it is used a purse that cannot
     * pay keeps the old job and the invitation, and paying works. The Profile offers the other four jobs as before.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void learningReplacesAnotherJobByTheUsualRules(GameTestHelper helper) {
        ServerPlayer free = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        helper.assertTrue(ClassService.chooseJob(free, FARMER), "the other jobs stay open in the Profile");
        helper.assertFalse(ClassService.changeJob(free, BLACKSMITH), "the Profile cannot change to it before the trial");
        TestSupport.passBlacksmithTrial(free);
        helper.assertTrue(JobInvitations.learn(free, smith, BLACKSMITH), "the first change is free");
        helper.assertTrue(ClassService.currentJob(free).filter(BLACKSMITH::equals).isPresent(), "a blacksmith now");

        ServerPlayer poor = TestSupport.fakePlayer(helper);
        ClassService.chooseJob(poor, FARMER);
        ClassService.changeJob(poor, Mitofus.id("fisher"));
        TestSupport.passBlacksmithTrial(poor);
        helper.assertFalse(JobInvitations.learn(poor, smith, BLACKSMITH), "the second change needs gold");
        helper.assertTrue(ClassService.currentJob(poor).filter(Mitofus.id("fisher")::equals).isPresent(), "the old job stays");
        helper.assertTrue(JobInvitations.offered(poor, ModEntities.BLACKSMITH.get()).isPresent(), "and the invitation too");
        Wallet.add(poor, Money.iron(JobDefinition.DEFAULT_CHANGE_COST));
        helper.assertTrue(JobInvitations.learn(poor, smith, BLACKSMITH), "with the gold it works");
        helper.assertValueEqual(Wallet.totalCopper(poor), 0L, "and the gold is paid");
        helper.succeed();
    }

    /** Players who already are blacksmiths keep it, and a Legendary Blacksmith is never offered the ordinary job. */
    @GameTest(template = TestSupport.EMPTY)
    public static void existingBlacksmithsKeepTheirJob(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        EntityType<?> ferran = ModEntities.BLACKSMITH.get();
        ServerPlayer old = TestSupport.fakePlayer(helper);
        ClassService.grantJob(old, BLACKSMITH);
        helper.assertTrue(ClassService.currentJob(old).filter(BLACKSMITH::equals).isPresent(), "kept without any trial");
        helper.assertTrue(JobInvitations.offered(old, ferran).isEmpty(), "nothing to offer them");

        ServerPlayer legend = TestSupport.fakePlayer(helper);
        ClassService.grantJob(legend, LEGENDARY);
        TestSupport.passBlacksmithTrial(legend);
        helper.assertTrue(JobInvitations.offered(legend, ferran).isEmpty(), "no downgrade offered");
        helper.assertFalse(JobInvitations.learn(legend, smith, BLACKSMITH), "nor accepted");
        helper.assertTrue(ClassService.currentJob(legend).filter(LEGENDARY::equals).isPresent(), "still legendary");
        helper.succeed();
    }

    /** Puts a real repair on the anvil for {@code player}, who must have taken the trial. */
    private static void finishTrial(ServerPlayer player, BlacksmithNpc smith) {
        QuestService.accept(player, TRIAL, smith);
        player.experienceLevel = 30;
        takeAnvilResult(player, worn(), new ItemStack(Items.IRON_INGOT), null);
    }

    /**
     * Uses a vanilla anvil menu as a player would: puts the items in, optionally renames, and clicks the result. Empty when the
     * anvil offers nothing to take.
     */
    private static Optional<ItemStack> takeAnvilResult(ServerPlayer player, ItemStack left, ItemStack right, String name) {
        if (player.experienceLevel < 10) {
            player.experienceLevel = 10;
        }
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory());
        anvil.getSlot(AnvilMenu.INPUT_SLOT).set(left);
        anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(right);
        if (name != null) {
            anvil.setItemName(name);
        }
        if (anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem().isEmpty()) {
            return Optional.empty();
        }
        anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        ItemStack taken = anvil.getCarried();
        return taken.isEmpty() ? Optional.empty() : Optional.of(taken);
    }

    /** An iron pickaxe with a quarter of its durability gone. */
    private static ItemStack worn() {
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.setDamageValue(pickaxe.getMaxDamage() / 4);
        return pickaxe;
    }

    private static int progress(ServerPlayer player) {
        Integer stored = QuestService.get(player).active().get(TRIAL);
        return stored == null ? -1 : GoalTracker.milestones(player, JobActivity.ITEM_REPAIRED) - stored;
    }

    private static String key(ServerPlayer player) {
        return ((TranslatableContents) NpcDialogue.line(player, ModEntities.BLACKSMITH.get()).orElseThrow().getContents()).getKey();
    }
}
