package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.lang.LangFiles;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A material rank looks like an equipment rating, but keeps its own identity in saves and data. */
class MaterialRankTest {
    private static final Map<MaterialRank, ItemRating> SHOWN_AS = Map.of(
            MaterialRank.FINE, ItemRating.RARE,
            MaterialRank.SELECT, ItemRating.EPIC,
            MaterialRank.SUPERIOR, ItemRating.EXCEPTIONAL,
            MaterialRank.MASTERWORK, ItemRating.UNIQUE);

    @Test
    void eachRankHasTheColorOfItsRating() {
        for (MaterialRank rank : MaterialRank.values()) {
            assertEquals(SHOWN_AS.get(rank).color(), rank.color(), rank.getSerializedName());
        }
    }

    @Test
    void theSavedNamesStayTheSame() {
        assertEquals(List.of("fine", "select", "superior", "masterwork"),
                Arrays.stream(MaterialRank.values()).map(MaterialRank::getSerializedName).toList());
        for (MaterialRank rank : MaterialRank.values()) {
            var saved = MaterialRank.CODEC.encodeStart(JsonOps.INSTANCE, rank).getOrThrow();
            assertEquals(new JsonPrimitive(rank.getSerializedName()), saved);
            assertEquals(rank, MaterialRank.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        }
    }

    /** The item ids are in the keys, so this also fails if one is renamed. */
    @Test
    void eachRankedItemIsNamedAfterItsRating() {
        JsonObject en = LangFiles.load("en_us.json");
        JsonObject es = LangFiles.load("es_es.json");
        for (MaterialRank rank : MaterialRank.values()) {
            String rating = "rating.mitofus." + SHOWN_AS.get(rank).getSerializedName();
            String item = "item.mitofus." + rank.getSerializedName();
            String english = en.get(rating).getAsString();
            assertEquals(english + " Plank", en.get(item + "_plank").getAsString());
            assertEquals(english + " Potato", en.get(item + "_potato").getAsString());
            assertEquals(english + " Baked Potato", en.get(item + "_baked_potato").getAsString());
            String spanish = " (" + es.get(rating).getAsString() + ")";
            assertEquals("Tablón" + spanish, es.get(item + "_plank").getAsString());
            assertEquals("Patata" + spanish, es.get(item + "_potato").getAsString());
            assertEquals("Patata cocida" + spanish, es.get(item + "_baked_potato").getAsString());
        }
    }
}
