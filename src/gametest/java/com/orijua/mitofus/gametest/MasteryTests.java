package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.MasteryBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.MasteryRules;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/**
 * Every profession rises to 50 and two masteries go on: the cap, taking and changing a mastery, what it gives, the legendary blacksmith,
 * and characters saved before any of it existed.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MasteryTests {
    private static final ResourceLocation BLACKSMITH = ClassService.BLACKSMITH;
    private static final ResourceLocation FARMER = Mitofus.id("farmer");
    private static final ResourceLocation FISHER = Mitofus.id("fisher");
    private static final ResourceLocation TAILOR = Mitofus.id("tailor");
    private static final ResourceLocation WOODCUTTER = Mitofus.id("woodcutter");
    private static final ResourceLocation HEIR = Mitofus.id("legendary_blacksmith");
    private static final int XP_50 = 25_000;

    private MasteryTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
    }

    /** A player whose professions of the list are all at level 50. */
    private static ServerPlayer atFifty(GameTestHelper helper, ResourceLocation... professions) {
        ServerPlayer player = player(helper);
        for (ResourceLocation profession : professions) {
            if (profession.equals(BLACKSMITH)) {
                ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(XP_50));
            } else {
                ProfessionService.setLevel(player, profession, 50);
            }
        }
        return player;
    }

    private static boolean take(ServerPlayer player, ResourceLocation profession) {
        return ProfessionService.master(player, profession, Optional.empty());
    }

    private static boolean change(ServerPlayer player, ResourceLocation leaving, ResourceLocation profession) {
        return ProfessionService.master(player, profession, Optional.of(leaving));
    }

    private static List<ResourceLocation> masteries(ServerPlayer player) {
        return ProfessionService.get(player).masteries();
    }

    private static int level(ServerPlayer player, ResourceLocation profession) {
        return ProfessionService.workingLevel(player, profession);
    }

    private static void harvest(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        player.serverLevel().setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
        player.serverLevel().setBlock(pos, wheat.getStateForAge(wheat.getMaxAge()), Block.UPDATE_CLIENTS);
        player.gameMode.destroyBlock(pos);
    }

    private static void login(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    /** A character read from {@code attachments} as saved by an earlier build, before any login. */
    private static ServerPlayer saved(GameTestHelper helper, String attachments) {
        try {
            return loaded(helper, TagParser.parseTag(attachments));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static ServerPlayer loaded(GameTestHelper helper, CompoundTag attachments) {
        ServerPlayer player = player(helper);
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        player.load(file);
        return player;
    }

    private static ServerPlayer rejoined(GameTestHelper helper, ServerPlayer player) {
        ServerPlayer again = loaded(helper, player.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY));
        login(again);
        return again;
    }

    private static String stats(int freePoints, int dexterity, int smithingXp) {
        return "\"mitofus:player_stats\": {level: 12, xp: 340, free_points: %d, strength: 7, stamina: 6, agility: 4, intelligence: 3, dexterity: %d, smithing_xp: %d}"
                .formatted(freePoints, dexterity, smithingXp);
    }

    // ---- The cap ----

    @GameTest(template = TestSupport.EMPTY)
    public static void everyProfessionStopsAtFiftyUntilItIsAMastery(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (var profession : ProfessionService.all(player)) {
            helper.assertValueEqual(level(player, profession.id()), 0, "open from the start: " + profession.id());
            helper.assertValueEqual(ProfessionService.cap(player, profession.id()), 50, "and up to 50");
        }
        player.setData(ModAttachments.PLAYER_PROFESSIONS, PlayerProfessions.EMPTY.withXp(FARMER, XP_50 - 5));
        ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(XP_50 - 5));
        for (int i = 0; i < 3; i++) {
            harvest(helper, player);
            ProgressionService.addSmithingXp(player, 100);
        }
        helper.assertValueEqual(ProfessionService.get(player).xp(FARMER), XP_50, "the XP stops exactly at level 50");
        helper.assertValueEqual(ProgressionService.get(player).smithingXp(), XP_50, "the blacksmith's too");
        helper.assertTrue(masteries(player).isEmpty(), "nothing is assigned by itself");

        helper.assertTrue(take(player, FARMER) && take(player, BLACKSMITH), "both taken");
        harvest(helper, player);
        ProgressionService.addSmithingXp(player, 100);
        helper.assertValueEqual(ProfessionService.get(player).xp(FARMER), XP_50 + 10, "a mastery goes on");
        helper.assertTrue(ProgressionService.get(player).smithingXp() > XP_50, "in both kinds of level");
        helper.assertValueEqual(ProfessionService.cap(player, FARMER), 100, "up to 100");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void xpAboveFiftySleepsUntilTheMastery(GameTestHelper helper) {
        ServerPlayer player = saved(helper, "{" + stats(5, 9, 64_000) + ", \"mitofus:player_professions\": {xp: {\"mitofus:farmer\": 100000}}, "
                + "\"mitofus:player_classes\": {slots: [], job: \"mitofus:blacksmith\", job_free_used: 1b}}");
        login(player);
        helper.assertTrue(level(player, FARMER) == 50 && level(player, BLACKSMITH) == 50, "both work as 50");
        helper.assertValueEqual(ProfessionService.level(player, FARMER).orElseThrow().reachedMilestones(), List.of(25, 50), "with the milestones of everyone");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 50, "and no blacksmith bonus: the old job is no mastery");
        harvest(helper, player);
        ProgressionService.addSmithingXp(player, 500);
        helper.assertValueEqual(ProfessionService.get(player).xp(FARMER), 100_000, "no XP is lost or added");
        helper.assertValueEqual(ProgressionService.get(player).smithingXp(), 64_000, "in the blacksmith either");

        long money = Wallet.totalCopper(player);
        helper.assertTrue(take(player, FARMER) && take(player, BLACKSMITH), "the first two are free for them too");
        helper.assertValueEqual(Wallet.totalCopper(player), money, "nothing paid, though the old free change was used");
        helper.assertTrue(level(player, FARMER) == 100 && level(player, BLACKSMITH) == 80, "the real levels wake up");
        helper.assertValueEqual(ProfessionService.level(player, FARMER).map(ProfessionLevel::nextMilestone).orElse(-1), 0, "and the milestone of 100");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 85, "with the five levels of the mastery");
        helper.succeed();
    }

    // ---- Taking and changing ----

    @GameTest(template = TestSupport.EMPTY)
    public static void twoMasteriesAtMostAndTheFirstChangeIsFree(GameTestHelper helper) {
        ServerPlayer player = atFifty(helper, FARMER, FISHER, TAILOR, BLACKSMITH);
        ProfessionService.setLevel(player, WOODCUTTER, 49);
        helper.assertFalse(take(player, WOODCUTTER), "49 is not enough");
        helper.assertFalse(take(player, HEIR), "a legendary form is only a quest's");
        helper.assertFalse(take(player, Mitofus.id("no_such_job")), "nor something unknown");
        helper.assertTrue(take(player, FARMER), "the first");
        helper.assertFalse(change(player, FARMER, FISHER), "nobody leaves one while a place is free");
        helper.assertTrue(take(player, FISHER), "the second");
        helper.assertFalse(take(player, TAILOR), "there is no third");
        helper.assertFalse(change(player, WOODCUTTER, TAILOR), "nor in the place of one that is not held");
        helper.assertValueEqual(masteries(player), List.of(FARMER, FISHER), "nothing moved");

        helper.assertTrue(change(player, FISHER, TAILOR), "the first change is free, with an empty purse");
        helper.assertValueEqual(masteries(player), List.of(FARMER, TAILOR), "changed");
        helper.assertFalse(change(player, FISHER, TAILOR), "the same click again is refused");

        long price = Money.iron(MasteryBalance.current().changeCost());
        Wallet.add(player, price - 1);
        long before = Wallet.totalCopper(player);
        PlayerProfessions held = ProfessionService.get(player);
        helper.assertFalse(change(player, TAILOR, BLACKSMITH), "the next one costs more than that");
        helper.assertTrue(Wallet.totalCopper(player) == before && ProfessionService.get(player).equals(held), "and nothing was taken or changed");
        Wallet.add(player, price + 1);
        helper.assertTrue(change(player, TAILOR, BLACKSMITH), "paid");
        helper.assertValueEqual(Wallet.balance(player), price, "the price of the data, once");
        helper.assertFalse(change(player, TAILOR, BLACKSMITH), "a repeated click");
        helper.assertValueEqual(Wallet.balance(player), price, "charges nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theMasteryLeftBehindKeepsItsXpAndLosesWhatItGave(GameTestHelper helper) {
        ServerPlayer player = atFifty(helper, FARMER, FISHER);
        ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(ProgressionRules.smithingXpFor(80)));
        take(player, BLACKSMITH);
        take(player, FARMER);
        helper.assertTrue(SkillService.get(player).knows(Mitofus.id("iron_guard")) && SkillService.get(player).knows(Mitofus.id("blacksmith_rage")),
                "the two blacksmith skills");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 85, "80 and 5");
        change(player, BLACKSMITH, FISHER);
        helper.assertFalse(SkillService.get(player).knows(Mitofus.id("iron_guard")) || SkillService.get(player).knows(Mitofus.id("blacksmith_rage")),
                "they go with the mastery");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 50, "it works as 50");
        helper.assertValueEqual(ProgressionService.get(player).smithingXp(), ProgressionRules.smithingXpFor(80), "and keeps its XP");
        TestSupport.setIron(player, Money.iron(50));
        helper.assertTrue(change(player, FARMER, BLACKSMITH), "back again");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 85, "at its real level");
        helper.succeed();
    }

    // ---- Attributes and starting points ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theThreePointsArriveOnce(GameTestHelper helper) {
        ServerPlayer fresh = player(helper);
        login(fresh);
        helper.assertValueEqual(ProgressionService.get(fresh).freePoints(), 5, "a new character starts with five");
        fresh = rejoined(helper, fresh);
        helper.assertValueEqual(ProgressionService.get(fresh).freePoints(), 5, "and gets no more");

        for (String job : List.of("", ", \"mitofus:player_classes\": {slots: [], job: \"mitofus:woodcutter\"}")) {
            ServerPlayer old = saved(helper, "{" + stats(1, 9, 700) + job + "}");
            helper.assertValueEqual(ProgressionService.effectiveStats(old).strength(), 6 + 7, "no attributes from the old job");
            login(old);
            PlayerStats after = ProgressionService.get(old);
            helper.assertTrue(after.freePoints() == 4 && after.strength() == 7 && after.dexterity() == 9, "three free points, nothing else moves: " + after);
            login(old);
            old = rejoined(helper, old);
            helper.assertTrue(ProgressionService.get(old).equals(after), "once: " + ProgressionService.get(old));
            ServerPlayer respawned = player(helper);
            respawned.restoreFrom(old, false);
            login(respawned);
            helper.assertTrue(ProgressionService.get(respawned).equals(after), "nor after dying");
        }

        ServerPlayer unreadable = saved(helper, "{\"mitofus:player_stats\": {level: \"twelve\"}}");
        login(unreadable);
        login(unreadable);
        helper.assertTrue(PreservedAttachments.unresolved(unreadable, "player_stats"), "unreadable stats keep waiting for their original");
        helper.assertTrue(ProgressionService.get(unreadable).equals(PlayerStats.starting(Balance.current())), "and are given nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyALegendaryFormMayGiveAttributes(GameTestHelper helper) {
        String ordinary = "{\"name\": \"x\", \"bonus_stats\": {\"strength\": 1}}";
        var ops = helper.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        helper.assertTrue(JobDefinition.CODEC.parse(ops, com.google.gson.JsonParser.parseString(ordinary)).isError(), "refused in an ordinary profession");
        helper.assertTrue(JobDefinition.CODEC.parse(ops, com.google.gson.JsonParser.parseString(
                ordinary.replace("}}", "}, \"legendary_form_of\": \"mitofus:farmer\"}"))).isSuccess(), "fine in a legendary form");
        helper.succeed();
    }

    /** An old blacksmith's gear that asked for the attributes of the job stays where it was. */
    @GameTest(template = TestSupport.EMPTY)
    public static void equipmentIsNeverLostWithTheAttributes(GameTestHelper helper) {
        ServerPlayer player = saved(helper, "{" + stats(0, 0, 0) + ", \"mitofus:player_classes\": {slots: [], job: \"mitofus:blacksmith\"}}");
        ItemStack helmet = new ItemStack(Items.NETHERITE_HELMET);
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        player.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
        player.setItemSlot(EquipmentSlot.MAINHAND, sword.copy());
        login(player);
        helper.assertTrue(ItemStack.matches(player.getItemBySlot(EquipmentSlot.HEAD), helmet) && ItemStack.matches(player.getMainHandItem(), sword),
                "still worn and held");
        helper.succeed();
    }

    // ---- The Heir of Sancho II ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aSavedLegendaryBlacksmithKeepsEverything(GameTestHelper helper) {
        ServerPlayer player = saved(helper, "{" + stats(5, 9, 1500) + ", \"mitofus:player_professions\": {xp: {\"mitofus:farmer\": 640}}, "
                + "\"mitofus:player_identity\": {titles: [\"mitofus:one_who_became_a_legend\"]}, "
                + "\"mitofus:player_classes\": {slots: [], job: \"mitofus:legendary_blacksmith\", job_free_used: 1b}}");
        player.getInventory().add(new ItemStack(com.orijua.mitofus.core.registry.ModItems.GUADALETE_BLUEPRINT.get()));
        Wallet.add(player, Money.iron(3));
        long money = Wallet.totalCopper(player);
        login(player);
        helper.assertTrue(ProfessionService.holds(player, HEIR), "the right to forge");
        helper.assertTrue(GuadaleteTests.anvilWithGuadaleteInputs(helper, player).canForge(), "the Guadalete");
        helper.assertValueEqual(masteries(player), List.of(BLACKSMITH), "the blacksmith mastery, below 50, and no other");
        helper.assertValueEqual(ProgressionService.blacksmith(player).base(), 12, "the same level");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 12 + 15, "with his fifteen");
        var stats = ProgressionService.effectiveStats(player);
        helper.assertValueEqual(stats.dexterity() - ProgressionService.get(player).dexterity(), 8, "his +8 DEX over the points he spent");
        helper.assertTrue(player.getData(ModAttachments.PLAYER_IDENTITY).hasTitle(Mitofus.id("one_who_became_a_legend")), "the title");
        helper.assertValueEqual(player.getInventory().countItem(com.orijua.mitofus.core.registry.ModItems.GUADALETE_BLUEPRINT.get()), 1, "the blueprint");
        helper.assertValueEqual(Wallet.totalCopper(player), money, "nothing charged");
        helper.assertValueEqual(ProfessionService.get(player).xp(FARMER), 640, "nor lost");
        PlayerProfessions after = ProfessionService.get(player);
        helper.assertTrue(ProfessionService.get(rejoined(helper, player)).equals(after), "the same after joining again");

        // He may leave the mastery: the form and its attributes wait, the right stays, and he needs no level to come back.
        ProfessionService.setLevel(player, FARMER, 50);
        ProfessionService.setLevel(player, FISHER, 50);
        take(player, FARMER);
        helper.assertTrue(change(player, BLACKSMITH, FISHER), "his first change is free");
        helper.assertValueEqual(ProgressionService.effectiveStats(player).dexterity(), stats.dexterity() - 8, "the attributes go with the form");
        helper.assertTrue(GuadaleteTests.anvilWithGuadaleteInputs(helper, player).canForge(), "the right does not");
        login(player);
        helper.assertValueEqual(masteries(player), List.of(FISHER, FARMER), "a login does not undo his choice");
        TestSupport.setIron(player, Money.iron(50));
        helper.assertTrue(change(player, FISHER, BLACKSMITH), "back at level 12");
        helper.assertTrue(ProgressionService.effectiveStats(player).equals(stats), "as he was");
        helper.succeed();
    }

    /** Nothing is written beside data that could not be read, and the heir gets the rest once it comes back. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHeirWaitsForUnreadableData(GameTestHelper helper) {
        String heir = "\"mitofus:player_classes\": {slots: [], job: \"mitofus:legendary_blacksmith\"}";
        ServerPlayer noProfessions = saved(helper, "{" + stats(5, 9, 1500) + ", " + heir + ", \"mitofus:player_professions\": {xp: \"many\"}}");
        login(noProfessions);
        helper.assertTrue(ProfessionService.get(noProfessions).equals(PlayerProfessions.EMPTY), "no mastery beside the original");
        helper.assertTrue(GuadaleteTests.anvilWithGuadaleteInputs(helper, noProfessions).canForge(), "but the right to forge holds");

        ServerPlayer noSkills = saved(helper, "{" + stats(5, 9, 1500) + ", " + heir + ", \"mitofus:player_skills\": {learned: 3}}");
        login(noSkills);
        helper.assertValueEqual(masteries(noSkills), List.of(BLACKSMITH), "the heir's mastery");
        helper.assertTrue(SkillService.get(noSkills).learned().isEmpty(), "no skill is written beside the original");
        noSkills.removeData(ModAttachments.UNREADABLE);
        login(noSkills);
        helper.assertTrue(SkillService.get(noSkills).knows(Mitofus.id("sancho_link")), "they come once the saved ones are back");
        helper.succeed();
    }

    /** One who had read Sancho's book and then changed job gets the form back: his quest says so. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theCompletedLegacyIsEnough(GameTestHelper helper) {
        ServerPlayer player = saved(helper, "{" + stats(5, 9, 1500) + ", \"mitofus:player_quests\": {completed: [\"mitofus:sancho_legacy\"]}, "
                + "\"mitofus:player_classes\": {slots: [], job: \"mitofus:farmer\", job_free_used: 1b}}");
        helper.assertTrue(QuestService.get(player).isCompleted(Mitofus.id("sancho_legacy")), "the quest was read");
        login(player);
        helper.assertTrue(ProfessionService.holds(player, HEIR) && masteries(player).equals(List.of(BLACKSMITH)), "the heir again");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLegendaryFormWaitsForAPlace(GameTestHelper helper) {
        ServerPlayer player = atFifty(helper, FARMER, FISHER);
        take(player, FARMER);
        take(player, FISHER);
        var stats = ProgressionService.effectiveStats(player);
        TestSupport.heir(player);
        helper.assertValueEqual(masteries(player), List.of(FARMER, FISHER), "the two masteries stay");
        helper.assertTrue(ProgressionService.effectiveStats(player).equals(stats) && ProgressionService.effectiveSmithingLevel(player) == 0, "the form waits");
        helper.assertTrue(GuadaleteTests.anvilWithGuadaleteInputs(helper, player).canForge(), "the right to forge does not");
        helper.assertTrue(ProfessionService.check(player, BLACKSMITH, Optional.empty()) == MasteryRules.Check.NO_PLACE && ProfessionService.ready(player, BLACKSMITH),
                "the Profile offers it at any level");
        login(player);
        helper.assertValueEqual(masteries(player), List.of(FARMER, FISHER), "still waiting after a login");
        helper.assertTrue(change(player, FISHER, BLACKSMITH), "given the place, free as any first change");
        helper.assertValueEqual(ProgressionService.effectiveSmithingLevel(player), 15, "his fifteen levels");
        helper.assertTrue(SkillService.get(player).knows(Mitofus.id("sancho_link")), "and his skill");
        helper.succeed();
    }
}
