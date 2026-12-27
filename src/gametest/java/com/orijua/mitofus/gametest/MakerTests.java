package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.SmithShopBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.EquipmentTooltip;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.MakerDefinition;
import com.orijua.mitofus.feature.equipment.Makers;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.SmithShop;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Who made a bow (name and trait), and the signed Rare bow Ferrán sells. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MakerTests {
    private static final int PRICE = 15;
    private static final int FERRAN_DURABILITY = 422;
    private static final int PLAIN_DURABILITY = 384;

    private MakerTests() {
    }

    private static ItemStack bow(GameTestHelper helper, ResourceLocation maker, ItemRating rating) {
        ItemStack bow = new ItemStack(Items.BOW);
        helper.assertTrue(Makers.sign(helper.getLevel(), bow, maker), maker + " signs a bow");
        EquipmentService.rateAs(helper.getLevel(), bow, rating, RandomSource.create(1));
        return bow;
    }

    static List<String> tooltip(GameTestHelper helper, ItemStack stack) {
        return EquipmentTooltip.lines(stack, helper.getLevel().registryAccess(), TestSupport.fakePlayer(helper)).stream()
                .map(Component::getString).toList();
    }

    static void assertMadeBy(GameTestHelper helper, ItemStack stack, ResourceLocation maker, int durability, String when) {
        helper.assertTrue(maker.equals(stack.get(ModDataComponents.MAKER)), when + ", the maker: " + stack.get(ModDataComponents.MAKER));
        helper.assertTrue(stack.getMaxDamage() == durability, when + ", the maximum durability: " + stack.getMaxDamage());
    }

    private static List<MerchantOffer> bowOffers(BlacksmithNpc smith) {
        return offers(smith, Items.BOW);
    }

    static List<MerchantOffer> offers(BlacksmithNpc smith, Item item) {
        return smith.getOffers().stream().filter(offer -> offer.getResult().is(item)).toList();
    }

    private static SmithShop.Result buyBow(ServerPlayer player, BlacksmithNpc smith) {
        return buy(player, smith, Items.BOW);
    }

    static SmithShop.Result buy(ServerPlayer player, BlacksmithNpc smith, Item item) {
        MerchantOffer offer = offers(smith, item).getFirst();
        return SmithShop.buy(player, smith, smith.getOffers().indexOf(offer), offer.getResult().copy(), offer.getItemCostA().count(), 0);
    }

    /** A level 1 player with {@code gold} in the purse, trading with a smith. */
    static ServerPlayer customer(GameTestHelper helper, BlacksmithNpc smith, int gold) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        player.setData(ModAttachments.PURSE.get(), new Purse((long) gold * Money.IRON_PER_GOLD));
        smith.startTrading(player);
        return player;
    }

    static long gold(ServerPlayer player) {
        return Wallet.balance(player) / Money.IRON_PER_GOLD;
    }

    private static List<ItemStack> droppedBows(GameTestHelper helper, ServerPlayer player) {
        return dropped(helper, player, Items.BOW);
    }

    static List<ItemStack> dropped(GameTestHelper helper, ServerPlayer player, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(3)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(item)).toList();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void ferranOffersOneSignedRareBow(GameTestHelper helper) {
        List<MerchantOffer> offers = bowOffers(TestSupport.smith(helper));
        helper.assertTrue(offers.size() == 1, "one bow on sale: " + offers.size());
        MerchantOffer offer = offers.getFirst();
        ItemStack bow = offer.getResult();
        helper.assertTrue(offer.getItemCostA().count() == PRICE && offer.getItemCostB().isEmpty(), "15 gold and nothing else");
        helper.assertTrue(bow.getCount() == 1 && bow.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE
                && !AppraisalService.isUnappraised(bow) && !bow.has(ModDataComponents.ITEM_OPTIONS), "Rare, appraised, with no random effects");
        assertMadeBy(helper, bow, Makers.FERRAN, FERRAN_DURABILITY, "on sale");
        List<String> lines = tooltip(helper, bow);
        helper.assertTrue(lines.contains("Made by Ferrán") && lines.stream().anyMatch(line -> line.contains("7")),
                "the maker and the level are in sight before paying: " + lines);
        helper.succeed();
    }

    /** A smith already in the world, saved before he sold bows, and one whose numbers changed since. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSmithAlreadyInTheWorldSellsTheBowAtThePriceOfTheData(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        smith.getOffers().removeIf(offer -> offer.getResult().is(Items.BOW));
        ServerPlayer player = customer(helper, smith, 0);
        helper.assertTrue(bowOffers(smith).size() == 1, "he gets the offer when his shop opens");

        SmithShopBalance d = SmithShopBalance.DEFAULT;
        SmithShopBalance changed = new SmithShopBalance(d.stonePrice(), d.blessedStonePrice(), d.blessedScrollPrice(), d.stoneStock(),
                d.blessedStock(), d.respecScrollPrice(), d.mithrilSaleGold(), d.skillBookPrice(), d.eyePrice(), d.eyeDailyStock(), 20, ItemRating.EPIC,
                d.swordPrice(), d.swordRating());
        SmithShopBalance.withOverride(changed, smith::followCatalogue);
        helper.assertTrue(bowOffers(smith).size() == 1, "still one bow");
        MerchantOffer offer = bowOffers(smith).getFirst();
        helper.assertTrue(offer.getItemCostA().count() == 20 && offer.getResult().get(ModDataComponents.ITEM_RATING) == ItemRating.EPIC,
                "price and rating come from the data");

        // Saved and loaded: the same deal, and opening the shop does not add a second one.
        smith.followCatalogue();
        CompoundTag tag = new CompoundTag();
        smith.addAdditionalSaveData(tag);
        BlacksmithNpc loaded = helper.spawn(ModEntities.BLACKSMITH.get(), 2, 1, 1);
        loaded.readAdditionalSaveData(tag);
        loaded.startTrading(player);
        helper.assertTrue(bowOffers(loaded).size() == 1 && ItemStack.matches(bowOffers(loaded).getFirst().getResult(),
                bowOffers(TestSupport.smith(helper)).getFirst().getResult()), "a loaded smith offers the same bow once");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onePurchaseTakesFifteenGoldAndGivesOneBow(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        ServerPlayer player = customer(helper, smith, 2 * PRICE + 1);
        ItemStack shown = bowOffers(smith).getFirst().getResult().copy();
        helper.assertTrue(buyBow(player, smith) == SmithShop.Result.OK, "bought at level 1, below what the bow asks for");
        helper.assertTrue(gold(player) == PRICE + 1, "exactly 15 gold: " + gold(player));
        helper.assertTrue(player.getInventory().countItem(Items.BOW) == 1 && ItemStack.matches(player.getInventory().getItem(0), shown),
                "one bow, the one shown");
        helper.assertTrue(buyBow(player, smith) == SmithShop.Result.OK && player.getInventory().countItem(Items.BOW) == 2 && gold(player) == 1,
                "and another the same day");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aRefusedPurchaseMovesNothing(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        ServerPlayer player = customer(helper, smith, PRICE - 1);
        helper.assertTrue(buyBow(player, smith) == SmithShop.Result.NOT_ENOUGH, "one gold short");
        helper.assertTrue(gold(player) == PRICE - 1 && player.getInventory().countItem(Items.BOW) == 0, "nothing moved");

        BlacksmithNpc second = helper.spawn(ModEntities.BLACKSMITH.get(), 2, 1, 1);
        ServerPlayer frozen = customer(helper, second, 2 * PRICE);
        PreservedAttachmentTests.freezePurse(frozen);
        Purse before = frozen.getData(ModAttachments.PURSE.get());
        helper.assertTrue(buyBow(frozen, second) == SmithShop.Result.NOT_ENOUGH, "a frozen purse pays nothing");
        helper.assertTrue(frozen.getData(ModAttachments.PURSE.get()).equals(before) && frozen.getInventory().countItem(Items.BOW) == 0
                && droppedBows(helper, frozen).isEmpty() && bowOffers(second).getFirst().getUses() == 0, "and nothing moved");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void withAFullInventoryTheBowFallsAtTheFeet(GameTestHelper helper) {
        BlacksmithNpc smith = TestSupport.smith(helper);
        ServerPlayer player = customer(helper, smith, PRICE);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        helper.assertTrue(buyBow(player, smith) == SmithShop.Result.OK && gold(player) == 0, "paid");
        List<ItemStack> dropped = droppedBows(helper, player);
        helper.assertTrue(player.getInventory().countItem(Items.BOW) == 0 && dropped.size() == 1, "one bow on the ground: " + dropped);
        assertMadeBy(helper, dropped.getFirst(), Makers.FERRAN, FERRAN_DURABILITY, "on the ground");
        helper.assertTrue(player.getInventory().countItem(Items.DIRT) == 36 * 64, "and the inventory is as it was");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theMakerGivesTheTraitAndNotTheLevel(GameTestHelper helper) {
        ItemStack ferran = bow(helper, Makers.FERRAN, ItemRating.RARE);
        ItemStack common = bow(helper, Makers.COMMON_SMITH, ItemRating.RARE);
        assertMadeBy(helper, ferran, Makers.FERRAN, FERRAN_DURABILITY, "Ferrán");
        assertMadeBy(helper, common, Makers.COMMON_SMITH, PLAIN_DURABILITY, "a common smith");
        helper.assertTrue(Definitions.get(helper.getLevel(), ModDatapackRegistries.MAKER, Makers.FERRAN).orElseThrow().durabilityBonus() == 0.10,
                "Ferrán's trait is data");
        for (String bonus : new String[]{"-0.1", "10.5"}) {
            helper.assertTrue(MakerDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                    "{\"name\": \"someone\", \"durability_bonus\": " + bonus + "}")).error().isPresent(), "a bonus of " + bonus + " is refused");
        }
        ItemStack unsigned = new ItemStack(Items.BOW);
        EquipmentService.rateAs(helper.getLevel(), unsigned, ItemRating.RARE, RandomSource.create(1));
        for (ItemStack rare : List.of(ferran, common, unsigned)) {
            helper.assertTrue(EquipLevels.effectiveLevel(rare, EquipLevelBalance.current()) == 7, "a Rare bow asks for level 7: " + rare);
        }
        helper.assertTrue(tooltip(helper, common).contains("Made by a common smith"), "nobody known: " + tooltip(helper, common));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyAnUnsignedOrdinaryWeaponIsSignedAndOtherGearShowsNoMaker(GameTestHelper helper) {
        for (Item item : List.of(Items.DIAMOND_SWORD, Items.IRON_AXE, Items.CROSSBOW, Items.IRON_CHESTPLATE)) {
            ItemStack stack = new ItemStack(item);
            helper.assertFalse(Makers.sign(helper.getLevel(), stack, Makers.FERRAN), item + " is not signed");
            helper.assertTrue(ItemStack.matches(stack, new ItemStack(item)), item + " is left as it was");
        }
        ItemStack signed = bow(helper, Makers.COMMON_SMITH, ItemRating.COMMON);
        helper.assertFalse(Makers.sign(helper.getLevel(), signed, Makers.FERRAN), "a signed bow keeps its maker");
        assertMadeBy(helper, signed, Makers.COMMON_SMITH, PLAIN_DURABILITY, "signed twice");
        helper.assertFalse(Makers.sign(helper.getLevel(), new ItemStack(Items.BOW), Mitofus.id("nobody")), "a maker the data does not have");
        for (Item item : List.of(Items.BOW, Items.IRON_SWORD, Items.IRON_CHESTPLATE)) {
            ItemStack stack = new ItemStack(item);
            EquipmentService.rateAs(helper.getLevel(), stack, ItemRating.RARE, RandomSource.create(1));
            helper.assertTrue(tooltip(helper, stack).stream().noneMatch(line -> line.contains("Made by")), item + " with no maker shows no line");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void makerAndTraitSurviveSavingSendingAndAppraisal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack bow = bow(helper, Makers.FERRAN, ItemRating.RARE);
        ItemStack loaded = ItemStack.parse(registries, bow.save(registries)).orElseThrow();
        helper.assertTrue(ItemStack.matches(bow, loaded), "saved and loaded: " + loaded);
        assertMadeBy(helper, loaded, Makers.FERRAN, FERRAN_DURABILITY, "loaded");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        ItemStack.STREAM_CODEC.encode(buf, bow);
        helper.assertTrue(ItemStack.matches(bow, ItemStack.STREAM_CODEC.decode(buf)), "sent to the client and back, as the shop compares it");

        AppraisalService.markUnappraised(bow, RandomSource.create(1));
        helper.assertTrue(AppraisalService.isUnappraised(bow) && tooltip(helper, bow).contains("Made by Ferrán"), "the mark is in sight while unappraised");
        assertMadeBy(helper, bow, Makers.FERRAN, FERRAN_DURABILITY, "unappraised");
        while (AppraisalService.isUnappraised(bow)) {
            AppraisalService.revealNext(bow, 1);
        }
        assertMadeBy(helper, bow, Makers.FERRAN, FERRAN_DURABILITY, "appraised");
        helper.succeed();
    }

    private static ItemStack worn(ItemStack bow) {
        bow.setDamageValue(300);
        return bow;
    }

    static ItemStack joinInGrid(GameTestHelper helper, ItemStack first, ItemStack second) {
        CraftingInput grid = CraftingInput.of(2, 1, List.of(first, second));
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).orElseThrow()
                .value().assemble(grid, helper.getLevel().registryAccess());
    }

    static ItemStack grind(ServerPlayer player, ItemStack top, ItemStack bottom) {
        GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory());
        menu.getSlot(GrindstoneMenu.INPUT_SLOT).set(top);
        menu.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).set(bottom);
        return menu.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
    }

    /** The three vanilla repairs: the name and the durability always go together. */
    @GameTest(template = TestSupport.EMPTY)
    public static void makerAndTraitSurviveRepair(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.experienceLevel = 100;
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory());
        anvil.getSlot(AnvilMenu.INPUT_SLOT).set(worn(bow(helper, Makers.FERRAN, ItemRating.RARE)));
        anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(worn(new ItemStack(Items.BOW)));
        ItemStack repaired = anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
        helper.assertTrue(repaired.is(Items.BOW) && repaired.getDamageValue() < 300, "the anvil repairs it");
        assertMadeBy(helper, repaired, Makers.FERRAN, FERRAN_DURABILITY, "anvil");
        helper.assertTrue(repaired.get(ModDataComponents.ITEM_RATING) == ItemRating.RARE, "and it is still Rare");

        for (boolean signedFirst : new boolean[]{true, false}) {
            ItemStack signed = worn(bow(helper, Makers.FERRAN, ItemRating.RARE));
            ItemStack other = worn(signedFirst ? new ItemStack(Items.BOW) : bow(helper, Makers.COMMON_SMITH, ItemRating.COMMON));
            ItemStack joined = joinInGrid(helper, signedFirst ? signed : other, signedFirst ? other : signed);
            helper.assertTrue(joined.getDamageValue() < 300, "the grid repairs it");
            assertMadeBy(helper, joined, Makers.FERRAN, FERRAN_DURABILITY, "grid, signed first " + signedFirst);
        }
        ItemStack plain = joinInGrid(helper, worn(new ItemStack(Items.BOW)), worn(new ItemStack(Items.BOW)));
        helper.assertTrue(!plain.has(ModDataComponents.MAKER) && plain.getMaxDamage() == PLAIN_DURABILITY, "two plain bows make a plain one");
        ItemStack sword = joinInGrid(helper, new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(ItemStack.matches(sword, new ItemStack(Items.IRON_SWORD)), "other gear is repaired as in vanilla: " + sword);

        assertMadeBy(helper, grind(player, worn(bow(helper, Makers.FERRAN, ItemRating.RARE)), worn(new ItemStack(Items.BOW))),
                Makers.FERRAN, FERRAN_DURABILITY, "grindstone");
        helper.assertTrue(grind(player, worn(new ItemStack(Items.BOW)), worn(bow(helper, Makers.FERRAN, ItemRating.RARE))).isEmpty(),
                "the trait does not pass to a bow of another maker");
        helper.assertTrue(grind(player, worn(new ItemStack(Items.BOW)), worn(new ItemStack(Items.BOW))).is(Items.BOW), "plain bows still grind");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void sellingTheBowBackPaysLessThanItCosts(GameTestHelper helper) {
        ItemStack bow = bowOffers(TestSupport.smith(helper)).getFirst().getResult().copy();
        helper.assertTrue(TradeGoods.refusal(bow).isEmpty(), "it can be sold");
        long paid = TradeGoods.price(bow, TradeSaturation.EMPTY, 0, TradeBalance.current());
        helper.assertTrue(paid > 0 && paid < (long) PRICE * Money.IRON_PER_GOLD, "it sells for less than 15 gold: " + paid + " iron");
        helper.succeed();
    }
}
