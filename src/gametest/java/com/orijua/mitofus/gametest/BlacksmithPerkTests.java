package com.orijua.mitofus.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.JobPerkBalance;
import com.orijua.mitofus.core.config.MasteryBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.progression.BlacksmithPerks;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.smithing.SmithingHammers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The blacksmith's milestone perk: combat gear wears more slowly from the earned level alone, through every real way of wearing it.
 * The player's random source is seeded, so each use is known beforehand to be spared or not.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BlacksmithPerkTests {
    private static final ResourceLocation SANCHO_LINK = Mitofus.id("sancho_link");
    private static final int TOP = 35;

    private BlacksmithPerkTests() {
    }

    /** The blacksmith earned up to {@code level}, as a mastery when it needs one to get there. */
    private static void earn(ServerPlayer player, int level) {
        mastery(player, level > MasteryBalance.current().capWithoutMastery());
        ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(ProgressionRules.smithingXpFor(level)));
    }

    private static void mastery(ServerPlayer player, boolean mastered) {
        PlayerProfessions none = ProfessionService.get(player).withoutMasteries();
        player.setData(ModAttachments.PLAYER_PROFESSIONS, mastered ? none.withMastery(ClassService.BLACKSMITH) : none);
    }

    /** A seed whose first roll is exactly {@code roll} out of 100: spared by any perk above it, worn by the rest. */
    private static long seed(int roll) {
        for (long seed = 0; ; seed++) {
            if (RandomSource.create(seed).nextInt(100) == roll) {
                return seed;
            }
        }
    }

    /** What {@code stack} loses in {@code use} when the perk's roll is {@code roll}. */
    private static int wear(ServerPlayer player, ItemStack stack, int roll, Runnable use) {
        int before = stack.getDamageValue();
        player.getRandom().setSeed(seed(roll));
        use.run();
        return stack.getDamageValue() - before;
    }

    private static int hit(ServerPlayer player, ItemStack stack, int roll) {
        return wear(player, stack, roll, () -> stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND));
    }

    /** The perk in force is {@code percent}: a roll just below it is spared and one at it wears. */
    private static void assertPercent(GameTestHelper helper, ServerPlayer player, int percent, String when) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        if (percent > 0) {
            helper.assertTrue(hit(player, sword, percent - 1) == 0, when + ": a roll under " + percent + " is spared");
        }
        helper.assertTrue(hit(player, sword, percent) == 1, when + ": a roll of " + percent + " wears");
    }

    /** {@code use} wears {@code stack} without the perk, nothing when the perk spares it, and something when the roll misses. */
    private static void assertSpared(GameTestHelper helper, ServerPlayer player, ItemStack stack, String what, Runnable use) {
        earn(player, 24);
        helper.assertTrue(wear(player, stack, 0, use) > 0, what + " wears below level 25");
        earn(player, 100);
        helper.assertTrue(wear(player, stack, 0, use) == 0, what + " is spared by the perk");
        helper.assertTrue(wear(player, stack, TOP, use) > 0, what + " still wears when the roll misses");
    }

    private static ItemStack hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachMilestoneReplacesTheOneBefore(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        int[][] expected = {{0, 0}, {24, 0}, {25, 15}, {49, 15}, {50, 25}, {99, 25}, {100, 35}};
        for (int[] row : expected) {
            earn(player, row[0]);
            assertPercent(helper, player, row[1], "level " + row[0]);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheEarnedLevelCountsNotTheMasteryBonus(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 24);
        mastery(player, true);
        helper.assertTrue(ProgressionService.blacksmith(player).total() >= 25, "the mastery's bonus lifts the shown level past 25");
        assertPercent(helper, player, 0, "a mastery bonus");
        earn(player, 25);
        assertPercent(helper, player, 15, "without a mastery");
        mastery(player, true);
        assertPercent(helper, player, 15, "with the mastery");
        earn(player, 100);
        mastery(player, false);
        assertPercent(helper, player, 25, "a mastery left at 100 works as level 50");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void thePerkWorksInEveryWorld(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 50);
        for (boolean mitofus : new boolean[]{true, false}) {
            TestSupport.inWorld(helper, mitofus, () -> assertPercent(helper, player, 25, mitofus ? "in Mitofus" : "outside Mitofus"));
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void combatGearIsCoveredAndToolsAreNot(GameTestHelper helper) {
        for (Item item : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.BOW, Items.CROSSBOW, Items.MACE, Items.TRIDENT, Items.SHIELD,
                Items.IRON_HELMET, Items.LEATHER_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.GOLDEN_BOOTS)) {
            helper.assertTrue(new ItemStack(item).is(BlacksmithPerks.COMBAT_GEAR), item + " is combat gear");
        }
        for (Item item : List.of(Items.IRON_PICKAXE, Items.IRON_SHOVEL, Items.IRON_HOE, Items.FISHING_ROD, Items.SHEARS, Items.FLINT_AND_STEEL,
                Items.BRUSH, Items.ELYTRA, Items.WOLF_ARMOR)) {
            helper.assertFalse(new ItemStack(item).is(BlacksmithPerks.COMBAT_GEAR), item + " is not combat gear");
        }
        // Everything of the mod that wears is combat gear, except the smithing hammers: a new weapon cannot be forgotten.
        BuiltInRegistries.ITEM.stream().filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Mitofus.MODID))
                .map(ItemStack::new).filter(ItemStack::isDamageableItem).forEach(stack ->
                        helper.assertTrue(stack.is(BlacksmithPerks.COMBAT_GEAR) != SmithingHammers.isHammer(stack), stack + " is on the wrong side"));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void toolsAndHammersWearAsBefore(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 100);
        for (ItemStack tool : List.of(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.FISHING_ROD))) {
            helper.assertTrue(hit(player, tool, 0) == 1, tool + " gets nothing from the perk");
        }
        ItemStack pickaxe = hold(player, new ItemStack(Items.IRON_PICKAXE));
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        helper.assertTrue(wear(player, pickaxe, 0, () -> pickaxe.mineBlock(helper.getLevel(), Blocks.STONE.defaultBlockState(), pos, player)) == 1,
                "mining wears the pickaxe");
        ItemStack hammer = hold(player, new ItemStack(ModItems.IRON_SMITHING_HAMMER.get()));
        helper.assertTrue(wear(player, hammer, 0, () -> SmithingHammers.wear(player, EquipmentSlot.MAINHAND)) == 1, "forging wears the hammer");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMeleeHitAndSkillWearAreReducedOnce(GameTestHelper helper) {
        ServerPlayer player = TestSupport.armedPlayer(helper);
        ItemStack sword = hold(player, new ItemStack(Items.IRON_SWORD));
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        assertSpared(helper, player, sword, "a sword hit", () -> sword.postHurtEnemy(zombie, player));

        SkillService.learn(player, SANCHO_LINK);
        player.setData(ModAttachments.MANA, 1000f);
        int points = SkillService.definition(player, SANCHO_LINK).orElseThrow().weaponWear();
        // Each of the points rolls once: counted on a copy of the same random source, taken as the wear starts.
        RandomSource rolls = RandomSource.create(seed(0));
        int expected = 0;
        for (int i = 0; i < points; i++) {
            expected += rolls.nextInt(100) >= TOP ? 1 : 0;
        }
        helper.assertTrue(expected < points, "the seed spares at least one point");
        int lost = wear(player, sword, 0, () -> helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.SUCCESS, "the cast succeeds"));
        helper.assertTrue(lost == expected, "the skill wears " + expected + " of " + points + ", lost " + lost);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void bowsAndCrossbowsAreCovered(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
        ItemStack bow = hold(player, new ItemStack(Items.BOW));
        assertSpared(helper, player, bow, "a bow shot", () -> bow.releaseUsing(helper.getLevel(), player, bow.getUseDuration(player) - 20));
        ItemStack crossbow = hold(player, new ItemStack(Items.CROSSBOW));
        assertSpared(helper, player, crossbow, "a crossbow shot", () -> {
            crossbow.releaseUsing(helper.getLevel(), player, 0);
            helper.assertTrue(CrossbowItem.isCharged(crossbow), "the crossbow is loaded");
            crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        });
        helper.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(player.blockPosition()).inflate(8), arrow -> arrow.getOwner() == player)
                .forEach(AbstractArrow::discard);
        helper.succeed();
    }

    /** A fake player whose shield can take a blow directly (they are immune to real damage). */
    private static final class Blocker extends FakePlayer {
        Blocker(GameTestHelper helper) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "mitofus-block"));
        }

        void block(ItemStack shield, float damage) {
            setItemInHand(InteractionHand.OFF_HAND, shield);
            startUsingItem(InteractionHand.OFF_HAND);
            hurtCurrentlyUsedShield(damage);
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void armorAndShieldsAreCovered(GameTestHelper helper) {
        Blocker player = new Blocker(helper);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        assertSpared(helper, player, chest, "a chestplate", () -> CommonHooks.onArmorHurt(player.damageSources().generic(),
                new EquipmentSlot[]{EquipmentSlot.CHEST}, 1, player));

        // A blow of 3 takes 4 points from a shield; each rolls on its own.
        ItemStack shield = new ItemStack(Items.SHIELD);
        earn(player, 24);
        helper.assertTrue(wear(player, shield, 0, () -> player.block(shield, 3f)) == 4, "a block wears 4 below level 25");
        earn(player, 100);
        int lost = wear(player, shield, 0, () -> player.block(shield, 3f));
        helper.assertTrue(lost < 4, "the perk spares part of a block, lost " + lost);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unbreakingAddsToThePerk(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 100);
        var unbreaking = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
        ItemStack plain = new ItemStack(Items.NETHERITE_SWORD);
        ItemStack enchanted = new ItemStack(Items.NETHERITE_SWORD);
        enchanted.enchant(unbreaking, 3);
        ItemStack pickaxe = new ItemStack(Items.NETHERITE_PICKAXE);
        pickaxe.enchant(unbreaking, 3);
        // 2000 points at once, each rolled apart: 65 %, 25 % x 65 % and 25 %. The margins are over six standard deviations.
        player.getRandom().setSeed(459);
        for (ItemStack stack : List.of(plain, enchanted, pickaxe)) {
            stack.hurtAndBreak(2000, player, EquipmentSlot.MAINHAND);
        }
        helper.assertTrue(Math.abs(plain.getDamageValue() - 1300) < 140, "the perk alone: " + plain.getDamageValue());
        helper.assertTrue(Math.abs(enchanted.getDamageValue() - 325) < 110, "with Unbreaking III: " + enchanted.getDamageValue());
        helper.assertTrue(Math.abs(pickaxe.getDamageValue() - 500) < 125, "Unbreaking III on a tool, as always: " + pickaxe.getDamageValue());
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void gearStillBreaksOnItsLastPoint(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 100);
        ItemStack sword = hold(player, new ItemStack(Items.IRON_SWORD));
        sword.setDamageValue(sword.getMaxDamage() - 1);
        helper.assertTrue(hit(player, sword, 0) == 0 && !sword.isEmpty(), "a spared point keeps it");
        player.getRandom().setSeed(seed(TOP));
        sword.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the next one breaks it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void othersAndCreativeAreUntouched(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 100);
        player.setGameMode(GameType.CREATIVE);
        helper.assertTrue(hit(player, new ItemStack(Items.IRON_SWORD), TOP) == 0, "creative wears nothing");
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        for (int i = 0; i < 50; i++) {
            sword.hurtAndBreak(1, zombie, EquipmentSlot.MAINHAND);
        }
        helper.assertTrue(sword.getDamageValue() == 50, "a mob's sword wears as always");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesThePerkAndABrokenFileKeepsIt(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        earn(player, 25);
        helper.assertTrue(JobPerkBalance.blacksmith().equals(JobPerkBalance.DEFAULT), "the shipped file is in force");
        try {
            BalanceReloadTests.reload(helper, withFirstPercent(helper, 20));
            assertPercent(helper, player, 20, "after a reload");
            BalanceReloadTests.reload(helper, withFirstPercent(helper, 100));
            assertPercent(helper, player, 20, "after a broken file");

            RegistryAccess access = helper.getLevel().registryAccess();
            CompoundTag sent = ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, access));
            ReloadableDefinitions.receive(sent, access);
            helper.assertTrue(DefinitionOverlay.of(true, ModDatapackRegistries.JOB_PERK).orElseThrow().get(JobPerkBalance.BLACKSMITH)
                    .equals(JobPerkBalance.blacksmith()), "the client shows what the server uses");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> withFirstPercent(GameTestHelper helper, int percent) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = BalanceReloadTests.shipped(helper);
        Map<ResourceLocation, JsonElement> perks = new HashMap<>(files.get(ModDatapackRegistries.JOB_PERK));
        JsonElement json = perks.get(JobPerkBalance.BLACKSMITH).deepCopy();
        JsonArray tiers = json.getAsJsonObject().getAsJsonArray("slower_wear");
        tiers.get(0).getAsJsonObject().addProperty("percent", percent);
        perks.put(JobPerkBalance.BLACKSMITH, json);
        files.put(ModDatapackRegistries.JOB_PERK, perks);
        return files;
    }
}
