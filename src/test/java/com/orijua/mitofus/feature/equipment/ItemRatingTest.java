package com.orijua.mitofus.feature.equipment;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemRatingTest {
    @Test
    void theEightRatingsGoFromCommonToMythic() {
        assertEquals(List.of("common", "rare", "epic", "exceptional", "unique", "legendary", "ancestral", "mythic"),
                Arrays.stream(ItemRating.values()).map(ItemRating::getSerializedName).toList());
        assertEquals(ItemRating.COMMON, ItemRating.LOWEST);
        assertEquals(ItemRating.MYTHIC, ItemRating.HIGHEST);
    }

    @Test
    void everyRatingSavesAndLoadsByName() {
        for (ItemRating rating : ItemRating.values()) {
            var saved = ItemRating.CODEC.encodeStart(JsonOps.INSTANCE, rating).getOrThrow();
            assertEquals(new JsonPrimitive(rating.getSerializedName()), saved);
            assertEquals(rating, ItemRating.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        }
    }

    @Test
    void anItemSavedAsNormalLoadsAsCommon() {
        assertEquals(ItemRating.COMMON, ItemRating.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("normal")).getOrThrow());
        assertEquals(new JsonPrimitive("common"), ItemRating.CODEC.encodeStart(JsonOps.INSTANCE, ItemRating.COMMON).getOrThrow(),
                "and is saved again as common");
    }

    @Test
    void anUnknownRatingIsAnError() {
        assertTrue(ItemRating.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("divine")).error().isPresent());
    }

    @Test
    void theNewRatingsHaveTheirColors() {
        assertEquals(0xF28C28, ItemRating.EXCEPTIONAL.color());
        assertEquals(0x3FE0D0, ItemRating.MYTHIC.color());
    }
}
