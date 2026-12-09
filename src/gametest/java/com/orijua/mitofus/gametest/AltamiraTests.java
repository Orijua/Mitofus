package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.AltamiraBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelRules;
import com.orijua.mitofus.feature.mob.MobLevelService;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.sancho.GoldenTableBlock;
import com.orijua.mitofus.feature.world.TorreDelOro;
import com.orijua.mitofus.feature.world.Altamira;
import com.orijua.mitofus.feature.world.AltamiraProtection;
import com.orijua.mitofus.feature.world.PoolPieces;
import com.orijua.mitofus.feature.world.StartingVillage;
import com.orijua.mitofus.feature.world.Eibar;
import com.orijua.mitofus.feature.world.WorldSitePlacement;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** The Altamira Cave: where it goes in each world, how it assembles, the hall that can't be looted and the golden table. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class AltamiraTests {
    private AltamiraTests() {
    }

    /** A test's template is loaded one block above its structure block, which is what the helper's positions count from. */
    private static BlockPos inPiece(int x, int y, int z) {
        return new BlockPos(x, y + 1, z);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void caveGeneratesOnlyAtItsWorldsSite(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        helper.assertTrue(registries.registryOrThrow(Registries.STRUCTURE).containsKey(Altamira.STRUCTURE), "structure");
        StructureSet set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(Altamira.STRUCTURE);
        helper.assertTrue(set != null && set.placement() instanceof WorldSitePlacement site && site.site().equals(WorldSites.ALTAMIRA),
                "placed at the cave's site");
        WorldSitePlacement placement = (WorldSitePlacement) set.placement();
        long seed = -7_123_456_790L;
        helper.assertFalse(placement.applyAdditionalChunkRestrictions(0, 0, seed), "a world without a site has no cave");
        WorldSites.remember(seed, WorldSites.ALTAMIRA, new ChunkPos(3, -60));
        try {
            helper.assertTrue(new ChunkPos(3, -60).equals(placement.getPotentialStructureChunk(seed, 7, 7)), "/locate goes to the site");
            helper.assertTrue(WorldSites.siteFor(seed, WorldSites.COVADONGA).isEmpty(), "the sites don't mix");
        } finally {
            WorldSites.forget(seed, WorldSites.ALTAMIRA);
        }
        TagKey<Biome> cold = TagKey.create(Registries.BIOME, Mitofus.id("has_structure/altamira"));
        helper.assertTrue(registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.SNOWY_PLAINS).is(cold), "snowy plains are cold");
        helper.assertFalse(registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS).is(cold), "plains are not");
        helper.succeed();
    }

    /**
     * The real jigsaw assembly on real terrain (in the flat test world the surface is too close to the bottom of the
     * world for the descent): entrance, descent, hall and sanctum, in that order and each one deeper or level.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void caveAssemblesGoingDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RegistryAccess registries = level.registryAccess();
        Structure cave = registries.registryOrThrow(Registries.STRUCTURE).get(Altamira.STRUCTURE);
        Holder<NoiseGeneratorSettings> settings = registries.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        ChunkGenerator generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(registries
                .registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                settings);
        RandomState random = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), 12345L);
        StructureStart start = cave.generate(registries, generator, generator.getBiomeSource(), random, level.getStructureManager(),
                12345L, new ChunkPos(400, 400), 0, LevelHeightAccessor.create(-64, 384), biome -> true);
        helper.assertTrue(start.isValid(), "the cave should assemble");
        List<StructurePiece> pieces = start.getPieces();
        List<Optional<ResourceLocation>> templates = pieces.stream().map(PoolPieces::templateOf).toList();
        helper.assertTrue(pieces.size() == 4, "four pieces, got " + templates);
        List<String> order = List.of(Altamira.ENTRANCE, Altamira.DESCENT, Altamira.HALL, Altamira.SANCTUM);
        for (int i = 0; i < order.size(); i++) {
            helper.assertTrue(templates.get(i).filter(Mitofus.id(order.get(i))::equals).isPresent(), "piece " + i + " is " + order.get(i) + ": " + templates);
        }
        int entranceFloor = pieces.get(0).getBoundingBox().minY() + 2;
        int hallFloor = pieces.get(2).getBoundingBox().minY() + 1;
        helper.assertTrue(entranceFloor - hallFloor == Altamira.DROP, "the hall lies " + Altamira.DROP
                + " below the mouth: " + entranceFloor + " -> " + hallFloor);
        helper.assertTrue(pieces.get(3).getBoundingBox().minY() == pieces.get(2).getBoundingBox().minY(), "the sanctum is level with the hall");
        helper.succeed();
    }

    /** The table gives the book once, with the system's notice, and is empty after. It can't be broken. */
    @GameTest(template = Altamira.SANCTUM)
    public static void theGoldenTableGivesTheBookOnce(GameTestHelper helper) {
        BlockPos table = inPiece(6, 2, 6);
        helper.assertBlockPresent(ModBlocks.GOLDEN_TABLE.get(), table);
        helper.assertBlockProperty(table, GoldenTableBlock.BOOK, true);
        helper.assertTrue(helper.getBlockState(table).getDestroySpeed(helper.getLevel(), helper.absolutePos(table)) < 0, "unbreakable");
        ServerPlayer player = TestSupport.fakePlayer(helper);
        helper.useBlock(table, player);
        helper.assertBlockProperty(table, GoldenTableBlock.BOOK, false);
        helper.assertTrue(player.getInventory().countItem(ModItems.UNAPPRAISED_BOOK.get()) == 1, "the book");
        helper.useBlock(table, player);
        helper.assertTrue(player.getInventory().countItem(ModItems.UNAPPRAISED_BOOK.get()) == 1, "only one");
        helper.succeed();
    }

    /** The stands in the hall: all relics, locked and invulnerable, and a survival player's blow doesn't touch them. */
    @GameTest(template = Altamira.HALL)
    public static void theHallsGearCantBeTaken(GameTestHelper helper) {
        List<ArmorStand> stands = helper.getEntities(EntityType.ARMOR_STAND);
        helper.assertTrue(stands.size() == 10, "ten armored stands, got " + stands.size());
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (ArmorStand stand : stands) {
            helper.assertTrue(AltamiraProtection.isRelic(stand), "a relic");
            helper.assertTrue(stand.isInvulnerable(), "invulnerable");
            helper.assertFalse(stand.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "wearing its armor");
        }
        ArmorStand first = stands.getFirst();
        player.attack(first);
        helper.assertTrue(first.isAlive() && !first.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "still there, still armored");
        helper.succeed();
    }

    /** The hall's undead are levelled when they join the world; its spawners wait by the sanctum door. */
    @GameTest(template = Altamira.HALL)
    public static void theHallsUndeadAreLevelled(GameTestHelper helper) {
        List<Mob> undead = new java.util.ArrayList<>();
        undead.addAll(helper.getEntities(EntityType.ZOMBIE));
        undead.addAll(helper.getEntities(EntityType.STRAY));
        helper.assertTrue(undead.size() >= 4, "four undead, got " + undead.size());
        for (Mob mob : undead) {
            helper.assertTrue(MobLevelService.get(mob).isLeveled(), "a level");
        }
        helper.assertBlockPresent(Blocks.SPAWNER, inPiece(4, 2, 2));
        helper.assertBlockPresent(Blocks.SPAWNER, inPiece(18, 2, 2));
        helper.assertTrue(AltamiraProtection.breakable(Blocks.SPAWNER.defaultBlockState()), "a survival player may break a spawner");
        helper.assertFalse(AltamiraProtection.breakable(Blocks.STONE_BRICKS.defaultBlockState()), "but not the cave");
        helper.succeed();
    }

    /** The Keeper: named, an elite above the player's level, stronger than an elite of its level, and it drops its reward. */
    @GameTest(template = Altamira.SANCTUM)
    public static void theKeeperGuardsTheSanctumAndDropsItsReward(GameTestHelper helper) {
        List<Stray> strays = helper.getEntities(EntityType.STRAY);
        helper.assertTrue(strays.size() == 1, "one keeper, got " + strays.size());
        Stray keeper = strays.getFirst();
        helper.assertTrue(AltamiraKeeper.is(keeper), "the keeper");
        helper.assertTrue(keeper.getCustomName() != null, "named");
        MobLevel level = MobLevelService.get(keeper);
        AltamiraBalance balance = AltamiraBalance.current();
        helper.assertTrue(level.elite(), "always an elite");
        helper.assertTrue(level.level() >= balance.keeperLevel(0), "above the player: " + level.level());
        double elite = 20.0 * (1.0 + MobLevelRules.healthBonus(MobBalance.current(), level));
        helper.assertTrue(keeper.getMaxHealth() >= elite * balance.healthMultiplier() - 0.01,
                "extra health: " + keeper.getMaxHealth() + " for an elite's " + elite);
        helper.assertTrue(keeper.getHealth() == keeper.getMaxHealth(), "at full health");
        helper.assertTrue(keeper.getLootTable().location().equals(AltamiraKeeper.LOOT), "its own reward");
        keeper.kill();
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = helper.getEntities(EntityType.ITEM);
            helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().is(ModItems.GOLD_COIN.get())), "gold coins");
            helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().is(Items.DIAMOND)), "diamonds");
            helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().is(Items.ENCHANTED_BOOK)), "an enchanted book");
            helper.succeed();
        });
    }

    /** The frost burst slows the players within its radius and leaves the far ones alone. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFrostBurstSlowsNearbyPlayers(GameTestHelper helper) {
        Stray keeper = helper.spawn(EntityType.STRAY, 1, 1, 1);
        keeper.addTag(AltamiraKeeper.TAG);
        AltamiraKeeper.prepare(keeper);
        helper.assertTrue(keeper.goalSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal().getClass().getSimpleName().equals("FrostBurstGoal")), "it has its burst");
        AltamiraBalance balance = AltamiraBalance.current();
        ServerPlayer near = TestSupport.fakePlayer(helper);
        ServerPlayer far = TestSupport.fakePlayer(helper);
        far.moveTo(keeper.getX() + balance.burstRadius() + 3, keeper.getY(), keeper.getZ());
        List<Player> caught = AltamiraKeeper.burstAmong(keeper, List.of(near, far));
        helper.assertTrue(caught.equals(List.of(near)), "only the near player is caught: " + caught.size());
        MobEffectInstance slow = near.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        helper.assertTrue(slow != null && slow.getAmplifier() == balance.burstSlowAmplifier(), "slowed");
        helper.assertTrue(near.getTicksFrozen() > 0, "chilled");
        helper.assertTrue(far.getEffect(MobEffects.MOVEMENT_SLOWDOWN) == null, "the far one is not");
        helper.succeed();
    }
}
