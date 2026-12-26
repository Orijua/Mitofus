package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.config.WoodcuttingBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ModRecipes;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import com.orijua.mitofus.feature.smithing.ForgingRecipeInput;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import com.orijua.mitofus.feature.woodcutting.ActiveCuts;
import com.orijua.mitofus.feature.woodcutting.CutStrikePayload;
import com.orijua.mitofus.feature.woodcutting.CuttingBlockEntity;
import com.orijua.mitofus.feature.woodcutting.RankedPlankItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The cutting block: one log in, four planks out, once; who may cut and when a strike counts; the woodcutter's earned level;
 * and what Select planks are good for. The block's ticks are run by hand, so a whole cut fits in one game tick.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class WoodcuttingTests {
    /** The rank most tests cut; the others behave alike. */
    private static final DeferredItem<RankedPlankItem> SELECT = ModItems.RANKED_PLANKS.get(MaterialRank.SELECT);
    private static final ResourceLocation WOODCUTTER = Mitofus.id("woodcutter");
    private static final int LOG_XP = 10;

    private WoodcuttingTests() {
    }

    // ---- Helpers ----

    private static BlockPos spot(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 1, 1));
    }

    private static CuttingBlockEntity station(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlock(pos, ModBlocks.CUTTING_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        return (CuttingBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    private static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), mode);
        stand(player, spot(helper));
        return player;
    }

    private static ServerPlayer woodcutter(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        helper.assertTrue(ClassService.chooseJob(player, WOODCUTTER), "the woodcutter job is chosen");
        return player;
    }

    private static void stand(ServerPlayer player, BlockPos pos) {
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() - 0.5, 0, 0);
    }

    /** A real right click with what the player holds. */
    private static void click(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private static void ticks(CuttingBlockEntity block, int count) {
        for (int i = 0; i < count; i++) {
            block.tick();
        }
    }

    private static boolean strike(ServerPlayer player, int round, int strike) {
        return ActiveCuts.strike(player, new CutStrikePayload(round, strike));
    }

    /** Puts {@code log} and starts cutting it, both by clicking. */
    private static int begin(GameTestHelper helper, ServerPlayer player, CuttingBlockEntity block, Item log) {
        hold(player, new ItemStack(log));
        click(player, block.getBlockPos());
        helper.assertTrue(block.log().is(log) && player.getMainHandItem().isEmpty(), "the log is on the block");
        hold(player, new ItemStack(Items.IRON_AXE));
        click(player, block.getBlockPos());
        helper.assertTrue(block.cut() != null, "the cut starts");
        return block.cut().round();
    }

    /** Strikes every turn {@code away} ticks from the mark. */
    private static void strikes(GameTestHelper helper, ServerPlayer player, CuttingBlockEntity block, int away) {
        WoodcuttingBalance.Cutting rhythm = WoodcuttingBalance.current().cutting();
        int round = block.cut().round();
        for (int i = 0; i < rhythm.strikes(); i++) {
            ticks(block, i * rhythm.strikeTicks() + rhythm.hitAt() + away - block.cut().ticks());
            helper.assertTrue(strike(player, round, i), "strike " + i + " is taken");
        }
    }

    private static void cut(GameTestHelper helper, ServerPlayer player, CuttingBlockEntity block, Item log, int away) {
        begin(helper, player, block, log);
        strikes(helper, player, block, away);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static ItemStack select(ServerPlayer player) {
        return player.getInventory().items.stream().filter(stack -> stack.is(SELECT)).findFirst().orElse(ItemStack.EMPTY);
    }

    private static int dropped(ServerLevel level, BlockPos pos, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp().getOrDefault(WOODCUTTER, -1);
    }

    private static void setXp(ServerPlayer player, int xp) {
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(WOODCUTTER, xp)));
    }

    /** Runs {@code body} with {@code woodcutting/default.json} changed by {@code edit}, as after a reload. */
    private static void withData(GameTestHelper helper, Consumer<JsonObject> edit, Runnable body) {
        try {
            reload(helper, edit);
            body.run();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    private static void reload(GameTestHelper helper, Consumer<JsonObject> edit) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        edit.accept(files.get(ModDatapackRegistries.WOODCUTTING).get(BalanceData.ID).getAsJsonObject());
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    /** From level 1 on, every cut is Select. */
    private static Consumer<JsonObject> always() {
        return json -> json.getAsJsonObject("quality").add("bands",
                JsonParser.parseString("[{\"level\": 1, \"rank\": \"select\", \"chance\": 100}]"));
    }

    // ---- The log on the block ----

    @GameTest(template = TestSupport.EMPTY)
    public static void oneLogGoesOnAndTheSameLogComesBack(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        hold(player, new ItemStack(Items.BIRCH_LOG, 5));
        click(player, pos);
        helper.assertTrue(block.log().is(Items.BIRCH_LOG) && block.log().getCount() == 1, "one log is on it");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "and one left the hand");
        click(player, pos);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "a second one does not fit, nor is it placed in the world");
        helper.assertTrue(helper.getLevel().getBlockState(pos.above()).isAir(), "nothing above");

        player.getInventory().clearContent();
        click(player, pos);
        helper.assertTrue(block.log().is(Items.BIRCH_LOG), "a hand that is still pressing does not take it at once");
        helper.runAfterDelay(12, () -> {
            ServerPlayer other = player(helper, GameType.SURVIVAL);
            click(other, pos);
            helper.assertTrue(block.log().is(Items.BIRCH_LOG) && other.getInventory().isEmpty(), "it is not another player's to take");
        });
        helper.runAfterDelay(30, () -> {
            click(player, pos);
            helper.assertTrue(block.log().isEmpty(), "the owner takes it back");
            helper.assertValueEqual(count(player, Items.BIRCH_LOG), 1, "once");
            player.getInventory().selected = 5;
            click(player, pos);
            helper.assertValueEqual(count(player, Items.BIRCH_LOG), 1, "and there is no other");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, null) == null, "a hopper finds no slots");
            helper.succeed();
        });
    }

    /** A right click as the client sends it: the main hand first and, if that did nothing, the other. */
    private static void clickWithBothHands(ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.gameMode.useItemOn(player, player.serverLevel(), player.getItemInHand(hand), hand, hit).consumesAction()) {
                return;
            }
        }
    }

    /** Logs in the off hand go on the block, never on top of it, with an axe, another item or nothing in the main hand. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aLogInTheOffHandGoesOnTheBlock(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        for (ItemStack main : List.of(ItemStack.EMPTY, new ItemStack(Items.STICK), new ItemStack(Items.IRON_AXE))) {
            CuttingBlockEntity block = station(helper, pos);
            ServerPlayer player = player(helper, GameType.SURVIVAL);
            hold(player, main);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BIRCH_LOG, 5));
            clickWithBothHands(player, pos);
            helper.assertTrue(block.log().is(Items.BIRCH_LOG), "the log is on the block with " + main + " in the main hand");
            helper.assertValueEqual(player.getOffhandItem().getCount(), 4, "logs left in the off hand");
            helper.assertTrue(block.cut() == null, "the click that puts the log does not start the cut");
            clickWithBothHands(player, pos);
            helper.assertValueEqual(player.getOffhandItem().getCount(), 4, "logs in the off hand after a second click");
            helper.assertTrue(helper.getLevel().getBlockState(pos.above()).isAir(), "nothing is placed on top");
            helper.assertValueEqual(block.cut() != null, main.is(Items.IRON_AXE), "only the axe starts the cut");
            helper.getLevel().removeBlock(pos, false);
        }
        helper.succeed();
    }

    /** With an empty main hand, a held button takes the log back and does not put it on again from the off hand. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aHeldButtonDoesNotPutTheLogBackOn(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BIRCH_LOG, 5));
        clickWithBothHands(player, pos);
        helper.assertFalse(block.log().isEmpty(), "the log is on the block");
        helper.runAfterDelay(15, () -> {
            clickWithBothHands(player, pos);
            helper.assertTrue(block.log().isEmpty(), "the log is taken back");
            helper.assertValueEqual(count(player, Items.BIRCH_LOG), 5, "all the logs");
            hold(player, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BIRCH_LOG, 5));
            clickWithBothHands(player, pos);
            helper.assertTrue(block.log().isEmpty(), "the same press does not put it on again");
            helper.assertValueEqual(player.getOffhandItem().getCount(), 5, "nor does it leave the hand");
            helper.assertTrue(helper.getLevel().getBlockState(pos.above()).isAir(), "or go on top");
        });
        helper.runAfterDelay(30, () -> {
            clickWithBothHands(player, pos);
            helper.assertFalse(block.log().isEmpty(), "a new click does");
            helper.succeed();
        });
    }

    /** Clicks of others, with a log or with nothing, do not count for the owner's wait, and a machine leaves no log that nobody could take. */
    @GameTest(template = TestSupport.EMPTY)
    public static void othersCannotKeepTheOwnerFromTheLog(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer owner = player(helper, GameType.SURVIVAL);
        ServerPlayer other = player(helper, GameType.SURVIVAL);
        ServerPlayer machine = TestSupport.fakePlayer(helper);
        helper.assertFalse(block.put(machine, new ItemStack(Items.OAK_LOG)), "a machine puts nothing on it");
        block.put(owner, new ItemStack(Items.OAK_LOG));
        helper.onEachTick(() -> {
            hold(other, new ItemStack(Items.OAK_LOG));
            click(other, pos);
            hold(other, ItemStack.EMPTY);
            click(other, pos);
            block.takeBack(machine);
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(block.takeBack(owner), "the owner takes it back as soon as ever");
            helper.assertTrue(count(owner, Items.OAK_LOG) == 1 && other.getInventory().countItem(Items.OAK_LOG) <= 1, "the only one");
            helper.succeed();
        });
    }

    /** The list of woods is data: a line that is not a log and its own planks is as if it were not there. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aWrongLineInTheListOfWoodsTakesNoLog(GameTestHelper helper) {
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        Map<String, String> wrong = Map.of("minecraft:oak_log", "minecraft:diamond", "minecraft:birch_log", "minecraft:air",
                "minecraft:spruce_log", "gone:planks", "minecraft:jungle_log", "minecraft:oak_planks", "minecraft:acacia_log", "minecraft:acacia_slab",
                "minecraft:bamboo_block", "minecraft:bamboo_planks", "minecraft:diamond", "minecraft:oak_planks",
                "minecraft:stripped_oak_log", "minecraft:oak_planks");
        withData(helper, json -> wrong.forEach((log, planks) -> json.getAsJsonObject("woods").addProperty(log, planks)), () -> {
            wrong.keySet().forEach(id -> {
                ItemStack log = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
                boolean right = id.equals("minecraft:stripped_oak_log"); // a pack may add it: it is a log and the grid agrees
                helper.assertValueEqual(CuttingBlockEntity.planksOf(helper.getLevel(), log).isPresent(), right, id + " to " + wrong.get(id));
                if (!right) {
                    helper.assertFalse(block.put(player, log), id + " does not go on");
                    helper.assertTrue(log.getCount() == 1 && block.log().isEmpty(), "and stays in the hand");
                }
            });
            cut(helper, player, block, Items.CHERRY_LOG, 0);
            helper.assertValueEqual(count(player, Items.CHERRY_PLANKS), 4, "the right lines go on working");
        });

        begin(helper, player, block, Items.OAK_LOG);
        withData(helper, json -> json.getAsJsonObject("woods").addProperty("minecraft:oak_log", "minecraft:diamond"), () -> strikes(helper, player, block, 0));
        helper.assertTrue(block.log().is(Items.OAK_LOG) && count(player, Items.DIAMOND) == 0 && xp(player) == LOG_XP, "nor in the middle of a cut");
        helper.succeed();
    }

    /** Every wood of the list gives, in the block, exactly what the crafting grid gives, and nothing outside the list goes on. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachLogGivesItsOwnFourPlanks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        helper.assertValueEqual(WoodcuttingBalance.current().woods().size(), 10, "ten woods");
        WoodcuttingBalance.current().woods().forEach((logId, planksId) -> {
            Item log = BuiltInRegistries.ITEM.get(logId);
            Item planks = BuiltInRegistries.ITEM.get(planksId);
            ItemStack vanilla = craft(level, new ItemStack(log)).orElse(ItemStack.EMPTY);
            helper.assertTrue(vanilla.is(planks) && vanilla.getCount() == WoodcuttingBalance.PLANKS_PER_LOG, logId + " in the grid gives " + vanilla);
            player.getInventory().clearContent();
            cut(helper, player, block, log, 0);
            helper.assertValueEqual(count(player, planks), 4, "planks of " + logId);
            helper.assertTrue(block.log().isEmpty() && block.cut() == null && count(player, log) == 0, "and the log is used up");
        });
        for (Item other : List.of(Items.STRIPPED_OAK_LOG, Items.OAK_WOOD, Items.BAMBOO_BLOCK, Items.OAK_PLANKS, Items.STONE, SELECT.get())) {
            helper.assertFalse(block.put(player, new ItemStack(other)), other + " does not go on it");
            helper.assertTrue(block.log().isEmpty(), "still empty");
        }
        helper.succeed();
    }

    private static Optional<ItemStack> craft(ServerLevel level, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(grid.length, 1, List.of(grid));
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input, level.registryAccess()));
    }

    // ---- Who cuts, and when ----

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheCuttersOwnStrikesInTheirTurnCount(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = woodcutter(helper);
        ServerPlayer other = player(helper, GameType.SURVIVAL);
        hold(other, new ItemStack(Items.IRON_AXE));
        hold(player, new ItemStack(Items.OAK_LOG));
        click(player, pos);
        click(other, pos);
        helper.assertTrue(block.cut() == null, "the log is not another player's to cut");
        hold(player, new ItemStack(Items.STICK));
        click(player, pos);
        helper.assertTrue(block.cut() == null && !block.start(player), "a stick cuts nothing");
        helper.assertFalse(strike(player, 0, 0), "no cut, no strike");
        hold(player, new ItemStack(Items.IRON_AXE));
        click(player, pos);
        int round = block.cut().round();
        click(player, pos);
        helper.assertTrue(block.cut().round() == round && block.cut().strikesDone() == 0, "clicking again neither starts over nor strikes");

        WoodcuttingBalance.Cutting rhythm = WoodcuttingBalance.current().cutting();
        ticks(block, rhythm.hitAt());
        helper.assertFalse(strike(other, round, 0), "another player's strike");
        helper.assertFalse(strike(player, round - 1, 0) || strike(player, round + 1, 0), "of another cut");
        helper.assertFalse(strike(player, round, 1) || strike(player, round, 2), "out of order");
        helper.assertTrue(strike(player, round, 0), "the right one");
        for (int i = 0; i < 100; i++) {
            helper.assertFalse(strike(player, round, i % 4), "a flood of them does nothing");
        }
        helper.assertValueEqual(block.cut().strikesDone(), 1, "one strike per turn");
        helper.assertTrue(block.log().is(Items.OAK_LOG) && xp(player) == 0 && count(player, Items.OAK_PLANKS) == 0, "nothing is given halfway");
        ticks(block, rhythm.strikeTicks());
        strike(player, round, 1);
        ticks(block, rhythm.strikeTicks());
        helper.assertTrue(strike(player, round, 2), "the last one");
        for (int i = 0; i < 4; i++) {
            helper.assertFalse(strike(player, round, i), "a finished cut cannot be finished again");
        }
        helper.assertValueEqual(xp(player), LOG_XP, "paid once");
        helper.assertValueEqual(count(player, Items.OAK_PLANKS), 4, "four planks");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 1, "one use of the axe");
        helper.succeed();
    }

    /** Whatever stops a cut, the log is still there, whole and once, and nothing was given. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCutThatStopsKeepsTheLog(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = woodcutter(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        Map<String, Runnable> reasons = Map.of(
                "a missed strike", () -> ticks(block, 60),
                "walking away", () -> player.moveTo(pos.getX() + 20, pos.getY(), pos.getZ()),
                "putting the axe away", () -> hold(player, new ItemStack(Items.STICK)),
                "dying", () -> player.setHealth(0),
                "another world", () -> player.setServerLevel(nether),
                "leaving", () -> player.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER),
                "becoming a spectator", () -> player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR));
        hold(player, new ItemStack(Items.OAK_LOG));
        click(player, pos);
        reasons.forEach((reason, happen) -> {
            for (boolean strikeFirst : new boolean[]{true, false}) {
                hold(player, new ItemStack(Items.IRON_AXE));
                click(player, pos);
                helper.assertTrue(block.cut() != null, "it can be cut again, before " + reason);
                int round = block.cut().round();
                ticks(block, WoodcuttingBalance.current().cutting().hitAt());
                strike(player, round, 0);
                happen.run();
                if (strikeFirst) {
                    ticks(block, 1);
                }
                ticks(block, strikeFirst ? 0 : WoodcuttingBalance.current().cutting().strikeTicks() - 1);
                helper.assertFalse(strike(player, round, 1), "no strike after " + reason);
                helper.assertTrue(block.cut() == null && block.log().is(Items.OAK_LOG), "the log stays after " + reason);
                player.setHealth(20);
                player.setServerLevel(helper.getLevel());
                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                stand(player, pos);
                revive(player);
            }
        });
        helper.assertValueEqual(xp(player), 0, "no XP for any of it");
        helper.assertValueEqual(count(player, Items.OAK_PLANKS) + count(player, Items.OAK_LOG), 0, "no planks and no second log");
        hold(player, new ItemStack(Items.IRON_AXE));
        click(player, pos);
        strikes(helper, player, block, 0);
        helper.assertValueEqual(count(player, Items.OAK_PLANKS), 4, "and in the end it is cut");
        helper.succeed();
    }

    private static void revive(ServerPlayer player) {
        player.revive();
    }

    /** Breaking the block, an unload and a restart: the log comes out or stays, once, and the cut is gone. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theLogSurvivesTheBlockTheChunkAndTheServer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = woodcutter(helper);
        int round = begin(helper, player, block, Items.CHERRY_LOG);
        ticks(block, WoodcuttingBalance.current().cutting().hitAt());
        strike(player, round, 0);

        CompoundTag saved = block.saveWithFullMetadata(level.registryAccess());
        helper.assertFalse(saved.contains("cut"), "a cut is never saved: " + saved);
        block.setRemoved();
        helper.assertFalse(strike(player, round, 1), "an unloaded block takes no strike");
        helper.assertTrue(block.log().is(Items.CHERRY_LOG), "and keeps its log");
        CuttingBlockEntity loaded = (CuttingBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,
                level.getBlockState(pos), saved, level.registryAccess());
        level.setBlockEntity(loaded);
        helper.assertTrue(loaded.log().is(Items.CHERRY_LOG) && loaded.log().getCount() == 1 && loaded.cut() == null, "the log is back, with no cut");
        ServerPlayer other = player(helper, GameType.SURVIVAL);
        hold(other, new ItemStack(Items.IRON_AXE));
        helper.assertFalse(loaded.start(other), "and it is still its owner's");

        helper.assertTrue(loaded.start(player), "who can cut it");
        level.destroyBlock(pos, true);
        helper.assertValueEqual(dropped(level, pos, Items.CHERRY_LOG), 1, "breaking the block drops the log once");
        helper.assertValueEqual(dropped(level, pos, ModItems.CUTTING_BLOCK.get()), 1, "and the block");
        helper.assertFalse(strike(player, round, 1) || strike(player, round + 1, 0), "and ends the cut");
        helper.assertValueEqual(xp(player), 0, "with no XP");
        helper.assertValueEqual(count(player, Items.CHERRY_PLANKS), 0, "and no planks");
        CuttingBlockEntity again = station(helper, pos);
        helper.assertTrue(again.log().isEmpty(), "a new block is empty");
        helper.assertTrue(begin(helper, player, again, Items.OAK_LOG) > round, "and the player can start another cut");
        helper.succeed();
    }

    /** The ways out that are not a player's hand: no drops from blocks, commands that move blocks, a chunk that stopped ticking and logging out. */
    @GameTest(template = TestSupport.EMPTY)
    public static void noLogIsLostOrDoubledAndNoCutIsLeftBehind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = spot(helper);
        ServerPlayer player = woodcutter(helper);
        CuttingBlockEntity block = station(helper, pos);
        block.put(player, new ItemStack(Items.JUNGLE_LOG));
        var drops = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        drops.set(false, level.getServer());
        try {
            level.destroyBlock(pos, true);
        } finally {
            drops.set(true, level.getServer());
        }
        helper.assertValueEqual(dropped(level, pos, Items.JUNGLE_LOG), 1, "with block drops off the log still comes out");

        block = station(helper, pos);
        block.put(player, new ItemStack(Items.ACACIA_LOG));
        net.minecraft.world.Clearable.tryClear(block);
        level.removeBlock(pos, false);
        helper.assertValueEqual(dropped(level, pos, Items.ACACIA_LOG), 0, "a command that emptied it before moving it leaves no second log");

        CuttingBlockEntity first = station(helper, pos);
        CuttingBlockEntity second = station(helper, pos.east(2));
        first.put(player, new ItemStack(Items.OAK_LOG));
        second.put(player, new ItemStack(Items.OAK_LOG));
        hold(player, new ItemStack(Items.IRON_AXE));
        helper.assertTrue(first.start(player) && !second.start(player), "one cut at a time");
        player.moveTo(pos.getX() + 6.5, pos.getY(), pos.getZ() + 0.5);
        helper.assertTrue(second.start(player), "a cut left behind, in a block that does not tick, does not hold the player back");
        helper.assertTrue(first.cut() == null && first.log().is(Items.OAK_LOG), "it is over, and its log is there");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
        helper.assertTrue(second.cut() == null && second.log().is(Items.OAK_LOG), "logging out ends it at once");

        ServerPlayer creative = player(helper, GameType.CREATIVE);
        CuttingBlockEntity third = station(helper, pos.south(2));
        third.put(creative, new ItemStack(Items.MANGROVE_LOG));
        for (int slot = 0; slot < creative.getInventory().items.size(); slot++) {
            creative.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        hold(creative, new ItemStack(Items.IRON_AXE));
        third.start(creative);
        strikes(helper, creative, third, 0);
        helper.assertValueEqual(dropped(level, pos, Items.MANGROVE_PLANKS), 4, "a full Creative inventory drops them too");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void twoPlayersCutAtOnceAndEachGetsTheirOwn(GameTestHelper helper) {
        BlockPos pos = spot(helper);
        CuttingBlockEntity first = station(helper, pos);
        CuttingBlockEntity second = station(helper, pos.east());
        ServerPlayer one = woodcutter(helper);
        ServerPlayer two = woodcutter(helper);
        int roundOne = begin(helper, one, first, Items.OAK_LOG);
        int roundTwo = begin(helper, two, second, Items.SPRUCE_LOG);
        helper.assertFalse(strike(one, roundTwo, 0) || strike(two, roundOne, 0), "nobody strikes the other's cut");
        strikes(helper, one, first, 0);
        helper.assertTrue(second.cut() != null && second.cut().strikesDone() == 0, "the other cut goes on by itself");
        strikes(helper, two, second, 0);
        helper.assertTrue(count(one, Items.OAK_PLANKS) == 4 && count(one, Items.SPRUCE_PLANKS) == 0, "each their own planks");
        helper.assertTrue(count(two, Items.SPRUCE_PLANKS) == 4 && count(two, Items.OAK_PLANKS) == 0, "each their own planks");
        helper.assertTrue(xp(one) == LOG_XP && xp(two) == LOG_XP, "and their own XP");

        begin(helper, one, first, Items.OAK_LOG);
        hold(one, new ItemStack(Items.OAK_LOG));
        click(one, pos.east());
        hold(one, new ItemStack(Items.IRON_AXE));
        click(one, pos.east());
        helper.assertTrue(second.cut() == null && first.cut() != null, "a player has one cut at a time");
        withData(helper, json -> json.getAsJsonObject("cutting").addProperty("max_active_cuts", 1), () -> {
            hold(two, new ItemStack(Items.IRON_AXE));
            CuttingBlockEntity third = station(helper, pos.south());
            third.put(two, new ItemStack(Items.OAK_LOG));
            helper.assertFalse(third.start(two), "nor does the server run more than its limit");
        });
        helper.succeed();
    }

    /** What does not fit in the inventory falls at the player's feet, and all of it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aFullInventoryLosesNoPlanks(GameTestHelper helper) {
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        begin(helper, player, block, Items.OAK_LOG);
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (player.getInventory().getItem(slot).isEmpty()) {
                player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
        }
        int room = player.getInventory().selected == 9 ? 10 : 9;
        player.getInventory().setItem(room, new ItemStack(Items.OAK_PLANKS, 63));
        strikes(helper, player, block, 0);
        helper.assertValueEqual(count(player, Items.OAK_PLANKS), 64, "one fits");
        helper.assertValueEqual(dropped(helper.getLevel(), spot(helper), Items.OAK_PLANKS), 3, "and three are dropped");
        helper.assertValueEqual(xp(player), LOG_XP, "paid once");
        helper.succeed();
    }

    /** Another mod may refuse every drop: then what does not fit waits on the block, whole, and the cut is not paid or rolled again. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRefusedDropWaitsOnTheBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = woodcutter(helper);
        ServerPlayer other = player(helper, GameType.SURVIVAL);
        AABB here = new AABB(pos).inflate(4);
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity() instanceof ItemEntity item && here.contains(item.position())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(refuse);
        try {
            for (int room : new int[]{0, 1}) {
                player.getInventory().clearContent();
                int xp = xp(player);
                CuttingBlockEntity cutting = block;
                begin(helper, player, cutting, Items.OAK_LOG);
                fill(player);
                if (room == 1) {
                    player.getInventory().setItem(20, new ItemStack(Items.OAK_PLANKS, 63));
                }
                withData(helper, json -> json.getAsJsonObject("quality").add("bands", JsonParser.parseString(
                        "[]")), () -> strikes(helper, player, cutting, 0));
                helper.assertTrue(block.log().is(Items.OAK_PLANKS) && block.log().getCount() == 4 - room && block.cut() == null,
                        "what did not fit is on the block: " + block.log());
                helper.assertValueEqual(count(player, Items.OAK_PLANKS), room * 64, "and only that");
                helper.assertValueEqual(xp(player), xp + LOG_XP, "the cut is paid");
                int wear = player.getMainHandItem().getDamageValue();
                helper.assertFalse(block.start(player) || block.takeBack(other), "it is not cut again, nor another player's");
                helper.assertFalse(block.put(player, new ItemStack(Items.OAK_LOG)), "nor covered by another log");
                CuttingBlockEntity loaded = (CuttingBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,
                        level.getBlockState(pos), block.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                helper.assertTrue(ItemStack.matches(loaded.log(), block.log()), "it is saved whole");
                level.setBlockEntity(loaded);
                block = loaded;

                helper.assertFalse(block.takeBack(player), "with no room it stays");
                helper.assertValueEqual(block.log().getCount(), 4 - room, "all of it");
                player.getInventory().setItem(21, ItemStack.EMPTY);
                level.setBlockEntity(block = copy(level, block));
                helper.assertTrue(block.takeBack(player) && block.log().isEmpty(), "with room it comes");
                helper.assertValueEqual(count(player, Items.OAK_PLANKS), room * 63 + 4, "four in all");
                helper.assertTrue(xp(player) == xp + LOG_XP && player.getMainHandItem().getDamageValue() == wear, "with no more XP or wear");
            }

            player.getInventory().clearContent();
            hold(player, new ItemStack(Items.OAK_LOG));
            block.put(player, player.getMainHandItem());
            fill(player);
            level.setBlockEntity(block = copy(level, block));
            helper.assertFalse(block.takeBack(player), "nor does an uncut log leave without a place to go");
            helper.assertTrue(block.log().is(Items.OAK_LOG) && count(player, Items.OAK_LOG) == 0, "it is still there, once");
            hold(player, new ItemStack(Items.IRON_AXE));
            helper.assertTrue(block.start(player), "and can be cut");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.succeed();
    }

    private static void fill(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (player.getInventory().getItem(slot).isEmpty()) {
                player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
        }
    }

    /** The block as it comes back from its save: at rest. */
    private static CuttingBlockEntity copy(ServerLevel level, CuttingBlockEntity block) {
        return (CuttingBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(block.getBlockPos(), block.getBlockState(),
                block.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
    }

    // ---- The woodcutter's level ----

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyAFinishedCutOfALearnedWoodcutterGivesXp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = spot(helper);
        CuttingBlockEntity block = station(helper, pos);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        cut(helper, player, block, Items.OAK_LOG, 0);
        helper.assertValueEqual(count(player, Items.OAK_PLANKS), 4, "anyone gets ordinary planks");
        helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "but learns nothing by it");

        ClassService.chooseJob(player, WOODCUTTER);
        helper.assertValueEqual(xp(player), 0, "the earlier cut is not paid afterwards");
        var smithing = ProgressionService.get(player);
        var counters = player.getData(ModAttachments.PLAYER_COUNTERS);
        int expected = 0;
        for (Item log : List.of(Items.OAK_LOG, Items.CRIMSON_STEM)) {
            for (int away : new int[]{0, 13}) {
                cut(helper, player, block, log, away);
                helper.assertValueEqual(xp(player), expected += LOG_XP, "the same for " + log + " however it is cut");
            }
        }
        helper.assertTrue(ProgressionService.get(player).equals(smithing), "smithing and character XP do not move");
        helper.assertTrue(player.getData(ModAttachments.PLAYER_COUNTERS).equals(counters), "nor do the quest counts");

        BlockPos tree = pos.above(1);
        for (int i = 0; i < 3; i++) {
            level.setBlock(tree, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            player.gameMode.destroyBlock(tree);
        }
        helper.assertValueEqual(xp(player), expected, "chopping, or placing and breaking again, gives no XP");
        helper.assertValueEqual(player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.LOGS_CHOPPED)), 3,
                "the quests still count the chopped logs");

        helper.assertTrue(ClassService.changeJob(player, Mitofus.id("tailor")), "another job");
        cut(helper, player, block, Items.OAK_LOG, 0);
        helper.assertValueEqual(xp(player), expected + LOG_XP, "what was learned keeps training");

        ServerPlayer creative = player(helper, GameType.CREATIVE);
        ClassService.chooseJob(creative, WOODCUTTER);
        setXp(creative, 100_000);
        block.put(creative, new ItemStack(Items.OAK_LOG));
        hold(creative, new ItemStack(Items.IRON_AXE));
        withData(helper, always(), () -> {
            block.start(creative);
            strikes(helper, creative, block, 0);
        });
        helper.assertValueEqual(xp(creative), 100_000, "Creative gives no XP");
        helper.assertTrue(select(creative).isEmpty(), "and nothing Select");

        ServerPlayer machine = TestSupport.fakePlayer(helper);
        stand(machine, pos);
        hold(machine, new ItemStack(Items.IRON_AXE));
        block.put(machine, new ItemStack(Items.OAK_LOG));
        helper.assertFalse(block.start(machine), "a machine cannot cut");
        helper.succeed();
    }

    /** A woodcutter from before the level existed has it learned at login; the level, the cap and what is saved are those of the other jobs. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theWoodcutterIsLearnedLikeTheOtherJobs(GameTestHelper helper) {
        ServerPlayer old = player(helper, GameType.SURVIVAL);
        old.setData(ModAttachments.PLAYER_CLASSES, PlayerClasses.DEFAULT.withJob(WOODCUTTER));
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(old));
        helper.assertValueEqual(xp(old), 0, "learned at login, with no XP");
        int[][] edges = {{0, 0}, {10, 1}, {6249, 24}, {6250, 25}, {25_000, 50}, {99_999, 99}, {100_000, 100}, {Integer.MAX_VALUE - 1, 100}};
        for (int[] edge : edges) {
            setXp(old, edge[0]);
            helper.assertValueEqual(ProfessionService.level(old, WOODCUTTER).orElseThrow().level(), edge[1], "level at " + edge[0]);
        }
        CuttingBlockEntity block = station(helper, spot(helper));
        cut(helper, old, block, Items.OAK_LOG, 0);
        helper.assertValueEqual(xp(old), Integer.MAX_VALUE, "XP never wraps around");
        helper.succeed();
    }

    // ---- Select planks ----

    /** Every wood of the list gives the same item, and all of it goes in one stack. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyWoodGivesTheSameSelectPlank(GameTestHelper helper) {
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        withData(helper, always(), () -> {
            cut(helper, player, block, Items.OAK_LOG, 0);
            helper.assertTrue(select(player).isEmpty() && count(player, Items.OAK_PLANKS) == 4, "level 0 is always ordinary");
            int cuts = 0;
            for (ResourceLocation log : WoodcuttingBalance.current().woods().keySet()) {
                cut(helper, player, block, BuiltInRegistries.ITEM.get(log), cuts % 2 == 0 ? 0 : 13);
                cuts++;
                helper.assertValueEqual(count(player, SELECT.get()), 4 * cuts, "four more from " + log);
                helper.assertValueEqual(xp(player), (1 + cuts) * LOG_XP, "the quality changes no XP");
            }
            helper.assertValueEqual(player.getInventory().items.stream().filter(stack -> stack.is(ItemTags.PLANKS)).count(), 2L,
                    "one stack of Select planks and the four ordinary ones");
        });
        ItemStack stack = select(player);
        helper.assertTrue(stack.getCount() == 40 && stack.getComponentsPatch().isEmpty() && stack.getMaxStackSize() == 64, "nothing tells the woods apart: " + stack);
        ItemStack saved = ItemStack.parseOptional(helper.getLevel().registryAccess(), (CompoundTag) stack.save(helper.getLevel().registryAccess()));
        helper.assertTrue(ItemStack.matches(saved, stack), "kept when saved");
        helper.succeed();
    }

    /** What did not fit waits on the block and comes back whole, also when it is Select. */
    @GameTest(template = TestSupport.EMPTY)
    public static void selectPlanksWaitOnTheBlockToo(GameTestHelper helper) {
        ServerPlayer player = woodcutter(helper);
        setXp(player, LOG_XP);
        CuttingBlockEntity block = station(helper, spot(helper));
        AABB here = new AABB(spot(helper)).inflate(4);
        Consumer<EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity() instanceof ItemEntity item && here.contains(item.position())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(refuse);
        try {
            begin(helper, player, block, Items.OAK_LOG);
            fill(player);
            withData(helper, always(), () -> strikes(helper, player, block, 0));
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.assertTrue(block.log().is(SELECT) && block.log().getCount() == 4, "all four are on the block: " + block.log());
        helper.assertFalse(block.start(player), "and are not cut again");
        player.getInventory().setItem(21, ItemStack.EMPTY);
        CuttingBlockEntity rested = copy(helper.getLevel(), block);
        helper.getLevel().setBlockEntity(rested);
        helper.assertTrue(rested.takeBack(player) && rested.log().isEmpty() && select(player).getCount() == 4, "with room they come");
        helper.succeed();
    }

    /** Not a block and not gear, but planks for every recipe that takes any plank, alone or with ordinary ones. */
    @GameTest(template = TestSupport.EMPTY)
    public static void selectPlanksWorkWhereAnyPlankDoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack select = new ItemStack(SELECT.get(), 5);
        helper.assertFalse(select.getItem() instanceof BlockItem, "it cannot be placed");
        helper.assertTrue(select.is(ItemTags.PLANKS) && !select.is(ItemTags.LOGS), "it is in the tag of planks");
        helper.assertValueEqual(select.getBurnTime(RecipeType.SMELTING), new ItemStack(Items.OAK_PLANKS).getBurnTime(RecipeType.SMELTING), "and burns as they do");
        ItemStack one = select.copyWithCount(1);
        helper.assertFalse(EquipmentService.isEquipment(one) || EquipmentService.canEnhance(one) || one.has(ModDataComponents.ITEM_RATING), "nor gear");
        EquipmentService.rateLoot(level, one, 0, ItemRating.COMMON, level.getRandom());
        helper.assertFalse(one.has(ModDataComponents.ITEM_RATING) || one.has(ModDataComponents.APPRAISAL), "nothing rates or hides it");

        ItemStack oak = new ItemStack(Items.OAK_PLANKS);
        ItemStack stick = new ItemStack(Items.STICK);
        ItemStack none = ItemStack.EMPTY;
        for (ItemStack other : List.of(select, oak)) {
            assertMade(helper, craftGrid(level, 1, 2, select, other), Items.STICK, 4);
            assertMade(helper, craftGrid(level, 2, 2, select, other, other, select), Items.CRAFTING_TABLE, 1);
            assertMade(helper, craftGrid(level, 3, 3, select, other, other, select, none, select, select, select, select), Items.CHEST, 1);
            assertMade(helper, craftGrid(level, 3, 3, select, other, select, none, stick, none, none, stick, none), Items.WOODEN_PICKAXE, 1);
            assertMade(helper, craftGrid(level, 3, 2, none, new ItemStack(Items.OAK_LOG), none, select, other, select), ModItems.CUTTING_BLOCK.get(), 1);
        }
        helper.succeed();
    }

    private static Optional<ItemStack> craftGrid(ServerLevel level, int width, int height, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(width, height, List.of(grid));
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input, level.registryAccess()));
    }

    private static void assertMade(GameTestHelper helper, Optional<ItemStack> made, Item item, int count) {
        helper.assertTrue(made.filter(stack -> stack.is(item) && stack.getCount() == count && stack.getComponentsPatch().isEmpty()).isPresent(),
                "the ordinary " + item + ": " + made);
    }

    /** No recipe of any kind makes planks, or anything of one wood, from Select planks: one wood never becomes another. */
    @GameTest(template = TestSupport.EMPTY)
    public static void selectPlanksNeverBecomeTheWoodOfATree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack select = new ItemStack(SELECT.get());
        helper.assertTrue(craft(level, select).isEmpty(), "alone it makes nothing");
        for (Item planks : BuiltInRegistries.ITEM.stream().filter(item -> new ItemStack(item).is(ItemTags.PLANKS)).toList()) {
            helper.assertTrue(craft(level, new ItemStack(planks)).filter(made -> made.is(ItemTags.PLANKS)).isEmpty(), "and none is made from " + planks);
        }
        level.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.value().getIngredients().stream().anyMatch(ingredient -> ingredient.test(select)))
                .forEach(recipe -> helper.assertFalse(recipe.value().getResultItem(level.registryAccess()).is(ItemTags.PLANKS), recipe.id() + " gives planks"));
        // Two by three, the shape of a door: each wood has its own, so there is none for these.
        helper.assertTrue(craftGrid(level, 2, 3, select, select, select, select, select, select).isEmpty(), "no door of any wood");
        helper.assertTrue(craftGrid(level, 3, 1, select, select, select).isEmpty(), "nor slab");
        helper.assertTrue(craftGrid(level, 3, 1, new ItemStack(Items.OAK_PLANKS), select, new ItemStack(Items.OAK_PLANKS)).isEmpty(), "not even mixed");
        helper.succeed();
    }

    /** The approved chances, in real cuts: at level 0 none, at 100 some and not all. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedChanceDependsOnTheLevel(GameTestHelper helper) {
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        player.getRandom().setSeed(833);
        for (int level : new int[]{0, 100}) {
            player.getInventory().clearContent();
            for (int i = 0; i < 40; i++) {
                setXp(player, 10 * level * level);
                cut(helper, player, block, Items.OAK_LOG, 0);
            }
            int select = count(player, ModItems.RANKED_PLANKS.get(MaterialRank.MASTERWORK).get());
            helper.assertValueEqual(select + count(player, Items.OAK_PLANKS), 160, "four planks each time");
            helper.assertTrue(level == 0 ? select == 0 : select > 0 && select < 160, select + " Masterwork planks at level " + level);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenFileKeepsTheLastGoodOne(GameTestHelper helper) {
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        try {
            reload(helper, always());
            reload(helper, json -> json.getAsJsonObject("quality").addProperty("precision_bonus", 500));
            setXp(player, 10);
            cut(helper, player, block, Items.OAK_LOG, 0);
            helper.assertValueEqual(select(player).getCount(), 4, "the last good odds are still in force");
            begin(helper, player, block, Items.OAK_LOG);
            reload(helper, json -> json.getAsJsonObject("woods").remove("minecraft:oak_log"));
            int round = block.cut().round();
            for (int i = 0; i < 3; i++) {
                ticks(block, i * 40 + 26 - block.cut().ticks());
                strike(player, round, i);
            }
            helper.assertTrue(block.log().is(Items.OAK_LOG) && block.cut() == null, "a wood taken off the list in the middle of a cut gives its log back");
            helper.assertValueEqual(xp(player), 20, "with no XP for it");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.succeed();
    }

    /** What the client is told: the log and the cut, and that both are gone, with the server's time. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theClientSeesTheLogAndTheCut(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        CuttingBlockEntity seen = new CuttingBlockEntity(block.getBlockPos(), block.getBlockState());
        int round = begin(helper, player, block, Items.OAK_LOG);
        ticks(block, 5);
        seen.handleUpdateTag(block.getUpdateTag(registries), registries);
        helper.assertTrue(seen.log().is(Items.OAK_LOG) && seen.viewOf(player).filter(view -> view.round() == round && view.strikesDone() == 0).isPresent(), "a cut");
        helper.assertValueEqual(seen.viewTicks(), 5, "from where it is");
        helper.assertTrue(seen.viewOf(player(helper, GameType.SURVIVAL)).isEmpty() && seen.view().isPresent(), "of its cutter only");
        ticks(block, 21);
        strike(player, round, 0);
        seen.handleUpdateTag(block.getUpdateTag(registries), registries);
        helper.assertTrue(seen.view().filter(view -> view.strikesDone() == 1 && view.lastScore() == 1).isPresent(), "a strike");
        helper.assertValueEqual(seen.viewTicks(), 26, "and the server's time, whatever this client had counted");
        ticks(block, 100);
        seen.handleUpdateTag(block.getUpdateTag(registries), registries);
        helper.assertTrue(seen.view().isEmpty() && seen.log().is(Items.OAK_LOG), "the cut is over and the log is there");
        helper.succeed();
    }

    /** A reload in the middle of a cut changes neither side of it, and the next one has the new rhythm. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aCutKeepsItsRhythmThroughAReload(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        CuttingBlockEntity block = station(helper, spot(helper));
        ServerPlayer player = woodcutter(helper);
        CuttingBlockEntity seen = new CuttingBlockEntity(block.getBlockPos(), block.getBlockState());
        WoodcuttingBalance.Cutting before = WoodcuttingBalance.current().cutting();
        int round = begin(helper, player, block, Items.OAK_LOG);
        ticks(block, before.hitAt());
        strike(player, round, 0);
        withData(helper, json -> {
            JsonObject cutting = json.getAsJsonObject("cutting");
            cutting.addProperty("strikes", 2);
            cutting.addProperty("strike_ticks", 100);
            cutting.addProperty("opens_at", 50);
            cutting.addProperty("hit_at", 80);
        }, () -> {
            WoodcuttingBalance.Cutting after = WoodcuttingBalance.current().cutting();
            helper.assertFalse(after.equals(before), "the data changed");
            seen.handleUpdateTag(block.getUpdateTag(registries), registries);
            helper.assertTrue(seen.viewOf(player).orElseThrow().rhythm().equals(before), "the client goes on with the rhythm of the cut");
            for (int i = 1; i < before.strikes(); i++) {
                ticks(block, i * before.strikeTicks() + before.hitAt() - block.cut().ticks());
                helper.assertTrue(strike(player, round, i), "and so does the server, strike " + i);
            }
            helper.assertTrue(count(player, Items.OAK_PLANKS) + select(player).getCount() == 4 && xp(player) == LOG_XP, "it ends as it started");

            player.getInventory().clearContent();
            begin(helper, player, block, Items.OAK_LOG);
            seen.handleUpdateTag(block.getUpdateTag(registries), registries);
            helper.assertTrue(seen.viewOf(player).orElseThrow().rhythm().equals(after), "the next one is told the new rhythm");
            strikes(helper, player, block, 0);
            helper.assertTrue(block.cut() == null && xp(player) == 2 * LOG_XP, "and is made with it");
        });
        helper.succeed();
    }

    // ---- At the smithing anvil ----

    private static SmithingAnvilMenu anvil(GameTestHelper helper, ServerPlayer smith, ItemStack material) {
        SmithingAnvilMenu menu = new SmithingAnvilMenu(1, smith.getInventory(), ContainerLevelAccess.create(helper.getLevel(), spot(helper)));
        menu.getSlot(SmithingAnvilMenu.TOP_SLOT).set(material);
        menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).set(new ItemStack(Items.STICK));
        return menu;
    }

    /** Every recipe that takes any plank takes them and gets their points, and no other does. */
    @GameTest(template = TestSupport.EMPTY)
    public static void everyForgingRecipeOfAnyPlankTakesSelectOnes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack select = new ItemStack(SELECT.get(), 64);
        ItemStack oak = new ItemStack(Items.OAK_PLANKS, 64);
        ItemStack acacia = new ItemStack(Items.ACACIA_PLANKS, 64);
        List<RecipeHolder<ForgingRecipe>> all = level.getRecipeManager().getAllRecipesFor(ModRecipes.FORGING.get());
        List<String> taking = all.stream().filter(recipe -> recipe.value().material().test(select)).map(recipe -> recipe.id().getPath()).sorted().toList();
        helper.assertTrue(taking.equals(List.of("forging/shield", "forging/wooden_axe", "forging/wooden_hoe", "forging/wooden_pickaxe", "forging/wooden_shovel",
                "forging/wooden_sword")), "these take them: " + taking);
        all.forEach(recipe -> helper.assertTrue(recipe.value().material().test(select) == (recipe.value().material().test(oak) && recipe.value().material().test(acacia)),
                recipe.id() + " takes them as it takes any plank"));
        for (int count = 1; count <= 6; count++) {
            for (ItemStack handle : List.of(new ItemStack(Items.STICK), new ItemStack(Items.IRON_INGOT), ItemStack.EMPTY)) {
                List<ResourceLocation> with = ForgingRecipe.candidates(level.getRecipeManager(), new ForgingRecipeInput(select.copyWithCount(count), handle), level)
                        .stream().map(RecipeHolder::id).toList();
                List<ResourceLocation> without = ForgingRecipe.candidates(level.getRecipeManager(), new ForgingRecipeInput(oak.copyWithCount(count), handle), level)
                        .stream().map(RecipeHolder::id).toList();
                helper.assertTrue(with.equals(without), count + " with " + handle + ": " + with + ", ordinary " + without);
            }
        }
        helper.assertValueEqual(RankedPlankItem.forgeSkill(select), 4, "the shipped points");
        helper.assertValueEqual(RankedPlankItem.forgeSkill(oak), 0, "ordinary planks add nothing");
        ModItems.RANKED_PLANKS.forEach((rank, plank) -> {
            ItemStack stack = new ItemStack(plank.get());
            helper.assertTrue(stack.is(ItemTags.PLANKS), rank + " planks are planks");
            helper.assertValueEqual(RankedPlankItem.forgeSkill(stack), 2 * (rank.ordinal() + 1), "the shipped points of " + rank);
        });
        withData(helper, json -> json.getAsJsonObject("forge_skill").addProperty("select", 5), () -> helper.assertValueEqual(RankedPlankItem.forgeSkill(select), 5, "a reload changes them"));
        helper.succeed();
    }

    /** The same roll, forged at the anvil and rated by hand with the points, comes out the same: they are added once. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 200)
    public static void selectPlanksAddTheirPointsToTheForgeOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ForgingRecipe sword = level.getRecipeManager().getAllRecipesFor(ModRecipes.FORGING.get()).stream()
                .filter(recipe -> recipe.id().getPath().equals("forging/wooden_sword")).findFirst().orElseThrow().value();
        Map<Item, Integer> points = Map.of(Items.OAK_PLANKS, 0, SELECT.get(), 4, ModItems.RANKED_PLANKS.get(MaterialRank.MASTERWORK).get(), 8);
        List<Runnable> checks = new java.util.ArrayList<>();
        points.forEach((planks, skill) -> {
            for (int i = 0; i < 40; i++) {
                long seed = (1000 + i) * 0x9E3779B97F4A7C15L; // seeds in a row would all roll alike
                ServerPlayer smith = player(helper, GameType.SURVIVAL);
                SmithingAnvilMenu menu = anvil(helper, smith, new ItemStack(planks, 2));
                helper.assertTrue(menu.getSlot(SmithingAnvilMenu.RESULT_SLOT).getItem().is(Items.WOODEN_SWORD), "the sword is shown");
                helper.assertTrue(menu.clickMenuButton(smith, SmithingAnvilMenu.AUTO_FORGE_BUTTON), "forging starts");
                checks.add(() -> {
                    var untouched = smith.getData(ModAttachments.RARITY_PITY.get());
                    int xpBefore = ProgressionService.get(smith).smithingXp();
                    smith.getRandom().setSeed(seed);
                    menu.broadcastChanges();
                    ItemStack forged = smith.getInventory().items.stream().filter(stack -> stack.is(Items.WOODEN_SWORD)).findFirst().orElse(ItemStack.EMPTY);
                    helper.assertValueEqual(count(smith, Items.WOODEN_SWORD), 1, "one sword");
                    helper.assertTrue(menu.getSlot(SmithingAnvilMenu.TOP_SLOT).getItem().isEmpty(), "two planks used");
                    helper.assertTrue(menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).getItem().isEmpty(), "and the stick");
                    helper.assertValueEqual(ProgressionService.get(smith).smithingXp() - xpBefore, sword.smithingXp(), "the XP does not change");

                    ServerPlayer twin = player(helper, GameType.SURVIVAL);
                    twin.setData(ModAttachments.RARITY_PITY.get(), untouched);
                    twin.getRandom().setSeed(seed);
                    ItemStack expected = new ItemStack(Items.WOODEN_SWORD);
                    EquipmentService.stampForged(twin, expected, sword.requirements(), sword.extras(), skill, 0,
                            com.orijua.mitofus.feature.smithing.ForgingRules.greatSuccessChance(ProgressionService.effectiveStats(twin).dexterity(),
                                    ProgressionService.effectiveSmithingLevel(twin), -1));
                    helper.assertTrue(forged.get(ModDataComponents.ITEM_RATING) == expected.get(ModDataComponents.ITEM_RATING),
                            planks + " with seed " + seed + ": " + forged.get(ModDataComponents.ITEM_RATING) + ", expected " + expected.get(ModDataComponents.ITEM_RATING));
                });
            }
        });
        helper.runAfterDelay(90, () -> {
            checks.forEach(Runnable::run);
            helper.succeed();
        });
    }
}
