package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.core.config.SmithShopBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.FoundWeapons;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.Makers;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.SmithShop;
import com.orijua.mitofus.feature.smithing.ForgingExtras;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The ordinary iron sword: its own rarity benefits, the melee effects, its maker, where it is found and the one Ferrán sells. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class IronSwordTests {
    private static final Map<ItemRating, Double> DAMAGE = new EnumMap<>(Map.of(
            ItemRating.COMMON, 0.0, ItemRating.RARE, 1.0, ItemRating.EPIC, 2.0, ItemRating.EXCEPTIONAL, 2.0,
            ItemRating.UNIQUE, 2.0, ItemRating.LEGENDARY, 3.5, ItemRating.ANCESTRAL, 5.0, ItemRating.MYTHIC, 7.0));
    private static final Map<ItemRating, Integer> OPTIONS = new EnumMap<>(Map.of(
            ItemRating.COMMON, 0, ItemRating.RARE, 0, ItemRating.EPIC, 0, ItemRating.EXCEPTIONAL, 2,
            ItemRating.UNIQUE, 2, ItemRating.LEGENDARY, 3, ItemRating.ANCESTRAL, 3, ItemRating.MYTHIC, 3));
    private static final Set<ResourceLocation> MELEE = Set.of(Mitofus.id("sharpness"), Mitofus.id("swiftness"),
            Mitofus.id("bleeding"), Mitofus.id("life_steal"), Mitofus.id("burn_on_hit"));
    private static final int PRICE = 15;
    private static final int FERRAN_DURABILITY = 275;
    private static final int PLAIN_DURABILITY = 250;
    private static final int ROLLS = 4000;

    private IronSwordTests() {
    }

    // ---- Helpers ----

    private static ItemStack rated(ItemRating rating, RolledOption... options) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.ITEM_RATING, rating);
        if (options.length > 0) {
            sword.set(ModDataComponents.ITEM_OPTIONS, List.of(options));
        }
        return sword;
    }

    private static ItemStack signed(GameTestHelper helper, ResourceLocation maker, ItemRating rating) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        helper.assertTrue(Makers.sign(helper.getLevel(), sword, maker), maker + " signs an iron sword");
        EquipmentService.rateAs(helper.getLevel(), sword, rating, RandomSource.create(1));
        return sword;
    }

    private static List<RolledOption> options(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.ITEM_OPTIONS, List.of());
    }

    private static int level(ItemStack sword) {
        return EquipLevels.requirements(sword).orElseThrow().level();
    }

    private static ItemStack worn(ItemStack stack) {
        stack.setDamageValue(200);
        return stack;
    }

    private static LootItemFunction zombieSword(GameTestHelper helper) {
        return helper.getLevel().getServer().reloadableRegistries().lookup().get(Registries.ITEM_MODIFIER, FoundWeapons.ZOMBIE_SWORD)
                .orElseThrow().value();
    }

    /** A found sword: Common or Rare, by a known maker with the durability of their work, unappraised and asking for level 5. */
    private static void assertFound(GameTestHelper helper, ItemStack sword) {
        ItemRating rating = sword.get(ModDataComponents.ITEM_RATING);
        boolean ferran = Makers.FERRAN.equals(sword.get(ModDataComponents.MAKER));
        helper.assertTrue(sword.is(Items.IRON_SWORD) && (rating == ItemRating.COMMON || rating == ItemRating.RARE), "Common or Rare: " + rating);
        helper.assertTrue(ferran || Makers.COMMON_SMITH.equals(sword.get(ModDataComponents.MAKER)), "it has a maker");
        helper.assertTrue(sword.getMaxDamage() == (ferran ? FERRAN_DURABILITY : PLAIN_DURABILITY), "the durability of its maker: " + sword.getMaxDamage());
        helper.assertTrue(AppraisalService.isUnappraised(sword) && options(sword).isEmpty(), "unappraised, no random effects");
        helper.assertTrue(level(sword) == 5, "unappraised it asks for level 5: " + level(sword));
    }

    private static boolean plain(ItemStack sword) {
        return !sword.has(ModDataComponents.ITEM_RATING) && !sword.has(ModDataComponents.MAKER);
    }

    private static void assertPlain(GameTestHelper helper, List<ItemStack> swords, String who) {
        helper.assertTrue(swords.size() == 1 && plain(swords.getFirst()), who + " drops its vanilla sword: " + swords);
    }

    /** How many swords came out, how many of them Rare and how many signed by Ferrán. Every one is checked on the way. */
    private static final class Tally {
        int swords;
        int rare;
        int signed;

        void add(GameTestHelper helper, ItemStack sword) {
            assertFound(helper, sword);
            swords++;
            rare += sword.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE ? 1 : 0;
            signed += Makers.FERRAN.equals(sword.get(ModDataComponents.MAKER)) ? 1 : 0;
        }

        @Override
        public String toString() {
            return swords + " swords, " + rare + " Rare, " + signed + " signed";
        }
    }

    private static Tally roll(GameTestHelper helper, LootItemFunction function) {
        Tally tally = new Tally();
        LootContext context = new LootContext.Builder(FoundBowTests.chestAt(helper)).withOptionalRandomSource(RandomSource.create(920))
                .create(Optional.empty());
        for (int i = 0; i < ROLLS; i++) {
            tally.add(helper, function.apply(new ItemStack(Items.IRON_SWORD), context));
        }
        return tally;
    }

    /**
     * What the tent adds to its usual loot, from one chest: with the same seed the weaponsmith's table gives the same pieces first,
     * then comes the bow if there is one, and last the iron sword.
     */
    private static Optional<ItemStack> addedSword(GameTestHelper helper, long seed) {
        List<ItemStack> usual = FoundBowTests.table(helper, BuiltInLootTables.VILLAGE_WEAPONSMITH).getRandomItems(FoundBowTests.chestAt(helper), seed);
        List<ItemStack> tent = FoundBowTests.table(helper, FoundWeapons.TENT_CHEST).getRandomItems(FoundBowTests.chestAt(helper), seed);
        int bows = (int) tent.stream().filter(stack -> stack.is(Items.BOW)).count();
        int added = tent.size() - usual.size() - bows;
        helper.assertTrue(added == 0 || added == 1, "at most one sword more: " + usual + " and " + tent);
        for (int i = 0; i < usual.size(); i++) {
            helper.assertTrue(usual.get(i).is(tent.get(i).getItem()) && usual.get(i).getCount() == tent.get(i).getCount()
                    && !tent.get(i).has(ModDataComponents.MAKER), "the usual loot, its own swords included, has no maker: " + tent);
        }
        if (added == 0) {
            return Optional.empty();
        }
        helper.assertTrue(tent.getLast().is(Items.IRON_SWORD), "the piece it adds is an iron sword: " + tent);
        return Optional.of(tent.getLast());
    }

    private static Tally rollChests(GameTestHelper helper) {
        Tally tally = new Tally();
        RandomSource seeds = RandomSource.create(920);
        for (int i = 0; i < ROLLS; i++) {
            addedSword(helper, seeds.nextLong()).ifPresent(sword -> tally.add(helper, sword));
        }
        return tally;
    }

    /** An ordinary, not elite mob of {@code type} with an iron sword that always drops (a chance of 1 is not a picked-up item). */
    private static Mob armed(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob mob = helper.spawn(type, 1, 1, 1);
        MobLevelService.assign(mob, new MobLevel(5, false), MobBalance.DEFAULT);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        mob.setDropChance(EquipmentSlot.MAINHAND, 1.0f);
        return mob;
    }

    private static List<ItemStack> kill(GameTestHelper helper, Mob mob) {
        return FoundBowTests.kill(helper, mob, Items.IRON_SWORD);
    }

    // ---- Rarity and effects ----

    @GameTest(template = TestSupport.EMPTY)
    public static void eachRatingAddsItsFixedDamageAndSaysSo(GameTestHelper helper) {
        for (ItemRating rating : ItemRating.values()) {
            ItemStack sword = rated(rating);
            double points = DAMAGE.get(rating);
            TestSupport.assertClose(helper, points, TestSupport.attackBonusOver(helper, sword, 100), rating + ", in the hand");
            List<String> shown = MakerTests.tooltip(helper, sword).stream().filter(line -> line.contains("+")).toList();
            helper.assertTrue(points == 0 ? shown.isEmpty() : shown.size() == 1 && shown.getFirst().endsWith(" +" + points),
                    rating + ", in the tooltip: " + shown);
        }
        // The other weapons keep the shared numbers.
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        double bare = TestSupport.attackBonusOver(helper, axe.copy(), 100);
        axe.set(ModDataComponents.ITEM_RATING, ItemRating.EPIC);
        TestSupport.assertClose(helper, bare + 1, TestSupport.attackBonusOver(helper, axe, 100), "an Epic iron axe");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theSwordRollsOnlyTheMeleeEffects(GameTestHelper helper) {
        for (ItemRating rating : ItemRating.values()) {
            Set<ResourceLocation> seen = new HashSet<>();
            for (int seed = 0; seed < 300; seed++) {
                ItemStack sword = new ItemStack(Items.IRON_SWORD);
                EquipmentService.rateAs(helper.getLevel(), sword, rating, RandomSource.create(seed));
                List<RolledOption> rolled = options(sword);
                helper.assertTrue(rolled.size() == OPTIONS.get(rating), rating + ", seed " + seed + ": " + rolled);
                for (RolledOption option : rolled) {
                    seen.add(option.option());
                    ItemOptionDefinition definition = Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, option.option()).orElseThrow();
                    ItemOptionDefinition.Roll range = definition.rollOn(sword).orElseThrow();
                    helper.assertTrue(option.value() >= range.min() && option.value() <= range.max(), option + " outside " + range);
                    ItemOptionDefinition.Roll expected = option.option().equals(Mitofus.id("burn_on_hit"))
                            ? new ItemOptionDefinition.Roll(10, 0.05f, 0.20f)
                            : new ItemOptionDefinition.Roll(definition.weight(), definition.min(), definition.max());
                    helper.assertTrue(range.equals(expected), option.option() + " rolls with " + range);
                }
            }
            helper.assertTrue(seen.equals(OPTIONS.get(rating) == 0 ? Set.of() : MELEE), rating + " rolls exactly the five: " + seen);
        }
        helper.succeed();
    }

    /** A perfect manual forge adds an effect only from Exceptional up; other gear gets it at any rating, as before. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aForgedSwordFollowsTheSameTable(GameTestHelper helper) {
        for (ItemRating rating : ItemRating.values()) {
            ForgingExtras exactly = new ForgingExtras(Optional.empty(), rating, rating, List.of());
            for (int seed = 0; seed < 20; seed++) {
                for (int extra = 0; extra <= 1; extra++) {
                    ItemStack sword = new ItemStack(Items.IRON_SWORD);
                    EquipmentService.stampForged(helper.getLevel(), sword, Optional.empty(), exactly, 0, 1, 0, extra, RandomSource.create(seed));
                    int expected = OPTIONS.get(rating) == 0 ? 0 : OPTIONS.get(rating) + extra;
                    helper.assertTrue(sword.get(ModDataComponents.ITEM_RATING) == rating && options(sword).size() == expected,
                            rating + " with extra " + extra + ": " + options(sword));
                }
            }
        }
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        EquipmentService.stampForged(helper.getLevel(), axe, Optional.empty(),
                new ForgingExtras(Optional.empty(), ItemRating.COMMON, ItemRating.COMMON, List.of()), 0, 1, 0, 1, RandomSource.create(1));
        helper.assertTrue(options(axe).size() == 1, "a Common axe still gets the extra effect: " + options(axe));
        helper.succeed();
    }

    /** A Rare sword from before, with the maximum health it could roll then: the effect stays and works, with the new damage. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSwordFromBeforeKeepsItsEffects(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack old = rated(ItemRating.RARE, new RolledOption(Mitofus.id("vitality"), 4f));
        ItemStack loaded = ItemStack.parse(registries, old.save(registries)).orElseThrow();
        helper.assertTrue(ItemStack.matches(old, loaded) && options(loaded).size() == 1, "the same effects: " + options(loaded));
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 100);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        com.orijua.mitofus.feature.equipment.EquipmentBonuses.apply(player);
        double health = player.getAttributeValue(Attributes.MAX_HEALTH);
        player.setItemInHand(InteractionHand.MAIN_HAND, loaded);
        com.orijua.mitofus.feature.equipment.EquipmentBonuses.apply(player);
        helper.assertTrue(player.getAttributeValue(Attributes.MAX_HEALTH) > health, "it still gives maximum health");
        TestSupport.assertClose(helper, 1, TestSupport.attackBonusOver(helper, loaded, 100), "and the fixed damage of the table");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void burningWorksFromASwordBlow(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 100);
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        target.setHealth(1000);
        player.setItemInHand(InteractionHand.MAIN_HAND, rated(ItemRating.EXCEPTIONAL, new RolledOption(Mitofus.id("burn_on_hit"), 1f)));
        target.hurt(player.damageSources().playerAttack(player), 5f);
        helper.assertTrue(target.hasEffect(ModEffects.BURNING), "the target burns");
        helper.succeed();
    }

    // ---- The maker ----

    @GameTest(template = TestSupport.EMPTY)
    public static void makerAndTraitSurviveSavingAndAppraisal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack sword = signed(helper, Makers.FERRAN, ItemRating.RARE);
        ItemStack loaded = ItemStack.parse(registries, sword.save(registries)).orElseThrow();
        helper.assertTrue(ItemStack.matches(sword, loaded), "saved and loaded: " + loaded);
        AppraisalService.markUnappraised(loaded, RandomSource.create(1));
        MakerTests.assertMadeBy(helper, loaded, Makers.FERRAN, FERRAN_DURABILITY, "unappraised");
        helper.assertTrue(MakerTests.tooltip(helper, loaded).contains("Made by Ferrán"), "the mark is in sight while unappraised");
        AppraisalService.appraiseFully(loaded);
        MakerTests.assertMadeBy(helper, loaded, Makers.FERRAN, FERRAN_DURABILITY, "appraised");
        helper.assertTrue(level(loaded) == 7, "a Rare one asks for level 7: " + level(loaded));
        MakerTests.assertMadeBy(helper, signed(helper, Makers.COMMON_SMITH, ItemRating.COMMON), Makers.COMMON_SMITH, PLAIN_DURABILITY, "a common smith");
        helper.assertFalse(Makers.sign(helper.getLevel(), loaded, Makers.COMMON_SMITH), "a signed sword keeps its maker");
        helper.succeed();
    }

    /** The three vanilla repairs: the name and the durability always go together. */
    @GameTest(template = TestSupport.EMPTY)
    public static void makerAndTraitSurviveRepair(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.experienceLevel = 100;
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory());
        anvil.getSlot(AnvilMenu.INPUT_SLOT).set(worn(signed(helper, Makers.FERRAN, ItemRating.RARE)));
        anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(new ItemStack(Items.IRON_INGOT, 2));
        ItemStack repaired = anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
        helper.assertTrue(repaired.is(Items.IRON_SWORD) && repaired.getDamageValue() < 200, "the anvil repairs it");
        MakerTests.assertMadeBy(helper, repaired, Makers.FERRAN, FERRAN_DURABILITY, "anvil");
        helper.assertTrue(repaired.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE, "and it is still Rare");

        for (boolean signedFirst : new boolean[]{true, false}) {
            ItemStack ferran = worn(signed(helper, Makers.FERRAN, ItemRating.RARE));
            ItemStack other = worn(signedFirst ? new ItemStack(Items.IRON_SWORD) : signed(helper, Makers.COMMON_SMITH, ItemRating.COMMON));
            ItemStack joined = MakerTests.joinInGrid(helper, signedFirst ? ferran : other, signedFirst ? other : ferran);
            helper.assertTrue(joined.getDamageValue() < 200, "the grid repairs it");
            MakerTests.assertMadeBy(helper, joined, Makers.FERRAN, FERRAN_DURABILITY, "grid, signed first " + signedFirst);
        }
        MakerTests.assertMadeBy(helper, MakerTests.grind(player, worn(signed(helper, Makers.FERRAN, ItemRating.RARE)), worn(new ItemStack(Items.IRON_SWORD))),
                Makers.FERRAN, FERRAN_DURABILITY, "grindstone");
        helper.assertTrue(MakerTests.grind(player, worn(new ItemStack(Items.IRON_SWORD)), worn(signed(helper, Makers.FERRAN, ItemRating.RARE))).isEmpty(),
                "the trait does not pass to a sword of another maker");
        helper.assertTrue(MakerTests.grind(player, worn(new ItemStack(Items.IRON_SWORD)), worn(new ItemStack(Items.IRON_SWORD))).is(Items.IRON_SWORD),
                "plain swords still grind");
        helper.succeed();
    }

    // ---- The tent chest ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theTentSometimesAddsOneSwordWithItsOwnOdds(GameTestHelper helper) {
        FoundBowTests.inBiome(helper, Biomes.FOREST, () -> {
            Tally chest = rollChests(helper);
            FoundBowTests.assertShare(helper, chest.swords, ROLLS, 0.15, "chests with an added sword");
            FoundBowTests.assertShare(helper, chest.rare, chest.swords, 0.05, "Rare");
            FoundBowTests.assertShare(helper, chest.signed, chest.swords, 0.15, "signed");
        });
        helper.succeed();
    }

    /** The weaponsmith's own iron sword keeps the general odds, in the tent and in a village: rated, and nobody's work. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theUsualLootKeepsItsGeneralOdds(GameTestHelper helper) {
        for (var key : List.of(FoundWeapons.TENT_CHEST, BuiltInLootTables.VILLAGE_WEAPONSMITH)) {
            RandomSource random = RandomSource.create(920);
            Set<ItemRating> ratings = new HashSet<>();
            for (int i = 0; i < ROLLS; i++) {
                for (ItemStack stack : FoundBowTests.table(helper, key).getRandomItems(FoundBowTests.chestAt(helper), random)) {
                    if (stack.is(Items.IRON_SWORD) && !stack.has(ModDataComponents.MAKER)) {
                        helper.assertTrue(stack.has(ModDataComponents.ITEM_RATING), "rated like any chest: " + stack);
                        ratings.add(stack.get(ModDataComponents.ITEM_RATING));
                    }
                    helper.assertTrue(key == FoundWeapons.TENT_CHEST || !stack.has(ModDataComponents.MAKER), "a village chest has no signed piece");
                }
            }
            helper.assertTrue(ratings.contains(ItemRating.EPIC), "ratings the found swords never have: " + ratings);
        }
        helper.succeed();
    }

    // ---- Zombies and husks ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theZombieSwordHasItsOwnOddsAndStarterBiomesGiveOnlyCommon(GameTestHelper helper) {
        FoundBowTests.inBiome(helper, Biomes.FOREST, () -> {
            Tally zombie = roll(helper, zombieSword(helper));
            FoundBowTests.assertShare(helper, zombie.rare, ROLLS, 0.02, "Rare");
            FoundBowTests.assertShare(helper, zombie.signed, ROLLS, 0.05, "signed");
        });
        for (ResourceKey<Biome> biome : List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW)) {
            FoundBowTests.inBiome(helper, biome, () -> {
                Tally chest = rollChests(helper);
                helper.assertTrue(chest.swords > 0 && chest.rare == 0, biome.location() + ", chest: " + chest);
                Tally zombie = roll(helper, zombieSword(helper));
                helper.assertTrue(zombie.rare == 0, biome.location() + ", zombie: " + zombie);
                FoundBowTests.assertShare(helper, zombie.signed, ROLLS, 0.05, biome.location() + ", zombie, signed");
                helper.assertTrue(roll(helper, FoundBowTests.withOdds(helper, 1, 0)).rare == 0, "not even with a certain Rare");
            });
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theSwordOfAZombieOrAHuskBecomesAFoundOne(GameTestHelper helper) {
        Holder<Enchantment> sharpness = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
        for (EntityType<? extends Mob> type : List.of(EntityType.ZOMBIE, EntityType.HUSK)) {
            Mob mob = armed(helper, type);
            mob.getMainHandItem().enchant(sharpness, 2);
            List<ItemStack> swords = kill(helper, mob);
            helper.assertTrue(swords.size() == 1, "one sword, the one it carried: " + swords);
            assertFound(helper, swords.getFirst());
            helper.assertTrue(swords.getFirst().getEnchantmentLevel(sharpness) == 2, "with its enchantment");
            Mob unlucky = armed(helper, type);
            unlucky.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            helper.assertTrue(kill(helper, unlucky).isEmpty(), "no sword when vanilla drops none");
        }
        ItemStack converted = zombieSword(helper).apply(worn(new ItemStack(Items.IRON_SWORD)),
                new LootContext.Builder(FoundBowTests.chestAt(helper)).create(Optional.empty()));
        helper.assertTrue(converted.getDamageValue() == 200, "the same wear: " + converted.getDamageValue());
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void elitesBossesOtherMobsAndPickedUpSwordsAreLeftOut(GameTestHelper helper) {
        Mob elite = armed(helper, EntityType.ZOMBIE);
        MobLevelService.assign(elite, new MobLevel(5, true), MobBalance.DEFAULT);
        MobBalance.withOverride(MobBalance.DEFAULT.withEliteDrop(0.0, 0.0, 1.0), () -> assertPlain(helper, kill(helper, elite), "an elite"));
        Mob keeper = armed(helper, EntityType.ZOMBIE);
        keeper.addTag(AltamiraKeeper.TAG);
        assertPlain(helper, kill(helper, keeper), "a zombie with a boss's tag");
        for (EntityType<? extends Mob> type : List.of(EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER, EntityType.SKELETON)) {
            assertPlain(helper, kill(helper, armed(helper, type)), type + "");
        }

        ItemStack picked = new ItemStack(Items.IRON_SWORD);
        picked.setDamageValue(37);
        Mob zombie = armed(helper, EntityType.ZOMBIE);
        zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        zombie.equipItemIfPossible(picked.copy());
        List<ItemStack> dropped = kill(helper, zombie);
        helper.assertTrue(dropped.size() == 1 && ItemStack.matches(dropped.getFirst(), picked), "a picked-up sword drops as it was: " + dropped);
        helper.succeed();
    }

    // ---- Outside Mitofus ----

    @GameTest(template = TestSupport.EMPTY)
    public static void outsideMitofusTheLootShareDecides(GameTestHelper helper) {
        MitofusOnlyTests.realWorld(helper, () -> {
            for (double share : new double[]{0.0, 0.5, 1.0}) {
                OutsideBalance.withOverride(MitofusOnlyTests.outsideAt(5, share), () -> {
                    RandomSource seeds = RandomSource.create(920);
                    int added = 0;
                    int found = 0;
                    for (int i = 0; i < ROLLS; i++) {
                        Optional<ItemStack> sword = addedSword(helper, seeds.nextLong());
                        added += sword.isPresent() ? 1 : 0;
                        if (sword.filter(s -> !plain(s)).isPresent()) {
                            // Never rated afterwards by the general rule for chests, which gives no maker.
                            assertFound(helper, sword.get());
                            found++;
                        }
                    }
                    double got = (double) found / added;
                    helper.assertTrue(Math.abs(got - share) <= (share == 0.5 ? 0.08 : 0), "share " + share + " of the chest swords: " + got);
                    if (share != 0.5) {
                        helper.assertTrue(plain(kill(helper, armed(helper, EntityType.ZOMBIE)).getFirst()) == (share == 0), "a zombie, with share " + share);
                    }
                });
            }
        });
        helper.succeed();
    }

    // ---- The commission ----

    @GameTest(template = TestSupport.EMPTY)
    public static void ferranOffersOneSignedRareSword(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        List<MerchantOffer> offers = MakerTests.offers(smith, Items.IRON_SWORD);
        helper.assertTrue(offers.size() == 1, "one iron sword on sale: " + offers.size());
        ItemStack sword = offers.getFirst().getResult();
        helper.assertTrue(offers.getFirst().getItemCostA().count() == PRICE && offers.getFirst().getItemCostB().isEmpty(), "15 gold and nothing else");
        helper.assertTrue(sword.getCount() == 1 && sword.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE
                && !AppraisalService.isUnappraised(sword) && options(sword).isEmpty(), "Rare, appraised, with no random effects");
        MakerTests.assertMadeBy(helper, sword, Makers.FERRAN, FERRAN_DURABILITY, "on sale");

        helper.assertTrue(TradeGoods.refusal(sword).isEmpty(), "it can be sold");
        long paid = TradeGoods.price(sword.copy(), TradeSaturation.EMPTY, 0, TradeBalance.current());
        helper.assertTrue(paid > 0 && paid < (long) PRICE * Money.IRON_PER_GOLD, "it sells for less than 15 gold: " + paid + " iron");
        helper.succeed();
    }

    /** A smith already in the world, saved before he sold swords, and one whose numbers changed since. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSmithAlreadyInTheWorldSellsTheSwordAtThePriceOfTheData(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        smith.getOffers().removeIf(offer -> offer.getResult().is(Items.IRON_SWORD));
        ServerPlayer player = MakerTests.customer(helper, smith, 0);
        helper.assertTrue(MakerTests.offers(smith, Items.IRON_SWORD).size() == 1 && MakerTests.offers(smith, Items.BOW).size() == 1,
                "he gets the offer when his shop opens, and keeps his bow");

        SmithShopBalance d = SmithShopBalance.DEFAULT;
        SmithShopBalance changed = new SmithShopBalance(d.stonePrice(), d.blessedStonePrice(), d.blessedScrollPrice(), d.stoneStock(),
                d.blessedStock(), d.respecScrollPrice(), d.mithrilSaleGold(), d.skillBookPrice(), d.eyePrice(), d.eyeDailyStock(),
                d.bowPrice(), d.bowRating(), 20, ItemRating.EPIC);
        SmithShopBalance.withOverride(changed, smith::followCatalogue);
        MerchantOffer sword = MakerTests.offers(smith, Items.IRON_SWORD).getFirst();
        MerchantOffer bow = MakerTests.offers(smith, Items.BOW).getFirst();
        helper.assertTrue(sword.getItemCostA().count() == 20 && sword.getResult().get(ModDataComponents.ITEM_RATING) == ItemRating.EPIC,
                "price and rating come from the data");
        helper.assertTrue(bow.getItemCostA().count() == PRICE && bow.getResult().get(ModDataComponents.ITEM_RATING) == ItemRating.RARE, "the bow's do not change");

        smith.followCatalogue();
        CompoundTag tag = new CompoundTag();
        smith.addAdditionalSaveData(tag);
        BlacksmithNpc loaded = helper.spawn(ModEntities.BLACKSMITH.get(), 2, 1, 1);
        loaded.readAdditionalSaveData(tag);
        loaded.startTrading(player);
        helper.assertTrue(MakerTests.offers(loaded, Items.IRON_SWORD).size() == 1 && MakerTests.offers(loaded, Items.BOW).size() == 1,
                "a loaded smith offers each weapon once");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onePurchaseTakesFifteenGoldAndARefusalTakesNothing(GameTestHelper helper) {
        Item item = Items.IRON_SWORD;
        BlacksmithNpc smith = TestSupport.smith(helper);
        ServerPlayer player = MakerTests.customer(helper, smith, 2 * PRICE - 1);
        ItemStack shown = MakerTests.offers(smith, item).getFirst().getResult().copy();
        helper.assertTrue(MakerTests.buy(player, smith, item) == SmithShop.Result.OK && MakerTests.gold(player) == PRICE - 1, "exactly 15 gold");
        helper.assertTrue(player.getInventory().countItem(item) == 1 && ItemStack.matches(player.getInventory().getItem(0), shown), "one sword, the one shown");
        helper.assertTrue(MakerTests.buy(player, smith, item) == SmithShop.Result.NOT_ENOUGH, "one gold short");
        helper.assertTrue(MakerTests.gold(player) == PRICE - 1 && player.getInventory().countItem(item) == 1
                && MakerTests.dropped(helper, player, item).isEmpty(), "nothing moved");

        // Full inventory: the sword falls at the feet.
        player.setData(ModAttachments.PURSE.get(), new Purse((long) PRICE * Money.IRON_PER_GOLD));
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        helper.assertTrue(MakerTests.buy(player, smith, item) == SmithShop.Result.OK && MakerTests.gold(player) == 0, "paid");
        List<ItemStack> dropped = MakerTests.dropped(helper, player, item);
        helper.assertTrue(dropped.size() == 1 && ItemStack.matches(dropped.getFirst(), shown)
                && player.getInventory().countItem(Items.DIRT) == 36 * 64, "one sword on the ground and the inventory as it was: " + dropped);
        helper.succeed();
    }
}
