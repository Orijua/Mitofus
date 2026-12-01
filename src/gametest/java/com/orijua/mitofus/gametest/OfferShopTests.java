package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.OfferBought;
import com.orijua.mitofus.feature.economy.OfferEntry;
import com.orijua.mitofus.feature.economy.OfferRules;
import com.orijua.mitofus.feature.economy.OfferBuyPayload;
import com.orijua.mitofus.feature.economy.OfferRequestPayload;
import com.orijua.mitofus.feature.economy.OfferService;
import com.orijua.mitofus.feature.economy.OfferShop;
import com.orijua.mitofus.feature.economy.OfferState;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.equipment.EquipmentRules;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/**
 * The daily offer of the shop tab: the offer itself and buying a piece straight into the inventory, in Mitofus and in
 * the real world. The services are called directly with the balance of the test.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class OfferShopTests {
    private static final BlockPos LANDING = new BlockPos(1, 1, 1);
    private static final OfferBalance D = OfferBalance.DEFAULT;
    private static final TradeBalance TRADE = TradeBalance.DEFAULT;
    /** Pieces of the daily offer: perRank for each rating from normal up to the highest. */
    private static final int OFFER_SIZE = D.offerPerRank() * (D.offerMaxRating().ordinal() + 1);
    /** Position of the first piece of the second rating (rare): the offer has perRank pieces of each rating, Normal first. */
    private static final int FIRST_RARE = D.offerPerRank();

    private OfferShopTests() {
    }

    private static void real(GameTestHelper helper, Runnable body) {
        TestSupport.withAllDefaults(() -> VrHelmetTests.outsideMitofus(helper, body));
    }

    private static void mitofus(GameTestHelper helper, Runnable body) {
        TestSupport.withAllDefaults(() -> VrHelmetTests.inMitofus(helper, helper.absolutePos(LANDING), body));
    }

    private static void fillStone(ServerPlayer player, int from, int to) {
        for (int slot = from; slot < to; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
    }

    private static int emptySlots(ServerPlayer player) {
        return OfferShop.freeSlots(player.getInventory());
    }

    private static long iron(ServerPlayer player) {
        return Wallet.purse(player).iron();
    }

    private static List<OfferEntry> offer(GameTestHelper helper, long day) {
        return OfferShop.offer(helper.getLevel(), day, D, TRADE);
    }

    private static OfferBought bought(ServerPlayer player) {
        return player.getData(ModAttachments.OFFER_BOUGHT.get());
    }

    /** A rejected attempt must leave the coins, the inventory and the bought-today marks exactly as they were. */
    private static void assertUnchanged(GameTestHelper helper, ServerPlayer player, long won, int free, OfferBought bought, String what) {
        helper.assertTrue(iron(player) == won, what + ": the iron changed to " + iron(player));
        helper.assertTrue(emptySlots(player) == free, what + ": the inventory changed");
        helper.assertTrue(bought(player).equals(bought), what + ": the bought marks changed");
    }

    // ---- The offer ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theOfferIsTheSameForEveryoneAndChangesWithTheDay(GameTestHelper helper) {
        List<OfferEntry> a = offer(helper, 42L);
        List<OfferEntry> b = offer(helper, 42L);
        helper.assertTrue(a.size() == OFFER_SIZE && b.size() == OFFER_SIZE, "pieces: " + a.size());
        int differing = 0;
        List<OfferEntry> other = offer(helper, 43L);
        for (int i = 0; i < OFFER_SIZE; i++) {
            helper.assertTrue(ItemStack.matches(a.get(i).stack(), b.get(i).stack()) && a.get(i).price() == b.get(i).price(), "same day, same piece " + i);
            if (!ItemStack.matches(a.get(i).stack(), other.get(i).stack())) {
                differing++;
            }
        }
        helper.assertTrue(differing > 6, "another day changes most of the offer: " + differing + " of " + OFFER_SIZE);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theOfferHasSixNormalAndSixRarePiecesOfTheConfiguredTypes(GameTestHelper helper) {
        for (long day : new long[]{0L, 1L, 77L, 1234L}) {
            List<OfferEntry> offer = offer(helper, day);
            for (OfferEntry entry : offer) {
                ItemStack stack = entry.stack();
                ItemRating expected = entry.position() < FIRST_RARE ? ItemRating.NORMAL : ItemRating.RARE;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                helper.assertTrue(stack.get(ModDataComponents.ITEM_RATING) == expected, "rating of " + entry.position() + " on day " + day);
                helper.assertTrue(D.offerItems().contains(id), "an offered type: " + id);
                helper.assertFalse(id.getPath().contains("diamond") || id.getPath().contains("netherite"), "nothing OP: " + id);
                List<RolledOption> options = stack.getOrDefault(ModDataComponents.ITEM_OPTIONS, List.of());
                helper.assertTrue(options.size() <= EquipmentRules.optionCount(expected), "options within the rating: " + options.size());
                helper.assertTrue(stack.getCount() == 1, "one unit");
                // The offered piece is unappraised, but the shop charges its real value: the true reference.
                helper.assertTrue(entry.price() == OfferRules.price(TradeGoods.trueReferenceValue(stack, TRADE), D.buyMultiplier(), com.orijua.mitofus.feature.economy.Money.IRON_PER_GOLD)
                        && entry.price() >= 1L, "price: " + entry.price());
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void buyingAPieceChargesPutsItInTheInventoryAndMarksIt(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (boolean inMitofus : new boolean[]{false, true}) {
            player.getInventory().clearContent();
            fillStone(player, 0, 2);
            player.getInventory().setItem(3, new ItemStack(Items.DIRT, 5));
            player.setData(ModAttachments.OFFER_BOUGHT.get(), OfferBought.EMPTY);
            TestSupport.setIron(player, 1_000_000L);
            Runnable body = () -> {
                OfferEntry entry = offer(helper, 7L).get(3);
                int free = emptySlots(player);
                OfferShop.Outcome outcome = OfferShop.buyOffer(player, 3, entry.stack(), entry.price(), 7L, D, TRADE);
                helper.assertTrue(outcome.result() == OfferShop.Result.OK, "bought: " + outcome.result());
                helper.assertTrue(outcome.price() == entry.price() && iron(player) == 1_000_000L - entry.price(), "charged the price");
                helper.assertTrue(emptySlots(player) == free - 1, "one slot of the inventory was taken");
                helper.assertTrue(ItemStack.matches(player.getInventory().getItem(2), entry.stack()), "the piece is the offered one, in the first free slot");
                helper.assertTrue(bought(player).has(3, 7L), "marked as bought");
                helper.assertTrue(OfferShop.message(outcome).isPresent(), "and says so");
                helper.assertTrue(OfferShop.buyOffer(player, 3, entry.stack(), entry.price(), 7L, D, TRADE).result() == OfferShop.Result.SOLD_OUT,
                        "one unit per day");
            };
            if (inMitofus) {
                mitofus(helper, body);
            } else {
                real(helper, body);
            }
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void tomorrowThePieceCanBeBoughtAgain(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        real(helper, () -> {
            OfferEntry today = offer(helper, 7L).get(3);
            helper.assertTrue(OfferShop.buyOffer(player, 3, today.stack(), today.price(), 7L, D, TRADE).result() == OfferShop.Result.OK, "today");
            OfferEntry tomorrow = offer(helper, 8L).get(3);
            helper.assertTrue(OfferShop.buyOffer(player, 3, tomorrow.stack(), tomorrow.price(), 8L, D, TRADE).result() == OfferShop.Result.OK,
                    "the next day it can be bought again");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPieceOrPriceThatChangedIsStaleAndChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        OfferBought marks = bought(player);
        real(helper, () -> {
            OfferEntry entry = offer(helper, 7L).get(0);
            int free = emptySlots(player);
            ItemStack two = entry.stack().copyWithCount(2);
            ItemStack reRated = entry.stack().copy();
            reRated.set(ModDataComponents.ITEM_RATING, ItemRating.EPIC);
            record Attempt(String what, int position, ItemStack seen, long price) {
            }
            for (Attempt a : List.of(
                    new Attempt("another piece", 0, new ItemStack(Items.STONE), entry.price()),
                    new Attempt("an empty piece", 0, ItemStack.EMPTY, entry.price()),
                    new Attempt("another price", 0, entry.stack(), entry.price() + 1),
                    new Attempt("two units", 0, two, entry.price()),
                    new Attempt("another rating", 0, reRated, entry.price()),
                    new Attempt("position 12", 12, entry.stack(), entry.price()),
                    new Attempt("position -1", -1, entry.stack(), entry.price()))) {
                helper.assertTrue(OfferShop.buyOffer(player, a.position(), a.seen(), a.price(), 7L, D, TRADE).result() == OfferShop.Result.STALE,
                        a.what());
                assertUnchanged(helper, player, 1_000_000L, free, marks, a.what());
            }
            // The order of the checks: a stale view comes before a sold-out piece.
            OfferShop.buyOffer(player, 0, entry.stack(), entry.price(), 7L, D, TRADE);
            helper.assertTrue(OfferShop.buyOffer(player, 0, entry.stack(), entry.price() + 1, 7L, D, TRADE).result() == OfferShop.Result.STALE,
                    "stale and sold out: stale comes first");
            helper.assertTrue(OfferShop.buyOffer(player, 0, entry.stack(), entry.price(), 7L, D, TRADE).result() == OfferShop.Result.SOLD_OUT,
                    "sold out");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSinglePieceIsTheSameAsInTheWholeOffer(GameTestHelper helper) {
        for (long day : new long[]{0L, 1L, 42L, 1234L, -5L}) {
            List<OfferEntry> whole = offer(helper, day);
            for (int position = 0; position < whole.size(); position++) {
                Optional<OfferEntry> one = OfferShop.offerEntry(helper.getLevel(), day, position, D, TRADE);
                helper.assertTrue(one.isPresent() && ItemStack.matches(one.get().stack(), whole.get(position).stack())
                        && one.get().price() == whole.get(position).price() && one.get().position() == position,
                        "day " + day + " position " + position);
            }
            helper.assertTrue(OfferShop.offerEntry(helper.getLevel(), day, -1, D, TRADE).isEmpty(), "position -1");
            helper.assertTrue(OfferShop.offerEntry(helper.getLevel(), day, whole.size(), D, TRADE).isEmpty(), "position size");
        }
        helper.assertTrue(OfferShop.offerEntry(helper.getLevel(), 5L, 0, D.withOffer(0, ItemRating.RARE, D.offerItems()), TRADE).isEmpty(), "offer off");
        helper.succeed();
    }
    @GameTest(template = TestSupport.EMPTY)
    public static void aPieceWithoutRoomOrWonChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        fillStone(player, 0, 36);
        TestSupport.setIron(player, 1_000_000L);
        real(helper, () -> {
            OfferEntry entry = offer(helper, 7L).get(5);
            helper.assertTrue(OfferShop.buyOffer(player, 5, entry.stack(), entry.price(), 7L, D, TRADE).result() == OfferShop.Result.NO_ROOM, "36 slots of stone");
            assertUnchanged(helper, player, 1_000_000L, 0, OfferBought.EMPTY, "no room");

            player.getInventory().setItem(0, ItemStack.EMPTY);
            TestSupport.setIron(player, entry.price() - 1);
            helper.assertTrue(OfferShop.buyOffer(player, 5, entry.stack(), entry.price(), 7L, D, TRADE).result() == OfferShop.Result.NOT_ENOUGH,
                    "one iron short");
            assertUnchanged(helper, player, entry.price() - 1, 1, OfferBought.EMPTY, "one iron short");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anUntrustedPurseRefusesThePurchaseAndChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        PreservedAttachmentTests.freezePurse(player);
        OfferBought marks = bought(player);
        real(helper, () -> {
            OfferEntry entry = offer(helper, 7L).get(5);
            helper.assertTrue(OfferShop.buyOffer(player, 5, entry.stack(), entry.price(), 7L, D, TRADE).result() == OfferShop.Result.NOT_ENOUGH,
                    "a purse that cannot be trusted pays nothing");
            helper.assertTrue(emptySlots(player) == 36, "no piece reaches the inventory");
            helper.assertTrue(bought(player).equals(marks), "and the offer is not marked");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theBuyAndRequestPayloadsRoundTrip(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        OfferEntry entry = offer(helper, 5L).get(7);
        RegistryFriendlyByteBuf buf = buffer(player);
        OfferBuyPayload.STREAM_CODEC.encode(buf, new OfferBuyPayload(7, entry.stack(), entry.price()));
        OfferBuyPayload decoded = OfferBuyPayload.STREAM_CODEC.decode(buf);
        helper.assertTrue(decoded.position() == 7 && decoded.seenPrice() == entry.price()
                && ItemStack.matches(decoded.seen(), entry.stack()), "the purchase payload");
        RegistryFriendlyByteBuf request = buffer(player);
        OfferRequestPayload.STREAM_CODEC.encode(request, new OfferRequestPayload());
        OfferRequestPayload.STREAM_CODEC.decode(request);
        helper.assertTrue(request.readableBytes() == 0, "the request payload carries nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDecodedOfferPayloadBuysThePiece(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        real(helper, () -> {
            long today = OfferService.today(player);
            OfferEntry entry = offer(helper, today).get(7);
            RegistryFriendlyByteBuf buf = buffer(player);
            OfferBuyPayload.STREAM_CODEC.encode(buf, new OfferBuyPayload(7, entry.stack(), entry.price()));
            OfferShop.Outcome outcome = OfferShop.buyOffer(player, OfferBuyPayload.STREAM_CODEC.decode(buf));
            helper.assertTrue(outcome.result() == OfferShop.Result.OK, "bought by the decoded payload: " + outcome.result());
            helper.assertTrue(outcome.price() == entry.price() && iron(player) == 1_000_000L - entry.price(), "charged the price");
            helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), entry.stack()), "the piece is the offered one, in slot 0");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theStateCarriesTheOfferAndWhatWasBought(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        real(helper, () -> {
            long today = OfferService.today(player);
            OfferEntry entry = offer(helper, today).get(7);
            OfferShop.Outcome bought = OfferShop.buyOffer(player, 7, entry.stack(), entry.price(), today, D, TRADE);
            helper.assertTrue(bought.result() == OfferShop.Result.OK, "bought: " + bought.result());
            helper.assertTrue(OfferBought.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, bought(player)).result().isPresent(), "the mark persists");

            OfferState state = OfferService.state(player, Optional.empty());
            RegistryFriendlyByteBuf buf = buffer(player);
            OfferState.STREAM_CODEC.encode(buf, state);
            OfferState back = OfferState.STREAM_CODEC.decode(buf);
            helper.assertTrue(back.offer().size() == OFFER_SIZE, "the state: offer");
            for (int i = 0; i < OFFER_SIZE; i++) {
                helper.assertTrue(ItemStack.matches(back.offer().get(i).stack(), state.offer().get(i).stack())
                        && back.offer().get(i).price() == state.offer().get(i).price() && back.offer().get(i).position() == i, "piece " + i);
            }
            helper.assertTrue(back.boughtToday().equals(java.util.Set.of(7)), "what was bought today: " + back.boughtToday());
            helper.assertTrue(back.freeSlots() == 35 && back.today() == today, "room and day");
        });
        helper.succeed();
    }

    private static RegistryFriendlyByteBuf buffer(ServerPlayer player) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theStateKeepsItsMessageThroughTheCodec(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        real(helper, () -> {
            OfferState told = OfferService.state(player, Optional.of(Component.literal("hello")));
            RegistryFriendlyByteBuf buf = buffer(player);
            OfferState.STREAM_CODEC.encode(buf, told);
            helper.assertTrue(OfferState.STREAM_CODEC.decode(buf).message().map(Component::getString).orElse("").equals("hello"),
                    "the codec keeps the message");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anOfferTurnedOffOrWithoutTypesIsEmptyAndNothingIsBought(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        OfferBalance off = D.withOffer(0, ItemRating.RARE, D.offerItems());
        OfferBalance noTypes = D.withOffer(6, ItemRating.RARE, List.of());
        OfferBalance junk = D.withOffer(6, ItemRating.RARE, List.of(ResourceLocation.withDefaultNamespace("stone"),
                ResourceLocation.withDefaultNamespace("does_not_exist"), ResourceLocation.withDefaultNamespace("iron_sword")));
        real(helper, () -> {
            helper.assertTrue(OfferShop.offer(helper.getLevel(), 5L, off, TRADE).isEmpty(), "perRank 0");
            helper.assertTrue(OfferShop.offer(helper.getLevel(), 5L, noTypes, TRADE).isEmpty(), "no types");
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            helper.assertTrue(OfferShop.buyOffer(player, 0, sword, 400L, 5L, off, TRADE).result() == OfferShop.Result.STALE, "stale with the offer off");
            helper.assertTrue(OfferShop.buyOffer(player, 0, sword, 400L, 5L, noTypes, TRADE).result() == OfferShop.Result.STALE, "stale without types");
            helper.assertTrue(iron(player) == 1_000_000L && emptySlots(player) == 36, "nothing changed");

            List<OfferEntry> offer = OfferShop.offer(helper.getLevel(), 5L, junk, TRADE);
            helper.assertTrue(offer.size() == OFFER_SIZE, "unknown ids and non-equipment are left out, the rest remains");
            for (OfferEntry entry : offer) {
                helper.assertTrue(entry.stack().is(Items.IRON_SWORD), "only the iron sword is left: " + entry.stack());
            }
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theOfferPricesFollowTheBalance(GameTestHelper helper) {
        OfferBalance dear = new OfferBalance(2.0, 6, ItemRating.RARE, D.offerItems());
        List<OfferEntry> base = OfferShop.offer(helper.getLevel(), 9L, D, TRADE);
        List<OfferEntry> cheap = OfferShop.offer(helper.getLevel(), 9L, dear, TRADE);
        for (int i = 0; i < OFFER_SIZE; i++) {
            // The offered pieces are unappraised; the price is made from the true reference.
            helper.assertTrue(cheap.get(i).price() == OfferRules.price(TradeGoods.trueReferenceValue(base.get(i).stack(), TRADE), 2.0, com.orijua.mitofus.feature.economy.Money.IRON_PER_GOLD),
                    "x2 instead of x4 at " + i);
        }
        helper.succeed();
    }
    /** The offered pieces are unappraised, but buying one pays the real price and the piece arrives unappraised, as offered. */
    @GameTest(template = TestSupport.EMPTY)
    public static void buyingAnUnappraisedPieceChargesItsRealPrice(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        OfferBought noMarks = bought(player);
        real(helper, () -> {
            OfferEntry entry = offer(helper, 7L).get(FIRST_RARE);
            helper.assertTrue(entry.position() == FIRST_RARE && entry.stack().get(ModDataComponents.ITEM_RATING) == ItemRating.RARE,
                    "the first rare piece of the offer");
            helper.assertTrue(entry.stack().has(ModDataComponents.APPRAISAL), "the offered piece is unappraised");
            long realPrice = OfferRules.price(TradeGoods.trueReferenceValue(entry.stack(), TRADE), D.buyMultiplier(), Money.IRON_PER_GOLD);
            long apparentPrice = OfferRules.price(TradeGoods.reference(entry.stack(), TRADE), D.buyMultiplier(), Money.IRON_PER_GOLD);
            helper.assertTrue(entry.price() == realPrice, "the offer shows the real price");
            helper.assertTrue(entry.price() > apparentPrice, "the real price is above what the piece would cost as a Normal one: "
                    + realPrice + " vs " + apparentPrice);

            // The price of a piece sold as Normal is stale, and nothing changes.
            helper.assertTrue(OfferShop.buyOffer(player, FIRST_RARE, entry.stack(), apparentPrice, 7L, D, TRADE).result() == OfferShop.Result.STALE,
                    "the apparent price is stale");
            assertUnchanged(helper, player, 1_000_000L, 36, noMarks, "the apparent price");
            // One iron short of the real price: refused and nothing is delivered.
            TestSupport.setIron(player, realPrice - 1);
            helper.assertTrue(OfferShop.buyOffer(player, FIRST_RARE, entry.stack(), entry.price(), 7L, D, TRADE).result()
                    == OfferShop.Result.NOT_ENOUGH, "one iron short of the real price");
            assertUnchanged(helper, player, realPrice - 1, 36, noMarks, "one iron short");
            TestSupport.setIron(player, 1_000_000L);

            OfferShop.Outcome outcome = OfferShop.buyOffer(player, FIRST_RARE, entry.stack(), entry.price(), 7L, D, TRADE);
            helper.assertTrue(outcome.result() == OfferShop.Result.OK, "bought, not stale: " + outcome.result());
            helper.assertTrue(iron(player) == 1_000_000L - realPrice, "charged the real price");
            ItemStack back = player.getInventory().getItem(0);
            helper.assertTrue(back.has(ModDataComponents.APPRAISAL) && ItemStack.matches(back, entry.stack()), "it arrives unappraised, as offered");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void resetAllClearsTheBoughtOffer(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setData(ModAttachments.OFFER_BOUGHT.get(), OfferBought.EMPTY.with(2, 5L));
        ModAttachments.resetAll(player);
        helper.assertTrue(bought(player).equals(OfferBought.EMPTY), "reset all clears the bought offer");
        helper.succeed();
    }
}
