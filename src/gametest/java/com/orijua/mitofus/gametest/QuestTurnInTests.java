package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.bag.MaterialsBag;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.QuestTurnIn;
import com.orijua.mitofus.feature.quest.QuestTurnIn.Requirement;
import com.orijua.mitofus.feature.quest.QuestTurnIn.Route;
import com.orijua.mitofus.feature.quest.goal.DeliverGoal;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** What the Quests tab and the HUD say a quest needs next agrees with the rules that claim and deliver it. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class QuestTurnInTests {
    private static final ResourceLocation FIREWOOD = Mitofus.id("smith_firewood");
    private static final ResourceLocation GRAND_MASTER = Mitofus.id("grade_swordsman_grand_master");

    private QuestTurnInTests() {
    }

    private static QuestDefinition quest(GameTestHelper helper, String id) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.QUEST, Mitofus.id(id)).orElseThrow();
    }

    private static int carried(ServerPlayer player, ResourceLocation id) {
        QuestDefinition quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).orElseThrow();
        return QuestTurnIn.carried(player.getInventory(), (DeliverGoal) QuestService.goal(player, id, quest));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void carriedItemsAreTheOnesADeliveryTakes(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        QuestService.accept(player, FIREWOOD, smith);
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 20));
        player.getInventory().add(new ItemStack(ModItems.MATERIALS_BAG.get()));
        player.setData(ModAttachments.MATERIALS_BAG.get(), MaterialsBag.EMPTY.with(MaterialsBag.DEFAULT,
                List.of(new MaterialsBag.Entry(0, (CompoundTag) new ItemStack(Items.OAK_LOG, 64).save(player.registryAccess())))));
        helper.assertTrue(carried(player, FIREWOOD) == 0, "neither iron nor logs in the bag are carried logs");
        helper.assertTrue(QuestService.deliver(player, FIREWOOD, smith) == QuestService.Result.NOTHING_TO_DELIVER, "nor delivered");

        player.getInventory().add(new ItemStack(Items.OAK_LOG, 30));
        player.getInventory().add(new ItemStack(Items.BIRCH_LOG, 10));
        PlayerQuests before = QuestService.get(player);
        helper.assertTrue(carried(player, FIREWOOD) == 40, "logs of any kind add up");
        helper.assertTrue(QuestService.get(player).equals(before) && player.getInventory().countItem(Items.OAK_LOG) == 30,
                "counting delivers nothing");

        QuestService.deliver(player, FIREWOOD, smith);
        helper.assertTrue(QuestService.get(player).active().get(FIREWOOD) == 40 && carried(player, FIREWOOD) == 0,
                "delivered logs are not carried any more");
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 64));
        helper.assertTrue(carried(player, FIREWOOD) == 64, "more than the 24 missing is still what is carried");
        helper.succeed();
    }

    /** What the detail says of carried logs (#1091): 16 of 64 right after accepting, all 64, and only what is still missing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aDeliverySaysHowManyItemsAreCarried(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = TestSupport.smith(helper);
        QuestService.accept(player, FIREWOOD, smith);
        assertDelivery(helper, player, "screen.mitofus.quest_status_to_deliver", 0, 64);
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 16));
        assertDelivery(helper, player, "screen.mitofus.quest_status_to_deliver", 16, 64);
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 48));
        assertDelivery(helper, player, "screen.mitofus.quest_status_carrying", 64, 64);

        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 40));
        QuestService.deliver(player, FIREWOOD, smith);
        assertDelivery(helper, player, "screen.mitofus.quest_status_to_deliver", 0, 24);
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 64));
        assertDelivery(helper, player, "screen.mitofus.quest_status_carrying", 24, 24);
        helper.succeed();
    }

    private static void assertDelivery(GameTestHelper helper, ServerPlayer player, String key, int carried, int missing) {
        QuestDefinition firewood = quest(helper, "smith_firewood");
        int left = QuestService.goal(player, FIREWOOD, firewood).target()
                - QuestService.progress(player, FIREWOOD, firewood, QuestService.get(player).active().get(FIREWOOD));
        Component expected = Component.translatable(key, carried, missing);
        Component text = QuestTurnIn.deliveryText(left, carried(player, FIREWOOD));
        helper.assertTrue(text.equals(expected), "expected " + expected + " but was " + text);
    }

    /** A Grand Master run from before its goal changed still asks for ingots, a new one for kills. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anOldRunKeepsItsDelivery(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.accept(GRAND_MASTER, 3));
        player.getInventory().add(new ItemStack(ModItems.WOLFRAM_INGOT.get(), 2));
        helper.assertTrue(carried(player, GRAND_MASTER) == 2, "the old delivery counts carried ingots");
        player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.accept(GRAND_MASTER, 3).onCurrentGoal(GRAND_MASTER));
        helper.assertFalse(QuestService.goal(player, GRAND_MASTER, quest(helper, GRAND_MASTER.getPath())) instanceof DeliverGoal,
                "a new run delivers nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theMissingBranchesAndLevelAreNamed(GameTestHelper helper) {
        QuestDefinition unlock = quest(helper, "arcane_duelist_fire_unlock");
        ServerPlayer newcomer = TestSupport.fakePlayer(helper);
        List<Component> missing = QuestTurnIn.missingRequirements(newcomer, unlock).orElseThrow();
        helper.assertTrue(missing.size() == 4, "three branches and the level: " + missing);
        helper.assertTrue(QuestTurnIn.requirement(Optional.of(missing)) == Requirement.MISSING, "missing");

        ServerPlayer duelist = TestSupport.arcaneDuelist(helper, false);
        helper.assertTrue(QuestService.fitsFinalClass(duelist, unlock)
                && QuestTurnIn.requirement(QuestTurnIn.missingRequirements(duelist, unlock)) == Requirement.MET, "met, as for the claim");
        TestSupport.characterLevel(duelist, 49);
        helper.assertTrue(!QuestService.fitsFinalClass(duelist, unlock)
                && QuestTurnIn.missingRequirements(duelist, unlock).orElseThrow()
                        .equals(List.of(Component.translatable("screen.mitofus.quest_status_level", 50))), "only the level asked for, not the player's");

        // A grade quest's class is only asked for on accepting it: it must not look like a claim requirement.
        helper.assertTrue(QuestTurnIn.missingRequirements(newcomer, quest(helper, GRAND_MASTER.getPath())).orElseThrow().isEmpty(),
                "the claim does not check required_class");
        helper.assertTrue(QuestTurnIn.requirement(Optional.empty()) == Requirement.UNKNOWN, "a class that is not loaded");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theRouteFollowsTheBoardOnlyForItsCommissions(GameTestHelper helper) {
        QuestDefinition commission = quest(helper, "covadonga_wood");
        QuestDefinition smiths = quest(helper, "smith_firewood");
        QuestDefinition own = quest(helper, "moonlit_hunt");
        helper.assertTrue(QuestTurnIn.route(commission, Optional.empty()) == Route.UNKNOWN, "an unknown board is not a missing one");
        helper.assertTrue(QuestTurnIn.route(smiths, Optional.empty()) == Route.PLACE, "the smith does not depend on it");
        helper.assertTrue(QuestTurnIn.route(own, Optional.empty()) == Route.QUESTS_TAB, "nor a quest nobody gives");
        for (BoardState state : BoardState.values()) {
            helper.assertTrue(QuestTurnIn.route(commission, Optional.of(state)) == Route.PLACE, "the board or the chief: " + state);
            helper.assertTrue(QuestTurnIn.route(own, Optional.of(state)) == Route.QUESTS_TAB, "the Quests tab: " + state);
        }
        helper.succeed();
    }
}
