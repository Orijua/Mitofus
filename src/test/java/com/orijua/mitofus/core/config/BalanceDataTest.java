package com.orijua.mitofus.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The economy numbers live in {@code data/mitofus/mitofus/<group>/default.json}. The file that ships must say what the record's
 * DEFAULT says (the game uses DEFAULT before a world is open and in tests), and a file with a number out of range must be refused.
 */
class BalanceDataTest {
    private static JsonObject shipped(String group) throws IOException {
        try (InputStream in = BalanceDataTest.class.getResourceAsStream("/data/mitofus/mitofus/" + group + "/default.json")) {
            assertTrue(in != null, group + "/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static <T> DataResult<T> parse(Codec<T> codec, JsonElement json) {
        return codec.parse(JsonOps.INSTANCE, json);
    }

    private static <T> void assertShippedIsDefault(String group, Codec<T> codec, T expected) throws IOException {
        DataResult<T> result = parse(codec, shipped(group));
        assertTrue(result.result().isPresent(), group + ": " + result.error().map(DataResult.Error::message).orElse(""));
        assertEquals(expected, result.result().get(), group + " default.json differs from DEFAULT");
        assertEquals(expected, parse(codec, codec.encodeStart(JsonOps.INSTANCE, expected).getOrThrow()).getOrThrow(), group + " does not round-trip");
    }

    private static <T> void assertRefused(String group, Codec<T> codec, String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped(group);
        spoil.accept(json);
        assertTrue(parse(codec, json).error().isPresent(), group + ": " + what + " must be refused");
    }

    @Test
    void shippedFilesSayWhatTheDefaultsSay() throws IOException {
        assertShippedIsDefault("trade", TradeBalance.CODEC, TradeBalance.DEFAULT);
        assertShippedIsDefault("offer", OfferBalance.CODEC, OfferBalance.DEFAULT);
        assertShippedIsDefault("storage", StorageBalance.CODEC, StorageBalance.DEFAULT);
        assertShippedIsDefault("smith_shop", SmithShopBalance.CODEC, SmithShopBalance.DEFAULT);
        assertShippedIsDefault("coach", CoachBalance.CODEC, CoachBalance.DEFAULT);
    }

    @Test
    void tradeRefusesNumbersOutOfRange() throws IOException {
        assertRefused("trade", TradeBalance.CODEC, "a price of 0", j -> j.getAsJsonObject("base_price").addProperty("rare", 0));
        assertRefused("trade", TradeBalance.CODEC, "a price above a million", j -> j.getAsJsonObject("base_price").addProperty("rare", 1_000_001));
        assertRefused("trade", TradeBalance.CODEC, "a missing rating", j -> j.getAsJsonObject("base_price").remove("ancestral"));
        assertRefused("trade", TradeBalance.CODEC, "a material multiplier above 100", j -> j.getAsJsonObject("material_multiplier").addProperty("iron", 100.5));
        assertRefused("trade", TradeBalance.CODEC, "an item multiplier below 0", j -> j.getAsJsonObject("item_multiplier").addProperty("mitofus:wolfram_sword", -1));
        assertRefused("trade", TradeBalance.CODEC, "a share above 1", j -> j.addProperty("sell_share", 1.5));
        assertRefused("trade", TradeBalance.CODEC, "a saturation floor above 1", j -> j.addProperty("saturation_floor", 1.1));
        assertRefused("trade", TradeBalance.CODEC, "a bonus above 10", j -> j.addProperty("level_bonus", 10.5));
        assertRefused("trade", TradeBalance.CODEC, "a margin above 1000", j -> j.addProperty("impossible_margin", 1001));
        assertRefused("trade", TradeBalance.CODEC, "a pressure cap of 0", j -> j.addProperty("pressure_cap", 0));
        assertRefused("trade", TradeBalance.CODEC, "a sale limit below 21", j -> j.addProperty("max_sell_gold", 20));
        assertRefused("trade", TradeBalance.CODEC, "a sale limit above 33333", j -> j.addProperty("max_sell_gold", 33_334));
        assertRefused("trade", TradeBalance.CODEC, "a missing number", j -> j.remove("sell_share"));
    }

    @Test
    void offerRefusesNumbersOutOfRange() throws IOException {
        assertRefused("offer", OfferBalance.CODEC, "a multiplier below 1", j -> j.addProperty("buy_multiplier", 0.5));
        assertRefused("offer", OfferBalance.CODEC, "too many pieces per rank", j -> j.addProperty("offer_per_rank", OfferBalance.MAX_OFFER_PER_RANK + 1));
        assertRefused("offer", OfferBalance.CODEC, "an unknown rating", j -> j.addProperty("offer_max_rating", "mythic"));
        assertRefused("offer", OfferBalance.CODEC, "an empty item list", j -> j.add("offer_items", new com.google.gson.JsonArray()));
    }

    @Test
    void storageSmithShopAndCoachRefuseNumbersOutOfRange() throws IOException {
        assertRefused("storage", StorageBalance.CODEC, "a negative cost", j -> j.addProperty("row3_iron", -1));
        assertRefused("storage", StorageBalance.CODEC, "a cost above the limit", j -> j.addProperty("open_iron", StorageBalance.MAX_IRON + 1));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a price of 0", j -> j.addProperty("stone_price", 0));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a stock above the limit", j -> j.addProperty("stone_stock", SmithShopBalance.MAX_STOCK + 1));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a mithril sale above a stack", j -> j.addProperty("mithril_sale_gold", 65));
        assertRefused("coach", CoachBalance.CODEC, "a trip longer than a minute", j -> j.addProperty("travel_seconds", 61));
        assertRefused("coach", CoachBalance.CODEC, "a fare of 0", j -> j.addProperty("base_iron", 0));
    }
}
