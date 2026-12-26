package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.farming.HerbCropBlock;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** The mountain thyme: who can plant it, exactly what each plant gives, and what counts as a farmer's harvest. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class HerbTests {
    private static final int CROP_XP = 2;
    private static final int MANY = 40;

    private HerbTests() {
    }

    private static BlockPos field(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 2, 1));
    }

    private static BlockState crop(int age) {
        return ModBlocks.MOUNTAIN_THYME.get().getStateForAge(age);
    }

    private static BlockState ripe() {
        return crop(HerbCropBlock.MAX_AGE);
    }

    private static BlockState wild() {
        return ModBlocks.WILD_MOUNTAIN_THYME.get().defaultBlockState();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp(Mitofus.id("farmer"));
    }

    private static int cropCount(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.CROPS_HARVESTED));
    }

    /** Uses one of three cuttings on {@code soil} as a player does, and leaves the result in the field. */
    private static void plant(GameTestHelper helper, ServerPlayer player, BlockState soil) {
        ServerLevel level = helper.getLevel();
        BlockPos ground = field(helper).below();
        level.setBlock(field(helper), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(ground, soil, Block.UPDATE_CLIENTS);
        ItemStack cuttings = new ItemStack(ModItems.MOUNTAIN_THYME_CUTTING.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, cuttings);
        player.gameMode.useItemOn(player, level, cuttings, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));
    }

    private static void assertPlanted(GameTestHelper helper, ServerPlayer player, String what) {
        helper.assertTrue(helper.getLevel().getBlockState(field(helper)) == crop(0), what + ": planted");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, what + ": cuttings left");
    }

    private static void assertRefused(GameTestHelper helper, ServerPlayer player, String what) {
        helper.assertTrue(helper.getLevel().getBlockState(field(helper)).isAir(), what + ": nothing is placed");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, what + ": cuttings kept");
    }

    private static void put(GameTestHelper helper, BlockState plant) {
        helper.getLevel().setBlock(field(helper).below(), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.getLevel().setBlock(field(helper), plant, Block.UPDATE_CLIENTS);
    }

    /** Has {@code player} break {@code plant}. */
    private static void harvest(GameTestHelper helper, ServerPlayer player, BlockState plant) {
        put(helper, plant);
        helper.assertTrue(player.gameMode.destroyBlock(field(helper)), "harvested " + plant);
    }

    /** Takes away what lies around the field and says how many cuttings and leaves it was; nothing else may be there. */
    private static Drops collect(GameTestHelper helper) {
        int cuttings = 0;
        int leaves = 0;
        for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(field(helper)).inflate(3))) {
            Item item = drop.getItem().getItem();
            boolean cutting = item == ModItems.MOUNTAIN_THYME_CUTTING.get();
            helper.assertTrue(cutting || item == ModItems.MOUNTAIN_THYME_LEAVES.get(), "unexpected drop " + drop.getItem());
            cuttings += cutting ? drop.getItem().getCount() : 0;
            leaves += cutting ? 0 : drop.getItem().getCount();
            drop.discard();
        }
        return new Drops(cuttings, leaves);
    }

    private record Drops(int cuttings, int leaves) {
        static final Drops NOTHING = new Drops(0, 0);

        boolean ripe() {
            return cuttings == 1 && (leaves == 1 || leaves == 2);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anyPlayerPlantsInEveryWorld(GameTestHelper helper) throws Exception {
        for (boolean mitofus : new boolean[]{true, false}) {
            TestSupport.inWorld(helper, mitofus, () -> {
                ServerPlayer player = player(helper);
                helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "a new player, with no farmer XP");
                plant(helper, player, Blocks.FARMLAND.defaultBlockState());
                assertPlanted(helper, player, mitofus ? "in Mitofus" : "outside Mitofus");
                helper.assertValueEqual(xp(player), 0, "planting gives no XP");
                harvest(helper, player, ripe());
                helper.assertTrue(collect(helper).ripe(), "the same harvest in every world");
                helper.assertValueEqual(xp(player), CROP_XP, "and the same XP");
            });
        }

        ServerPlayer unreadable = player(helper);
        CompoundTag file = unreadable.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, TagParser.parseTag("{\"mitofus:player_professions\": {xp: {\"mitofus:farmer\": \"many\"}}}"));
        unreadable.load(file);
        plant(helper, unreadable, Blocks.FARMLAND.defaultBlockState());
        assertPlanted(helper, unreadable, "with professions that cannot be read");
        harvest(helper, unreadable, ripe());
        helper.assertTrue(collect(helper).ripe(), "they harvest it too");
        helper.assertTrue(ProfessionService.get(unreadable).equals(PlayerProfessions.EMPTY), "but no XP is written over the original");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRefusedPlantingTakesNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (Block soil : List.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.STONE, Blocks.SAND)) {
            plant(helper, player, soil.defaultBlockState());
            assertRefused(helper, player, "on " + soil);
        }

        ServerPlayer machine = TestSupport.fakePlayer(helper);
        plant(helper, machine, Blocks.FARMLAND.defaultBlockState());
        assertRefused(helper, machine, "a machine");

        Consumer<BlockEvent.EntityPlaceEvent> refuse = event -> {
            if (event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, refuse);
        try {
            plant(helper, player, Blocks.FARMLAND.defaultBlockState());
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        assertRefused(helper, player, "a protection");
        plant(helper, player, Blocks.FARMLAND.defaultBlockState());
        assertPlanted(helper, player, "without it");
        helper.assertTrue(collect(helper).equals(Drops.NOTHING), "and nothing was dropped");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void everyPlantGivesExactlyItsDrops(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack hoe = new ItemStack(Items.NETHERITE_HOE);
        hoe.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        for (ItemStack tool : List.of(ItemStack.EMPTY, hoe)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
            Set<Integer> leaves = new HashSet<>();
            for (int i = 0; i < MANY; i++) {
                harvest(helper, player, ripe());
                Drops drops = collect(helper);
                helper.assertTrue(drops.ripe(), "ripe with " + tool + ": " + drops);
                leaves.add(drops.leaves());
                harvest(helper, player, wild());
                helper.assertTrue(collect(helper).equals(new Drops(1, 1)), "the wild plant gives one of each with " + tool);
            }
            helper.assertTrue(leaves.equals(Set.of(1, 2)), "a ripe plant gives sometimes one leaf and sometimes two: " + leaves);
            for (int age = 0; age < HerbCropBlock.MAX_AGE; age++) {
                harvest(helper, player, crop(age));
                helper.assertTrue(collect(helper).equals(new Drops(1, 0)), "stage " + age + " gives back its cutting with " + tool);
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyARipeSurvivalHarvestIsFarming(GameTestHelper helper) {
        ServerPlayer planter = player(helper);
        plant(helper, planter, Blocks.FARMLAND.defaultBlockState());
        ServerPlayer player = player(helper);
        harvest(helper, player, ripe());
        helper.assertValueEqual(xp(player), CROP_XP, "whoever harvests gets the XP of any crop, once");
        helper.assertValueEqual(cropCount(player), 1, "and one crop for the quests");
        helper.assertValueEqual(xp(planter), 0, "whoever planted it gets none");
        harvest(helper, player, crop(HerbCropBlock.MAX_AGE - 1));
        harvest(helper, player, wild());
        helper.assertValueEqual(xp(player), CROP_XP, "an unripe or a wild plant gives no XP");
        helper.assertValueEqual(cropCount(player), 1, "and no quest count");
        collect(helper);

        ServerPlayer creative = TestSupport.realPlayer(helper.getLevel(), GameType.CREATIVE);
        harvest(helper, creative, ripe());
        harvest(helper, creative, wild());
        helper.assertValueEqual(xp(creative), 0, "Creative gives no XP");
        helper.assertTrue(collect(helper).equals(Drops.NOTHING), "and no drops");
        ServerPlayer machine = TestSupport.fakePlayer(helper);
        harvest(helper, machine, ripe());
        helper.assertValueEqual(xp(machine), 0, "a machine earns no XP");
        helper.assertTrue(collect(helper).ripe(), "and gets no more than anyone");
        helper.succeed();
    }

    /** What the world does to a ripe plant never gives more than one harvest. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theWorldNeverMultipliesIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = field(helper);

        put(helper, ripe());
        FarmBlock.turnToDirt(null, level.getBlockState(pos.below()), level, pos.below());
        helper.assertTrue(level.getBlockState(pos).isAir() && collect(helper).ripe(), "trampled farmland gives one harvest");

        put(helper, ripe());
        level.destroyBlock(pos, true);
        helper.assertTrue(collect(helper).ripe(), "so does a piston or a villager");

        for (BlockState plant : List.of(ripe(), wild())) {
            put(helper, plant);
            BlockPos source = pos.above();
            level.setBlock(source, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.getFluidState(source).tick(level, source);
            Drops washed = collect(helper);
            helper.assertTrue(!level.getBlockState(pos).is(plant.getBlock()), "water takes the plant away");
            helper.assertTrue(washed.cuttings() == 1 && washed.leaves() >= 1 && washed.leaves() <= 2, "for one harvest: " + washed);
            level.setBlock(source, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        put(helper, ripe());
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, Level.ExplosionInteraction.BLOCK);
        List<ItemEntity> blown = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        int cuttings = blown.stream().map(ItemEntity::getItem).filter(s -> s.is(ModItems.MOUNTAIN_THYME_CUTTING.get())).mapToInt(ItemStack::getCount).sum();
        int leaves = blown.stream().map(ItemEntity::getItem).filter(s -> s.is(ModItems.MOUNTAIN_THYME_LEAVES.get())).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(level.getBlockState(pos).isAir() && cuttings <= 1 && leaves <= 2, "an explosion gives at most one harvest");
        blown.forEach(ItemEntity::discard);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void itGrowsInFourStagesLikeAnyCrop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = field(helper);
        put(helper, crop(0));
        Set<Integer> stages = new HashSet<>();
        for (int i = 0; i < 5000 && level.getBlockState(pos) != ripe(); i++) {
            stages.add(level.getBlockState(pos).getValue(HerbCropBlock.AGE));
            level.getBlockState(pos).randomTick(level, pos, level.random);
        }
        helper.assertTrue(level.getBlockState(pos) == ripe() && stages.equals(Set.of(0, 1, 2)), "grows one stage at a time: " + stages);

        ItemStack boneMeal = new ItemStack(Items.BONE_MEAL, 64);
        helper.assertFalse(BoneMealItem.growCrop(boneMeal, level, pos), "bone meal does nothing to a ripe plant");
        put(helper, crop(0));
        while (level.getBlockState(pos) != ripe() && BoneMealItem.growCrop(boneMeal, level, pos)) {
            helper.assertTrue(collect(helper).equals(Drops.NOTHING), "bone meal gives nothing by itself");
        }
        helper.assertTrue(level.getBlockState(pos) == ripe(), "but it ripens the crop");
        put(helper, wild());
        helper.assertFalse(BoneMealItem.growCrop(boneMeal, level, pos), "and the wild plant ignores it");

        put(helper, crop(1));
        level.getBlockState(pos.below()).randomTick(level, pos.below(), level.random);
        helper.assertTrue(level.getBlockState(pos.below()).is(Blocks.FARMLAND), "dry farmland stays while the crop is on it");
        helper.succeed();
    }

    /** The plant and its items are saved as they are, and a real reload keeps the drops and the farmer's pay. */
    @GameTest(template = TestSupport.EMPTY, batch = "herb_reload", timeoutTicks = 1200)
    public static void savingAndReloadingKeepIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockState plant : List.of(crop(0), crop(2), ripe(), wild())) {
            BlockState read = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), NbtUtils.writeBlockState(plant));
            helper.assertTrue(read == plant, "saved and read again: " + plant);
        }
        ServerPlayer player = player(helper);
        player.getInventory().add(new ItemStack(ModItems.MOUNTAIN_THYME_CUTTING.get(), 5));
        player.getInventory().add(new ItemStack(ModItems.MOUNTAIN_THYME_LEAVES.get(), 7));
        ServerPlayer rejoined = player(helper);
        rejoined.load(player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(rejoined.getInventory().countItem(ModItems.MOUNTAIN_THYME_CUTTING.get()) == 5
                && rejoined.getInventory().countItem(ModItems.MOUNTAIN_THYME_LEAVES.get()) == 7, "the items are kept after joining again");

        put(helper, crop(2));
        MinecraftServer server = level.getServer();
        CompletableFuture<Void> reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(reload.isDone(), "reloading"))
                .thenExecute(() -> {
                    helper.assertFalse(reload.isCompletedExceptionally(), "the reload worked");
                    helper.assertTrue(level.getBlockState(field(helper)).is(ModBlocks.MOUNTAIN_THYME.get()), "the plant is still there");
                    collect(helper);
                    harvest(helper, rejoined, ripe());
                    helper.assertTrue(collect(helper).ripe(), "with the same drops");
                    helper.assertValueEqual(xp(rejoined), CROP_XP, "and the same XP");
                })
                .thenSucceed();
    }
}
