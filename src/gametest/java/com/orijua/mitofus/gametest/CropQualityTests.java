package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.farming.CropQuality;
import com.orijua.mitofus.feature.farming.GradedPotatoItem;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The grade of the potatoes a farmer harvests, and how it survives stacking, cooking and saving. Harvests are real block breaks, cooking
 * happens in real blocks, and the odds are made certain where the grade matters.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CropQualityTests {
    private static final ResourceLocation FARMER = CropQuality.FARMER;
    private static final List<ItemRating> GRADES = List.of(ItemRating.RARE, ItemRating.EPIC, ItemRating.EXCEPTIONAL);
    private static final int INPUT = 0;
    private static final int FUEL = 1;
    private static final int OUTPUT = 2;

    private CropQualityTests() {
    }

    // ---- Helpers ----

    private static BlockPos field(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 2, 1));
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
    }

    /** A learned farmer with {@code xp} (10 is level 1). */
    private static ServerPlayer farmer(GameTestHelper helper, int xp) {
        ServerPlayer player = player(helper);
        helper.assertTrue(ClassService.chooseJob(player, FARMER), "the farmer job is chosen");
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, xp)));
        return player;
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp().getOrDefault(FARMER, -1);
    }

    private static BlockState ripe(Block crop) {
        return ((CropBlock) crop).getStateForAge(((CropBlock) crop).getMaxAge());
    }

    private static void plant(ServerLevel level, BlockPos pos, BlockState crop) {
        level.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(pos, crop, Block.UPDATE_CLIENTS);
    }

    /** Has {@code player} break {@code crop} and picks up what falls. */
    private static List<ItemStack> harvest(ServerPlayer player, BlockPos pos, BlockState crop) {
        plant(player.serverLevel(), pos, crop);
        player.gameMode.destroyBlock(pos);
        return pickUp(player.serverLevel(), pos);
    }

    private static List<ItemStack> pickUp(ServerLevel level, BlockPos pos) {
        List<ItemStack> found = new ArrayList<>();
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5))) {
            found.add(entity.getItem().copy());
            entity.discard();
        }
        return found;
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static boolean anyGraded(List<ItemStack> stacks) {
        return stacks.stream().anyMatch(stack -> stack.getItem() instanceof GradedPotatoItem);
    }

    private static void withData(GameTestHelper helper, Consumer<JsonObject> edit, Runnable body) {
        try {
            reload(helper, edit);
            body.run();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    /** {@code farming/default.json} changed by {@code edit}, as after a {@code /reload}. */
    private static void reload(GameTestHelper helper, Consumer<JsonObject> edit) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        edit.accept(files.get(ModDatapackRegistries.FARMING).get(BalanceData.ID).getAsJsonObject().getAsJsonObject("potato"));
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    /** From level 1 on, every plant gives {@code grade}. */
    private static Consumer<JsonObject> always(ItemRating grade) {
        return potato -> potato.add("bands", JsonParser.parseString("""
                [{"level": 0, "common": 100, "rare": 0, "epic": 0, "exceptional": 0},
                 {"level": 1, "common": 0, "rare": %d, "epic": %d, "exceptional": %d}]""".formatted(
                grade == ItemRating.RARE ? 100 : 0, grade == ItemRating.EPIC ? 100 : 0, grade == ItemRating.EXCEPTIONAL ? 100 : 0)));
    }

    private static <T extends net.neoforged.bus.api.Event> void listening(EventPriority priority, Class<T> type, Consumer<T> listener, Runnable body) {
        NeoForge.EVENT_BUS.addListener(priority, false, type, listener);
        try {
            body.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    // ---- The harvest ----

    /** Whatever the plant drops, with Fortune or without: the same amounts, all of one grade, and one award of XP. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRipePlantGivesItsPotatoesOneGrade(GameTestHelper helper) {
        ItemStack hoe = new ItemStack(Items.DIAMOND_HOE);
        hoe.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        for (ItemRating grade : GRADES) {
            withData(helper, always(grade), () -> {
                ServerPlayer player = farmer(helper, 10);
                int[] before = new int[2];
                Consumer<BlockDropsEvent> watch = event -> {
                    if (event.getBreaker() == player) {
                        List<ItemStack> drops = event.getDrops().stream().map(ItemEntity::getItem).toList();
                        before[0] = count(drops, Items.POTATO);
                        before[1] = count(drops, Items.POISONOUS_POTATO);
                    }
                };
                listening(EventPriority.HIGHEST, BlockDropsEvent.class, watch, () -> {
                    for (int plant = 1; plant <= 100; plant++) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, plant % 2 == 0 ? hoe.copy() : ItemStack.EMPTY);
                        List<ItemStack> drops = harvest(player, field(helper), ripe(Blocks.POTATOES));
                        helper.assertTrue(before[0] > 0, "a ripe plant has potatoes");
                        helper.assertValueEqual(count(drops, CropQuality.potato(grade, false)), before[0], "as many " + grade + " potatoes as it dropped");
                        helper.assertValueEqual(count(drops, Items.POTATO), 0, "none left ordinary");
                        helper.assertValueEqual(count(drops, Items.POISONOUS_POTATO), before[1], "the poisonous one stays as it was");
                        helper.assertValueEqual(drops.stream().mapToInt(ItemStack::getCount).sum(), before[0] + before[1], "and nothing else falls");
                        helper.assertValueEqual(xp(player), 10 + 10 * plant, "one award for each plant");
                    }
                });
                helper.assertValueEqual(player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.CROPS_HARVESTED)), 100,
                        "the quests' own count moves as before");
            });
        }
        helper.succeed();
    }

    /** With the shipped odds: only the grades the level has, and one grade per plant. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedOddsOpenGradesByLevel(GameTestHelper helper) {
        int[] levelXp = {10, 6250, 25_000, 100_000};
        ItemRating[] best = {ItemRating.RARE, ItemRating.EPIC, ItemRating.EPIC, ItemRating.EXCEPTIONAL};
        for (int i = 0; i < levelXp.length; i++) {
            ServerPlayer player = farmer(helper, 0);
            int ordinary = 0;
            for (int plant = 0; plant < 60; plant++) {
                player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, levelXp[i])));
                List<ItemStack> drops = harvest(player, field(helper), ripe(Blocks.POTATOES)).stream().filter(stack -> !stack.is(Items.POISONOUS_POTATO)).toList();
                helper.assertValueEqual((int) drops.stream().map(ItemStack::getItem).distinct().count(), 1, "one grade in a plant");
                if (drops.getFirst().getItem() instanceof GradedPotatoItem potato) {
                    helper.assertTrue(potato.grade().compareTo(best[i]) <= 0, potato.grade() + " with " + levelXp[i] + " XP");
                } else {
                    ordinary++;
                }
            }
            helper.assertTrue(ordinary > 0, "most are still ordinary");
        }
        helper.succeed();
    }

    /** With a different certain grade in each band, real harvests one XP point below each level and right at it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachLevelBandDecidesFromItsFirstPointOfXp(GameTestHelper helper) {
        for (int[] level : new int[][]{{25, 6250, 50, 25_000}, {75, 56_250, 100, 100_000}}) {
            withData(helper, potato -> potato.add("bands", JsonParser.parseString("""
                    [{"level": 0, "common": 100, "rare": 0, "epic": 0, "exceptional": 0},
                     {"level": 1, "common": 0, "rare": 100, "epic": 0, "exceptional": 0},
                     {"level": %d, "common": 0, "rare": 0, "epic": 100, "exceptional": 0},
                     {"level": %d, "common": 0, "rare": 0, "epic": 0, "exceptional": 100}]""".formatted(level[0], level[2]))), () -> {
                int[] xp = {9, 10, level[1] - 1, level[1], level[3] - 1, level[3], 500_000};
                List<ItemRating> expected = List.of(ItemRating.COMMON, ItemRating.RARE, ItemRating.RARE, ItemRating.EPIC, ItemRating.EPIC,
                        ItemRating.EXCEPTIONAL, ItemRating.EXCEPTIONAL);
                for (int i = 0; i < xp.length; i++) {
                    List<ItemStack> drops = harvest(farmer(helper, xp[i]), field(helper), ripe(Blocks.POTATOES));
                    helper.assertTrue(count(drops, CropQuality.potato(expected.get(i), false)) > 0, expected.get(i) + " with " + xp[i] + " XP: " + drops);
                }
            });
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLevelBeforeTheHarvestDecidesWhateverTheJobNow(GameTestHelper helper) {
        withData(helper, always(ItemRating.EPIC), () -> {
            ServerPlayer player = farmer(helper, 0);
            helper.assertFalse(anyGraded(harvest(player, field(helper), ripe(Blocks.POTATOES))), "the harvest that reaches level 1 is still at level 0");
            helper.assertValueEqual(xp(player), 10, "it is level 1 now");
            helper.assertTrue(anyGraded(harvest(player, field(helper), ripe(Blocks.POTATOES))), "so the next one has a grade");
            helper.assertTrue(ClassService.changeJob(player, Mitofus.id("tailor")), "another job");
            helper.assertTrue(anyGraded(harvest(player, field(helper), ripe(Blocks.POTATOES))), "what was learned stays");

            ServerPlayer unlearned = player(helper);
            helper.assertFalse(anyGraded(harvest(unlearned, field(helper), ripe(Blocks.POTATOES))), "without the job they are ordinary");
            helper.assertTrue(anyGraded(harvest(player, field(helper), ripe(Blocks.POTATOES))), "each player harvests with their own level");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyARealHarvestOfRipePotatoesHasAGrade(GameTestHelper helper) {
        withData(helper, always(ItemRating.EXCEPTIONAL), () -> {
            BlockPos pos = field(helper);
            ServerLevel level = helper.getLevel();
            ServerPlayer player = farmer(helper, 10);
            for (int age = 0; age < 7; age++) {
                helper.assertFalse(anyGraded(harvest(player, pos, ((CropBlock) Blocks.POTATOES).getStateForAge(age))), "unripe at " + age);
            }
            for (Block crop : List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.BEETROOTS)) {
                helper.assertFalse(anyGraded(harvest(player, pos, ripe(crop))), "no other crop");
            }
            for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
                player.gameMode.changeGameModeForPlayer(mode);
                helper.assertFalse(anyGraded(harvest(player, pos, ripe(Blocks.POTATOES))), "nothing in " + mode);
            }
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);

            Consumer<BlockEvent.BreakEvent> refuse = event -> event.setCanceled(event.getPlayer() == player || event.isCanceled());
            listening(EventPriority.LOWEST, BlockEvent.BreakEvent.class, refuse, () ->
                    helper.assertTrue(harvest(player, pos, ripe(Blocks.POTATOES)).isEmpty(), "a protected plant drops nothing"));
            Consumer<BlockDropsEvent> take = event -> event.setCanceled(event.getBreaker() == player || event.isCanceled());
            listening(EventPriority.NORMAL, BlockDropsEvent.class, take, () ->
                    helper.assertTrue(harvest(player, pos, ripe(Blocks.POTATOES)).isEmpty(), "drops another mod takes over are not brought back"));

            plant(level, pos, ripe(Blocks.POTATOES));
            level.destroyBlock(pos, true);
            List<ItemStack> world = pickUp(level, pos);
            helper.assertTrue(count(world, Items.POTATO) > 0 && !anyGraded(world), "broken by the world they are ordinary");

            ServerPlayer machine = TestSupport.fakePlayer(helper);
            machine.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 100_000)));
            List<ItemStack> automatic = harvest(machine, pos, ripe(Blocks.POTATOES));
            helper.assertTrue(count(automatic, Items.POTATO) > 0 && !anyGraded(automatic), "a machine's are ordinary");
        });
        helper.succeed();
    }

    /** Other mods' changes to the drops are kept: extra potatoes take the plant's grade, anything marked or different is not touched. */
    @GameTest(template = TestSupport.EMPTY)
    public static void changedDropsAreRespected(GameTestHelper helper) {
        withData(helper, always(ItemRating.RARE), () -> {
            ServerPlayer player = farmer(helper, 10);
            BlockPos pos = field(helper);
            ItemStack named = new ItemStack(Items.POTATO, 2);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Lucky"));
            Consumer<BlockDropsEvent> change = event -> {
                if (event.getBreaker() == player) {
                    event.getDrops().clear();
                    for (ItemStack stack : List.of(new ItemStack(Items.POTATO, 40), new ItemStack(Items.POTATO, 3), named, new ItemStack(Items.DIAMOND))) {
                        event.getDrops().add(new ItemEntity(event.getLevel(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, stack.copy()));
                    }
                }
            };
            listening(EventPriority.LOW, BlockDropsEvent.class, change, () -> {
                List<ItemStack> drops = harvest(player, pos, ripe(Blocks.POTATOES));
                helper.assertValueEqual(count(drops, ModItems.RARE_POTATO.get()), 43, "every ordinary potato takes the grade");
                helper.assertTrue(drops.stream().anyMatch(stack -> ItemStack.matches(stack, named)), "a marked one stays as it is");
                helper.assertValueEqual(count(drops, Items.DIAMOND), 1, "and so does everything else");
            });
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theGradeIsTheSameInEveryWorld(GameTestHelper helper) {
        withData(helper, always(ItemRating.EPIC), () -> {
            for (boolean mitofus : new boolean[]{true, false}) {
                TestSupport.inWorld(helper, mitofus, () -> helper.assertTrue(
                        anyGraded(harvest(farmer(helper, 10), field(helper), ripe(Blocks.POTATOES))), mitofus ? "in Mitofus" : "outside Mitofus"));
            }
            for (ResourceKey<Level> world : List.of(Level.NETHER, Level.END)) {
                ServerPlayer player = TestSupport.realPlayer(helper.getLevel().getServer().getLevel(world), GameType.SURVIVAL);
                player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 10)));
                List<ItemStack> drops = new ArrayList<>();
                Consumer<BlockDropsEvent> watch = event -> {
                    if (event.getBreaker() == player) {
                        event.getDrops().forEach(drop -> drops.add(drop.getItem().copy()));
                    }
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockDropsEvent.class, watch);
                try {
                    harvest(player, player.blockPosition().atY(100), ripe(Blocks.POTATOES));
                } finally {
                    NeoForge.EVENT_BUS.unregister(watch);
                }
                helper.assertTrue(anyGraded(drops), "in " + world.location());
            }
        });
        helper.succeed();
    }

    // ---- The item ----

    private static Optional<ItemStack> craft(ServerLevel level, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(grid.length, 1, List.of(grid));
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input, level.registryAccess()));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void gradedPotatoesStackApartAndConvertOneToOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        for (var holder : ModItems.GRADED_POTATOES) {
            GradedPotatoItem item = holder.get();
            ItemStack stack = new ItemStack(item, 5);
            helper.assertTrue(stack.getMaxStackSize() == 64 && CropQuality.potato(item.grade(), item.baked()) == item, "stacks like a potato");
            player.getInventory().clearContent();
            for (var other : ModItems.GRADED_POTATOES) {
                player.getInventory().add(new ItemStack(other.get(), 3));
            }
            player.getInventory().add(new ItemStack(item.ordinary(), 3));
            player.getInventory().add(stack.copy());
            helper.assertValueEqual(player.getInventory().countItem(item), 8, "only its own kind joins the stack");
            helper.assertValueEqual((int) player.getInventory().items.stream().filter(slot -> !slot.isEmpty()).count(), 7, "one slot for each kind");

            ItemStack ordinary = craft(level, stack).orElse(ItemStack.EMPTY);
            helper.assertTrue(ordinary.is(item.ordinary()) && ordinary.getCount() == 1 && ordinary.getComponentsPatch().isEmpty(), "one gives one ordinary: " + ordinary);
            helper.assertTrue(craft(level, stack, stack.copy()).isEmpty() && craft(level, stack, new ItemStack(item.ordinary())).isEmpty(), "two make nothing");
            helper.assertTrue(craft(level, new ItemStack(item.ordinary())).isEmpty(), "and there is no way back");

            helper.assertFalse(EquipmentService.isEquipment(stack) || EquipmentService.canEnhance(stack) || stack.has(ModDataComponents.ITEM_RATING), "it is not gear");
            helper.assertTrue(TradeGoods.refusal(stack).isPresent(), "and nobody pays more for it");
            ItemStack back = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) stack.save(level.registryAccess()));
            helper.assertTrue(ItemStack.matches(back, stack), "saved and loaded it is the same");
        }
        ItemStack old = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) new ItemStack(Items.POTATO, 7).save(level.registryAccess()));
        helper.assertTrue(old.is(Items.POTATO) && old.getCount() == 7 && old.getComponentsPatch().isEmpty(), "ordinary potatoes have nothing added");
        helper.succeed();
    }

    /** The farmer variants of the Expert grade take crops: graded potatoes are left alone, and made ordinary they are accepted. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theExpertQuestTakesOnlyOrdinaryPotatoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var chief = TestSupport.chief(helper);
        for (String branch : List.of("swordsman", "archer", "cleric", "mage")) {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            ResourceLocation quest = Mitofus.id("grade_" + branch + "_expert_farmer");
            player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.accept(quest, 0));
            for (var holder : ModItems.GRADED_POTATOES) {
                player.getInventory().add(new ItemStack(holder.get(), 16));
            }
            helper.assertTrue(QuestService.deliver(player, quest, chief) == QuestService.Result.NOTHING_TO_DELIVER, quest + " takes no graded potato");
            for (var holder : ModItems.GRADED_POTATOES) {
                helper.assertValueEqual(player.getInventory().countItem(holder.get()), 16, quest + " leaves every " + holder.getId());
            }

            // Sixteen of one grade, made ordinary one by one in the crafting grid.
            Item epic = ModItems.EPIC_POTATO.get();
            for (int i = 0; i < 16; i++) {
                player.getInventory().clearOrCountMatchingItems(stack -> stack.is(epic), 1, player.inventoryMenu.getCraftSlots());
                player.getInventory().add(craft(level, new ItemStack(epic)).orElseThrow());
            }
            helper.assertValueEqual(player.getInventory().countItem(Items.POTATO), 16, "sixteen ordinary potatoes");
            helper.assertTrue(QuestService.deliver(player, quest, chief) == QuestService.Result.SUCCESS, quest + " takes them made ordinary");
            helper.assertValueEqual(QuestService.get(player).active().get(quest), 16, "all of them count");
            helper.assertValueEqual(player.getInventory().countItem(Items.POTATO), 0, "and are handed over");
            helper.assertValueEqual(player.getInventory().countItem(ModItems.RARE_POTATO.get()), 16, "the graded ones are still there");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyOrdinaryPotatoesArePlanted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos pos = field(helper);
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() - 0.5, 0, 0);
        for (Item item : List.of(ModItems.RARE_POTATO.get(), ModItems.EPIC_POTATO.get(), ModItems.EXCEPTIONAL_POTATO.get(), Items.POTATO)) {
            plant(level, pos, Blocks.AIR.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, 2));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, 0.4, 0), Direction.UP, pos.below(), false));
            boolean ordinary = item == Items.POTATO;
            helper.assertTrue(level.getBlockState(pos).is(Blocks.POTATOES) == ordinary, item + " planted: " + !ordinary);
            helper.assertValueEqual(player.getMainHandItem().getCount(), ordinary ? 1 : 2, "and only then is one used");
        }
        helper.succeed();
    }

    // ---- Eating ----

    private static float[] eaten(ServerPlayer player, Item item) {
        player.getFoodData().setFoodLevel(14);
        player.getFoodData().setSaturation(0);
        ItemStack stack = new ItemStack(item, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ItemStack left = stack.finishUsingItem(player.serverLevel(), player);
        return new float[]{player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel(), left.getCount(), player.getActiveEffects().size()};
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBetterBakedPotatoOnlyFillsForLonger(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (boolean baked : new boolean[]{false, true}) {
            float[] vanilla = eaten(player, baked ? Items.BAKED_POTATO : Items.POTATO);
            helper.assertTrue(vanilla[1] > 0 && vanilla[2] == 1, "one ordinary potato is eaten");
            for (int i = 0; i < GRADES.size(); i++) {
                Item item = CropQuality.potato(GRADES.get(i), baked);
                float[] graded = eaten(player, item);
                helper.assertTrue(graded[0] == vanilla[0] && graded[2] == 1 && graded[3] == 0, "the same hunger, one eaten and no effect: " + item);
                TestSupport.assertClose(helper, vanilla[1] * (baked ? 1.1 + 0.1 * i : 1), graded[1], "saturation of " + item);
                FoodProperties food = new ItemStack(item).getFoodProperties(player);
                FoodProperties ordinary = new ItemStack(baked ? Items.BAKED_POTATO : Items.POTATO).getFoodProperties(player);
                helper.assertTrue(food.eatSeconds() == ordinary.eatSeconds() && food.canAlwaysEat() == ordinary.canAlwaysEat(), "eaten in the same way");
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheNumbersAndNeverTheItems(GameTestHelper helper) {
        ServerPlayer player = farmer(helper, 10);
        ItemStack kept = new ItemStack(ModItems.EPIC_BAKED_POTATO.get(), 9);
        float vanilla = eaten(player, Items.BAKED_POTATO)[1];
        try {
            reload(helper, potato -> potato.getAsJsonObject("baked_extra_saturation").addProperty("epic", 0.3));
            TestSupport.assertClose(helper, vanilla * 1.3, eaten(player, kept.getItem())[1], "the new benefit");
            reload(helper, potato -> potato.getAsJsonObject("baked_extra_saturation").addProperty("epic", 5));
            TestSupport.assertClose(helper, vanilla * 1.3, eaten(player, kept.getItem())[1], "a broken file leaves the last good one");
            helper.assertTrue(kept.is(ModItems.EPIC_BAKED_POTATO.get()) && kept.getCount() == 9 && kept.getComponentsPatch().isEmpty(), "the stack is as it was");
        } finally {
            DefinitionOverlay.clearServer();
        }
        TestSupport.assertClose(helper, vanilla * 1.2, eaten(player, kept.getItem())[1], "the shipped data is back");
        helper.succeed();
    }

    // ---- Cooking ----

    private static AbstractFurnaceBlockEntity furnace(GameTestHelper helper, Block block, ItemStack input, int fuel) {
        BlockPos pos = field(helper);
        helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.getLevel().setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(pos);
        furnace.setItem(INPUT, input);
        furnace.setItem(FUEL, new ItemStack(Items.COAL, fuel));
        return furnace;
    }

    private static void ticks(AbstractFurnaceBlockEntity furnace, int count) {
        for (int i = 0; i < count; i++) {
            AbstractFurnaceBlockEntity.serverTick(furnace.getLevel(), furnace.getBlockPos(), furnace.getLevel().getBlockState(furnace.getBlockPos()), furnace);
        }
    }

    private static boolean holds(AbstractFurnaceBlockEntity furnace, int slot, Item item, int count) {
        ItemStack stack = furnace.getItem(slot);
        return count == 0 ? stack.isEmpty() : stack.is(item) && stack.getCount() == count && stack.getComponentsPatch().isEmpty();
    }

    /** Vanilla's time and fuel, for the ordinary potato and for every grade. */
    @GameTest(template = TestSupport.EMPTY)
    public static void furnaceAndSmokerKeepTheGrade(GameTestHelper helper) {
        List<ItemRating> all = List.of(ItemRating.COMMON, ItemRating.RARE, ItemRating.EPIC, ItemRating.EXCEPTIONAL);
        for (Block block : List.of(Blocks.FURNACE, Blocks.SMOKER)) {
            int time = block == Blocks.FURNACE ? 200 : 100;
            for (ItemRating grade : all) {
                Item raw = CropQuality.potato(grade, false);
                Item baked = CropQuality.potato(grade, true);
                AbstractFurnaceBlockEntity furnace = furnace(helper, block, new ItemStack(raw, 3), 1);
                ticks(furnace, time - 1);
                helper.assertTrue(holds(furnace, INPUT, raw, 3) && holds(furnace, OUTPUT, baked, 0), "not ready before its time: " + grade);
                ticks(furnace, 1);
                helper.assertTrue(holds(furnace, INPUT, raw, 2) && holds(furnace, OUTPUT, baked, 1), "one in, one out of the same grade: " + grade);
                ticks(furnace, 2 * time);
                helper.assertTrue(holds(furnace, INPUT, raw, 0) && holds(furnace, OUTPUT, baked, 3), "and so the rest: " + grade);
                helper.assertTrue(holds(furnace, FUEL, Items.COAL, 0), "one piece of fuel was used");
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFurnaceWaitsRatherThanMixGrades(GameTestHelper helper) {
        Item epic = ModItems.EPIC_POTATO.get();
        for (ItemStack blocking : List.of(new ItemStack(ModItems.RARE_BAKED_POTATO.get(), 2), new ItemStack(Items.BAKED_POTATO, 2),
                new ItemStack(ModItems.EPIC_BAKED_POTATO.get(), 64))) {
            AbstractFurnaceBlockEntity furnace = furnace(helper, Blocks.FURNACE, new ItemStack(epic, 2), 2);
            furnace.setItem(OUTPUT, blocking.copy());
            ticks(furnace, 500);
            helper.assertTrue(holds(furnace, INPUT, epic, 2) && ItemStack.matches(furnace.getItem(OUTPUT), blocking) && holds(furnace, FUEL, Items.COAL, 2),
                    "nothing is used or mixed with " + blocking);
            furnace.setItem(OUTPUT, ItemStack.EMPTY);
            ticks(furnace, 400);
            helper.assertTrue(holds(furnace, OUTPUT, ModItems.EPIC_BAKED_POTATO.get(), 2), "it goes on once there is room");
        }
        AbstractFurnaceBlockEntity swapped = furnace(helper, Blocks.FURNACE, new ItemStack(Items.POTATO), 1);
        ticks(swapped, 199);
        swapped.setItem(INPUT, new ItemStack(ModItems.EXCEPTIONAL_POTATO.get()));
        ticks(swapped, 1);
        helper.assertTrue(holds(swapped, OUTPUT, Items.AIR, 0), "another grade put in halfway starts again");
        ticks(swapped, 200);
        helper.assertTrue(holds(swapped, OUTPUT, ModItems.EXCEPTIONAL_BAKED_POTATO.get(), 1), "and comes out as what went in");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSavedFurnaceGoesOnWithTheSameGrade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AbstractFurnaceBlockEntity furnace = furnace(helper, Blocks.FURNACE, new ItemStack(ModItems.EPIC_POTATO.get(), 2), 1);
        ticks(furnace, 300);
        CompoundTag saved = furnace.saveWithFullMetadata(level.registryAccess());
        BlockPos pos = furnace.getBlockPos();
        BlockState state = level.getBlockState(pos);
        level.removeBlockEntity(pos);
        level.setBlockEntity(BlockEntity.loadStatic(pos, state, saved, level.registryAccess()));
        AbstractFurnaceBlockEntity loaded = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(loaded != furnace && holds(loaded, INPUT, ModItems.EPIC_POTATO.get(), 1) && holds(loaded, OUTPUT, ModItems.EPIC_BAKED_POTATO.get(), 1),
                "loaded as it was");
        ticks(loaded, 100);
        helper.assertTrue(holds(loaded, INPUT, Items.AIR, 0) && holds(loaded, OUTPUT, ModItems.EPIC_BAKED_POTATO.get(), 2), "the second one was halfway");
        helper.succeed();
    }

    /** Hopper, furnace, hopper, with nobody around: three grades go in and the same three come out. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 1200)
    public static void hoppersFeedAndEmptyAFurnaceWithoutLosingGrades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = field(helper);
        level.setBlock(middle.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
        AbstractFurnaceBlockEntity furnace = furnace(helper, Blocks.FURNACE, ItemStack.EMPTY, 1);
        level.setBlock(middle.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
        HopperBlockEntity in = (HopperBlockEntity) level.getBlockEntity(middle.above());
        HopperBlockEntity out = (HopperBlockEntity) level.getBlockEntity(middle.below());
        in.setItem(0, new ItemStack(ModItems.EPIC_POTATO.get()));
        in.setItem(1, new ItemStack(Items.POTATO));
        in.setItem(2, new ItemStack(ModItems.RARE_POTATO.get()));
        helper.succeedWhen(() -> {
            for (Item baked : List.of(ModItems.EPIC_BAKED_POTATO.get(), Items.BAKED_POTATO, ModItems.RARE_BAKED_POTATO.get())) {
                helper.assertValueEqual(out.countItem(baked), 1, "baked " + baked);
            }
            helper.assertTrue(in.isEmpty() && furnace.getItem(INPUT).isEmpty() && furnace.getItem(OUTPUT).isEmpty(), "nothing left behind");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCampfireCooksFourGradesAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos pos = field(helper);
        level.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        CampfireBlockEntity campfire = (CampfireBlockEntity) level.getBlockEntity(pos);
        List<Item> raw = List.of(Items.POTATO, ModItems.RARE_POTATO.get(), ModItems.EPIC_POTATO.get(), ModItems.EXCEPTIONAL_POTATO.get());
        for (Item item : raw) {
            ItemStack held = new ItemStack(item, 2);
            int time = campfire.getCookableRecipe(held).orElseThrow().value().getCookingTime();
            helper.assertValueEqual(time, 600, "vanilla's time for " + item);
            helper.assertTrue(campfire.placeFood(player, held, time) && held.getCount() == 1, "one goes on: " + item);
        }
        for (int i = 0; i < 599; i++) {
            CampfireBlockEntity.cookTick(level, pos, level.getBlockState(pos), campfire);
        }
        helper.assertTrue(pickUp(level, pos).isEmpty(), "not ready before its time");
        CampfireBlockEntity.cookTick(level, pos, level.getBlockState(pos), campfire);
        List<ItemStack> cooked = pickUp(level, pos);
        for (ItemRating grade : List.of(ItemRating.COMMON, ItemRating.RARE, ItemRating.EPIC, ItemRating.EXCEPTIONAL)) {
            helper.assertValueEqual(count(cooked, CropQuality.potato(grade, true)), 1, "one baked " + grade);
        }
        helper.assertValueEqual(cooked.stream().mapToInt(ItemStack::getCount).sum(), 4, "and nothing else");
        helper.succeed();
    }
}
