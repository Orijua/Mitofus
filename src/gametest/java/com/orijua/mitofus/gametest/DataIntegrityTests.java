package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.sancho.OrbeAurifero;
import com.orijua.mitofus.feature.sancho.SanchoStory;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.storage.Storage;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Checks from the data integrity audit (architecture/data-integrity.md in the docs): quest rewards given once and never left
 * half way by a bad reward (Q3), what the operator's {@code reset all} keeps and clears (Q4), and Sancho's book never spent for
 * nothing (Q5). The quests here are test-only definitions, never loaded into the game.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class DataIntegrityTests {
    private static final ResourceLocation TEST_QUEST = Mitofus.id("test_integrity_quest");
    private static final ResourceLocation TEST_MILESTONE = Mitofus.id("test_integrity_milestone");

    private DataIntegrityTests() {
    }

    /** A quest definition read from JSON, as a datapack would give it. */
    private static QuestDefinition quest(String json) {
        return QuestDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static String milestoneGoal(ResourceLocation milestone) {
        return "\"goal\": {\"type\": \"milestone\", \"milestone\": \"" + milestone + "\"}";
    }

    /** The player has {@code id} active with its goal already met (a milestone goal reached once since accepting). */
    private static void readyToClaim(ServerPlayer player) {
        player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.accept(TEST_QUEST, 0));
        com.orijua.mitofus.feature.quest.goal.GoalTracker.milestone(player, TEST_MILESTONE);
    }

    /** Q3: rewards that name no loaded class or job are skipped; the items and XP still come, once, and the quest can't be claimed again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aBadRewardIsSkippedAndTheOthersAreGivenOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        QuestDefinition quest = quest("{\"name\": \"test\", " + milestoneGoal(TEST_MILESTONE) + ", \"xp_reward\": 40,"
                + " \"item_rewards\": [{\"id\": \"minecraft:diamond\", \"count\": 2}],"
                + " \"class_reward\": \"mitofus:no_such_class\", \"job_reward\": \"mitofus:no_such_job\"}");
        readyToClaim(player);
        PlayerStats before = ProgressionService.get(player);
        PlayerClasses classes = ClassService.classes(player);

        helper.assertTrue(QuestService.claim(player, TEST_QUEST, quest, null) == QuestService.Result.SUCCESS, "claimed");
        PlayerStats after = ProgressionService.get(player);
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 2, "the item reward is given");
        helper.assertTrue(after.level() > before.level() || after.xp() > before.xp(), "the XP is given: " + after);
        helper.assertTrue(ClassService.classes(player).equals(classes), "the unknown class and job change nothing");
        helper.assertTrue(QuestService.get(player).isCompleted(TEST_QUEST), "the quest is done");

        helper.assertTrue(QuestService.claim(player, TEST_QUEST, quest, null) == QuestService.Result.NOT_ACTIVE, "a second claim is refused");
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 2, "nothing is given twice");
        helper.assertTrue(ProgressionService.get(player).equals(after), "no XP twice");
        helper.succeed();
    }

    /** Q3: a class reward with no free slot tells the player and gives no class, but the quest and its other rewards still go through. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aClassRewardWithoutAFreeSlotDoesNotBlockTheQuest(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(player, 0, Mitofus.id("swordsman"));
        QuestDefinition quest = quest("{\"name\": \"test\", " + milestoneGoal(TEST_MILESTONE) + ","
                + " \"item_rewards\": [{\"id\": \"minecraft:emerald\"}], \"class_reward\": \"mitofus:archer\"}");
        readyToClaim(player);

        helper.assertTrue(QuestService.claim(player, TEST_QUEST, quest, null) == QuestService.Result.SUCCESS, "claimed");
        helper.assertFalse(ClassService.classes(player).hasClass(Mitofus.id("archer")), "no free slot at level 1: no class");
        helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 1, "the item reward is still given");
        helper.assertTrue(QuestService.get(player).isCompleted(TEST_QUEST), "the quest is done");
        helper.succeed();
    }

    /** Q3: a full inventory drops the item reward at the player's feet instead of losing it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anItemRewardForAFullInventoryIsDropped(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, new ItemStack(Items.DIRT, 64));
        }
        QuestDefinition quest = quest("{\"name\": \"test\", " + milestoneGoal(TEST_MILESTONE) + ","
                + " \"item_rewards\": [{\"id\": \"minecraft:emerald\", \"count\": 3}]}");
        readyToClaim(player);
        int dropped = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(4))
                .size();

        helper.assertTrue(QuestService.claim(player, TEST_QUEST, quest, null) == QuestService.Result.SUCCESS, "claimed");
        int emeralds = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(4))
                .stream().filter(item -> item.getItem().is(Items.EMERALD)).mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(emeralds == 3, "the reward lies on the ground: " + emeralds + " (other drops before: " + dropped + ")");
        helper.succeed();
    }

    /**
     * Q4: the operator's {@code reset all} starts the character over. It keeps the save version, the copies of unreadable data
     * and the vanilla inventory; it clears progression, quests, money, paid storage with its items and the apprentice roster.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void resetAllKeepsAndClearsWhatItSays(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        int version = player.getData(ModAttachments.SAVE_VERSION.get());
        CompoundTag unreadable = new CompoundTag();
        CompoundTag record = new CompoundTag();
        record.putInt("raw", 5);
        unreadable.put("some_attachment", record);
        player.setData(ModAttachments.UNREADABLE.get(), unreadable);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        ClassService.chooseClass(player, 0, Mitofus.id("swordsman"));
        ProgressionService.set(player, new PlayerStats(12, 40, 3, 9, 4, 2, 1, 5, 700, 5));
        player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.complete(TEST_QUEST));
        player.setData(ModAttachments.PURSE.get(), new Purse(50L));
        CompoundTag items = new CompoundTag();
        items.putString("marker", "kept items");
        player.setData(ModAttachments.STORAGE.get(), new Storage(2, 7, items));
        player.setData(ModAttachments.APPRENTICES.get(), List.of(UUID.randomUUID()));

        var source = player.createCommandSourceStack().withPermission(4);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "mitofus reset all");

        helper.assertValueEqual(player.getData(ModAttachments.SAVE_VERSION.get()), version, "the save version is kept");
        helper.assertTrue(player.getData(ModAttachments.UNREADABLE.get()).getCompound("some_attachment").getInt("raw") == 5,
                "the copies of unreadable data are kept");
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3, "the vanilla inventory is kept");
        helper.assertTrue(ProgressionService.get(player).level() == 1 && ProgressionService.get(player).smithingXp() == 0,
                "progression starts over: " + ProgressionService.get(player));
        helper.assertTrue(ClassService.classes(player).classIds().isEmpty(), "no classes");
        helper.assertTrue(QuestService.get(player).equals(PlayerQuests.EMPTY), "no quests");
        helper.assertTrue(player.getData(ModAttachments.PURSE.get()).equals(Purse.EMPTY), "the purse is emptied");
        helper.assertTrue(player.getData(ModAttachments.STORAGE.get()).equals(Storage.NONE), "the paid storage and its items are gone");
        helper.assertTrue(player.getData(ModAttachments.APPRENTICES.get()).isEmpty(), "the apprentice roster is cleared");
        helper.succeed();
    }

    /**
     * Q5: if a datapack changes Sancho's legacy so that reading cannot complete it (a giver, another goal, or no legacy at all),
     * the book is refused untouched: nothing is spent and nothing is reset. With the shipped legacy it then reads normally.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBookIsLeftUnreadIfReadingCannotCompleteTheLegacy(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ClassService.chooseClass(player, 0, Mitofus.id("swordsman"));
        SkillService.learn(player, Mitofus.id("rending_slash"));
        ProgressionService.set(player, new PlayerStats(12, 40, 3, 9, 4, 2, 1, 5, 700, 5));
        player.getInventory().add(new ItemStack(ModItems.ORBE_AURIFERO.get()));
        PlayerStats grown = ProgressionService.get(player);
        var skills = SkillService.get(player);

        List<Optional<QuestDefinition>> changed = List.of(
                Optional.empty(),
                Optional.of(quest("{\"name\": \"legacy\", " + milestoneGoal(SanchoStory.READ) + ", \"giver\": \"mitofus:village_chief\"}")),
                Optional.of(quest("{\"name\": \"legacy\", " + milestoneGoal(TEST_MILESTONE) + "}")));
        for (Optional<QuestDefinition> legacy : changed) {
            helper.assertFalse(OrbeAurifero.read(player, legacy), "refused with " + legacy);
            helper.assertTrue(player.getInventory().countItem(ModItems.ORBE_AURIFERO.get()) == 1, "the book is kept");
            helper.assertTrue(ProgressionService.get(player).equals(grown), "stats are untouched");
            helper.assertTrue(SkillService.get(player).equals(skills), "skills are untouched");
            helper.assertFalse(QuestService.get(player).isCompleted(SanchoStory.LEGACY), "the legacy is not done");
        }

        helper.assertTrue(OrbeAurifero.read(player), "the shipped legacy reads");
        helper.assertTrue(QuestService.get(player).isCompleted(SanchoStory.LEGACY), "and is completed");
        helper.assertTrue(player.getInventory().countItem(ModItems.ORBE_AURIFERO.get()) == 0, "the book is spent");
        helper.succeed();
    }
}
