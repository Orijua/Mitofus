package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.dialogue.NpcDialogue;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/**
 * Ferrán's optional blacksmith trial: accepting it changes nothing else, only a real repair after accepting counts (vanilla anvil or
 * crafting grid, per player), and finishing it neither opens nor gives anything of the profession.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BlacksmithTrialTests {
    private static final ResourceLocation TRIAL = TestSupport.BLACKSMITH_TRIAL;
    private static final ResourceLocation FIREWOOD = Mitofus.id("smith_firewood");
    private static final String SMITH_GREETING = "dialogue.mitofus.blacksmith.greeting";
    private static final String SMITH_READY = "dialogue.mitofus.blacksmith.quest_ready";

    private BlacksmithTrialTests() {
    }

    /** A1: the trial is one of Ferrán's quests to take; taking it assigns nothing, takes no money and leaves his other quests open. */
    @GameTest(template = TestSupport.EMPTY)
    public static void acceptingTheTrialChangesNothingElse(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        Wallet.add(player, Money.iron(5));
        long money = Wallet.totalCopper(player);
        helper.assertFalse(QuestService.get(player).isActive(TRIAL), "nothing starts on its own");
        helper.assertTrue(QuestService.accept(player, TRIAL, smith) == QuestService.Result.SUCCESS, "taken at Ferrán");
        helper.assertTrue(ProfessionService.get(player).masteries().isEmpty(), "no mastery");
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

    /** The trial is only an introduction: smithing works without it, and finishing it assigns no mastery and takes no money. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTrialLocksAndGrantsNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(ProgressionRules.smithingXpFor(50)));
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 50, "the level counts without the trial");
        helper.assertTrue(ProfessionService.master(player, ClassService.BLACKSMITH, Optional.empty()), "and so does the mastery");
        ProfessionService.resetMasteries(player);

        Wallet.add(player, Money.iron(5));
        long money = Wallet.totalCopper(player);
        finishTrial(player, smith);
        helper.assertTrue(QuestService.claim(player, TRIAL, smith) == QuestService.Result.SUCCESS, "claimed at Ferrán");
        helper.assertTrue(ProfessionService.get(player).masteries().isEmpty(), "no mastery is assigned");
        helper.assertValueEqual(Wallet.totalCopper(player), money, "nothing is paid");
        helper.assertTrue(key(player).equals(SMITH_GREETING), "and he greets as usual: " + key(player));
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
