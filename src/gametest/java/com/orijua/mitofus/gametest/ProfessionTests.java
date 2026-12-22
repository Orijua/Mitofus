package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Jobs that are learned once and keep their own level, with the farmer as the first one: how it is learned, what gives XP and what does
 * not, and that nothing else of the character changes. Harvests are real block breaks by a player that is not a fake one.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ProfessionTests {
    private static final ResourceLocation FARMER = Mitofus.id("farmer");
    private static final ResourceLocation WOODCUTTER = Mitofus.id("woodcutter");
    private static final ResourceLocation TAILOR = Mitofus.id("tailor");
    /** The one basic job without a level of this kind: its level is the smithing one. */
    private static final ResourceLocation BLACKSMITH = ClassService.BLACKSMITH;
    private static final int CROP_XP = 10;

    private ProfessionTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
    }

    private static ServerPlayer farmer(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.assertTrue(ClassService.chooseJob(player, FARMER), "the farmer job is chosen");
        return player;
    }

    private static BlockState ripe(Block crop) {
        return ((CropBlock) crop).getStateForAge(((CropBlock) crop).getMaxAge());
    }

    private static BlockPos field(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 2, 1));
    }

    /** Puts {@code state} on farmland and has {@code player} break it. */
    private static boolean harvest(ServerPlayer player, BlockPos pos, BlockState state) {
        ServerLevel level = player.serverLevel();
        level.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return player.gameMode.destroyBlock(pos);
    }

    private static boolean harvestWheat(GameTestHelper helper, ServerPlayer player) {
        return harvest(player, field(helper), ripe(Blocks.WHEAT));
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp().getOrDefault(FARMER, -1);
    }

    private static int level(ServerPlayer player) {
        return ProfessionService.level(player, FARMER).map(ProfessionLevel::level).orElse(-1);
    }

    private static int cropCount(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.CROPS_HARVESTED));
    }

    private static void login(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    private static void load(ServerPlayer player, CompoundTag attachments) {
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        player.load(file);
    }

    private static CompoundTag save(ServerPlayer player) {
        return player.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void cropsGiveNoXpUntilTheFarmerIsLearned(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.assertTrue(harvestWheat(helper, player), "anyone can harvest");
        helper.assertValueEqual(cropCount(player), 1, "the quest count moves as before");
        helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "nothing is learned by harvesting");

        helper.assertFalse(ClassService.chooseJob(player, Mitofus.id("no_such_job")), "an unknown job is refused");
        helper.assertFalse(ClassService.changeJob(player, FARMER), "there is no job to change yet");
        helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "a refused request teaches nothing");

        helper.assertTrue(ClassService.chooseJob(player, FARMER), "chosen");
        helper.assertValueEqual(xp(player), 0, "learned, and the earlier harvest is not paid afterwards");
        harvestWheat(helper, player);
        helper.assertValueEqual(xp(player), CROP_XP, "now a ripe crop gives XP");
        helper.assertValueEqual(cropCount(player), 2, "and the quest count still moves one by one");
        helper.assertFalse(ClassService.chooseJob(player, FARMER), "choosing again is refused");
        helper.assertValueEqual(xp(player), CROP_XP, "and changes nothing");
        helper.succeed();
    }

    /** The job change keeps its prices: a purse that cannot pay learns nothing, and coming back to a learned job is an ordinary change. */
    @GameTest(template = TestSupport.EMPTY)
    public static void learningFollowsTheOrdinaryJobPrices(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ClassService.grantJob(player, BLACKSMITH);
        helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "a job without a level of its own is not learned");
        helper.assertTrue(ClassService.changeJob(player, WOODCUTTER), "the free change");
        helper.assertFalse(ClassService.changeJob(player, FARMER), "the purse cannot pay");
        helper.assertFalse(ProfessionService.get(player).learned(FARMER), "so nothing is learned");

        Wallet.add(player, Money.iron(3));
        long before = Wallet.totalCopper(player);
        helper.assertTrue(ClassService.changeJob(player, FARMER), "paid");
        long price = before - Wallet.totalCopper(player);
        helper.assertTrue(price > 0 && ProfessionService.get(player).learned(FARMER), "learned for the ordinary price");
        harvestWheat(helper, player);
        helper.assertTrue(ClassService.changeJob(player, TAILOR) && ClassService.changeJob(player, FARMER), "away and back");
        helper.assertValueEqual(before - Wallet.totalCopper(player), 3 * price, "each change at the same price, with no extra fee");
        helper.assertValueEqual(xp(player), CROP_XP, "and the XP is where it was");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFarmerFromBeforeIsLearnedOnceAtLogin(GameTestHelper helper) {
        ServerPlayer old = player(helper);
        old.setData(ModAttachments.PLAYER_CLASSES, PlayerClasses.DEFAULT.withJob(FARMER));
        login(old);
        helper.assertValueEqual(xp(old), 0, "learned with no XP");
        harvestWheat(helper, old);
        login(old);
        helper.assertValueEqual(xp(old), CROP_XP, "a second login keeps the XP");
        helper.assertTrue(ClassService.currentJob(old).filter(FARMER::equals).isPresent(), "still a farmer");

        ServerPlayer changed = player(helper);
        changed.setData(ModAttachments.PLAYER_CLASSES, PlayerClasses.DEFAULT.withJob(FARMER).withChangedJob(BLACKSMITH));
        login(changed);
        helper.assertTrue(ProfessionService.get(changed).equals(PlayerProfessions.EMPTY), "an earlier job is not guessed");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void changingJobsKeepsTheLevelAndMovesOnlyTheJobsBonus(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        int without = ProgressionService.effectiveStats(player).stamina();
        ClassService.chooseJob(player, FARMER);
        helper.assertValueEqual(ProgressionService.effectiveStats(player).stamina(), without + 2, "the farmer's bonus");
        harvestWheat(helper, player);
        helper.assertTrue(ClassService.changeJob(player, WOODCUTTER), "to another job");
        int asWoodcutter = ProgressionService.effectiveStats(player).stamina();
        ServerPlayer plainWoodcutter = player(helper);
        ClassService.chooseJob(plainWoodcutter, WOODCUTTER);
        helper.assertValueEqual(asWoodcutter, ProgressionService.effectiveStats(plainWoodcutter).stamina(), "a learned farmer adds no bonus to a woodcutter");
        helper.assertValueEqual(xp(player), CROP_XP, "the XP stays");
        harvestWheat(helper, player);
        helper.assertValueEqual(xp(player), 2 * CROP_XP, "and farming still trains it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void everyBasicRipeCropGivesTheSameWhateverItDrops(GameTestHelper helper) {
        ServerPlayer player = farmer(helper);
        var fortune = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        ItemStack hoe = new ItemStack(Items.DIAMOND_HOE);
        hoe.enchant(fortune, 3);
        int expected = 0;
        for (Block crop : List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS)) {
            for (ItemStack tool : List.of(ItemStack.EMPTY, hoe)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
                helper.assertTrue(harvest(player, field(helper), ripe(crop)), "harvested");
                helper.assertValueEqual(xp(player), expected += CROP_XP, crop + " with " + tool);
            }
            for (int age = 0; age < ((CropBlock) crop).getMaxAge(); age++) {
                harvest(player, field(helper), ((CropBlock) crop).getStateForAge(age));
            }
            helper.assertValueEqual(xp(player), expected, "an unripe " + crop + " gives nothing");
        }
        harvest(player, field(helper), Blocks.OAK_LOG.defaultBlockState());
        harvest(player, field(helper), Blocks.TORCHFLOWER_CROP.defaultBlockState());
        helper.assertValueEqual(xp(player), expected, "nor does anything outside the tag");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyARealFinishedHarvestCounts(GameTestHelper helper) {
        ServerPlayer player = farmer(helper);
        BlockPos pos = field(helper);
        ServerLevel level = helper.getLevel();

        Consumer<BlockEvent.BreakEvent> refuse = event -> {
            if (event.getPlayer() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, refuse);
        try {
            helper.assertFalse(harvestWheat(helper, player), "a protection refuses the break at the last moment");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.assertValueEqual(xp(player), 0, "a refused break gives nothing");

        for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
            player.gameMode.changeGameModeForPlayer(mode);
            harvestWheat(helper, player);
            helper.assertValueEqual(xp(player), 0, mode + " gives nothing");
        }
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);

        level.setBlock(pos, ripe(Blocks.WHEAT), Block.UPDATE_CLIENTS);
        level.destroyBlock(pos, true);
        level.setBlock(pos, ripe(Blocks.WHEAT), Block.UPDATE_CLIENTS);
        Block.dropResources(ripe(Blocks.WHEAT), level, pos);
        helper.assertValueEqual(xp(player), 0, "a crop broken by the world gives nothing");

        ServerPlayer machine = TestSupport.fakePlayer(helper);
        ClassService.chooseJob(machine, FARMER);
        harvestWheat(helper, machine);
        helper.assertValueEqual(xp(machine), 0, "a machine acting as a player gives nothing");

        Consumer<BlockDropsEvent> takeDrops = event -> {
            if (event.getBreaker() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockDropsEvent.class, takeDrops);
        try {
            harvestWheat(helper, player);
        } finally {
            NeoForge.EVENT_BUS.unregister(takeDrops);
        }
        helper.assertValueEqual(xp(player), CROP_XP, "a harvest whose drops another mod takes over still counts, once");
        helper.succeed();
    }

    /** The other XP has a share per dimension; this one is the same in all of them. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theXpIsTheSameInEveryWorld(GameTestHelper helper) {
        for (boolean mitofus : new boolean[]{true, false}) {
            TestSupport.inWorld(helper, mitofus, () -> {
                ServerPlayer player = farmer(helper);
                harvestWheat(helper, player);
                helper.assertValueEqual(xp(player), CROP_XP, mitofus ? "in Mitofus" : "outside Mitofus");
            });
        }
        for (ResourceKey<Level> world : List.of(Level.NETHER, Level.END)) {
            ServerPlayer player = TestSupport.realPlayer(helper.getLevel().getServer().getLevel(world), GameType.SURVIVAL);
            ClassService.chooseJob(player, FARMER);
            BlockPos pos = player.blockPosition().atY(100);
            harvest(player, pos, ripe(Blocks.WHEAT));
            helper.assertValueEqual(xp(player), CROP_XP, "in " + world.location());
        }
        helper.succeed();
    }

    /** The shipped curve at its edges, past the cap, and through good, broken and missing data after a reload. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theLevelFollowsTheDataSafely(GameTestHelper helper) {
        ServerPlayer player = farmer(helper);
        int[][] edges = {{0, 0}, {9, 0}, {10, 1}, {6249, 24}, {6250, 25}, {24_999, 49}, {25_000, 50}, {99_999, 99}, {100_000, 100}, {500_000, 100}};
        for (int[] edge : edges) {
            player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, edge[0])));
            helper.assertValueEqual(level(player), edge[1], "level at " + edge[0] + " XP");
        }
        harvestWheat(helper, player);
        helper.assertValueEqual(xp(player), 500_000 + CROP_XP, "XP past the cap is kept");
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, Integer.MAX_VALUE - 1)));
        harvestWheat(helper, player);
        helper.assertValueEqual(xp(player), Integer.MAX_VALUE, "and never wraps around");

        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 100)));
        PlayerStats stats = ProgressionService.effectiveStats(player);
        try {
            reload(helper, "{\"xp_per_level_squared\": 1, \"activities\": {\"mature_crop\": {\"blocks\": \"#mitofus:farmer_crops\", \"xp\": 44}}}");
            helper.assertValueEqual(level(player), 10, "the new curve is in force");
            harvestWheat(helper, player);
            helper.assertValueEqual(xp(player), 144, "and the new XP");
            reload(helper, "{\"xp_per_level_squared\": 0, \"activities\": {}}");
            helper.assertValueEqual(level(player), 12, "a broken file leaves the last good one");
            reload(helper, null);
            helper.assertValueEqual(level(player), -1, "without the file the farmer has no level");
            harvestWheat(helper, player);
            helper.assertValueEqual(xp(player), 144, "but what was earned stays");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.assertValueEqual(level(player), 3, "the shipped data is back");
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 100_000)));
        ProgressionService.refreshEffects(player);
        helper.assertTrue(ProgressionService.effectiveStats(player).equals(stats), "a milestone changes no stat");
        helper.succeed();
    }

    /** Without its XP file the farmer is still learned, however the job is taken, and keeps that when the file is back. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aMissingXpFileNeverLosesWhatWasPaidFor(GameTestHelper helper) {
        ServerPlayer paid = player(helper);
        ClassService.chooseJob(paid, WOODCUTTER);
        ClassService.changeJob(paid, TAILOR);
        Wallet.add(paid, Money.iron(2));
        long before = Wallet.totalCopper(paid);
        ServerPlayer first = player(helper);
        ServerPlayer old = player(helper);
        old.setData(ModAttachments.PLAYER_CLASSES, PlayerClasses.DEFAULT.withJob(FARMER));
        try {
            reload(helper, null);
            helper.assertTrue(ClassService.changeJob(paid, FARMER), "the first paid farmer");
            helper.assertTrue(Wallet.totalCopper(paid) < before, "it was paid");
            helper.assertTrue(ClassService.chooseJob(first, FARMER), "the first free farmer");
            login(old);
            for (ServerPlayer player : List.of(paid, first, old)) {
                harvestWheat(helper, player);
                helper.assertTrue(ClassService.changeJob(player, TAILOR), "away before the file is back");
            }
        } finally {
            DefinitionOverlay.clearServer();
        }
        for (ServerPlayer player : List.of(paid, first, old)) {
            ServerPlayer rejoined = player(helper);
            load(rejoined, save(player));
            login(rejoined);
            helper.assertValueEqual(xp(rejoined), 0, "learned, with nothing earned while there was no file");
            helper.assertFalse(ProfessionService.get(rejoined).learned(Mitofus.id("fisher")), "and no job that was never taken");
            harvestWheat(helper, rejoined);
            helper.assertValueEqual(xp(rejoined), CROP_XP, "and it earns again");
        }
        helper.succeed();
    }

    /** A learned job the data no longer has keeps its XP as it was, even if its XP file is still there. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aJobThatNoLongerExistsEarnsNothing(GameTestHelper helper) {
        ResourceLocation gone = Mitofus.id("no_such_job");
        ServerPlayer player = player(helper);
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 0, gone, 70)));
        try {
            reload(helper, gone, "{\"xp_per_level_squared\": 10, \"activities\": {\"mature_crop\": {\"blocks\": \"#mitofus:farmer_crops\", \"xp\": 10}}}");
            harvestWheat(helper, player);
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.assertValueEqual(xp(player), CROP_XP, "the farmer earns as usual");
        helper.assertValueEqual(ProfessionService.get(player).xp().get(gone), 70, "the other keeps its XP, with nothing hidden added");
        helper.succeed();
    }

    /** Swaps the server's {@code job_xp/farmer.json} as a reload would; null removes it. */
    private static void reload(GameTestHelper helper, String json) {
        reload(helper, FARMER, json);
    }

    private static void reload(GameTestHelper helper, ResourceLocation job, String json) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        if (json == null) {
            files.get(ModDatapackRegistries.JOB_XP).remove(job);
        } else {
            files.get(ModDatapackRegistries.JOB_XP).put(job, JsonParser.parseString(json));
        }
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    /** Learning and farming touch nothing else of the character, and all of it survives death, a save and another world. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theRestOfTheCharacterIsUntouchedAndEverythingIsKept(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ClassService.chooseClass(player, 0, Mitofus.id("swordsman"));
        ClassService.grantJob(player, Mitofus.id("legendary_blacksmith"));
        ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(1500));
        Wallet.add(player, Money.iron(2));
        PlayerStats stats = ProgressionService.get(player);
        var blacksmith = ProgressionService.blacksmith(player);
        long money = Wallet.totalCopper(player);
        var slots = ClassService.classes(player).slots();
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 0)));

        harvestWheat(helper, player);
        helper.assertValueEqual(xp(player), CROP_XP, "a legendary blacksmith who learned farming trains it");
        helper.assertTrue(ProgressionService.get(player).equals(stats), "the character's stats and smithing XP are the same");
        helper.assertTrue(ProgressionService.blacksmith(player).equals(blacksmith), "and the blacksmith level");
        helper.assertValueEqual(Wallet.totalCopper(player), money, "and the purse");
        helper.assertTrue(ClassService.classes(player).slots().equals(slots)
                && ClassService.currentJob(player).filter(Mitofus.id("legendary_blacksmith")::equals).isPresent(), "and the branches and job");

        PlayerProfessions earned = ProfessionService.get(player);
        ServerPlayer respawned = player(helper);
        respawned.restoreFrom(player, false);
        helper.assertTrue(ProfessionService.get(respawned).equals(earned), "kept after dying");
        ServerPlayer travelled = TestSupport.realPlayer(helper.getLevel().getServer().getLevel(Level.NETHER), GameType.SURVIVAL);
        travelled.restoreFrom(respawned, true);
        helper.assertTrue(ProfessionService.get(travelled).equals(earned), "kept in another world");
        ServerPlayer rejoined = player(helper);
        load(rejoined, save(travelled));
        login(rejoined);
        helper.assertTrue(ProfessionService.get(rejoined).equals(earned), "kept after saving and joining again");
        helper.assertTrue(ProgressionService.get(rejoined).equals(stats), "with the rest");
        ModAttachments.resetAll(rejoined);
        helper.assertTrue(ProfessionService.get(rejoined).equals(PlayerProfessions.EMPTY), "reset all empties it");
        helper.succeed();
    }

    /** Professions this build cannot read are kept as they were: no XP is written over them and no job is paid for without being learned. */
    @GameTest(template = TestSupport.EMPTY)
    public static void unreadableProfessionsWaitForTheirOriginal(GameTestHelper helper) throws Exception {
        ServerPlayer player = player(helper);
        load(player, TagParser.parseTag("{\"mitofus:player_professions\": {xp: {\"mitofus:farmer\": \"many\"}}}"));
        player.setData(ModAttachments.PLAYER_CLASSES, PlayerClasses.DEFAULT.withJob(WOODCUTTER).withChangedJob(TAILOR));
        Wallet.add(player, Money.iron(1));
        long money = Wallet.totalCopper(player);
        helper.assertFalse(ClassService.changeJob(player, FARMER), "the farmer waits");
        helper.assertValueEqual(Wallet.totalCopper(player), money, "and nothing is paid");
        harvestWheat(helper, player);
        ClassService.grantJob(player, FARMER);
        login(player);
        helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "nothing is written beside the original");
        CompoundTag kept = save(player).getCompound("mitofus:unreadable_attachments").getCompound("player_professions");
        helper.assertTrue(kept.getCompound("raw").getCompound("xp").getString("mitofus:farmer").equals("many"), "the original is saved: " + kept);

        // A build that can read it again gives it back.
        ServerPlayer later = player(helper);
        load(later, TagParser.parseTag("{\"mitofus:unreadable_attachments\": {player_professions: {raw: {xp: {\"mitofus:farmer\": 640}}}}}"));
        PreservedAttachments.recover(later);
        helper.assertValueEqual(xp(later), 640, "restored");
        helper.succeed();
    }
}
