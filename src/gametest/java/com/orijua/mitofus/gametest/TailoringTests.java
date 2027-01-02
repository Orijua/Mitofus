package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.TailoringBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.equipment.DurabilityLevel;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.EquipmentEvents;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import com.orijua.mitofus.feature.tailoring.TailoringService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The tailor's own level and the first ordinary garment: what making and mending cloth pays, and what does not. Garments are made and
 * mended in the vanilla menus with the clicks a player would use.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class TailoringTests {
    private static final ResourceLocation TAILOR = Mitofus.id("tailor");
    private static final ResourceLocation FARMER = Mitofus.id("farmer");
    private static final int CRAFT_XP = 55;
    /** For every 10 points of durability restored. */
    private static final int MEND_XP = 5;
    private static final int DURABILITY = 80;
    /** The recipe, slot by slot. */
    private static final String PATTERN = "W WSWSW W";

    private TailoringTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
    }

    private static ServerPlayer tailor(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        return player;
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp(TAILOR);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    /** A crafting table with the recipe laid out for {@code times} tunics, in wools of several colors. */
    private static CraftingMenu table(ServerPlayer player, int times) {
        CraftingMenu table = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
        List<Item> wools = List.of(Items.WHITE_WOOL, Items.RED_WOOL, Items.BLACK_WOOL);
        for (int i = 0; i < PATTERN.length(); i++) {
            char part = PATTERN.charAt(i);
            if (part != ' ') {
                table.getSlot(1 + i).set(new ItemStack(part == 'S' ? Items.STRING : wools.get(i % wools.size()), times));
            }
        }
        return table;
    }

    private static boolean gridEmpty(CraftingMenu table) {
        return table.slots.subList(1, 10).stream().noneMatch(slot -> slot.hasItem());
    }

    private static void craft(GameTestHelper helper, ServerPlayer player) {
        CraftingMenu table = table(player, 1);
        table.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(table.getCarried().is(ModItems.CLOTH_TUNIC.get()) && gridEmpty(table), "a tunic is made and paid for");
    }

    private static ItemStack worn(Item item, int damage) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    private static ItemStack wornTunic(int damage) {
        return worn(ModItems.CLOTH_TUNIC.get(), damage);
    }

    private static ItemStack wool(int count) {
        return new ItemStack(Items.WHITE_WOOL, count);
    }

    private static AnvilMenu anvil(ServerPlayer player, ItemStack left, ItemStack right) {
        player.experienceLevel = 30;
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory());
        anvil.getSlot(AnvilMenu.INPUT_SLOT).set(left);
        anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(right);
        return anvil;
    }

    /** Takes the result of a vanilla anvil. */
    private static ItemStack useAnvil(GameTestHelper helper, ServerPlayer player, ItemStack left, ItemStack right, String name) {
        AnvilMenu anvil = anvil(player, left, right);
        if (name != null) {
            anvil.setItemName(name);
        }
        anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        ItemStack taken = anvil.getCarried();
        helper.assertFalse(taken.isEmpty(), "the anvil gives a result");
        return taken;
    }

    private static int repairs(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_COUNTERS).get(MilestoneGoal.counterKey(JobActivity.ITEM_REPAIRED));
    }

    private static void login(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    /** Swaps one file of the server's data as a reload would. */
    private static void reload(GameTestHelper helper, ResourceKey<?> registry, ResourceLocation id, String json) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        files.get(registry).put(id, JsonParser.parseString(json));
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anyoneIsPaidFromTheFirstGarment(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        craft(helper, player);
        helper.assertValueEqual(xp(player), CRAFT_XP, "a tunic gives XP");
        helper.assertValueEqual(ProfessionService.level(player, TAILOR).map(ProfessionLevel::level).orElse(-1), 2, "level 2");
        helper.assertValueEqual(useAnvil(helper, player, wornTunic(60), wool(1), null).getDamageValue(), 40, "mended like any armor");
        helper.assertValueEqual(xp(player), CRAFT_XP + 2 * MEND_XP, "and mending gives a little");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachGarmentPaidForIsWorthOneAward(GameTestHelper helper) {
        ServerPlayer player = tailor(helper);
        CraftingMenu preview = table(player, 1);
        helper.assertTrue(preview.getSlot(0).getItem().is(ModItems.CLOTH_TUNIC.get()), "the table offers a tunic");
        preview.clicked(1, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(preview.getSlot(0).getItem().isEmpty(), "taking the wool back cancels it");
        preview.clicked(0, 0, ClickType.PICKUP, player);
        preview.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(xp(player), 0, "seeing a tunic, or clicking where it was, gives nothing");
        player.getInventory().clearContent();

        CraftingMenu batch = table(player, 5);
        batch.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(count(player, ModItems.CLOTH_TUNIC.get()), 5, "a shift-click makes all five");
        helper.assertTrue(gridEmpty(batch), "and uses up the cloth");
        helper.assertValueEqual(xp(player), 5 * CRAFT_XP, "one award for each");
        batch.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(xp(player), 5 * CRAFT_XP, "the same click again finds nothing to pay");

        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, slot < 2 ? ItemStack.EMPTY : new ItemStack(Items.DIRT, 64));
        }
        CraftingMenu full = table(player, 5);
        full.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(count(player, ModItems.CLOTH_TUNIC.get()), 2, "room for two");
        helper.assertValueEqual(full.getSlot(1).getItem().getCount(), 3, "so three stay unmade");
        helper.assertValueEqual(xp(player), 7 * CRAFT_XP, "and only two are paid");
        helper.succeed();
    }

    private static List<ResourceLocation> cues(GameTestHelper helper, ServerPlayer player, Runnable body) {
        return TestSupport.professionCues(helper, player, body);
    }

    /** One sound for a click that makes garments, however many; none for looking, a full inventory, a repair or Creative. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aGarmentMadeSoundsOnceForEachClick(GameTestHelper helper) {
        List<ResourceLocation> made = List.of(TailoringService.GARMENT_MADE_CUE);
        ServerPlayer one = tailor(helper);
        helper.assertValueEqual(cues(helper, one, () -> craft(helper, one)), made, "one tunic");

        ServerPlayer batch = tailor(helper);
        CraftingMenu table = table(batch, 5);
        helper.assertValueEqual(cues(helper, batch, () -> table.clicked(0, 0, ClickType.QUICK_MOVE, batch)), made, "five in a shift-click");
        helper.assertValueEqual(count(batch, ModItems.CLOTH_TUNIC.get()), 5, "all five are made");
        helper.assertValueEqual(xp(batch), 5 * CRAFT_XP, "and paid");

        ServerPlayer capped = tailor(helper);
        capped.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(TAILOR, 25_000)));
        helper.assertValueEqual(cues(helper, capped, () -> craft(helper, capped)), made, "at the cap it is still made");
        helper.assertValueEqual(xp(capped), 25_000, "with no XP");

        ServerPlayer quiet = tailor(helper);
        helper.assertTrue(cues(helper, quiet, () -> {
            CraftingMenu preview = table(quiet, 1);
            preview.clicked(1, 0, ClickType.QUICK_MOVE, quiet);
            preview.clicked(0, 0, ClickType.PICKUP, quiet);
            useAnvil(helper, quiet, wornTunic(60), wool(1), null);
            useAnvil(helper, quiet, wornTunic(60), ItemStack.EMPTY, "Old Faithful");
            var grid = quiet.inventoryMenu.getCraftSlots();
            grid.setItem(0, wornTunic(60));
            grid.setItem(1, wornTunic(60));
            quiet.inventoryMenu.clicked(0, 0, ClickType.PICKUP, quiet);
            for (int slot = 0; slot < quiet.getInventory().items.size(); slot++) {
                quiet.getInventory().items.set(slot, new ItemStack(Items.DIRT, 64));
            }
            table(quiet, 2).clicked(0, 0, ClickType.QUICK_MOVE, quiet);
        }).isEmpty(), "a preview, repairs and a full inventory make no garment");

        ServerPlayer creative = tailor(helper);
        creative.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        helper.assertTrue(cues(helper, creative, () -> craft(helper, creative)).isEmpty(), "nor does Creative tell of work");
        helper.succeed();
    }

    /** Creative, spectators and machines earn nothing, and neither does another player nearby. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheRealTailorWhoDidItIsPaid(GameTestHelper helper) {
        ServerPlayer other = tailor(helper);
        ServerPlayer player = tailor(helper);
        for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
            player.gameMode.changeGameModeForPlayer(mode);
            craft(helper, player);
            useAnvil(helper, player, wornTunic(79), wool(4), null);
            helper.assertValueEqual(xp(player), 0, mode + " gives nothing");
        }
        ServerPlayer machine = TestSupport.fakePlayer(helper);
        craft(helper, machine);
        useAnvil(helper, machine, wornTunic(79), wool(4), null);
        helper.assertValueEqual(xp(machine), 0, "a machine acting as a player gives nothing");
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        craft(helper, player);
        helper.assertValueEqual(xp(player), CRAFT_XP, "the tailor is paid");
        helper.assertValueEqual(xp(other), 0, "and nobody else");
        helper.succeed();
    }

    /** One award per 10 points of durability really restored in one go; mending in parts never pays more than all at once. */
    @GameTest(template = TestSupport.EMPTY)
    public static void mendingPaysForTheWearReallyRestored(GameTestHelper helper) {
        int[][] cases = {{79, 4, 0, 7}, {80 - 1, 1, 59, 2}, {60, 3, 0, 6}, {60, 64, 0, 6}, {25, 2, 0, 2}, {10, 1, 0, 1}, {9, 1, 0, 0}, {1, 1, 0, 0}};
        for (int[] row : cases) {
            ServerPlayer player = tailor(helper);
            ItemStack mended = useAnvil(helper, player, wornTunic(row[0]), wool(row[1]), null);
            helper.assertValueEqual(mended.getDamageValue(), row[2], "wear left of " + row[0] + " with " + row[1] + " wool");
            helper.assertValueEqual(xp(player), row[3] * MEND_XP, "XP for " + row[0] + " with " + row[1] + " wool");
            helper.assertValueEqual(repairs(player), 1, "the quests count one repair as always");

            ServerPlayer quick = tailor(helper);
            AnvilMenu anvil = anvil(quick, wornTunic(row[0]), wool(row[1]));
            anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, quick);
            helper.assertValueEqual(count(quick, ModItems.CLOTH_TUNIC.get()), 1, "shift-clicked");
            helper.assertValueEqual(xp(quick), row[3] * MEND_XP, "the same with a shift-click");
            anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, quick);
            helper.assertValueEqual(xp(quick), row[3] * MEND_XP, "and nothing for a second click");
        }
        for (int wear = 1; wear < DURABILITY; wear++) {
            ServerPlayer atOnce = tailor(helper);
            useAnvil(helper, atOnce, wornTunic(wear), wool(4), null);
            ServerPlayer inParts = tailor(helper);
            ItemStack tunic = wornTunic(wear);
            while (tunic.isDamaged()) {
                tunic = useAnvil(helper, inParts, tunic, wool(1), null);
                tunic.remove(net.minecraft.core.component.DataComponents.REPAIR_COST);
            }
            helper.assertTrue(xp(inParts) <= xp(atOnce), "in parts " + xp(inParts) + " of " + xp(atOnce) + " at wear " + wear);
            helper.assertTrue(xp(atOnce) < CRAFT_XP, "mending is worth less than making one");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void whatIsNotMendingPaysNothing(GameTestHelper helper) {
        ServerPlayer player = tailor(helper);
        helper.assertValueEqual(useAnvil(helper, player, wornTunic(60), ItemStack.EMPTY, "Old Faithful").getDamageValue(), 60, "renamed only");
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantments.getOrThrow(Enchantments.MENDING), 1));
        ItemStack enchanted = useAnvil(helper, player, wornTunic(60), book, null);
        helper.assertTrue(enchanted.isEnchanted() && enchanted.getDamageValue() == 60, "enchanted only");
        helper.assertTrue(useAnvil(helper, player, wornTunic(60), wornTunic(60), null).getDamageValue() < 60, "two worn tunics joined at the anvil");
        AnvilMenu whole = anvil(player, wornTunic(0), wool(1));
        helper.assertTrue(whole.getSlot(AnvilMenu.RESULT_SLOT).getItem().isEmpty(), "a whole tunic takes no wool");

        ItemStack gambeson = useAnvil(helper, player, worn(ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get(), 200), wool(4), null);
        helper.assertTrue(gambeson.getDamageValue() < 200, "the named gambeson takes wool as before");
        useAnvil(helper, player, worn(Items.LEATHER_CHESTPLATE, 60), new ItemStack(Items.LEATHER, 4), null);
        int before = repairs(player);

        var grid = player.inventoryMenu.getCraftSlots();
        grid.setItem(0, wornTunic(60));
        grid.setItem(1, wornTunic(60));
        player.inventoryMenu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(player.inventoryMenu.getCarried().is(ModItems.CLOTH_TUNIC.get()), "two worn tunics joined in the grid");
        helper.assertValueEqual(repairs(player), before + 1, "a repair for the quests, as before");
        helper.assertValueEqual(xp(player), 0, "none of it is tailoring");
        helper.succeed();
    }

    /** Lowest protection, no toughness, no slowdown, for everyone at level 1; the other armor is as it was. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTunicIsALightGarmentForEveryone(GameTestHelper helper) {
        ArmorItem tunic = ModItems.CLOTH_TUNIC.get();
        ItemStack stack = new ItemStack(tunic);
        helper.assertValueEqual(stack.getMaxDamage(), DURABILITY, "durability");
        var modifiers = stack.getAttributeModifiers().modifiers();
        helper.assertTrue(modifiers.size() == 1 && modifiers.getFirst().attribute().equals(Attributes.ARMOR)
                && modifiers.getFirst().modifier().amount() == 1, "one point of armor and nothing else: " + modifiers);
        ServerPlayer player = player(helper);
        helper.assertTrue(EquipmentEvents.meetsRequirements(player, stack), "no requirements");
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(player.level(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(tunic), "a right click puts it on");

        ItemStack rated = new ItemStack(tunic);
        rated.set(ModDataComponents.ITEM_RATING, ItemRating.COMMON);
        EquipLevelBalance shipped = EquipLevelBalance.current();
        helper.assertValueEqual(EquipLevels.effectiveLevel(rated, shipped), 1, "a Common one is for level 1");
        ProgressionService.set(player, ProgressionService.get(player).withProgress(1, 0, 0));
        helper.assertTrue(EquipmentEvents.meetsRequirements(player, rated), "which a new character has");
        rated.set(ModDataComponents.ITEM_RATING, ItemRating.RARE);
        helper.assertValueEqual(EquipLevels.effectiveLevel(rated, shipped), 3, "and ratings add their levels as usual");
        helper.assertValueEqual(EquipLevels.materialLevel(ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get(), shipped), 5, "other materials keep the fallback");
        helper.assertValueEqual(ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get().getDefense(), 5, "the gambeson protects as before");
        helper.assertValueEqual(new ItemStack(ModItems.PILGRIMS_GAMBESON_CHESTPLATE.get()).getMaxDamage(), 240, "and lasts as before");

        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        double bare = zombie.getAttributeBaseValue(Attributes.ARMOR);
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(tunic));
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(zombie.getAttributeValue(Attributes.ARMOR) == bare + 1, "worn, it protects");
            zombie.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(zombie.getAttributeValue(Attributes.ARMOR) == bare, "and no longer once off");
                zombie.discard();
                helper.succeed();
            });
        });
    }

    /** The values and the XP come from the data; a broken file leaves the last good one. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theValuesFollowTheDataSafely(GameTestHelper helper) {
        ServerPlayer player = tailor(helper);
        ItemStack old = wornTunic(70);
        ItemStack joined;
        try {
            reload(helper, ModDatapackRegistries.TAILORING, Mitofus.id("default"), "{\"cloth_tunic\": {\"armor\": 2, \"durability\": 40, \"enchantability\": 9}}");
            helper.assertValueEqual(old.getMaxDamage(), 40, "tunics made before change too");
            helper.assertValueEqual(old.getDamageValue(), 40, "with their wear inside the new limit");
            helper.assertTrue(DurabilityLevel.of(old) == DurabilityLevel.CRITICAL && DurabilityLevel.of(wornTunic(29)) == DurabilityLevel.NONE
                    && DurabilityLevel.of(wornTunic(30)) == DurabilityLevel.LOW, "and the durability warning goes by it too");
            helper.assertTrue(old.getAttributeModifiers().modifiers().getFirst().modifier().amount() == 2, "the armor");
            helper.assertValueEqual(old.getEnchantmentValue(), 9, "and the enchantability");
            var grid = player.inventoryMenu.getCraftSlots();
            grid.setItem(0, wornTunic(30));
            grid.setItem(1, wornTunic(30));
            player.inventoryMenu.clicked(0, 0, ClickType.PICKUP, player);
            joined = player.inventoryMenu.getCarried();
            helper.assertTrue(joined.is(ModItems.CLOTH_TUNIC.get()) && joined.getMaxDamage() == 40, "two joined while the limit is another");
            reload(helper, ModDatapackRegistries.TAILORING, Mitofus.id("default"), "{\"cloth_tunic\": {\"armor\": 2, \"durability\": 0, \"enchantability\": 9}}");
            helper.assertValueEqual(old.getMaxDamage(), 40, "a broken file leaves the last good one");

            reload(helper, ModDatapackRegistries.JOB_XP, TAILOR, "{\"xp_per_level_squared\": 10, \"activities\": {"
                    + "\"garment_crafted\": {\"items\": \"#mitofus:cloth_garments\", \"xp\": 3},"
                    + "\"garment_mended\": {\"items\": \"#mitofus:cloth_garments\", \"xp\": 2, \"per\": 20}}}");
            craft(helper, player);
            helper.assertValueEqual(xp(player), 3, "the new XP per tunic");
            useAnvil(helper, player, wornTunic(60), wool(4), null);
            helper.assertValueEqual(xp(player), 3 + 2 * 3, "and per wear restored");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.assertValueEqual(old.getMaxDamage(), DURABILITY, "the shipped values are back");
        helper.assertValueEqual(joined.getMaxDamage(), DURABILITY, "also for the joined one");
        helper.assertTrue(TailoringBalance.current().equals(TailoringBalance.DEFAULT), "and they say what the code does");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theXpIsTheSameInEveryWorldAndIsKept(GameTestHelper helper) {
        for (boolean mitofus : new boolean[]{true, false}) {
            TestSupport.inWorld(helper, mitofus, () -> {
                ServerPlayer player = tailor(helper);
                craft(helper, player);
                helper.assertValueEqual(xp(player), CRAFT_XP, mitofus ? "in Mitofus" : "outside Mitofus");
            });
        }
        for (ResourceKey<Level> world : List.of(Level.NETHER, Level.END)) {
            ServerPlayer player = TestSupport.realPlayer(helper.getLevel().getServer().getLevel(world), GameType.SURVIVAL);
            craft(helper, player);
            useAnvil(helper, player, wornTunic(60), wool(4), null);
            helper.assertValueEqual(xp(player), CRAFT_XP + 6 * MEND_XP, "in " + world.location());

            ServerPlayer respawned = player(helper);
            respawned.restoreFrom(player, false);
            helper.assertValueEqual(xp(respawned), CRAFT_XP + 6 * MEND_XP, "kept after dying and coming home");
            CompoundTag saved = respawned.saveWithoutId(new CompoundTag());
            helper.assertTrue(saved.contains(AttachmentHolder.ATTACHMENTS_NBT_KEY), "saved");
            ServerPlayer rejoined = player(helper);
            rejoined.load(saved);
            login(rejoined);
            helper.assertValueEqual(xp(rejoined), CRAFT_XP + 6 * MEND_XP, "and after joining again");
        }
        ServerPlayer rich = tailor(helper);
        rich.setData(ModAttachments.PLAYER_PROFESSIONS, new PlayerProfessions(Map.of(TAILOR, Integer.MAX_VALUE - 1), List.of(TAILOR), List.of(), 0));
        craft(helper, rich);
        helper.assertValueEqual(xp(rich), Integer.MAX_VALUE, "never wraps around");
        helper.assertValueEqual(ProfessionService.level(rich, TAILOR).map(ProfessionLevel::level).orElse(-1), 100, "and stops at the cap");
        helper.succeed();
    }

    /** A worn, renamed tunic is saved like any other item. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aWornTunicSurvivesSaving(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        ItemStack tunic = wornTunic(33);
        ItemStack read = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, tunic).getOrThrow()).getOrThrow();
        helper.assertTrue(ItemStack.matches(tunic, read) && read.getDamageValue() == 33, "the same tunic: " + read);
        helper.succeed();
    }
}
