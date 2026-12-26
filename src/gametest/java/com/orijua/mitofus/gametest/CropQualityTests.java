package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.farming.CropQuality;
import com.orijua.mitofus.feature.farming.RankedPotatoItem;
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
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * The rank of the potatoes a farmer harvests, and how it survives stacking, cooking and saving. Harvests are real block breaks, cooking
 * happens in real blocks, and the chance is made certain where the quality matters.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CropQualityTests {
    private static final ResourceLocation FARMER = CropQuality.FARMER;
    /** The one most tests harvest and cook; the others behave alike. */
    private static final DeferredItem<RankedPotatoItem> RAW = ModItems.RANKED_POTATOES.get(MaterialRank.SELECT);
    private static final DeferredItem<RankedPotatoItem> BAKED = ModItems.RANKED_BAKED_POTATOES.get(MaterialRank.SELECT);
    private static final List<DeferredItem<RankedPotatoItem>> RANKED = Stream.of(ModItems.RANKED_POTATOES, ModItems.RANKED_BAKED_POTATOES)
            .flatMap(items -> items.values().stream()).toList();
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

    /** A farmer with {@code xp} (10 is level 1), as a mastery so that every level works. */
    private static ServerPlayer farmer(GameTestHelper helper, int xp) {
        ServerPlayer player = player(helper);
        player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, xp), List.of(FARMER), List.of(), 0));
        return player;
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp(FARMER);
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

    private static boolean anyRanked(List<ItemStack> stacks) {
        return stacks.stream().anyMatch(stack -> stack.getItem() instanceof RankedPotatoItem);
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

    /** From level 1 on, every plant is Select. */
    private static Consumer<JsonObject> always() {
        return bands("[{\"level\": 1, \"rank\": \"select\", \"chance\": 100}]");
    }

    private static Consumer<JsonObject> bands(String json) {
        return potato -> potato.add("bands", JsonParser.parseString(json));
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

    /** Whatever the plant drops, with Fortune or without: the same amounts, all of one quality, and one award of XP. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRipePlantGivesAllItsPotatoesSelect(GameTestHelper helper) {
        ItemStack hoe = new ItemStack(Items.DIAMOND_HOE);
        hoe.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        withData(helper, always(), () -> {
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
                    helper.assertValueEqual(count(drops, RAW.get()), before[0], "as many Select potatoes as it dropped");
                    helper.assertValueEqual(count(drops, Items.POTATO), 0, "none left ordinary");
                    helper.assertValueEqual(count(drops, Items.POISONOUS_POTATO), before[1], "the poisonous one stays as it was");
                    helper.assertValueEqual(drops.stream().mapToInt(ItemStack::getCount).sum(), before[0] + before[1], "and nothing else falls");
                    helper.assertValueEqual(xp(player), 10 + 2 * plant, "one award for each plant");
                }
            });
            helper.assertValueEqual(player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.CROPS_HARVESTED)), 100,
                    "the quests' own count moves as before");
        });
        helper.succeed();
    }

    /** With the shipped chance: some plants at every level and never all, and one quality per plant. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedChanceGivesSomeSelectPlants(GameTestHelper helper) {
        for (int xp : new int[]{10, 100_000}) {
            ServerPlayer player = farmer(helper, xp);
            player.getRandom().setSeed(833);
            int select = 0;
            for (int plant = 0; plant < 80; plant++) {
                player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, xp), List.of(FARMER), List.of(), 0));
                List<ItemStack> drops = harvest(player, field(helper), ripe(Blocks.POTATOES)).stream().filter(stack -> !stack.is(Items.POISONOUS_POTATO)).toList();
                helper.assertValueEqual((int) drops.stream().map(ItemStack::getItem).distinct().count(), 1, "one quality in a plant");
                select += anyRanked(drops) ? 1 : 0;
            }
            helper.assertTrue(select > 0 && select < 80, select + " Select plants of 80 with " + xp + " XP");
        }
        helper.succeed();
    }

    /** Each milestone replaces the rank of the one before in what comes out, and what was harvested earlier keeps its own. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachMilestoneGivesItsOwnRank(GameTestHelper helper) {
        withData(helper, potato -> potato.getAsJsonArray("bands").forEach(band -> band.getAsJsonObject().addProperty("chance", 100)), () -> {
            ServerPlayer player = farmer(helper, 0);
            Map<Integer, MaterialRank> byLevel = Map.of(1, MaterialRank.FINE, 24, MaterialRank.FINE, 25, MaterialRank.SELECT, 49, MaterialRank.SELECT,
                    50, MaterialRank.SUPERIOR, 75, MaterialRank.SUPERIOR, 99, MaterialRank.SUPERIOR, 100, MaterialRank.MASTERWORK);
            byLevel.forEach((level, rank) -> {
                player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 10 * level * level), List.of(FARMER), List.of(), 0));
                List<ItemStack> drops = harvest(player, field(helper), ripe(Blocks.POTATOES)).stream().filter(stack -> !stack.is(Items.POISONOUS_POTATO)).toList();
                helper.assertTrue(!drops.isEmpty() && drops.stream().allMatch(stack -> stack.is(ModItems.RANKED_POTATOES.get(rank))), rank + " at level " + level + ": " + drops);
                drops.forEach(stack -> player.getInventory().add(stack));
            });
            player.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 100_000), List.of(), List.of(), 0));
            helper.assertTrue(count(harvest(player, field(helper), ripe(Blocks.POTATOES)), ModItems.RANKED_POTATOES.get(MaterialRank.SUPERIOR).get()) > 0,
                    "without the mastery it stays at the rank of level 50");
            ModItems.RANKED_POTATOES.forEach((rank, item) -> helper.assertTrue(player.getInventory().countItem(item.get()) > 0, "still " + rank));
        });
        helper.succeed();
    }

    /** With the chance certain from one level on, real harvests one XP point below that level and right at it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachLevelBandDecidesFromItsFirstPointOfXp(GameTestHelper helper) {
        for (int[] level : new int[][]{{1, 10}, {25, 6250}, {50, 25_000}, {75, 56_250}, {100, 100_000}}) {
            withData(helper, bands("[{\"level\": %d, \"rank\": \"select\", \"chance\": 100}]".formatted(level[0])), () -> {
                helper.assertFalse(anyRanked(harvest(farmer(helper, level[1] - 1), field(helper), ripe(Blocks.POTATOES))), "not yet at level " + level[0]);
                helper.assertTrue(anyRanked(harvest(farmer(helper, level[1]), field(helper), ripe(Blocks.POTATOES))), "Select at level " + level[0]);
                helper.assertTrue(anyRanked(harvest(farmer(helper, 500_000), field(helper), ripe(Blocks.POTATOES))), "and past every level");
            });
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLevelBeforeTheHarvestDecides(GameTestHelper helper) {
        withData(helper, always(), () -> {
            ServerPlayer player = farmer(helper, 9);
            helper.assertFalse(anyRanked(harvest(player, field(helper), ripe(Blocks.POTATOES))), "the harvest that reaches level 1 is still at level 0");
            helper.assertValueEqual(xp(player), 11, "it is level 1 now");
            helper.assertTrue(anyRanked(harvest(player, field(helper), ripe(Blocks.POTATOES))), "so the next one is Select");

            ServerPlayer beginner = player(helper);
            helper.assertFalse(anyRanked(harvest(beginner, field(helper), ripe(Blocks.POTATOES))), "a beginner's are ordinary");
            helper.assertTrue(anyRanked(harvest(player, field(helper), ripe(Blocks.POTATOES))), "each player harvests with their own level");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyARealHarvestOfRipePotatoesIsSelect(GameTestHelper helper) {
        withData(helper, always(), () -> {
            BlockPos pos = field(helper);
            ServerLevel level = helper.getLevel();
            ServerPlayer player = farmer(helper, 10);
            for (int age = 0; age < 7; age++) {
                helper.assertFalse(anyRanked(harvest(player, pos, ((CropBlock) Blocks.POTATOES).getStateForAge(age))), "unripe at " + age);
            }
            for (Block crop : List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.BEETROOTS)) {
                helper.assertFalse(anyRanked(harvest(player, pos, ripe(crop))), "no other crop");
            }
            for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
                player.gameMode.changeGameModeForPlayer(mode);
                helper.assertFalse(anyRanked(harvest(player, pos, ripe(Blocks.POTATOES))), "nothing in " + mode);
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
            helper.assertTrue(count(world, Items.POTATO) > 0 && !anyRanked(world), "broken by the world they are ordinary");

            ServerPlayer machine = TestSupport.fakePlayer(helper);
            machine.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(FARMER, 100_000), List.of(FARMER), List.of(), 0));
            List<ItemStack> automatic = harvest(machine, pos, ripe(Blocks.POTATOES));
            helper.assertTrue(count(automatic, Items.POTATO) > 0 && !anyRanked(automatic), "a machine's are ordinary");
        });
        helper.succeed();
    }

    /** Other mods' changes to the drops are kept: extra potatoes take the plant's quality, anything marked or different is not touched. */
    @GameTest(template = TestSupport.EMPTY)
    public static void changedDropsAreRespected(GameTestHelper helper) {
        withData(helper, always(), () -> {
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
                helper.assertValueEqual(count(drops, RAW.get()), 43, "every ordinary potato becomes Select");
                helper.assertTrue(drops.stream().anyMatch(stack -> ItemStack.matches(stack, named)), "a marked one stays as it is");
                helper.assertValueEqual(count(drops, Items.DIAMOND), 1, "and so does everything else");
            });
        });
        helper.succeed();
    }

    private static List<ResourceLocation> cues(GameTestHelper helper, ServerPlayer player, Block crop) {
        return TestSupport.professionCues(helper, player, () -> harvest(player, field(helper), ripe(crop)));
    }

    /** One sound for the first ranked plant, then a rest; none for ordinary plants or for drops that never fall. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aRankedHarvestSoundsOnceAndThenRests(GameTestHelper helper) {
        withData(helper, always(), () -> {
            ServerPlayer player = farmer(helper, 10);
            Consumer<BlockDropsEvent> take = event -> event.setCanceled(event.getBreaker() == player || event.isCanceled());
            for (EventPriority priority : List.of(EventPriority.NORMAL, EventPriority.LOWEST)) {
                listening(priority, BlockDropsEvent.class, take, () ->
                        helper.assertTrue(cues(helper, player, Blocks.POTATOES).isEmpty(), "drops taken over at " + priority));
            }
            helper.assertTrue(cues(helper, player, Blocks.WHEAT).isEmpty(), "wheat has no rank");
            helper.assertTrue(cues(helper, farmer(helper, 9), Blocks.POTATOES).isEmpty(), "an ordinary plant");
            helper.assertValueEqual(cues(helper, player, Blocks.POTATOES), List.of(CropQuality.RANKED_HARVEST_CUE), "the first ranked plant, once");
            int before = xp(player);
            for (int plant = 0; plant < 10; plant++) {
                helper.assertTrue(cues(helper, player, Blocks.POTATOES).isEmpty(), "quiet during the rest");
            }
            helper.assertValueEqual(xp(player), before + 20, "the quiet ones pay as always");
            ServerPlayer other = farmer(helper, 10);
            helper.assertValueEqual(cues(helper, other, Blocks.POTATOES), List.of(CropQuality.RANKED_HARVEST_CUE), "another farmer has their own rest");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theRestOfTheHarvestSoundIsData(GameTestHelper helper) {
        ServerPlayer player = farmer(helper, 10);
        rest(helper, 1, () -> helper.assertValueEqual(cues(helper, player, Blocks.POTATOES).size(), 1, "the first"));
        helper.runAfterDelay(25, () -> {
            rest(helper, 1, () -> {
                helper.assertValueEqual(cues(helper, player, Blocks.POTATOES).size(), 1, "again after one second");
                helper.assertValueEqual(cues(helper, player, Blocks.POTATOES).size(), 0, "and it rests again");
            });
            rest(helper, 0, () -> helper.assertValueEqual(cues(helper, player, Blocks.POTATOES).size(), 1, "with no rest every ranked plant sounds"));
            helper.succeed();
        });
    }

    /** Every plant is Select and the sound rests {@code seconds}. */
    private static void rest(GameTestHelper helper, int seconds, Runnable body) {
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
            ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
            JsonObject farming = files.get(ModDatapackRegistries.FARMING).get(BalanceData.ID).getAsJsonObject();
            farming.addProperty("ranked_harvest_cue_rest_seconds", seconds);
            always().accept(farming.getAsJsonObject("potato"));
            ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
            body.run();
        } finally {
            DefinitionOverlay.clearServer();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theChanceIsTheSameInEveryWorld(GameTestHelper helper) {
        withData(helper, always(), () -> {
            for (boolean mitofus : new boolean[]{true, false}) {
                TestSupport.inWorld(helper, mitofus, () -> helper.assertTrue(
                        anyRanked(harvest(farmer(helper, 10), field(helper), ripe(Blocks.POTATOES))), mitofus ? "in Mitofus" : "outside Mitofus"));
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
                helper.assertTrue(anyRanked(drops), "in " + world.location());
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
    public static void selectPotatoesStackApartAndConvertOneToOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        for (var holder : RANKED) {
            RankedPotatoItem item = holder.get();
            ItemStack stack = new ItemStack(item, 5);
            helper.assertTrue(stack.getMaxStackSize() == 64, "stacks like a potato");
            player.getInventory().clearContent();
            for (var other : RANKED) {
                player.getInventory().add(new ItemStack(other.get(), 3));
            }
            player.getInventory().add(new ItemStack(item.ordinary(), 3));
            player.getInventory().add(stack.copy());
            helper.assertValueEqual(player.getInventory().countItem(item), 8, "only its own kind joins the stack");
            helper.assertValueEqual((int) player.getInventory().items.stream().filter(slot -> !slot.isEmpty()).count(), RANKED.size() + 1, "one slot for each kind");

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

    /** The farmer variants of the Expert grade take crops: Select ones are left alone, and made ordinary they are accepted. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theExpertQuestTakesOnlyOrdinaryPotatoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var chief = TestSupport.chief(helper);
        for (String branch : List.of("swordsman", "archer", "cleric", "mage")) {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            ResourceLocation quest = Mitofus.id("grade_" + branch + "_expert_farmer");
            player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY.accept(quest, 0));
            for (var holder : RANKED) {
                player.getInventory().add(new ItemStack(holder.get(), 16));
            }
            helper.assertTrue(QuestService.deliver(player, quest, chief) == QuestService.Result.NOTHING_TO_DELIVER, quest + " takes no Select potato");
            for (var holder : RANKED) {
                helper.assertValueEqual(player.getInventory().countItem(holder.get()), 16, quest + " leaves every " + holder.getId());
            }

            // The sixteen raw ones, made ordinary one by one in the crafting grid.
            Item raw = RAW.get();
            for (int i = 0; i < 16; i++) {
                player.getInventory().clearOrCountMatchingItems(stack -> stack.is(raw), 1, player.inventoryMenu.getCraftSlots());
                player.getInventory().add(craft(level, new ItemStack(raw)).orElseThrow());
            }
            helper.assertValueEqual(player.getInventory().countItem(Items.POTATO), 16, "sixteen ordinary potatoes");
            helper.assertTrue(QuestService.deliver(player, quest, chief) == QuestService.Result.SUCCESS, quest + " takes them made ordinary");
            helper.assertValueEqual(QuestService.get(player).active().get(quest), 16, "all of them count");
            helper.assertValueEqual(player.getInventory().countItem(Items.POTATO), 0, "and are handed over");
            helper.assertValueEqual(player.getInventory().countItem(BAKED.get()), 16, "the baked ones are still there");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyOrdinaryPotatoesArePlanted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos pos = field(helper);
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() - 0.5, 0, 0);
        for (Item item : List.of(RAW.get(), Items.POTATO)) {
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
            FoodProperties ordinary = new ItemStack(baked ? Items.BAKED_POTATO : Items.POTATO).getFoodProperties(player);
            for (MaterialRank rank : MaterialRank.values()) {
                Item item = (baked ? ModItems.RANKED_BAKED_POTATOES : ModItems.RANKED_POTATOES).get(rank).get();
                float[] ranked = eaten(player, item);
                helper.assertTrue(ranked[0] == vanilla[0] && ranked[2] == 1 && ranked[3] == 0, "the same hunger, one eaten and no effect: " + item);
                TestSupport.assertClose(helper, vanilla[1] * (baked ? 1 + 0.1 * (rank.ordinal() + 1) : 1), ranked[1], "saturation of " + item);
                FoodProperties food = new ItemStack(item).getFoodProperties(player);
                helper.assertTrue(food.eatSeconds() == ordinary.eatSeconds() && food.canAlwaysEat() == ordinary.canAlwaysEat(), "eaten in the same way");
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheNumbersAndNeverTheItems(GameTestHelper helper) {
        ServerPlayer player = farmer(helper, 10);
        ItemStack kept = new ItemStack(BAKED.get(), 9);
        float vanilla = eaten(player, Items.BAKED_POTATO)[1];
        try {
            reload(helper, potato -> potato.getAsJsonObject("baked_extra_saturation").addProperty("select", 0.3));
            TestSupport.assertClose(helper, vanilla * 1.3, eaten(player, kept.getItem())[1], "the new benefit");
            reload(helper, potato -> potato.addProperty("baked_extra_saturation", 5));
            TestSupport.assertClose(helper, vanilla * 1.3, eaten(player, kept.getItem())[1], "a broken file leaves the last good one");
            helper.assertTrue(kept.is(BAKED.get()) && kept.getCount() == 9 && kept.getComponentsPatch().isEmpty(), "the stack is as it was");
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

    /** Vanilla's time and fuel, for the ordinary potato and for those of each rank. */
    @GameTest(template = TestSupport.EMPTY)
    public static void furnaceAndSmokerKeepTheQuality(GameTestHelper helper) {
        for (Block block : List.of(Blocks.FURNACE, Blocks.SMOKER)) {
            int time = block == Blocks.FURNACE ? 200 : 100;
            for (int kind = -1; kind < MaterialRank.values().length; kind++) {
                Item raw = kind < 0 ? Items.POTATO : ModItems.RANKED_POTATOES.get(MaterialRank.values()[kind]).get();
                Item baked = kind < 0 ? Items.BAKED_POTATO : ModItems.RANKED_BAKED_POTATOES.get(MaterialRank.values()[kind]).get();
                AbstractFurnaceBlockEntity furnace = furnace(helper, block, new ItemStack(raw, 3), 1);
                ticks(furnace, time - 1);
                helper.assertTrue(holds(furnace, INPUT, raw, 3) && holds(furnace, OUTPUT, baked, 0), "not ready before its time: " + raw);
                ticks(furnace, 1);
                helper.assertTrue(holds(furnace, INPUT, raw, 2) && holds(furnace, OUTPUT, baked, 1), "one in, one out of the same quality: " + raw);
                ticks(furnace, 2 * time);
                helper.assertTrue(holds(furnace, INPUT, raw, 0) && holds(furnace, OUTPUT, baked, 3), "and so the rest: " + raw);
                helper.assertTrue(holds(furnace, FUEL, Items.COAL, 0), "one piece of fuel was used");
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFurnaceWaitsRatherThanMixQualities(GameTestHelper helper) {
        for (boolean select : new boolean[]{true, false}) {
            Item raw = select ? RAW.get() : Items.POTATO;
            Item baked = select ? BAKED.get() : Items.BAKED_POTATO;
            Item other = select ? Items.BAKED_POTATO : BAKED.get();
            for (ItemStack blocking : List.of(new ItemStack(other, 2), new ItemStack(baked, 64))) {
                AbstractFurnaceBlockEntity furnace = furnace(helper, Blocks.FURNACE, new ItemStack(raw, 2), 2);
                furnace.setItem(OUTPUT, blocking.copy());
                ticks(furnace, 500);
                helper.assertTrue(holds(furnace, INPUT, raw, 2) && ItemStack.matches(furnace.getItem(OUTPUT), blocking) && holds(furnace, FUEL, Items.COAL, 2),
                        "nothing is used or mixed with " + blocking);
                furnace.setItem(OUTPUT, ItemStack.EMPTY);
                ticks(furnace, 400);
                helper.assertTrue(holds(furnace, OUTPUT, baked, 2), "it goes on once there is room");
            }
        }
        AbstractFurnaceBlockEntity swapped = furnace(helper, Blocks.FURNACE, new ItemStack(Items.POTATO), 1);
        ticks(swapped, 199);
        swapped.setItem(INPUT, new ItemStack(RAW.get()));
        ticks(swapped, 1);
        helper.assertTrue(holds(swapped, OUTPUT, Items.AIR, 0), "the other quality put in halfway starts again");
        ticks(swapped, 200);
        helper.assertTrue(holds(swapped, OUTPUT, BAKED.get(), 1), "and comes out as what went in");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSavedFurnaceGoesOnWithTheSameQuality(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AbstractFurnaceBlockEntity furnace = furnace(helper, Blocks.FURNACE, new ItemStack(RAW.get(), 2), 1);
        ticks(furnace, 300);
        CompoundTag saved = furnace.saveWithFullMetadata(level.registryAccess());
        BlockPos pos = furnace.getBlockPos();
        BlockState state = level.getBlockState(pos);
        level.removeBlockEntity(pos);
        level.setBlockEntity(BlockEntity.loadStatic(pos, state, saved, level.registryAccess()));
        AbstractFurnaceBlockEntity loaded = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(loaded != furnace && holds(loaded, INPUT, RAW.get(), 1) && holds(loaded, OUTPUT, BAKED.get(), 1),
                "loaded as it was");
        ticks(loaded, 100);
        helper.assertTrue(holds(loaded, INPUT, Items.AIR, 0) && holds(loaded, OUTPUT, BAKED.get(), 2), "the second one was halfway");
        helper.succeed();
    }

    /** Hopper, furnace, hopper, with nobody around: both qualities go in and the same come out. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 1200)
    public static void hoppersFeedAndEmptyAFurnaceWithoutMixingQualities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = field(helper);
        level.setBlock(middle.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
        AbstractFurnaceBlockEntity furnace = furnace(helper, Blocks.FURNACE, ItemStack.EMPTY, 1);
        level.setBlock(middle.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
        HopperBlockEntity in = (HopperBlockEntity) level.getBlockEntity(middle.above());
        HopperBlockEntity out = (HopperBlockEntity) level.getBlockEntity(middle.below());
        in.setItem(0, new ItemStack(RAW.get()));
        in.setItem(1, new ItemStack(Items.POTATO));
        in.setItem(2, new ItemStack(RAW.get()));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(out.countItem(BAKED.get()), 2, "the Select ones");
            helper.assertValueEqual(out.countItem(Items.BAKED_POTATO), 1, "and the ordinary one");
            helper.assertTrue(in.isEmpty() && furnace.getItem(INPUT).isEmpty() && furnace.getItem(OUTPUT).isEmpty(), "nothing left behind");
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCampfireCooksBothQualitiesAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos pos = field(helper);
        level.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        CampfireBlockEntity campfire = (CampfireBlockEntity) level.getBlockEntity(pos);
        List<Item> raw = List.of(Items.POTATO, RAW.get(), Items.POTATO, RAW.get());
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
        helper.assertValueEqual(count(cooked, Items.BAKED_POTATO), 2, "two ordinary ones");
        helper.assertValueEqual(count(cooked, BAKED.get()), 2, "and two Select ones");
        helper.assertValueEqual(cooked.stream().mapToInt(ItemStack::getCount).sum(), 4, "and nothing else");
        helper.succeed();
    }
}
