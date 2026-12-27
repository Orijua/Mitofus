package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.EquipmentRules;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The ordinary bow's own rarity benefits: arrow damage, the options of the ranged family, and nothing for other gear. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BowRarityTests {
    private static final Map<ItemRating, Double> ARROW_DAMAGE = new EnumMap<>(Map.of(
            ItemRating.COMMON, 0.0, ItemRating.RARE, 1.0, ItemRating.EPIC, 2.0, ItemRating.EXCEPTIONAL, 2.0,
            ItemRating.UNIQUE, 2.0, ItemRating.LEGENDARY, 2.0, ItemRating.ANCESTRAL, 2.0, ItemRating.MYTHIC, 2.0));
    private static final Map<ItemRating, Integer> OPTIONS = new EnumMap<>(Map.of(
            ItemRating.COMMON, 0, ItemRating.RARE, 0, ItemRating.EPIC, 0, ItemRating.EXCEPTIONAL, 2,
            ItemRating.UNIQUE, 2, ItemRating.LEGENDARY, 3, ItemRating.ANCESTRAL, 3, ItemRating.MYTHIC, 3));
    private static final Set<ResourceLocation> APPROVED = Set.of(Mitofus.id("bleeding"), Mitofus.id("life_steal"),
            Mitofus.id("burn_on_hit"), Mitofus.id("night_damage"), Mitofus.id("slow_on_hit"));

    private BowRarityTests() {
    }

    private static ItemStack rated(Item item, ItemRating rating, RolledOption... options) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.ITEM_RATING, rating);
        if (options.length > 0) {
            stack.set(ModDataComponents.ITEM_OPTIONS, List.of(options));
        }
        return stack;
    }

    private static List<RolledOption> options(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.ITEM_OPTIONS, List.of());
    }

    /** An archer whose level meets any bow. */
    private static ServerPlayer archer(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, 100);
        return player;
    }

    /** A target with no armor and plenty of health, so the health lost is the damage of the hit. */
    private static Zombie target(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        zombie.setNoAi(true);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        zombie.setHealth(1000);
        return zombie;
    }

    /** Draws {@code bow} for {@code ticks} and releases it, the vanilla way; the arrow it put in the world. */
    private static AbstractArrow shoot(GameTestHelper helper, ServerPlayer player, ItemStack bow, int ticks) {
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.getInventory().add(new ItemStack(Items.ARROW));
        bow.getItem().releaseUsing(bow, helper.getLevel(), player, bow.getUseDuration(player) - ticks);
        List<AbstractArrow> arrows = helper.getLevel().getEntitiesOfClass(AbstractArrow.class,
                new AABB(player.blockPosition()).inflate(4), arrow -> arrow.getOwner() == player);
        helper.assertTrue(arrows.size() == 1, "one arrow in the air: " + arrows);
        return arrows.getFirst();
    }

    /** Makes {@code arrow} strike {@code target} at {@code speed} through the vanilla impact; the damage it did. */
    private static float strike(AbstractArrow arrow, Zombie target, double speed) {
        arrow.setCritArrow(false); // the vanilla critical adds a random amount
        arrow.setDeltaMovement(new Vec3(0, 0, speed));
        target.invulnerableTime = 0;
        float before = target.getHealth();
        try {
            ObfuscationReflectionHelper.findMethod(AbstractArrow.class, "onHitEntity", EntityHitResult.class)
                    .invoke(arrow, new EntityHitResult(target));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        arrow.discard();
        return before - target.getHealth();
    }

    /** An arrow that says {@code weapon} shot it. */
    private static AbstractArrow arrowFrom(GameTestHelper helper, ServerPlayer player, ItemStack weapon) {
        return new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), weapon);
    }

    /** For all eight ratings, in and out of Mitofus: the approved points, the same with a weak and a full draw, once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void eachRatingAddsItsArrowDamageWhateverTheDraw(GameTestHelper helper) {
        ServerPlayer player = archer(helper);
        Zombie target = target(helper);
        for (boolean mitofus : new boolean[]{true, false}) {
            TestSupport.inWorld(helper, mitofus, () -> {
                for (ItemRating rating : ItemRating.values()) {
                    // Vanilla: 2 points times the speed.
                    float weak = strike(shoot(helper, player, rated(Items.BOW, rating), 5), target, 1);
                    float full = strike(shoot(helper, player, rated(Items.BOW, rating), 20), target, 3);
                    TestSupport.assertClose(helper, 2 + ARROW_DAMAGE.get(rating), weak, rating + ", weak draw, mitofus " + mitofus);
                    TestSupport.assertClose(helper, 6 + ARROW_DAMAGE.get(rating), full, rating + ", full draw, mitofus " + mitofus);
                }
            });
        }
        helper.succeed();
    }

    /** The points come from the bow that shot the arrow, not from the one in hand, and only from the ordinary bow. */
    @GameTest(template = TestSupport.EMPTY)
    public static void arrowDamageComesOnlyFromTheBowThatShot(GameTestHelper helper) {
        ServerPlayer player = archer(helper);
        Zombie target = target(helper);
        AbstractArrow common = shoot(helper, player, rated(Items.BOW, ItemRating.COMMON), 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, rated(Items.BOW, ItemRating.MYTHIC));
        TestSupport.assertClose(helper, 6, strike(common, target, 3), "a Common bow's arrow with a Mythic bow in hand");
        TestSupport.assertClose(helper, 6, strike(arrowFrom(helper, player, null), target, 3), "an arrow no bow shot (a skill)");
        for (Item other : List.of(ModItems.GREEN_WICKER_BOW.get(), ModItems.FALCONERS_BOW.get(), Items.CROSSBOW)) {
            TestSupport.assertClose(helper, 6, strike(arrowFrom(helper, player, rated(other, ItemRating.MYTHIC)), target, 3), other + "");
        }
        AbstractArrow mythic = shoot(helper, player, rated(Items.BOW, ItemRating.MYTHIC), 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        TestSupport.assertClose(helper, 8, strike(mythic, target, 3), "a Mythic bow's arrow after putting the bow away");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void belowTheRequirementsTheBowGivesNothing(GameTestHelper helper) {
        ServerPlayer player = archer(helper);
        Zombie target = target(helper);
        ItemStack rare = rated(Items.BOW, ItemRating.RARE, new RolledOption(Mitofus.id("slow_on_hit"), 1f));
        helper.assertTrue(EquipLevels.requirements(rare).orElseThrow().level() == 7, "a Rare bow asks for level 7");
        TestSupport.characterLevel(player, 6);
        TestSupport.assertClose(helper, 6, strike(shoot(helper, player, rare, 20), target, 3), "at level 6");
        helper.assertFalse(target.hasEffect(ModEffects.SLOWED), "and no effect");
        TestSupport.characterLevel(player, 7);
        TestSupport.assertClose(helper, 7, strike(shoot(helper, player, rare, 20), target, 3), "at level 7");
        helper.assertTrue(target.hasEffect(ModEffects.SLOWED), "with its effect");
        helper.succeed();
    }

    /** Each approved effect acts from the bow that shot the arrow, even once the archer holds something else. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFiveEffectsWorkFromAnArrow(GameTestHelper helper) {
        ServerPlayer player = archer(helper);
        Map<String, Holder<MobEffect>> statuses = Map.of("slow_on_hit", ModEffects.SLOWED, "burn_on_hit", ModEffects.BURNING,
                "bleeding", ModEffects.BLEEDING);
        statuses.forEach((option, status) -> {
            Zombie target = target(helper);
            strike(shotThenPutAway(helper, player, option, 1f), target, 3);
            helper.assertTrue(target.hasEffect(status), option + " gives " + status);
            target.discard();
        });
        Zombie target = target(helper);
        player.setHealth(10);
        strike(shotThenPutAway(helper, player, "life_steal", 0.5f), target, 3);
        TestSupport.assertClose(helper, 14, player.getHealth(), "life steal: half of the 8 points");

        long before = helper.getLevel().getDayTime();
        try {
            helper.getLevel().setDayTime(18000);
            helper.getLevel().updateSkyBrightness();
            // The percentage raises the arrow's 6 points, not the 2 of the rating.
            TestSupport.assertClose(helper, 6 * 1.5 + 2, strike(shotThenPutAway(helper, player, "night_damage", 0.5f), target, 3), "night");
            helper.getLevel().setDayTime(6000);
            helper.getLevel().updateSkyBrightness();
            TestSupport.assertClose(helper, 8, strike(shotThenPutAway(helper, player, "night_damage", 0.5f), target, 3), "day");
        } finally {
            helper.getLevel().setDayTime(before);
            helper.getLevel().updateSkyBrightness();
        }
        helper.succeed();
    }

    private static AbstractArrow shotThenPutAway(GameTestHelper helper, ServerPlayer player, String option, float value) {
        AbstractArrow arrow = shoot(helper, player, rated(Items.BOW, ItemRating.EXCEPTIONAL, new RolledOption(Mitofus.id(option), value)), 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return arrow;
    }

    /** Over many seeds: the approved number of effects, only the five approved ones, in range, and stronger from Legendary up. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBowRollsOnlyItsFiveEffects(GameTestHelper helper) {
        Map<ItemRating, Double> strength = new EnumMap<>(ItemRating.class);
        for (ItemRating rating : ItemRating.values()) {
            Set<ResourceLocation> seen = new HashSet<>();
            double sum = 0;
            int rolls = 0;
            for (int seed = 0; seed < 300; seed++) {
                ItemStack bow = new ItemStack(Items.BOW);
                EquipmentService.rateAs(helper.getLevel(), bow, rating, RandomSource.create(seed));
                List<RolledOption> rolled = options(bow);
                helper.assertTrue(rolled.size() == OPTIONS.get(rating), rating + ", seed " + seed + ": " + rolled);
                for (RolledOption option : rolled) {
                    seen.add(option.option());
                    ItemOptionDefinition.Roll range = Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, option.option())
                            .orElseThrow().rollOn(bow).orElseThrow();
                    helper.assertTrue(option.value() >= range.min() && option.value() <= range.max(), option + " outside " + range);
                    sum += (option.value() - range.min()) / (range.max() - range.min());
                    rolls++;
                }
            }
            helper.assertTrue(seen.equals(OPTIONS.get(rating) == 0 ? Set.of() : APPROVED), rating + " rolls exactly the five: " + seen);
            strength.put(rating, rolls == 0 ? 0 : sum / rolls);
        }
        helper.assertTrue(strength.get(ItemRating.LEGENDARY) < strength.get(ItemRating.ANCESTRAL)
                && strength.get(ItemRating.ANCESTRAL) < strength.get(ItemRating.MYTHIC), "stronger with each rarity: " + strength);
        helper.succeed();
    }

    private static Definitions.Entry<ItemOptionDefinition> option(GameTestHelper helper, String id, String extra) {
        String json = "{\"name\": \"" + id + "\", \"min\": 1, \"max\": 2, " + extra + "\"effect\": {\"type\": \"life_steal\"}}";
        return new Definitions.Entry<>(Mitofus.id(id), ItemOptionDefinition.CODEC.parse(
                RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess()), JsonParser.parseString(json)).getOrThrow());
    }

    /** A new effect joins the bow by declaring the family in its data; one that declares none stays out of it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anEffectJoinsTheBowByDeclaringItsFamily(GameTestHelper helper) {
        Definitions.Entry<ItemOptionDefinition> ranged = option(helper, "test_ranged", "\"families\": {\"ranged\": {}}, ");
        Definitions.Entry<ItemOptionDefinition> none = option(helper, "test_none", "");
        List<Definitions.Entry<ItemOptionDefinition>> pool = new ArrayList<>(EquipmentService.itemOptions(helper.getLevel()));
        pool.add(ranged);
        pool.add(none);
        Set<ResourceLocation> seen = new HashSet<>();
        for (int seed = 0; seed < 300; seed++) {
            ItemStack bow = new ItemStack(Items.BOW);
            EquipmentService.rateAs(bow, ItemRating.MYTHIC, RandomSource.create(seed), pool);
            options(bow).forEach(rolled -> seen.add(rolled.option()));
        }
        helper.assertTrue(seen.contains(ranged.id()), "the ranged effect rolls: " + seen);
        helper.assertFalse(seen.contains(none.id()), "the one with no family does not: " + seen);
        for (String bad : List.of("\"families\": {\"rangd\": {}}, ", "\"families\": {\"ranged\": {\"min\": 5}}, ")) {
            try {
                option(helper, "bad", bad);
            } catch (IllegalStateException refused) {
                continue;
            }
            helper.fail("must be refused: " + bad);
        }
        helper.succeed();
    }

    /** Same seed, same result as the rule before gear families, written out here, for everything that is not the ordinary bow or the iron sword. */
    @GameTest(template = TestSupport.EMPTY)
    public static void otherGearRollsAsBefore(GameTestHelper helper) {
        List<Definitions.Entry<ItemOptionDefinition>> all = EquipmentService.itemOptions(helper.getLevel());
        for (Item item : List.of(Items.STONE_SWORD, Items.DIAMOND_SWORD, Items.IRON_AXE, Items.IRON_CHESTPLATE, Items.CROSSBOW, Items.SHIELD,
                ModItems.IRON_SMITHING_HAMMER.get(), ModItems.GREEN_WICKER_BOW.get(), ModItems.FALCONERS_BOW.get(),
                ModItems.WATCHTOWER_CROSSBOW.get())) {
            ItemStack plain = new ItemStack(item);
            List<Definitions.Entry<ItemOptionDefinition>> pool = all.stream().filter(e -> e.value().weight() > 0
                    && e.value().appliesTo().map(plain::is).orElse(!(item instanceof com.orijua.mitofus.feature.smithing.SmithingHammerItem)))
                    .toList();
            for (ItemRating rating : ItemRating.values()) {
                for (int seed = 0; seed < 40; seed++) {
                    RandomSource random = RandomSource.create(seed);
                    List<RolledOption> expected = EquipmentRules.pickWeighted(pool, e -> e.value().weight(),
                                    EquipmentRules.optionCount(rating), random::nextDouble).stream()
                            .map(e -> new RolledOption(e.id(), EquipmentRules.rollValue(e.value().min(), e.value().max(), rating, random.nextDouble())))
                            .toList();
                    ItemStack stack = new ItemStack(item);
                    EquipmentService.rateAs(helper.getLevel(), stack, rating, RandomSource.create(seed));
                    helper.assertTrue(options(stack).equals(expected), item + " " + rating + " seed " + seed + ": " + options(stack));
                }
            }
        }
        helper.succeed();
    }

    /** An unappraised bow is a Common one: level 5, no points, no effects, and a tooltip that reveals nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anUnappraisedBowGivesAndRevealsNothing(GameTestHelper helper) {
        ServerPlayer player = archer(helper);
        Zombie target = target(helper);
        ItemStack bow = rated(Items.BOW, ItemRating.MYTHIC, new RolledOption(Mitofus.id("slow_on_hit"), 1f));
        AppraisalService.markUnappraised(bow, RandomSource.create(1));
        helper.assertTrue(EquipLevels.requirements(bow).orElseThrow().level() == 5, "it asks for level 5");
        TestSupport.assertClose(helper, 6, strike(shoot(helper, player, bow, 20), target, 3), "no points");
        helper.assertFalse(target.hasEffect(ModEffects.SLOWED), "no effect");
        for (String key : List.of("rating_arrow_damage", "tooltip.mitofus.rating", "option.mitofus")) {
            helper.assertFalse(shows(helper, bow, player, key), "the tooltip hides " + key);
        }
        AppraisalService.appraiseFully(bow);
        for (String key : List.of("rating_arrow_damage", "tooltip.mitofus.rating", "option.mitofus.slow_on_hit")) {
            helper.assertTrue(shows(helper, bow, player, key), "once appraised it shows " + key);
        }
        helper.succeed();
    }

    /** The bonus line shows the points of the rating, and only on a bow that has them. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTooltipShowsTheArrowDamage(GameTestHelper helper) {
        ServerPlayer player = archer(helper);
        ItemRating[] ratings = {ItemRating.COMMON, ItemRating.RARE, ItemRating.EPIC};
        for (int points = 0; points < ratings.length; points++) {
            ItemStack bow = rated(Items.BOW, ratings[points]);
            List<String> shown = lines(helper, bow, player).stream().filter(line -> line.toString().contains("rating_arrow_damage"))
                    .map(Component::getString).toList();
            helper.assertTrue(points == 0 ? shown.isEmpty() : shown.size() == 1 && shown.getFirst().endsWith(" +" + points + ".0"),
                    ratings[points] + ": " + shown);
        }
        for (ItemStack other : List.of(new ItemStack(Items.BOW), rated(Items.CROSSBOW, ItemRating.MYTHIC),
                rated(ModItems.FALCONERS_BOW.get(), ItemRating.MYTHIC), rated(Items.IRON_SWORD, ItemRating.MYTHIC))) {
            helper.assertFalse(shows(helper, other, player, "rating_arrow_damage"), "no line on " + other);
        }
        helper.succeed();
    }

    private static List<Component> lines(GameTestHelper helper, ItemStack stack, ServerPlayer player) {
        return EquipmentTooltip.lines(stack, helper.getLevel().registryAccess(), player);
    }

    private static boolean shows(GameTestHelper helper, ItemStack stack, ServerPlayer player, String key) {
        return lines(helper, stack, player).stream().anyMatch(line -> line.toString().contains(key));
    }
}
