package com.orijua.mitofus.feature.bestiary;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerBestiaryTest {
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");
    private static final Optional<ResourceLocation> EARTH = Optional.of(Mitofus.id("earth"));
    private static final Optional<ResourceLocation> FIRE = Optional.of(Mitofus.id("fire"));

    @Test
    void aSpeciesCountsOnceAndKeepsEveryElementSeen() {
        PlayerBestiary first = PlayerBestiary.EMPTY.with(ZOMBIE, EARTH);
        assertSame(first, first.with(ZOMBIE, EARTH));
        assertSame(first, first.with(ZOMBIE, Optional.empty()));
        PlayerBestiary both = first.with(ZOMBIE, FIRE);
        assertEquals(1, both.count());
        assertTrue(both.hasSeen(ZOMBIE, EARTH.get()) && both.hasSeen(ZOMBIE, FIRE.get()));
        assertFalse(first.hasSeen(ZOMBIE, FIRE.get()));
    }

    @Test
    void aSpeciesWithNoElementRecordsNone() {
        PlayerBestiary cow = PlayerBestiary.EMPTY.with(ResourceLocation.withDefaultNamespace("cow"), Optional.empty());
        assertEquals(1, cow.count());
        assertTrue(cow.species().getFirst().elements().isEmpty());
    }

    @Test
    void itNeverGrowsBeyondItsBounds() {
        PlayerBestiary full = PlayerBestiary.EMPTY;
        for (int i = 0; i < PlayerBestiary.MAX_SPECIES + 5; i++) {
            full = full.with(Mitofus.id("species_" + i), Optional.empty());
        }
        assertEquals(PlayerBestiary.MAX_SPECIES, full.count());
        PlayerBestiary varied = PlayerBestiary.EMPTY;
        for (int i = 0; i < PlayerBestiary.MAX_ELEMENTS + 5; i++) {
            varied = varied.with(ZOMBIE, Optional.of(Mitofus.id("element_" + i)));
        }
        assertEquals(PlayerBestiary.MAX_ELEMENTS, varied.species().getFirst().elements().size());
        assertEquals(full, roundTrip(full), "a full one can still be saved and read");
        assertEquals(varied, roundTrip(varied));
    }

    private static PlayerBestiary roundTrip(PlayerBestiary bestiary) {
        JsonElement saved = PlayerBestiary.CODEC.encodeStart(JsonOps.INSTANCE, bestiary).getOrThrow();
        return PlayerBestiary.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
    }

    private static void assertRefused(String json) {
        assertTrue(PlayerBestiary.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isError(), json);
    }

    @Test
    void malformedDataIsRefused() {
        assertEquals(PlayerBestiary.EMPTY, PlayerBestiary.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertRefused("{\"species\":[{\"id\":\"minecraft:cow\"},{\"id\":\"minecraft:cow\"}]}");
        assertRefused("{\"species\":[{\"id\":\"minecraft:zombie\",\"elements\":[\"mitofus:fire\",\"mitofus:fire\"]}]}");
        assertRefused("{\"species\":[{\"id\":\"Not An Id\"}]}");
        assertRefused("{\"species\":7}");
    }
}
