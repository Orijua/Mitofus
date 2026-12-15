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
import com.orijua.mitofus.feature.world.AdventurerCamp;
import com.orijua.mitofus.feature.world.ClearOfSitesPlacement;
import com.orijua.mitofus.feature.world.KeepClear;
import com.orijua.mitofus.feature.mob.MobElements;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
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

    /** A Keeper standing in the test, with its burst goal against the test's players; {@code target} is what it fights. */
    private static Stray keeper(GameTestHelper helper, Player target) {
        Stray keeper = helper.spawn(EntityType.STRAY, 1, 1, 1);
        keeper.addTag(AltamiraKeeper.TAG);
        AltamiraKeeper.prepare(keeper);
        keeper.setNoAi(true);
        keeper.setTarget(target);
        return keeper;
    }

    /** Ticks the goal as the game does: it stops when it may no longer run, and ticks while it runs. */
    private static void tick(AltamiraKeeper.FrostBurstGoal goal, int ticks) {
        for (int i = 0; i < ticks; i++) {
            if (!goal.canContinueToUse()) {
                goal.stop();
                return;
            }
            goal.tick();
        }
    }

    private static boolean untouched(Player player) {
        // Fake players take no damage, so the slow and the chill stand for the whole burst here.
        return player.getEffect(MobEffects.MOVEMENT_SLOWDOWN) == null && player.getTicksFrozen() == 0;
    }

    /**
     * The warning: nothing lands while the ring grows; the burst lands once, when it ends, on the player still inside;
     * the one who stepped out is spared; and the next comes a full interval later (#441).
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFrostBurstIsWarnedAndLandsOnce(GameTestHelper helper) {
        AltamiraBalance balance = AltamiraBalance.current();
        ServerPlayer stays = TestSupport.fakePlayer(helper);
        ServerPlayer leaves = TestSupport.fakePlayer(helper);
        stays.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        leaves.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Stray keeper = keeper(helper, stays);
        stays.moveTo(keeper.getX() + 1, keeper.getY(), keeper.getZ());
        leaves.moveTo(keeper.getX() - 1, keeper.getY(), keeper.getZ());
        AltamiraKeeper.FrostBurstGoal goal = AltamiraKeeper.burstGoal(keeper, () -> List.of(stays, leaves));
        helper.assertTrue(goal.canUse(), "it fights its target");
        goal.start();
        int quiet = balance.burstIntervalTicks() - balance.burstWindupTicks();
        tick(goal, quiet - 1);
        helper.assertFalse(goal.windingUp(), "no warning before its time");
        tick(goal, 1);
        helper.assertTrue(goal.windingUp(), "the warning starts");
        tick(goal, balance.burstWindupTicks() - 1);
        helper.assertTrue(goal.windingUp(), "still warning on its last tick");
        helper.assertTrue(untouched(stays) && untouched(leaves), "no damage, slow or chill during the warning");
        leaves.moveTo(keeper.getX() + balance.burstRadius() + 2, keeper.getY(), keeper.getZ());
        tick(goal, 1);
        helper.assertFalse(goal.windingUp(), "the warning is over");
        MobEffectInstance slow = stays.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        helper.assertTrue(slow != null && slow.getAmplifier() == balance.burstSlowAmplifier(), "the one who stayed is slowed");
        helper.assertTrue(stays.getTicksFrozen() > 0, "and chilled");
        helper.assertTrue(untouched(leaves), "the one who stepped out is spared");
        // One burst only: the next warning comes a full interval after the impact.
        stays.removeAllEffects();
        tick(goal, quiet - 1);
        helper.assertFalse(goal.windingUp(), "no second burst on its heels");
        helper.assertTrue(stays.getEffect(MobEffects.MOVEMENT_SLOWDOWN) == null, "no extra hit");
        tick(goal, 1 + balance.burstWindupTicks());
        helper.assertTrue(stays.getEffect(MobEffects.MOVEMENT_SLOWDOWN) != null, "the next cycle lands too");
        helper.succeed();
    }

    /** A warning in progress is dropped when the Keeper loses its target or dies: no late or doubled burst (#441). */
    @GameTest(template = TestSupport.EMPTY)
    public static void aWarningIsDroppedWhenTheFightEnds(GameTestHelper helper) {
        AltamiraBalance balance = AltamiraBalance.current();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Stray keeper = keeper(helper, player);
        player.moveTo(keeper.getX() + 1, keeper.getY(), keeper.getZ());
        AltamiraKeeper.FrostBurstGoal goal = AltamiraKeeper.burstGoal(keeper, () -> List.of(player));
        int quiet = balance.burstIntervalTicks() - balance.burstWindupTicks();
        goal.start();
        tick(goal, quiet + 2);
        helper.assertTrue(goal.windingUp(), "warning");
        keeper.setTarget(null);
        tick(goal, balance.burstWindupTicks() * 2);
        helper.assertFalse(goal.windingUp(), "dropped with the target");
        helper.assertTrue(untouched(player), "no burst without a target");

        keeper.setTarget(player);
        helper.assertTrue(goal.canUse(), "fights again");
        goal.start();
        tick(goal, quiet + 2);
        helper.assertTrue(goal.windingUp(), "warning again");
        keeper.kill();
        tick(goal, balance.burstWindupTicks() * 2);
        goal.tick();
        helper.assertFalse(goal.windingUp(), "dropped on death");
        helper.assertTrue(untouched(player), "no burst from a dead Keeper");
        helper.succeed();
    }

    /** The Keeper is Water wherever it stands; a stray beside it keeps the element of its place (#441). */
    @GameTest(template = TestSupport.EMPTY)
    public static void theKeeperIsWaterAndOrdinaryStraysAreNot(GameTestHelper helper) {
        Stray plain = helper.spawn(EntityType.STRAY, 2, 1, 2);
        var plainElement = MobElements.forSpawn(plain);
        Stray keeper = helper.spawn(EntityType.STRAY, 1, 1, 1);
        keeper.addTag(AltamiraKeeper.TAG);
        AltamiraKeeper.prepare(keeper);
        var water = java.util.Optional.of(AltamiraBalance.current().keeperElement());
        helper.assertTrue(water.get().equals(Mitofus.id("water")), "Water");
        helper.assertTrue(MobElements.of(keeper).equals(water), "the Keeper is Water: " + MobElements.of(keeper));
        helper.assertTrue(MobElements.forSpawn(keeper).equals(water), "and would be anywhere");
        helper.assertTrue(MobLevelService.get(keeper).elite(), "still the elite");
        helper.assertTrue(MobElements.forSpawn(plain).equals(plainElement), "the plain stray keeps its place's element: " + plainElement);
        helper.assertFalse(AltamiraKeeper.is(plain), "and is no Keeper");
        helper.succeed();
    }

    /**
     * A Keeper saved before #441 (with its place's element, hurt) is Water when it joins again, with the same level, the same
     * health and the same reward: nothing is rebuilt, relevelled or healed.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSavedKeeperTurnsWaterWithoutHealing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Stray keeper = helper.spawn(EntityType.STRAY, 1, 1, 1);
        keeper.addTag(AltamiraKeeper.TAG);
        AltamiraKeeper.prepare(keeper);
        MobLevel leveled = MobLevelService.get(keeper);
        keeper.setData(com.orijua.mitofus.core.registry.ModAttachments.MOB_LEVEL,
                leveled.withElement(java.util.Optional.of(Mitofus.id("earth"))));
        keeper.setHealth(keeper.getMaxHealth() / 2);
        float health = keeper.getHealth();
        float maxHealth = keeper.getMaxHealth();
        var loot = keeper.getLootTable();
        net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
        helper.assertTrue(keeper.save(saved), "saved");
        keeper.discard();
        Mob back = (Mob) EntityType.loadEntityRecursive(saved, level, entity -> entity);
        helper.assertTrue(back != null && level.addFreshEntity(back), "joins again");
        helper.assertTrue(MobElements.of(back).equals(java.util.Optional.of(Mitofus.id("water"))), "Water now: " + MobElements.of(back));
        MobLevel now = MobLevelService.get(back);
        helper.assertTrue(now.level() == leveled.level() && now.elite(), "same level, still elite");
        helper.assertTrue(back.getHealth() == health && back.getMaxHealth() == maxHealth, "not healed: " + back.getHealth() + "/" + back.getMaxHealth());
        helper.assertTrue(back.getLootTable().equals(loot), "same reward");
        helper.assertTrue(back.goalSelector.getAvailableGoals().stream()
                .filter(goal -> goal.getGoal() instanceof AltamiraKeeper.FrostBurstGoal).count() == 1, "one burst goal");
        back.discard();
        helper.succeed();
    }

    /** A Mitofus chunk generator state for {@code seed}; {@code realWorld} marks it as the overworld's. */
    private static ChunkGeneratorStructureState state(GameTestHelper helper, long seed, boolean realWorld) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        Holder<NoiseGeneratorSettings> settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        ChunkGenerator generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(registries
                .registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                settings);
        RandomState random = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed);
        if (realWorld) {
            WorldSites.exclude(random);
        }
        return generator.createState(registries.lookupOrThrow(Registries.STRUCTURE_SET), random, seed);
    }

    private static ClearOfSitesPlacement campPlacement(GameTestHelper helper) {
        StructureSet set = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(AdventurerCamp.STRUCTURE);
        helper.assertTrue(set != null && set.placement() instanceof ClearOfSitesPlacement, "the camp keeps clear of sites");
        return (ClearOfSitesPlacement) set.placement();
    }

    /**
     * The adventurers' camp skips a place whose ground meets the cave's mound, way in or descent, also when only a corner
     * touches, keeps the places that are clear and every place of the random spread elsewhere; the real world places as
     * before; and the same seed always answers the same (#441).
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void campsKeepOffTheCave(GameTestHelper helper) {
        ClearOfSitesPlacement placement = campPlacement(helper);
        long seed = -4_441_000_017L;
        ChunkGeneratorStructureState mitofus = state(helper, seed, false);
        ChunkGeneratorStructureState realWorld = state(helper, seed, true);
        ChunkPos camp = placement.getPotentialStructureChunk(seed, 2, -3); // the camp place of the spread region holding chunk (2, -3)
        helper.assertTrue(placement.isStructureChunk(mitofus, camp.x, camp.z), "a camp place with no cave around");
        try {
            WorldSites.remember(seed, WorldSites.ALTAMIRA, camp);
            helper.assertFalse(placement.isStructureChunk(mitofus, camp.x, camp.z), "skipped on the mound");
            helper.assertTrue(placement.isStructureChunk(realWorld, camp.x, camp.z), "the real world places it as before");
            WorldSites.remember(seed, WorldSites.ALTAMIRA, new ChunkPos(camp.x, camp.z - 2));
            helper.assertFalse(placement.isStructureChunk(mitofus, camp.x, camp.z), "skipped when only the way in is touched");
            helper.assertFalse(placement.isStructureChunk(mitofus, camp.x, camp.z), "the same answer again");
            WorldSites.remember(seed, WorldSites.ALTAMIRA, new ChunkPos(camp.x, camp.z - 3));
            helper.assertTrue(placement.isStructureChunk(mitofus, camp.x, camp.z), "kept when clear");
            // Elsewhere nothing changes: every other place of the spread is still a camp place.
            for (int rx = -4; rx <= 4; rx++) {
                for (int rz = -4; rz <= 4; rz++) {
                    ChunkPos other = placement.getPotentialStructureChunk(seed, camp.x + rx * placement.spacing(), camp.z + rz * placement.spacing());
                    if (!other.equals(camp)) {
                        helper.assertTrue(placement.isStructureChunk(mitofus, other.x, other.z), "unchanged at " + other);
                    }
                }
            }
        } finally {
            WorldSites.forget(seed, WorldSites.ALTAMIRA);
        }
        helper.succeed();
    }

    /**
     * Seed scan at the fixed cave site of the West Continent: every camp place whose ground meets the kept ground is skipped
     * in Mitofus and only those; the real world keeps them all (#441).
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400)
    public static void aSeedScanFindsNoCampOnTheCave(GameTestHelper helper) {
        ClearOfSitesPlacement placement = campPlacement(helper);
        ChunkPos cave = com.orijua.mitofus.feature.world.MitofusSites.west().all().get(WorldSites.ALTAMIRA);
        helper.assertTrue(cave != null, "the fixed cave site");
        int skipped = 0;
        for (long seed = 9_000L; seed < 9_400L; seed++) {
            ChunkGeneratorStructureState mitofus = state(helper, seed, false);
            ChunkGeneratorStructureState realWorld = state(helper, seed, true);
            WorldSites.remember(seed, WorldSites.ALTAMIRA, cave);
            try {
                // The potential camp chunk of the cave's spread region and of the eight around it (the method takes a chunk).
                for (int rx = -1; rx <= 1; rx++) {
                    for (int rz = -1; rz <= 1; rz++) {
                        ChunkPos camp = placement.getPotentialStructureChunk(seed, cave.x + rx * placement.spacing(), cave.z + rz * placement.spacing());
                        KeepClear.Area taken = KeepClear.footprint(camp, placement.footprint());
                        boolean meets = placement.keepClear().getFirst().worldAreas(cave).stream().anyMatch(taken::overlaps);
                        helper.assertTrue(placement.isStructureChunk(mitofus, camp.x, camp.z) == !meets, "seed " + seed + " at " + camp);
                        helper.assertTrue(placement.isStructureChunk(realWorld, camp.x, camp.z), "real world, seed " + seed);
                        skipped += meets ? 1 : 0;
                    }
                }
            } finally {
                WorldSites.forget(seed, WorldSites.ALTAMIRA);
            }
        }
        helper.assertTrue(skipped > 0, "the scan met at least one camp place on the cave");
        Mitofus.LOGGER.info("Altamira seed scan: {} camp places of 400 seeds met the kept ground", skipped);
        helper.succeed();
    }

    /**
     * The kept ground fits the real cave: generated on real terrain for several seeds (so in several turns), its mound is
     * exactly one turn of the kept mound and its descent lies in the same turn of the kept descent; and a real camp stays
     * inside its footprint (#441).
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400)
    public static void theKeptGroundFitsTheRealCaveAndCamp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RegistryAccess registries = level.registryAccess();
        ClearOfSitesPlacement placement = campPlacement(helper);
        KeepClear cave = placement.keepClear().getFirst();
        Structure altamira = registries.registryOrThrow(Registries.STRUCTURE).get(Altamira.STRUCTURE);
        Structure campStructure = registries.registryOrThrow(Registries.STRUCTURE).get(AdventurerCamp.STRUCTURE);
        Holder<NoiseGeneratorSettings> settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        ChunkGenerator generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(registries
                .registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                settings);
        java.util.Set<net.minecraft.world.level.block.Rotation> turns = java.util.EnumSet.noneOf(net.minecraft.world.level.block.Rotation.class);
        int camps = 0;
        for (long seed = 12_340L; seed < 12_372L; seed++) {
            RandomState random = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed);
            ChunkPos chunk = new ChunkPos(400 + (int) (seed % 7), 400);
            StructureStart start = altamira.generate(registries, generator, generator.getBiomeSource(), random, level.getStructureManager(),
                    seed, chunk, 0, LevelHeightAccessor.create(-64, 384), biome -> true);
            if (start.isValid()) {
                var entrance = (net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece) start.getPieces().get(0);
                net.minecraft.world.level.block.Rotation turn = entrance.getRotation();
                turns.add(turn);
                var box = entrance.getBoundingBox();
                KeepClear.Area mound = cave.areas().get(0).turned(turn, chunk.getMinBlockX(), chunk.getMinBlockZ());
                helper.assertTrue(mound.equals(new KeepClear.Area(box.minX(), box.minZ(), box.maxX(), box.maxZ())),
                        "the mound, seed " + seed + " " + turn + ": " + box + " vs " + mound);
                var descent = start.getPieces().get(1).getBoundingBox();
                KeepClear.Area kept = cave.areas().get(2).turned(turn, chunk.getMinBlockX(), chunk.getMinBlockZ());
                helper.assertTrue(kept.minX() <= descent.minX() && kept.minZ() <= descent.minZ() && kept.maxX() >= descent.maxX()
                        && kept.maxZ() >= descent.maxZ(), "the descent, seed " + seed + " " + turn + ": " + descent + " vs " + kept);
            }
            StructureStart campStart = campStructure.generate(registries, generator, generator.getBiomeSource(), random,
                    level.getStructureManager(), seed, chunk, 0, LevelHeightAccessor.create(-64, 384), biome -> true);
            if (campStart.isValid()) {
                camps++;
                KeepClear.Area footprint = KeepClear.footprint(chunk, placement.footprint() - 1);
                for (StructurePiece piece : campStart.getPieces()) {
                    var box = piece.getBoundingBox();
                    helper.assertTrue(footprint.minX() <= box.minX() && footprint.minZ() <= box.minZ() && footprint.maxX() >= box.maxX()
                            && footprint.maxZ() >= box.maxZ(), "camp piece inside its footprint, seed " + seed + ": " + box);
                }
            }
        }
        helper.assertTrue(turns.size() >= 3, "several turns were checked: " + turns);
        helper.assertTrue(camps > 0, "camps were checked");
        helper.succeed();
    }
}
