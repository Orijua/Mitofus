package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.debug.DebugGear;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.equipment.AppraisalRules;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.EquipLock;
import com.orijua.mitofus.feature.equipment.EquipRequirements;
import com.orijua.mitofus.feature.equipment.EquipmentEvents;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.skill.SkillService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Gear above the player's level: it cannot be fought with or worn, it is never lost, and everything else stays free. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class EquipLockTests {
    private static final EquipLevelBalance L = EquipLevelBalance.DEFAULT;

    private EquipLockTests() {
    }

    private static void defaults(Runnable body) {
        EquipLevelBalance.withOverride(L, () -> TradeBalance.withOverride(TradeBalance.DEFAULT, body));
    }

    private static ItemStack rated(Item item, ItemRating rating) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.ITEM_RATING, rating);
        return stack;
    }

    private static ServerPlayer playerAt(GameTestHelper helper, int level) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, level);
        return player;
    }

    /** The end of a player's tick on the server, where the lock acts (a fake player does not tick by itself). */
    private static void tick(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    /** A real right click with what the main hand holds. */
    private static void rightClick(ServerPlayer player) {
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void rightClickBlock(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
    }

    /** Whether the player can hit with {@code weapon}. The target is never added to the world. */
    private static boolean canHit(ServerPlayer player, ItemStack weapon) {
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        return !NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, EntityType.ZOMBIE.create(player.level()))).isCanceled();
    }

    /** Whether a right click makes the player start drawing, throwing or blocking with {@code stack}. */
    private static boolean startsUsing(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        rightClick(player);
        boolean using = player.isUsingItem();
        player.stopUsingItem();
        return using;
    }

    private static <T extends Entity> List<T> near(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6));
    }

    /** How many of {@code item} the player has anywhere: main inventory, armor, off hand. */
    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static void fill(ServerPlayer player) {
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    private static boolean hasLine(List<Component> lines, String key, Object... args) {
        return lines.stream().anyMatch(line -> isLine(line, key, args));
    }

    private static boolean isLine(Component line, String key, Object... args) {
        if (line.getContents() instanceof TranslatableContents contents && contents.getKey().equals(key)
                && (args.length == 0 || List.of(contents.getArgs()).equals(List.of(args)))) {
            return true;
        }
        return line.getSiblings().stream().anyMatch(sibling -> isLine(sibling, key, args));
    }

    private static List<Component> tooltip(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), player, TooltipFlag.NORMAL);
    }

    // ---- Weapons and shields ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aRatedBowTridentOrShieldWorksOnlyFromItsLevel(GameTestHelper helper) {
        defaults(() -> {
            for (Item item : List.of(Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.SHIELD)) {
                ItemStack stack = rated(item, ItemRating.RARE); // other material 5 + rare 2 = 7
                ServerPlayer player = playerAt(helper, 6);
                player.getInventory().setItem(20, new ItemStack(Items.ARROW, 8));
                helper.assertFalse(startsUsing(player, stack), item + ": level 6 cannot use it");
                helper.assertTrue(player.getMainHandItem() == stack, item + ": but it stays in the hand");
                player.startUsingItem(InteractionHand.MAIN_HAND);
                helper.assertFalse(player.isUsingItem(), item + ": nor by a use that is not a click");
                TestSupport.characterLevel(player, 7);
                helper.assertTrue(startsUsing(player, stack), item + ": level 7 can");
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLoadedCrossbowDoesNotShootBelowItsLevel(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 4);
            ItemStack crossbow = rated(Items.CROSSBOW, ItemRating.COMMON);
            crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
            player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
            rightClick(player);
            helper.assertTrue(CrossbowItem.isCharged(crossbow), "level 4: it stays loaded");
            helper.assertTrue(near(helper, AbstractArrow.class).isEmpty(), "and no arrow flies");
            TestSupport.characterLevel(player, 5);
            rightClick(player);
            helper.assertFalse(CrossbowItem.isCharged(crossbow), "level 5: it shoots");
            List<AbstractArrow> arrows = near(helper, AbstractArrow.class);
            helper.assertTrue(arrows.size() == 1, "one arrow: " + arrows.size());
            arrows.forEach(Entity::discard);
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aShieldThatStopsBeingAllowedIsLowered(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 5);
            ItemStack shield = rated(Items.SHIELD, ItemRating.LEGENDARY); // 25, but 5 while unappraised
            AppraisalService.markUnappraised(shield, RandomSource.create(1));
            player.setItemInHand(InteractionHand.OFF_HAND, shield);
            player.startUsingItem(InteractionHand.OFF_HAND);
            tick(player);
            helper.assertTrue(player.isUsingItem(), "unappraised, it can be raised at level 5");
            AppraisalService.appraiseFully(shield);
            tick(player);
            helper.assertFalse(player.isUsingItem(), "appraised as Legendary, it is lowered at once");
            helper.assertTrue(player.getOffhandItem() == shield, "and stays in the hand");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void hitsAndSkillsStayRefusedBelowTheLevel(GameTestHelper helper) {
        defaults(() -> {
            ItemStack sword = rated(Items.IRON_SWORD, ItemRating.RARE);
            ServerPlayer player = playerAt(helper, 6);
            helper.assertFalse(canHit(player, sword), "level 6 cannot hit with a level 7 sword");
            TestSupport.characterLevel(player, 7);
            helper.assertTrue(canHit(player, sword), "level 7 can");

            var skill = Mitofus.id("heavy_strike");
            player.setData(com.orijua.mitofus.core.registry.ModAttachments.PLAYER_SKILLS, SkillService.get(player).learn(skill).withSlot(0, Optional.of(skill)));
            TestSupport.characterLevel(player, 6);
            helper.assertTrue(SkillService.use(player, 0) == SkillService.Result.REQUIREMENTS_UNMET, "nor use a skill with it");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theRefusalNamesTheLevelOrTheAttributes(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            helper.assertTrue(isLine(EquipLock.refusal(player, rated(Items.BOW, ItemRating.RARE)), "message.mitofus.level_unmet", 7), "it says level 7");
            ItemStack strong = rated(Items.WOODEN_SWORD, ItemRating.COMMON);
            strong.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of(StatType.STRENGTH, 500)));
            int strength = stat(player, StatType.STRENGTH);
            helper.assertTrue(isLine(EquipLock.refusal(player, strong), MISSING, StatType.STRENGTH.displayName(), strength, 500, 500 - strength),
                    "only the strength is missing: how much of it");

            ItemStack demanding = rated(Items.IRON_SWORD, ItemRating.COMMON); // level 5
            demanding.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of(StatType.DEXTERITY, 500, StatType.AGILITY, 500)));
            helper.assertTrue(isLine(EquipLock.refusal(player, demanding), "message.mitofus.level_unmet", 5), "the level comes before any attribute");
            TestSupport.characterLevel(player, 5);
            int agility = stat(player, StatType.AGILITY);
            helper.assertTrue(isLine(EquipLock.refusal(player, demanding), MISSING, StatType.AGILITY.displayName(), agility, 500, 500 - agility),
                    "then the first attribute in the usual order");
            helper.assertTrue(isLine(EquipLock.refusal(player, new ItemStack(Items.STICK)), "message.mitofus.requirements_unmet"),
                    "nothing to name: the general text");
        });
        helper.succeed();
    }

    private static final String MISSING = "tooltip.mitofus.requirement_missing.many";

    private static int stat(ServerPlayer player, StatType stat) {
        return ProgressionService.effectiveStats(player).get(stat);
    }

    /** A player who keeps the messages shown to them. */
    private static ServerPlayer listener(GameTestHelper helper, List<Component> shown) {
        ServerPlayer player = new net.neoforged.neoforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mitofus-listener")) {
            @Override
            public void displayClientMessage(Component message, boolean overlay) {
                shown.add(message);
            }
        };
        TestSupport.characterLevel(player, 5);
        return player;
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 120)
    public static void aChangingAttributeDoesNotRepeatTheRefusalSooner(GameTestHelper helper) {
        List<Component> shown = new java.util.ArrayList<>();
        ServerPlayer player = listener(helper, shown);
        ItemStack sword = new ItemStack(Items.WOODEN_SWORD);
        sword.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of(StatType.STRENGTH, 500)));
        for (int strength = 0; strength < 5; strength++) {
            ProgressionService.set(player, ProgressionService.get(player).with(StatType.STRENGTH, strength));
            helper.assertFalse(canHit(player, sword), "refused with " + strength);
        }
        helper.assertTrue(shown.size() == 1, "one message while the strength changes: " + shown);

        ItemStack quick = new ItemStack(Items.WOODEN_SWORD);
        quick.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of(StatType.AGILITY, 500)));
        helper.assertFalse(canHit(player, quick), "another sword, refused for another attribute");
        helper.assertTrue(shown.size() == 2 && shown.get(1).equals(EquipLock.refusal(player, quick)), "a new reason is said: " + shown);
        helper.runAfterDelay(45, () -> {
            helper.assertFalse(canHit(player, quick), "still refused");
            helper.assertTrue(shown.size() == 3, "the same reason is said again after a while: " + shown);
            helper.succeed();
        });
    }

    /** The rows say "met" exactly when the real check does, below, at and above each limit, in any mix. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theRowsAgreeWithTheRealCheck(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            int base = stat(player, StatType.STRENGTH);
            ItemStack sword = rated(Items.IRON_SWORD, ItemRating.RARE); // level 7
            sword.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1,
                    Map.of(StatType.STRENGTH, base + 5, StatType.DEXTERITY, stat(player, StatType.DEXTERITY) + 5)));
            for (int level : new int[]{6, 7, 8}) {
                for (int strength : new int[]{4, 5, 6}) {
                    for (int dexterity : new int[]{4, 5, 6}) {
                        TestSupport.characterLevel(player, level);
                        ProgressionService.set(player, ProgressionService.get(player).with(StatType.STRENGTH, strength).with(StatType.DEXTERITY, dexterity));
                        String who = level + "/" + strength + "/" + dexterity;
                        List<Component> lines = tooltip(helper, player, sword);
                        long missing = lines.stream().filter(line -> isLine(line, "tooltip.mitofus.requirement_missing.one")).count();
                        long met = lines.stream().filter(line -> isLine(line, "tooltip.mitofus.requirement_met")).count();
                        long expected = (level < 7 ? 1 : 0) + (strength < 5 ? 1 : 0) + (dexterity < 5 ? 1 : 0);
                        helper.assertTrue(missing == expected && met == 3 - expected, who + ": " + missing + " missing and " + met + " met");
                        helper.assertTrue(EquipmentEvents.meetsRequirements(player, sword) == (missing == 0), who + ": as the real check");
                        helper.assertTrue(hasLine(lines, "tooltip.mitofus.cannot_use") == (missing > 0), who + ": and as the warning");
                    }
                }
            }
        });
        helper.succeed();
    }

    /** A worn piece that gives strength and asks for it: its row never counts what it gives, worn or not. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theRowOfAWornPieceLeavesOutItsOwnBonus(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 15);
            int base = stat(player, StatType.STRENGTH);
            ItemStack plate = DebugGear.armor(StatType.STRENGTH, 10); // level 15
            for (int needed : new int[]{base, base + 1}) {
                plate.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of(StatType.STRENGTH, needed)));
                String key = needed == base ? "tooltip.mitofus.requirement_met" : "tooltip.mitofus.requirement_missing.one";
                Object[] row = needed == base ? new Object[]{StatType.STRENGTH.displayName(), base, needed}
                        : new Object[]{StatType.STRENGTH.displayName(), base, needed, 1};
                player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                helper.assertTrue(hasLine(tooltip(helper, player, plate), key, row), "in the bag, asking for " + needed);
                player.setItemSlot(EquipmentSlot.CHEST, plate);
                helper.assertTrue(stat(player, StatType.STRENGTH) == (needed == base ? base + 10 : base), "the bonus is on only if met");
                helper.assertTrue(hasLine(tooltip(helper, player, plate), key, row), "the same row once worn, asking for " + needed);
                helper.assertTrue(EquipmentEvents.meetsRequirements(player, plate) == (needed == base), "as the real check");
            }
        });
        helper.succeed();
    }

    /** Hidden attributes of an unappraised piece change neither its tooltip nor its refusal. */
    @GameTest(template = TestSupport.EMPTY)
    public static void hiddenRequirementsDoNotShowInTheRowsNorTheRefusal(GameTestHelper helper) {
        defaults(() -> {
            for (int level : new int[]{4, 5}) {
                ServerPlayer player = playerAt(helper, level);
                List<List<Component>> tooltips = new java.util.ArrayList<>();
                List<Component> refusals = new java.util.ArrayList<>();
                for (Map<StatType, Integer> hidden : List.of(Map.<StatType, Integer>of(), Map.of(StatType.STRENGTH, 500),
                        Map.of(StatType.AGILITY, 1, StatType.DEXTERITY, 900))) {
                    ItemStack sword = rated(Items.IRON_SWORD, hidden.isEmpty() ? ItemRating.COMMON : ItemRating.EPIC);
                    sword.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, hidden));
                    AppraisalService.markUnappraised(sword, RandomSource.create(1));
                    tooltips.add(tooltip(helper, player, sword));
                    refusals.add(EquipLock.refusal(player, sword));
                }
                helper.assertTrue(tooltips.stream().distinct().count() == 1, "level " + level + ": the same tooltip: " + tooltips);
                helper.assertTrue(refusals.stream().distinct().count() == 1, "level " + level + ": the same refusal: " + refusals);
            }
        });
        helper.succeed();
    }

    // ---- Unrated weapons ----

    /** Written out on purpose: this is the approved list, and the tag is what the test checks. */
    private static final Map<Item, Integer> VANILLA_WEAPONS = Map.ofEntries(
            Map.entry(Items.WOODEN_SWORD, 1), Map.entry(Items.WOODEN_AXE, 1), Map.entry(Items.GOLDEN_SWORD, 1), Map.entry(Items.GOLDEN_AXE, 1),
            Map.entry(Items.STONE_SWORD, 3), Map.entry(Items.STONE_AXE, 3), Map.entry(Items.IRON_SWORD, 5), Map.entry(Items.IRON_AXE, 5),
            Map.entry(Items.DIAMOND_SWORD, 15), Map.entry(Items.DIAMOND_AXE, 15), Map.entry(Items.NETHERITE_SWORD, 25), Map.entry(Items.NETHERITE_AXE, 25),
            Map.entry(Items.BOW, 5), Map.entry(Items.CROSSBOW, 5), Map.entry(Items.TRIDENT, 5), Map.entry(Items.MACE, 5));

    @GameTest(template = TestSupport.EMPTY)
    public static void eachUnratedVanillaWeaponAsksForItsMaterialLevel(GameTestHelper helper) {
        defaults(() -> {
            long tagged = BuiltInRegistries.ITEM.stream().filter(item -> new ItemStack(item).is(EquipLevels.LEVEL_LOCKED_WEAPONS)).count();
            helper.assertTrue(tagged == VANILLA_WEAPONS.size(), "the tag holds the approved weapons and no other: " + tagged);
            VANILLA_WEAPONS.forEach((item, level) -> {
                ServerPlayer player = playerAt(helper, level);
                player.getInventory().setItem(20, new ItemStack(Items.ARROW, 8));
                ItemStack weapon = new ItemStack(item);
                boolean aimed = item == Items.BOW || item == Items.CROSSBOW || item == Items.TRIDENT;
                helper.assertTrue(canHit(player, weapon), item + " hits at level " + level);
                helper.assertTrue(!aimed || startsUsing(player, weapon), item + " shoots at level " + level);
                helper.assertTrue(TestSupport.asksFor(tooltip(helper, player, weapon), "tooltip.mitofus.requirement_level", level), item + ": the tooltip says level " + level);
                if (level > 1) {
                    TestSupport.characterLevel(player, level - 1);
                    helper.assertFalse(canHit(player, weapon), item + " does not hit at level " + (level - 1));
                    helper.assertFalse(aimed && startsUsing(player, weapon), item + " does not shoot at level " + (level - 1));
                    helper.assertTrue(hasLine(tooltip(helper, player, weapon), item instanceof net.minecraft.world.item.AxeItem
                            ? "tooltip.mitofus.cannot_fight" : "tooltip.mitofus.cannot_use"), item + ": the tooltip says it cannot be used");
                }
                helper.assertTrue(ItemStack.matches(weapon, new ItemStack(item)), item + ": nothing is written on it");
                helper.assertTrue(TradeGoods.refusal(weapon).equals(Optional.of(TradeRules.Refusal.UNRATED)), item + ": it still cannot be sold");
            });
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void unratedArmorShieldsToolsAndNamedWeaponsStayFree(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            for (Item tool : List.of(Items.NETHERITE_PICKAXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.SHEARS,
                    ModItems.GUADALETE_SWORD.get(), ModItems.WOLFRAM_SWORD.get(), ModItems.WATCHTOWER_CROSSBOW.get())) {
                helper.assertTrue(canHit(player, new ItemStack(tool)), tool + " hits at level 1");
                helper.assertFalse(hasLine(tooltip(helper, player, new ItemStack(tool)), "tooltip.mitofus.requires"), tool + " shows no level");
            }
            player.getInventory().setItem(20, new ItemStack(Items.ARROW, 8));
            helper.assertTrue(startsUsing(player, new ItemStack(ModItems.WATCHTOWER_CROSSBOW.get())), "a named crossbow loads");
            helper.assertTrue(startsUsing(player, new ItemStack(Items.SHIELD)), "a plain shield goes up");
            ItemStack plate = new ItemStack(Items.NETHERITE_CHESTPLATE);
            player.setItemInHand(InteractionHand.MAIN_HAND, plate.copy());
            rightClick(player);
            tick(player);
            helper.assertTrue(ItemStack.matches(player.getItemBySlot(EquipmentSlot.CHEST), plate), "plain netherite armor stays on");
        });
        helper.succeed();
    }

    // ---- Armor ----

    /** A Rare iron chestplate: level 7. */
    private static ItemStack plate() {
        return rated(Items.IRON_CHESTPLATE, ItemRating.RARE);
    }

    private static void assertReturned(GameTestHelper helper, ServerPlayer player, String how) {
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), how + ": it is not worn");
        helper.assertTrue(player.getInventory().items.stream().filter(stack -> ItemStack.matches(stack, plate())).count() == 1
                && count(player, Items.IRON_CHESTPLATE) == 1, how + ": it is in the inventory, once and unchanged");
        helper.assertTrue(near(helper, ItemEntity.class).isEmpty(), how + ": nothing on the ground");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void armorAboveTheLevelGoesBackHoweverItIsPutOn(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 6);
            player.setItemSlot(EquipmentSlot.CHEST, plate());
            tick(player);
            assertReturned(helper, player, "by hand");

            player = playerAt(helper, 6);
            ItemStack clicked = plate();
            player.setItemInHand(InteractionHand.MAIN_HAND, clicked);
            rightClick(player);
            helper.assertTrue(player.getMainHandItem() == clicked, "right click: it never leaves the hand");
            assertReturned(helper, player, "right click");

            TestSupport.characterLevel(player, 7);
            rightClick(player);
            tick(player);
            helper.assertTrue(ItemStack.matches(player.getItemBySlot(EquipmentSlot.CHEST), plate()), "level 7 wears it");
            helper.assertTrue(count(player, Items.IRON_CHESTPLATE) == 1, "and there is one");
        });
        helper.succeed();
    }

    /** With a player that is in the world for the length of the test and ticks as in the game: a dispenser, a command and a login. */
    @GameTest(template = TestSupport.EMPTY)
    public static void armorFromADispenserACommandOrALoginGoesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        try {
            level.addNewPlayer(player);
            defaults(() -> {
                TestSupport.characterLevel(player, 6);
                player.getInventory().clearContent();
                Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 2)));
                player.moveTo(at.x, at.y, at.z);

                BlockPos dispenser = new BlockPos(1, 1, 1);
                helper.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH));
                BlockPos absolute = helper.absolutePos(dispenser);
                BlockSource source = new BlockSource(level, absolute, level.getBlockState(absolute), (DispenserBlockEntity) level.getBlockEntity(absolute));
                helper.assertTrue(ArmorItem.dispenseArmor(source, plate()), "the dispenser puts it on");
                helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "worn for an instant");
                player.doTick();
                assertReturned(helper, player, "dispenser");

                player.getInventory().clearContent();
                level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                        "item replace entity " + player.getUUID() + " armor.chest with minecraft:iron_chestplate[mitofus:item_rating=\"rare\"]");
                helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the command puts it on");
                player.doTick();
                assertReturned(helper, player, "command");

                // Already worn when the update arrives: it comes from the save, with nobody putting it on.
                player.getInventory().clearContent();
                player.getInventory().armor.set(EquipmentSlot.CHEST.getIndex(), plate());
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
                player.doTick();
                assertReturned(helper, player, "login");
            });
        } finally {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void withAFullInventoryArmorStaysOnWithoutBonusesUntilASlotIsFree(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 6);
            fill(player);
            ItemStack worn = plate();
            worn.set(ModDataComponents.ENHANCEMENT, 5);
            ItemStack before = worn.copy();
            ItemStack boots = rated(Items.IRON_BOOTS, ItemRating.RARE);
            player.setItemSlot(EquipmentSlot.CHEST, worn);
            player.setItemSlot(EquipmentSlot.FEET, boots);
            com.orijua.mitofus.feature.progression.ProgressionService.refreshEffects(player);
            for (boolean creative : new boolean[]{false, true}) {
                player.getAbilities().instabuild = creative; // adding to a full creative inventory would destroy the piece
                for (int i = 0; i < 3; i++) {
                    tick(player);
                }
                helper.assertTrue(ItemStack.matches(player.getItemBySlot(EquipmentSlot.CHEST), before), "it stays on, creative " + creative);
            }
            player.getAbilities().instabuild = false;
            helper.assertTrue(player.getAttribute(Attributes.ARMOR).getModifier(Mitofus.id("equip_chest_enhancement")) == null, "without its bonuses");
            helper.assertTrue(count(player, Items.COBBLESTONE) == 64 * Inventory.INVENTORY_SIZE, "the inventory is untouched");
            helper.assertTrue(near(helper, ItemEntity.class).isEmpty(), "nothing is dropped");

            player.getInventory().setItem(17, ItemStack.EMPTY);
            tick(player);
            // One slot for two pieces: one moves, the other waits its turn.
            int stillWorn = (player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 0 : 1) + (player.getItemBySlot(EquipmentSlot.FEET).isEmpty() ? 0 : 1);
            helper.assertTrue(stillWorn == 1 && !player.getInventory().getItem(17).isEmpty(), "one piece takes the free slot");
            player.getInventory().setItem(3, ItemStack.EMPTY);
            tick(player);
            tick(player);
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && player.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "then the other");
            helper.assertTrue(player.getInventory().items.stream().anyMatch(stack -> ItemStack.matches(stack, before)), "the chestplate is unchanged");
            helper.assertTrue(count(player, Items.IRON_CHESTPLATE) == 1 && count(player, Items.IRON_BOOTS) == 1
                    && count(player, Items.COBBLESTONE) == 64 * (Inventory.INVENTORY_SIZE - 2), "one of each, and the rest untouched");
            helper.assertTrue(near(helper, ItemEntity.class).isEmpty(), "still nothing on the ground");
        });
        helper.succeed();
    }

    /** The slot of a lifted stack looks free, but the stack needs it back: taking it would send that stack to the ground. */
    @GameTest(template = TestSupport.EMPTY)
    public static void returnedArmorLeavesRoomForTheCursorAndTheCraftingGrid(GameTestHelper helper) {
        defaults(() -> {
            for (boolean onCursor : new boolean[]{true, false}) {
                String where = onCursor ? "cursor" : "crafting grid";
                ServerPlayer player = playerAt(helper, 6);
                fill(player);
                player.setItemSlot(EquipmentSlot.CHEST, plate());
                ItemStack lifted = player.getInventory().removeItemNoUpdate(5);
                if (onCursor) {
                    player.inventoryMenu.setCarried(lifted);
                } else {
                    player.inventoryMenu.getCraftSlots().setItem(0, lifted);
                }
                tick(player);
                helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), where + ": the only slot belongs to the lifted stack");
                player.getInventory().setItem(8, ItemStack.EMPTY);
                tick(player);
                helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), where + ": with a second one the armor moves");
                player.getInventory().placeItemBackInInventory(onCursor ? player.inventoryMenu.getCarried() : player.inventoryMenu.getCraftSlots().removeItemNoUpdate(0));
                helper.assertTrue(count(player, Items.COBBLESTONE) == 64 * (Inventory.INVENTORY_SIZE - 1) && count(player, Items.IRON_CHESTPLATE) == 1,
                        where + ": and the lifted stack fits back");
                helper.assertTrue(near(helper, ItemEntity.class).isEmpty(), where + ": nothing on the ground");
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLockedAxeDoesNotHurtAMobButBreaksABoat(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 2));
            player.attack(zombie);
            helper.assertTrue(zombie.getHealth() == zombie.getMaxHealth(), "level 1: the zombie takes nothing");
            for (EntityType<?> object : List.of(EntityType.BOAT, EntityType.MINECART, EntityType.PAINTING, EntityType.ITEM_FRAME, EntityType.ARMOR_STAND)) {
                Entity target = object.create(helper.getLevel());
                helper.assertFalse(NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, target)).isCanceled(), object + " can be broken");
            }
            TestSupport.characterLevel(player, 5);
            player.attack(zombie);
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "level 5: it does");
            zombie.discard();
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theTooltipSaysWhatEachKindOfPieceCannotDo(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            Map.of(Items.IRON_SWORD, "use", Items.BOW, "use", Items.TRIDENT, "use", Items.SHIELD, "use", Items.MACE, "use",
                    Items.SHEARS, "fight", Items.FISHING_ROD, "fight", Items.FLINT_AND_STEEL, "fight",
                    Items.IRON_BOOTS, "wear", Items.ELYTRA, "wear").forEach((item, what) -> helper.assertTrue(
                    hasLine(tooltip(helper, player, rated(item, ItemRating.COMMON)), "tooltip.mitofus.cannot_" + what), item + ": cannot " + what));
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void armorWithOnlyItsAttributesUnmetStaysOnWithoutBonuses(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 7);
            ItemStack worn = plate();
            worn.set(ModDataComponents.ENHANCEMENT, 5);
            worn.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of(StatType.STRENGTH, 500)));
            player.setItemSlot(EquipmentSlot.CHEST, worn);
            com.orijua.mitofus.feature.progression.ProgressionService.refreshEffects(player);
            tick(player);
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST) == worn, "it stays on");
            helper.assertTrue(player.getAttribute(Attributes.ARMOR).getModifier(Mitofus.id("equip_chest_enhancement")) == null, "without its bonuses");
            helper.assertTrue(hasLine(tooltip(helper, player, worn), "tooltip.mitofus.bonuses_inactive"), "the tooltip says the bonuses are off");
            worn.set(ModDataComponents.REQUIREMENTS, new EquipRequirements(1, Map.of()));
            com.orijua.mitofus.feature.progression.ProgressionService.refreshEffects(player);
            helper.assertTrue(player.getAttribute(Attributes.ARMOR).getModifier(Mitofus.id("equip_chest_enhancement")) != null, "with them met, the bonuses are on");
            TestSupport.characterLevel(player, 6);
            helper.assertTrue(hasLine(tooltip(helper, player, worn), "tooltip.mitofus.cannot_wear"), "below the level, that it cannot be worn");
        });
        helper.succeed();
    }

    // ---- What stays free ----

    @GameTest(template = TestSupport.EMPTY)
    public static void ratedToolsKeepWorkingBelowTheirLevel(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            BlockPos ground = new BlockPos(1, 0, 1);

            player.setItemInHand(InteractionHand.MAIN_HAND, rated(Items.IRON_PICKAXE, ItemRating.MYTHIC));
            helper.setBlock(ground, Blocks.STONE);
            player.gameMode.destroyBlock(helper.absolutePos(ground));
            helper.assertBlockPresent(Blocks.AIR, ground);
            helper.assertFalse(canHit(player, player.getMainHandItem()), "but the pickaxe does not hit");
            helper.assertTrue(hasLine(tooltip(helper, player, player.getMainHandItem()), "tooltip.mitofus.cannot_fight"), "and says so");

            useOn(helper, player, Items.IRON_AXE, ground, Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG);
            useOn(helper, player, Items.IRON_HOE, ground, Blocks.DIRT, Blocks.FARMLAND);
            useOn(helper, player, Items.IRON_SHOVEL, ground, Blocks.GRASS_BLOCK, Blocks.DIRT_PATH);

            helper.setBlock(ground, Blocks.NETHERRACK);
            player.setItemInHand(InteractionHand.MAIN_HAND, rated(Items.FLINT_AND_STEEL, ItemRating.MYTHIC));
            rightClickBlock(helper, player, ground);
            helper.assertBlockPresent(Blocks.FIRE, ground.above());
            helper.setBlock(ground.above(), Blocks.AIR);

            Sheep sheep = helper.spawn(EntityType.SHEEP, new BlockPos(1, 1, 2));
            player.setItemInHand(InteractionHand.MAIN_HAND, rated(Items.SHEARS, ItemRating.MYTHIC));
            player.interactOn(sheep, InteractionHand.MAIN_HAND);
            helper.assertTrue(sheep.isSheared(), "the shears shear");
            sheep.discard();
            near(helper, ItemEntity.class).forEach(Entity::discard);

            player.setItemInHand(InteractionHand.MAIN_HAND, rated(Items.FISHING_ROD, ItemRating.MYTHIC));
            rightClick(player);
            helper.assertTrue(player.fishing != null, "the rod casts");
            player.fishing.discard();
        });
        helper.succeed();
    }

    private static void useOn(GameTestHelper helper, ServerPlayer player, Item tool, BlockPos pos, Block from, Block to) {
        helper.setBlock(pos, from);
        player.setItemInHand(InteractionHand.MAIN_HAND, rated(tool, ItemRating.MYTHIC));
        rightClickBlock(helper, player, pos);
        helper.assertBlockPresent(to, pos);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBlockedPieceCanBeStoredDroppedPickedUpAndSold(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 1);
            SimpleContainer chest = new SimpleContainer(27);
            ChestMenu menu = ChestMenu.threeRows(1, player.getInventory(), chest);
            player.getInventory().setItem(9, plate());
            menu.quickMoveStack(player, 27); // the first slot after the chest's: inventory slot 9
            helper.assertTrue(chest.countItem(Items.IRON_CHESTPLATE) == 1 && count(player, Items.IRON_CHESTPLATE) == 0, "stored in a chest");
            menu.quickMoveStack(player, 0);
            helper.assertTrue(count(player, Items.IRON_CHESTPLATE) == 1, "and taken back");

            int slot = player.getInventory().findSlotMatchingItem(plate());
            ItemEntity dropped = player.drop(player.getInventory().removeItemNoUpdate(slot), false);
            helper.assertTrue(dropped != null && count(player, Items.IRON_CHESTPLATE) == 0, "dropped");
            ServerPlayer other = playerAt(helper, 1);
            dropped.setNoPickUpDelay();
            dropped.playerTouch(other);
            helper.assertTrue(count(other, Items.IRON_CHESTPLATE) == 1, "given to another player");
            dropped.discard();

            int held = other.getInventory().findSlotMatchingItem(plate());
            long price = TradeGoods.price(plate(), TradeSaturation.EMPTY, 0, TradeBalance.DEFAULT);
            TradeService.Outcome outcome = TradeService.sell(other, held, 0);
            helper.assertTrue(outcome.result() == TradeService.Result.SOLD && outcome.paid() == price, "sold at its price: " + outcome);
        });
        helper.succeed();
    }

    // ---- Appraisal ----

    @GameTest(template = TestSupport.EMPTY)
    public static void anUnappraisedPieceWarnsThatItsLevelMayRiseWhateverItIs(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = playerAt(helper, 5);
            List<List<Component>> tooltips = new java.util.ArrayList<>();
            for (ItemRating rating : List.of(ItemRating.COMMON, ItemRating.RARE, ItemRating.MYTHIC)) {
                ItemStack bow = rated(Items.BOW, rating);
                AppraisalService.markUnappraised(bow, RandomSource.create(1));
                helper.assertTrue(startsUsing(withArrows(player), bow), rating + ": it asks for the Common level");
                tooltips.add(tooltip(helper, player, bow));
            }
            helper.assertTrue(hasLine(tooltips.get(0), "tooltip.mitofus.level_may_rise"), "it warns that the level may go up");
            helper.assertTrue(tooltips.get(0).equals(tooltips.get(1)) && tooltips.get(0).equals(tooltips.get(2)), "with the same words for every rating");

            ItemStack known = rated(Items.BOW, ItemRating.RARE);
            AppraisalService.markUnappraised(known, RandomSource.create(1));
            known.set(ModDataComponents.APPRAISAL, new com.orijua.mitofus.feature.equipment.Appraisal(1, List.of(AppraisalRules.LEVEL)));
            helper.assertFalse(hasLine(tooltip(helper, player, known), "tooltip.mitofus.level_may_rise"), "once the level is revealed there is no warning");
        });
        helper.succeed();
    }

    private static ServerPlayer withArrows(ServerPlayer player) {
        player.getInventory().setItem(20, new ItemStack(Items.ARROW, 8));
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void appraisingAHeldOrWornPieceAppliesItsLevelAtOnce(GameTestHelper helper) {
        defaults(() -> {
            ServerPlayer player = withArrows(playerAt(helper, 5));
            ItemStack bow = rated(Items.BOW, ItemRating.RARE);
            AppraisalService.markUnappraised(bow, RandomSource.create(1));
            helper.assertTrue(startsUsing(player, bow), "unappraised: level 5 draws it");
            AppraisalService.appraiseFully(bow);
            helper.assertFalse(startsUsing(player, bow), "appraised as Rare: it asks for level 7");

            ItemStack worn = plate();
            AppraisalService.markUnappraised(worn, RandomSource.create(1));
            player.setItemSlot(EquipmentSlot.CHEST, worn);
            tick(player);
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST) == worn, "unappraised: level 5 wears it");
            AppraisalService.appraiseFully(worn);
            tick(player);
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && count(player, Items.IRON_CHESTPLATE) == 1,
                    "appraised as Rare: it goes back to the inventory");
        });
        helper.succeed();
    }

    // ---- Worlds ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theLockIsTheSameInEveryWorld(GameTestHelper helper) {
        for (var dimension : List.of(Level.OVERWORLD, Level.NETHER)) {
            ServerPlayer player = TestSupport.fakePlayerIn(helper.getLevel().getServer().getLevel(dimension));
            TestSupport.inWorld(helper, false, () -> assertLocked(helper, player, dimension.location().toString()));
        }
        TestSupport.inWorld(helper, true, () -> assertLocked(helper, TestSupport.fakePlayer(helper), "mitofus"));
        helper.succeed();
    }

    private static void assertLocked(GameTestHelper helper, ServerPlayer player, String world) {
        defaults(() -> {
            withArrows(player);
            TestSupport.characterLevel(player, 4);
            helper.assertFalse(canHit(player, new ItemStack(Items.IRON_SWORD)), world + ": level 4 does not hit with iron");
            helper.assertFalse(startsUsing(player, new ItemStack(Items.BOW)), world + ": nor draws a bow");
            player.setItemSlot(EquipmentSlot.CHEST, rated(Items.IRON_CHESTPLATE, ItemRating.COMMON));
            tick(player);
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), world + ": nor wears rated iron");
            TestSupport.characterLevel(player, 5);
            helper.assertTrue(canHit(player, new ItemStack(Items.IRON_SWORD)) && startsUsing(player, new ItemStack(Items.BOW)), world + ": level 5 does");
            helper.assertTrue(EquipmentEvents.meetsRequirements(player, rated(Items.IRON_CHESTPLATE, ItemRating.COMMON)), world + ": and may wear it");
        });
    }
}
