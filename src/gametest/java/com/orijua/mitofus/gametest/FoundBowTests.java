package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.FoundWeapons;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.Makers;
import com.orijua.mitofus.feature.equipment.RarityPity;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.BoneLord;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.trial.BrazierService;
import com.orijua.mitofus.feature.world.AdventurerCamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** The ordinary bows found in the chests of the adventurers' camp and on skeletons and strays. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FoundBowTests {
    private static final int ROLLS = 4000;
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    private FoundBowTests() {
    }

    // ---- Helpers ----

    /** Runs {@code body} with {@code biome} around the test area, and puts the old one back in the same tick. */
    static void inBiome(GameTestHelper helper, ResourceKey<Biome> biome, Runnable body) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(SPOT);
        Holder<Biome> before = level.getBiome(center);
        fill(helper, center, level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome));
        try {
            helper.assertTrue(level.getBiome(center).is(biome), "the test area is " + biome.location());
            body.run();
        } finally {
            fill(helper, center, before);
        }
    }

    private static void fill(GameTestHelper helper, BlockPos center, Holder<Biome> biome) {
        helper.assertTrue(FillBiomeCommand.fill(helper.getLevel(), center.offset(-8, -8, -8), center.offset(8, 8, 8), biome)
                .left().isPresent(), "the biome changes");
    }

    static LootParams chestAt(GameTestHelper helper) {
        return new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(SPOT))).create(LootContextParamSets.CHEST);
    }

    static LootTable table(GameTestHelper helper, ResourceKey<LootTable> key) {
        return helper.getLevel().getServer().reloadableRegistries().getLootTable(key);
    }

    private static LootItemFunction skeletonBow(GameTestHelper helper) {
        return helper.getLevel().getServer().reloadableRegistries().lookup().get(Registries.ITEM_MODIFIER, FoundWeapons.SKELETON_BOW)
                .orElseThrow().value();
    }

    /** The loot function as a file would write it, with these odds. */
    static LootItemFunction withOdds(GameTestHelper helper, double rare, double maker) {
        return LootItemFunctions.ROOT_CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess()),
                JsonParser.parseString("{\"function\": \"mitofus:found_weapon\", \"rare_chance\": " + rare
                        + ", \"maker\": \"mitofus:ferran\", \"maker_chance\": " + maker + "}")).getOrThrow();
    }

    /** How many bows came out, how many of them Rare, signed by Ferrán, and both. Every bow is checked on the way. */
    private static final class Tally {
        int bows;
        int rare;
        int signed;
        int both;

        void add(GameTestHelper helper, ItemStack bow) {
            assertFound(helper, bow);
            boolean isRare = bow.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE;
            boolean isSigned = Makers.FERRAN.equals(bow.get(ModDataComponents.MAKER));
            bows++;
            rare += isRare ? 1 : 0;
            signed += isSigned ? 1 : 0;
            both += isRare && isSigned ? 1 : 0;
        }

        @Override
        public String toString() {
            return bows + " bows, " + rare + " Rare, " + signed + " signed, " + both + " both";
        }
    }

    private static Tally roll(GameTestHelper helper, LootItemFunction function) {
        Tally tally = new Tally();
        LootContext context = new LootContext.Builder(chestAt(helper)).withOptionalRandomSource(RandomSource.create(609)).create(Optional.empty());
        for (int i = 0; i < ROLLS; i++) {
            tally.add(helper, function.apply(new ItemStack(Items.BOW), context));
        }
        return tally;
    }

    private static Tally rollChests(GameTestHelper helper) {
        Tally tally = new Tally();
        RandomSource random = RandomSource.create(609);
        for (int i = 0; i < ROLLS; i++) {
            table(helper, FoundWeapons.TENT_CHEST).getRandomItems(chestAt(helper), random).stream().filter(stack -> stack.is(Items.BOW))
                    .forEach(bow -> tally.add(helper, bow));
        }
        return tally;
    }

    static void assertShare(GameTestHelper helper, int count, int total, double expected, String what) {
        double share = (double) count / total;
        helper.assertTrue(share > expected * 0.6 && share < expected * 1.4, what + ": expected about " + expected + ", got " + share);
    }

    /** A pilot bow: Common or Rare, by a known maker with the durability of their work, unappraised and asking for level 5. */
    private static void assertFound(GameTestHelper helper, ItemStack bow) {
        ItemRating rating = bow.get(ModDataComponents.ITEM_RATING);
        boolean signed = Makers.FERRAN.equals(bow.get(ModDataComponents.MAKER));
        helper.assertTrue(bow.is(Items.BOW) && (rating == ItemRating.COMMON || rating == ItemRating.RARE), "Common or Rare: " + rating);
        helper.assertTrue(signed || Makers.COMMON_SMITH.equals(bow.get(ModDataComponents.MAKER)), "it has a maker");
        helper.assertTrue(bow.getMaxDamage() == (signed ? 422 : 384), "the durability of its maker: " + bow.getMaxDamage());
        helper.assertTrue(AppraisalService.isUnappraised(bow) && !bow.has(ModDataComponents.ITEM_OPTIONS), "unappraised, no random effects");
        helper.assertTrue(level(bow) == 5, "unappraised it asks for level 5: " + level(bow));
    }

    private static int level(ItemStack bow) {
        return EquipLevels.requirements(bow).orElseThrow().level();
    }

    private static void assertPlain(GameTestHelper helper, List<ItemStack> bows, String who) {
        helper.assertTrue(bows.size() == 1 && !bows.getFirst().has(ModDataComponents.ITEM_RATING)
                && !bows.getFirst().has(ModDataComponents.MAKER), who + " drops its vanilla bow: " + bows);
    }

    /** An ordinary, not elite mob of {@code type} with a bow that always drops (a chance of 1 is not a picked-up item). */
    private static <T extends Mob> T archer(GameTestHelper helper, EntityType<T> type) {
        T mob = helper.spawn(type, SPOT);
        MobLevelService.assign(mob, new MobLevel(5, false), MobBalance.DEFAULT);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        mob.setDropChance(EquipmentSlot.MAINHAND, 1.0f);
        return mob;
    }

    /** A player kills {@code mob}: the bows (or the given weapon) it really drops, after every listener. */
    private static List<ItemStack> kill(GameTestHelper helper, Mob mob) {
        return kill(helper, mob, Items.BOW);
    }

    static List<ItemStack> kill(GameTestHelper helper, Mob mob, Item weapon) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        RarityPity luck = new RarityPity(3, 40);
        player.setData(ModAttachments.RARITY_PITY.get(), luck);
        EliteDropTests.DropRecorder recorder = new EliteDropTests.DropRecorder(mob);
        NeoForge.EVENT_BUS.register(recorder);
        try {
            mob.hurt(player.damageSources().playerAttack(player), 1_000_000f);
        } finally {
            NeoForge.EVENT_BUS.unregister(recorder);
        }
        helper.assertTrue(mob.isDeadOrDying(), "it dies");
        if (!MobLevelService.get(mob).elite()) {
            helper.assertTrue(player.getData(ModAttachments.RARITY_PITY.get()).equals(luck), "the bad-luck bonus is not touched");
        }
        List<ItemStack> weapons = recorder.drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(weapon)).toList();
        recorder.drops.forEach(ItemEntity::discard);
        return weapons;
    }

    // ---- The tent chest ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theTentChestKeepsItsLootAndSometimesAddsOneBow(GameTestHelper helper) {
        LootTable tent = table(helper, FoundWeapons.TENT_CHEST);
        LootTable weaponsmith = table(helper, BuiltInLootTables.VILLAGE_WEAPONSMITH);
        RandomSource seeds = RandomSource.create(609);
        int withBow = 0;
        int rated = 0;
        for (int i = 0; i < 1000; i++) {
            long seed = seeds.nextLong();
            List<ItemStack> usual = weaponsmith.getRandomItems(chestAt(helper), seed);
            List<ItemStack> found = new ArrayList<>(tent.getRandomItems(chestAt(helper), seed));
            // The iron sword the tent may add has its own tests (FoundSwordTests); it is the only one with a maker.
            found.removeIf(stack -> stack.is(Items.IRON_SWORD) && stack.has(ModDataComponents.MAKER));
            long bows = found.stream().filter(stack -> stack.is(Items.BOW)).count();
            helper.assertTrue(bows <= 1, "at most one bow: " + found);
            helper.assertTrue(contents(usual).equals(contents(found)), "the rest is the usual loot: " + usual + " and " + found);
            withBow += (int) bows;
            for (ItemStack stack : found) {
                helper.assertTrue(stack.has(ModDataComponents.ITEM_RATING) == stack.isDamageableItem(), "its gear comes rated, as before: " + stack);
                rated += !stack.is(Items.BOW) && stack.isDamageableItem() ? 1 : 0;
            }
        }
        assertShare(helper, withBow, 1000, 0.15, "chests with a bow");
        helper.assertTrue(rated > 0, "there is gear of the usual loot");
        helper.succeed();
    }

    private static List<String> contents(List<ItemStack> loot) {
        return loot.stream().filter(stack -> !stack.is(Items.BOW)).map(stack -> stack.getItem() + " x" + stack.getCount()).toList();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void villageWeaponsmithChestsHaveNoBow(GameTestHelper helper) {
        RandomSource random = RandomSource.create(609);
        for (int i = 0; i < 500; i++) {
            helper.assertTrue(table(helper, BuiltInLootTables.VILLAGE_WEAPONSMITH).getRandomItems(chestAt(helper), random).stream()
                    .noneMatch(stack -> stack.is(Items.BOW)), "no bow in a village chest");
        }
        helper.succeed();
    }

    /** The chest of the real tent piece: it fills once, and stays as the players leave it. */
    @GameTest(template = AdventurerCamp.TENT)
    public static void anOpenedTentChestIsNotFilledAgain(GameTestHelper helper) {
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(2, 2, 1));
        helper.assertTrue(FoundWeapons.TENT_CHEST.equals(chest.getLootTable()), "a new tent uses its own table");
        ServerPlayer player = TestSupport.fakePlayer(helper);
        chest.unpackLootTable(player);
        helper.assertTrue(!chest.isEmpty() && chest.getLootTable() == null, "the first opening fills it");
        chest.clearContent();
        chest.unpackLootTable(player);
        helper.assertTrue(chest.isEmpty(), "and the next one does not");
        helper.succeed();
    }

    // ---- Odds ----

    @GameTest(template = TestSupport.EMPTY)
    public static void eachSourceHasItsOwnOddsForRareAndForTheMaker(GameTestHelper helper) {
        inBiome(helper, Biomes.FOREST, () -> {
            Tally chest = rollChests(helper);
            assertShare(helper, chest.bows, ROLLS, 0.15, "chest, bows");
            assertShare(helper, chest.rare, chest.bows, 0.05, "chest, Rare");
            assertShare(helper, chest.signed, chest.bows, 0.15, "chest, signed");
            Tally skeleton = roll(helper, skeletonBow(helper));
            assertShare(helper, skeleton.rare, ROLLS, 0.02, "skeleton, Rare");
            assertShare(helper, skeleton.signed, ROLLS, 0.05, "skeleton, signed");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void rareAndMakerAreReadFromTheDataAndRolledSeparately(GameTestHelper helper) {
        inBiome(helper, Biomes.FOREST, () -> {
            Tally onlyRare = roll(helper, withOdds(helper, 1, 0));
            helper.assertTrue(onlyRare.rare == ROLLS && onlyRare.signed == 0, "all Rare, none signed: " + onlyRare);
            Tally onlySigned = roll(helper, withOdds(helper, 0, 1));
            helper.assertTrue(onlySigned.rare == 0 && onlySigned.signed == ROLLS, "none Rare, all signed: " + onlySigned);
            Tally half = roll(helper, withOdds(helper, 0.5, 0.5));
            assertShare(helper, half.both, ROLLS, 0.25, "both, when each is a coin toss");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void starterBiomesGiveOnlyCommonBowsWithTheSameMakers(GameTestHelper helper) {
        for (ResourceKey<Biome> biome : List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW)) {
            inBiome(helper, biome, () -> {
                Tally chest = rollChests(helper);
                helper.assertTrue(chest.rare == 0, biome.location() + ", chest: " + chest);
                assertShare(helper, chest.signed, chest.bows, 0.15, biome.location() + ", chest, signed");
                Tally skeleton = roll(helper, skeletonBow(helper));
                helper.assertTrue(skeleton.rare == 0, biome.location() + ", skeleton: " + skeleton);
                assertShare(helper, skeleton.signed, ROLLS, 0.05, biome.location() + ", skeleton, signed");
                helper.assertTrue(roll(helper, withOdds(helper, 1, 0)).rare == 0, "not even with a certain Rare");
            });
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFoundRareBowAsksForLevelSevenOnceAppraised(GameTestHelper helper) {
        inBiome(helper, Biomes.FOREST, () -> {
            LootContext context = new LootContext.Builder(chestAt(helper)).create(Optional.empty());
            ItemStack rare = withOdds(helper, 1, 1).apply(new ItemStack(Items.BOW), context);
            assertFound(helper, rare);
            AppraisalService.appraiseFully(rare);
            helper.assertTrue(level(rare) == 7, "Rare: " + level(rare));
            ItemStack common = withOdds(helper, 0, 0).apply(new ItemStack(Items.BOW), context);
            AppraisalService.appraiseFully(common);
            helper.assertTrue(level(common) == 5, "Common: " + level(common));
        });
        helper.succeed();
    }

    // ---- Skeletons and strays ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theBowOfASkeletonOrAStrayBecomesAFoundOne(GameTestHelper helper) {
        for (EntityType<? extends Mob> type : List.of(EntityType.SKELETON, EntityType.STRAY)) {
            List<ItemStack> bows = kill(helper, archer(helper, type));
            helper.assertTrue(bows.size() == 1, "one bow, the one it carried: " + bows);
            assertFound(helper, bows.getFirst());
            Mob unlucky = archer(helper, type);
            unlucky.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            helper.assertTrue(kill(helper, unlucky).isEmpty(), "no bow when vanilla drops none");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aConvertedBowKeepsItsEnchantmentsAndWear(GameTestHelper helper) {
        Holder<net.minecraft.world.item.enchantment.Enchantment> power = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.POWER);
        Mob skeleton = archer(helper, EntityType.SKELETON);
        skeleton.getMainHandItem().enchant(power, 2);
        List<ItemStack> bows = kill(helper, skeleton);
        helper.assertTrue(bows.size() == 1 && bows.getFirst().getEnchantmentLevel(power) == 2, "still Power II: " + bows);
        assertFound(helper, bows.getFirst());

        ItemStack worn = new ItemStack(Items.BOW);
        worn.setDamageValue(100);
        ItemStack converted = skeletonBow(helper).apply(worn, new LootContext.Builder(chestAt(helper)).create(Optional.empty()));
        assertFound(helper, converted);
        helper.assertTrue(converted.getDamageValue() == 100, "the same wear: " + converted.getDamageValue());
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPickedUpBowDropsAsItWas(GameTestHelper helper) {
        ItemStack signed = new ItemStack(Items.BOW);
        Makers.sign(helper.getLevel(), signed, Makers.FERRAN);
        signed.set(ModDataComponents.ITEM_RATING, ItemRating.EPIC);
        ItemStack plain = new ItemStack(Items.BOW);
        for (ItemStack bow : List.of(signed, plain)) {
            bow.setDamageValue(37);
            Mob skeleton = archer(helper, EntityType.SKELETON);
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            skeleton.equipItemIfPossible(bow.copy());
            List<ItemStack> bows = kill(helper, skeleton);
            helper.assertTrue(bows.size() == 1 && ItemStack.matches(bows.getFirst(), bow), "exactly the same bow: " + bows);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void elitesGuardiansAndOtherSkeletonsKeepTheirDrops(GameTestHelper helper) {
        Mob elite = archer(helper, EntityType.SKELETON);
        MobLevelService.assign(elite, new MobLevel(5, true), MobBalance.DEFAULT);
        MobBalance.withOverride(MobBalance.DEFAULT.withEliteDrop(0.0, 0.0, 1.0), () -> assertPlain(helper, kill(helper, elite), "an elite"));

        // Not elites here, so that only their tags tell them apart.
        Consumer<Mob> keeper = mob -> mob.addTag(AltamiraKeeper.TAG);
        Consumer<Mob> guardian = keeper.andThen(mob -> mob.addTag(BrazierService.GUARDIAN_TAG));
        for (Consumer<Mob> tag : List.of(keeper, guardian)) {
            Mob stray = archer(helper, EntityType.STRAY);
            tag.accept(stray);
            assertPlain(helper, kill(helper, stray), "the Keeper or the Golden Guardian");
        }
        assertPlain(helper, kill(helper, archer(helper, EntityType.BOGGED)), "a bogged");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theSkeletonsOfTheLordOfTheBonesKeepTheirDrops(GameTestHelper helper) {
        BoneLord boss = BossTests.spawnBoss(helper);
        BossTests.hitTo(helper, boss, BossBalance.DEFAULT.phaseTwoHealth());
        BossTests.hitTo(helper, boss, BossBalance.DEFAULT.phaseThreeHealth());
        for (Mob raised : List.of(boss.summonedMinions().getFirst(), boss.raisedGuards().getFirst())) {
            MobLevelService.assign(raised, new MobLevel(5, false), MobBalance.DEFAULT);
            raised.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            raised.setDropChance(EquipmentSlot.MAINHAND, 1.0f);
            assertPlain(helper, kill(helper, raised), "a raised skeleton");
        }
        BossTests.cleanUp(boss);
        helper.succeed();
    }

    // ---- Outside Mitofus ----

    @GameTest(template = TestSupport.EMPTY)
    public static void outsideMitofusTheLootShareDecidesWhetherTheBowIsAFoundOne(GameTestHelper helper) {
        MitofusOnlyTests.realWorld(helper, () -> {
            OutsideBalance.withOverride(MitofusOnlyTests.outsideAt(5, 0.0), () -> {
                assertPlain(helper, kill(helper, archer(helper, EntityType.SKELETON)), "with no share, a skeleton");
                assertPlain(helper, List.of(firstChestBow(helper)), "with no share, the chest");
            });
            OutsideBalance.withOverride(MitofusOnlyTests.outsideAt(5, 1.0), () -> {
                assertFound(helper, kill(helper, archer(helper, EntityType.SKELETON)).getFirst());
                assertFound(helper, firstChestBow(helper));
            });
            // Half: a chest bow the share left plain is not rated afterwards by the general rule for chests.
            OutsideBalance.withOverride(MitofusOnlyTests.outsideAt(5, 0.5), () -> {
                RandomSource random = RandomSource.create(609);
                List<ItemStack> bows = java.util.stream.IntStream.range(0, ROLLS)
                        .mapToObj(i -> table(helper, FoundWeapons.TENT_CHEST).getRandomItems(chestAt(helper), random))
                        .flatMap(List::stream).filter(stack -> stack.is(Items.BOW)).toList();
                List<ItemStack> found = bows.stream().filter(bow -> bow.has(ModDataComponents.ITEM_RATING)).toList();
                found.forEach(bow -> assertFound(helper, bow));
                double share = (double) found.size() / bows.size();
                helper.assertTrue(share > 0.42 && share < 0.58, "half of the chest bows: " + share);
            });
        });
        helper.succeed();
    }

    private static ItemStack firstChestBow(GameTestHelper helper) {
        RandomSource random = RandomSource.create(609);
        while (true) {
            Optional<ItemStack> bow = table(helper, FoundWeapons.TENT_CHEST).getRandomItems(chestAt(helper), random).stream()
                    .filter(stack -> stack.is(Items.BOW)).findFirst();
            if (bow.isPresent()) {
                return bow.get();
            }
        }
    }
}
