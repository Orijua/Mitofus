package com.orijua.mitofus.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EliteDropRules;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.LootEvents;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The named piece an elite can drop instead of its ordinary one, from the region where it stands. A test lends its area the
 * biome it needs and gives the plains back in the same tick. Every roll has a fixed seed: the results never change.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class RegionalEliteLootTests {
    private static final int ROLLS = 1500;
    private static final int KILLS = 150;
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    /** A region as designed: its biomes and tags, and its pieces. */
    private record Region(Set<String> biomes, Set<Item> pieces) {
    }

    private RegionalEliteLootTests() {
    }

    private static List<Region> regions() {
        return List.of(
                new Region(Set.of("minecraft:desert", "#minecraft:is_badlands"), Set.of(ModItems.DRY_AMBER_SWORD.get())),
                new Region(Set.of("#minecraft:is_river", "minecraft:swamp", "minecraft:mangrove_swamp"),
                        Set.of(ModItems.RIVERBANK_FALCATA.get(), ModItems.RIVERBANK_HARNESS_HELMET.get(), ModItems.RIVERBANK_HARNESS_CHESTPLATE.get(),
                                ModItems.RIVERBANK_HARNESS_LEGGINGS.get(), ModItems.RIVERBANK_HARNESS_BOOTS.get())),
                new Region(Set.of("minecraft:forest", "minecraft:flower_forest"),
                        Set.of(ModItems.GREEN_WICKER_BOW.get(), ModItems.LEATHER_ADARGA.get())),
                new Region(Set.of("minecraft:windswept_hills", "minecraft:windswept_gravelly_hills", "minecraft:windswept_forest",
                        "minecraft:windswept_savanna", "minecraft:stony_peaks", "minecraft:jagged_peaks", "minecraft:frozen_peaks"),
                        Set.of(ModItems.FALCONERS_BOW.get(), ModItems.WATCHTOWER_CROSSBOW.get(), ModItems.WALL_PAVISE.get(), ModItems.FRONTIER_MAIL_HELMET.get(),
                                ModItems.FRONTIER_MAIL_CHESTPLATE.get(), ModItems.FRONTIER_MAIL_LEGGINGS.get(), ModItems.FRONTIER_MAIL_BOOTS.get())));
    }

    private static Set<Item> allNamed() {
        Set<Item> all = new HashSet<>();
        regions().forEach(region -> all.addAll(region.pieces()));
        return all;
    }

    /** Runs {@code body} with the test area in {@code biome}, then gives the area its plains back. */
    private static void inBiome(GameTestHelper helper, ResourceKey<Biome> biome, Runnable body) {
        helper.assertTrue(helper.getLevel().getBiome(helper.absolutePos(SPOT)).is(Biomes.PLAINS), "the test world is all plains");
        try {
            fill(helper, biome);
            helper.assertTrue(helper.getLevel().getBiome(helper.absolutePos(SPOT)).is(biome), "the area is " + biome.location());
            body.run();
        } finally {
            fill(helper, Biomes.PLAINS);
        }
    }

    private static void fill(GameTestHelper helper, ResourceKey<Biome> biome) {
        BlockPos center = helper.absolutePos(SPOT);
        var result = FillBiomeCommand.fill(helper.getLevel(), center.offset(-8, -8, -8), center.offset(8, 8, 8),
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome));
        helper.assertTrue(result.left().isPresent(), "the biome should be set: " + result);
    }

    private static ItemStack ordinary(ItemRating rating) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        stack.set(ModDataComponents.ITEM_RATING, rating);
        return stack;
    }

    private static Mob elite(GameTestHelper helper, EntityType<? extends Mob> type, int level) {
        Mob mob = helper.spawn(type, SPOT);
        MobLevelService.assign(mob, new MobLevel(level, true), MobBalance.DEFAULT);
        return mob;
    }

    /** The named pieces {@code mob} gives instead of a Rare piece in {@link #ROLLS} rolls of one fixed sequence (the first numbers of consecutive small seeds are nearly equal). */
    private static List<ItemStack> rolls(GameTestHelper helper, Mob mob) {
        return rolls(helper, mob, ItemRating.RARE);
    }

    private static List<ItemStack> rolls(GameTestHelper helper, Mob mob, ItemRating rating) {
        List<ItemStack> named = new ArrayList<>();
        RandomSource random = RandomSource.create(604);
        for (int i = 0; i < ROLLS; i++) {
            LootEvents.regionalPiece(mob, ordinary(rating), random).ifPresent(named::add);
        }
        return named;
    }

    /** Kills one mob, with its random numbers fixed by {@code seed} and a flat elite drop chance; returns its equipment drops. */
    private static List<ItemStack> kill(GameTestHelper helper, Mob mob, double chance, long seed, DamageSource source) {
        List<ItemStack> pieces = new ArrayList<>();
        Set<Item> named = allNamed();
        Consumer<LivingDropsEvent> recorder = event -> {
            if (event.getEntity() == mob) {
                event.getDrops().stream().map(ItemEntity::getItem)
                        .filter(stack -> stack.is(LootEvents.ELITE_DROPS) || named.contains(stack.getItem())).forEach(pieces::add);
                event.getDrops().clear();
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDropsEvent.class, recorder);
        try {
            mob.getRandom().setSeed(seed);
            MobBalance.withOverride(MobBalance.DEFAULT.withEliteDrop(chance, chance, 1.0), () -> mob.hurt(source, 100_000.0f));
        } finally {
            NeoForge.EVENT_BUS.unregister(recorder);
        }
        helper.assertTrue(mob.isDeadOrDying(), "the mob should die");
        mob.discard();
        return pieces;
    }

    /** The control of the tests that expect none: here, the same rolls and kills do give a zombie elite named pieces. */
    private static void assertNamedPiecesHere(GameTestHelper helper, DamageSource source) {
        Mob zombie = elite(helper, EntityType.ZOMBIE, 20);
        helper.assertTrue(!rolls(helper, zombie).isEmpty(), "the rolls give named pieces here");
        zombie.discard();
        Set<Item> named = allNamed();
        boolean seen = false;
        for (int seed = 1; seed <= KILLS; seed++) {
            seen |= kill(helper, elite(helper, EntityType.ZOMBIE, 20), 1.0, seed, source).stream().anyMatch(stack -> named.contains(stack.getItem()));
        }
        helper.assertTrue(seen, "the kills give named pieces here");
    }

    /** One biome of each region: every piece of its pool, none of another, in about 10% of the pieces dropped. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachRegionGivesItsOwnPieces(GameTestHelper helper) {
        List<ResourceKey<Biome>> biomes = List.of(Biomes.BADLANDS, Biomes.RIVER, Biomes.FOREST, Biomes.WINDSWEPT_HILLS);
        Mob zombie = elite(helper, EntityType.ZOMBIE, 5);
        for (int i = 0; i < biomes.size(); i++) {
            Region region = regions().get(i);
            String name = biomes.get(i).location().toString();
            inBiome(helper, biomes.get(i), () -> {
                Map<Item, Integer> seen = new HashMap<>();
                List<ItemStack> named = rolls(helper, zombie);
                named.forEach(stack -> seen.merge(stack.getItem(), 1, Integer::sum));
                helper.assertTrue(seen.keySet().equals(region.pieces()), name + ": exactly its own pool, got " + seen);
                helper.assertTrue(named.size() > ROLLS * 0.07 && named.size() < ROLLS * 0.13, name + ": about 10%, got " + named.size());
            });
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBiomeOutsideTheRegionsGivesNone(GameTestHelper helper) {
        Mob zombie = elite(helper, EntityType.ZOMBIE, 5);
        helper.assertTrue(rolls(helper, zombie).isEmpty(), "the plains give no named piece");
        inBiome(helper, Biomes.TAIGA, () -> helper.assertTrue(rolls(helper, zombie).isEmpty(), "the taiga gives no named piece"));
        helper.succeed();
    }

    /**
     * The same kills in the plains and in the highlands, at levels with no minimum, a Rare one and an Epic one: always exactly one
     * piece, either the very same or a named one with its rating, unappraised and with its signature.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void theNamedPieceReplacesTheOrdinaryOneAndKeepsItsRating(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        DamageSource source = player.damageSources().playerAttack(player);
        Set<Item> highlands = regions().get(3).pieces();
        for (int level : new int[]{5, 40, 60}) {
            List<ItemStack> ordinary = new ArrayList<>();
            for (int seed = 1; seed <= KILLS; seed++) {
                ordinary.addAll(kill(helper, elite(helper, EntityType.ZOMBIE, level), 1.0, seed, source));
            }
            helper.assertTrue(ordinary.size() == KILLS && ordinary.stream().noneMatch(stack -> highlands.contains(stack.getItem())),
                    "one ordinary piece a kill in the plains, got " + ordinary.size());
            inBiome(helper, Biomes.STONY_PEAKS, () -> {
                int replaced = 0;
                for (int seed = 1; seed <= KILLS; seed++) {
                    List<ItemStack> pieces = kill(helper, elite(helper, EntityType.ZOMBIE, level), 1.0, seed, source);
                    ItemStack before = ordinary.get(seed - 1);
                    helper.assertTrue(pieces.size() == 1, "exactly one piece, got " + pieces);
                    ItemStack piece = pieces.get(0);
                    if (!highlands.contains(piece.getItem())) {
                        helper.assertTrue(ItemStack.matches(before, piece), "not replaced, so the same piece: " + before + " and " + piece);
                        continue;
                    }
                    replaced++;
                    ItemRating rating = piece.get(ModDataComponents.ITEM_RATING);
                    helper.assertTrue(rating != null && rating == before.get(ModDataComponents.ITEM_RATING), "the rating of the replaced piece, got " + rating);
                    helper.assertTrue(rating.ordinal() >= EliteDropRules.minimumRating(level).ordinal(), "the minimum of level " + level + ", got " + rating);
                    helper.assertTrue(AppraisalService.isUnappraised(piece), "unappraised: " + piece);
                    helper.assertTrue(EquipmentTooltip.lines(piece, helper.getLevel().registryAccess(), null).stream()
                            .anyMatch(line -> line.toString().contains("tooltip.mitofus.signature")), "its signature shows: " + piece);
                }
                helper.assertTrue(replaced > 0, "some pieces are named at level " + level);
            });
        }
        helper.succeed();
    }

    /** The Watchtower Crossbow takes the rating of any piece it replaces, unappraised, and its tooltip keeps both of its rules. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theHighlandCrossbowKeepsItsSignatureAndTheRating(GameTestHelper helper) {
        Mob zombie = elite(helper, EntityType.ZOMBIE, 5);
        inBiome(helper, Biomes.STONY_PEAKS, () -> {
            for (ItemRating rating : ItemRating.values()) {
                List<ItemStack> crossbows = rolls(helper, zombie, rating).stream().filter(stack -> stack.is(ModItems.WATCHTOWER_CROSSBOW.get())).toList();
                helper.assertTrue(!crossbows.isEmpty(), "the highlands give the crossbow as " + rating);
                for (ItemStack crossbow : crossbows) {
                    helper.assertTrue(crossbow.get(ModDataComponents.ITEM_RATING) == rating, "the rating of the replaced piece, " + rating + ": " + crossbow);
                    helper.assertTrue(AppraisalService.isUnappraised(crossbow), "unappraised: " + crossbow);
                    String tooltip = EquipmentTooltip.lines(crossbow, helper.getLevel().registryAccess(), null).toString();
                    helper.assertTrue(tooltip.contains("tooltip.mitofus.signature_piercing.one") && tooltip.contains("tooltip.mitofus.signature_charge.slower"),
                            "its signature shows: " + tooltip);
                }
            }
        });
        helper.succeed();
    }

    /** A normal mob, a failed roll, no credited player and a kill outside Mitofus: never a named piece. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyASuccessfulEliteDropInMitofusCanBeNamed(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        DamageSource byPlayer = player.damageSources().playerAttack(player);
        inBiome(helper, Biomes.DESERT, () -> {
            assertNamedPiecesHere(helper, byPlayer);
            for (int seed = 1; seed <= KILLS; seed++) {
                Mob normal = helper.spawn(EntityType.ZOMBIE, SPOT);
                MobLevelService.assign(normal, new MobLevel(5, false), MobBalance.DEFAULT);
                helper.assertTrue(kill(helper, normal, 1.0, seed, byPlayer).isEmpty(), "a normal mob drops no piece");
                helper.assertTrue(kill(helper, elite(helper, EntityType.ZOMBIE, 5), 0.0, seed, byPlayer).isEmpty(), "a failed roll gives nothing");
                helper.assertTrue(kill(helper, elite(helper, EntityType.ZOMBIE, 5), 1.0, seed, helper.getLevel().damageSources().generic()).isEmpty(),
                        "no player, no piece");
            }
            MitofusOnlyTests.realWorld(helper, () -> OutsideBalance.withOverride(MitofusOnlyTests.outsideAt(5, 1.0), () -> {
                for (int seed = 1; seed <= KILLS; seed++) {
                    List<ItemStack> pieces = kill(helper, elite(helper, EntityType.ZOMBIE, 5), 1.0, seed, byPlayer);
                    helper.assertTrue(pieces.size() == 1 && pieces.get(0).is(LootEvents.ELITE_DROPS), "outside, the ordinary piece: " + pieces);
                }
            }));
        });
        helper.succeed();
    }

    /** The Keeper is an elite in code: he keeps his ordinary piece. No boss uses the regional pools, even flagged as an elite. */
    @GameTest(template = TestSupport.EMPTY)
    public static void bossesNeverGiveARegionalPiece(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        DamageSource source = player.damageSources().playerAttack(player);
        inBiome(helper, Biomes.DESERT, () -> {
            assertNamedPiecesHere(helper, source);
            for (int seed = 1; seed <= KILLS; seed++) {
                Mob keeper = elite(helper, EntityType.STRAY, 20);
                keeper.addTag(AltamiraKeeper.TAG);
                List<ItemStack> pieces = kill(helper, keeper, 1.0, seed, source);
                helper.assertTrue(pieces.size() == 1 && pieces.get(0).is(LootEvents.ELITE_DROPS), "the Keeper's ordinary piece: " + pieces);
            }
            for (EntityType<? extends Mob> type : List.of(ModEntities.BONE_LORD.get(), ModEntities.TARASCA.get(), EntityType.WITHER)) {
                Mob boss = elite(helper, type, 20);
                helper.assertTrue(rolls(helper, boss).isEmpty(), type + " gives no regional piece");
                boss.discard();
            }
        });
        helper.succeed();
    }

    /** The shipped table is the design: a 10% chance, equal weights, the regions' ids (all of them real) and no overlap. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTableHoldsTheChanceTheRegionsAndTheirPieces(GameTestHelper helper) {
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(LootEvents.ELITE_REGIONAL);
        JsonArray pools = LootTable.DIRECT_CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess()), table)
                .getOrThrow().getAsJsonObject().getAsJsonArray("pools");
        helper.assertTrue(pools.size() == 1, "one pool, so never two pieces");
        JsonObject pool = pools.get(0).getAsJsonObject();
        JsonElement chance = pool.getAsJsonArray("conditions").get(0).getAsJsonObject().get("chance");
        double value = chance.isJsonObject() ? chance.getAsJsonObject().get("value").getAsDouble() : chance.getAsDouble();
        helper.assertTrue(Math.abs(value - 0.1) < 1e-6, "10%, got " + value);

        Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<Region> found = new ArrayList<>();
        Set<Item> pieces = new HashSet<>();
        Set<Holder<Biome>> covered = new HashSet<>();
        for (JsonElement entry : pool.getAsJsonArray("entries")) {
            Set<String> ids = new HashSet<>();
            collectBiomes(entry.getAsJsonObject().get("conditions"), ids);
            Set<Holder<Biome>> own = new HashSet<>();
            for (String id : ids) {
                List<Holder<Biome>> real = id.startsWith("#")
                        ? biomes.getTag(TagKey.create(Registries.BIOME, ResourceLocation.parse(id.substring(1)))).map(tag -> tag.stream().toList()).orElse(List.of())
                        : biomes.getHolder(ResourceLocation.parse(id)).<List<Holder<Biome>>>map(List::of).orElse(List.of());
                helper.assertTrue(!real.isEmpty(), id + " should exist");
                own.addAll(real);
            }
            for (Holder<Biome> biome : own) {
                helper.assertTrue(covered.add(biome), biome + " is in two regions");
            }
            Set<Item> items = new HashSet<>();
            for (JsonElement child : entry.getAsJsonObject().getAsJsonArray("children")) {
                JsonObject piece = child.getAsJsonObject();
                ResourceLocation id = ResourceLocation.parse(piece.get("name").getAsString());
                helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id), id + " should exist");
                helper.assertTrue(!piece.has("weight") || piece.get("weight").getAsInt() == 1, id + ": equal weights");
                helper.assertTrue(pieces.add(BuiltInRegistries.ITEM.get(id)), id + " is in two pools");
                items.add(BuiltInRegistries.ITEM.get(id));
            }
            found.add(new Region(ids, items));
        }
        helper.assertTrue(found.equals(regions()), "the designed regions, got " + found);
        for (ResourceKey<Biome> starter : List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW)) {
            helper.assertTrue(!covered.contains(biomes.getHolderOrThrow(starter)), starter.location() + " is in no region");
        }
        helper.succeed();
    }

    /** Every value of a {@code biomes} field inside {@code json}: ids and #tags. */
    private static void collectBiomes(JsonElement json, Set<String> into) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(element -> collectBiomes(element, into));
        } else if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(field -> {
                if (!field.getKey().equals("biomes")) {
                    collectBiomes(field.getValue(), into);
                } else if (field.getValue().isJsonArray()) {
                    field.getValue().getAsJsonArray().forEach(id -> into.add(id.getAsString()));
                } else {
                    into.add(field.getValue().getAsString());
                }
            });
        }
    }
}
