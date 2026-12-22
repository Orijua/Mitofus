package com.orijua.mitofus.feature.fishing;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerCatchLogTest {
    private static final ResourceLocation COD = ResourceLocation.withDefaultNamespace("cod");
    private static final PlayerCatchLog.Area RIVER = area("minecraft:overworld", "minecraft:river");
    private static final PlayerCatchLog.Area NETHER_RIVER = area("minecraft:the_nether", "minecraft:river");

    private static PlayerCatchLog.Area area(String dimension, String biome) {
        return new PlayerCatchLog.Area(ResourceLocation.parse(dimension), ResourceLocation.parse(biome));
    }

    @Test
    void eachSpeciesHasOneEntryAndEachAreaIsThereOnce() {
        PlayerCatchLog log = PlayerCatchLog.EMPTY.caught(COD, RIVER);
        assertSame(log, log.caught(COD, RIVER), "nothing new");
        log = log.caught(COD, NETHER_RIVER);
        assertEquals(1, log.species().size());
        assertEquals(List.of(RIVER, NETHER_RIVER), log.species().get(COD).areas(), "the same biome of another world is another area");
    }

    @Test
    void theBonusWaitsUntilItIsPaidAndNeverComesBack() {
        assertFalse(PlayerCatchLog.EMPTY.bonusPending(COD), "not caught");
        PlayerCatchLog log = PlayerCatchLog.EMPTY.caught(COD, RIVER);
        assertTrue(log.bonusPending(COD));
        log = log.withBonusEarned(COD).caught(COD, NETHER_RIVER);
        assertFalse(log.bonusPending(COD), "a new area keeps it paid");
        assertEquals(2, log.species().get(COD).areas().size());
    }

    @Test
    void theLogStaysBounded() {
        PlayerCatchLog log = PlayerCatchLog.EMPTY;
        for (int i = 0; i < PlayerCatchLog.MAX_AREAS + 5; i++) {
            log = log.caught(COD, area("minecraft:overworld", "test:biome_" + i));
        }
        for (int i = 0; i < PlayerCatchLog.MAX_SPECIES + 5; i++) {
            log = log.caught(ResourceLocation.parse("test:fish_" + i), RIVER);
        }
        assertEquals(PlayerCatchLog.MAX_AREAS, log.species().get(COD).areas().size());
        assertEquals(PlayerCatchLog.MAX_SPECIES, log.species().size());
    }

    @Test
    void whatTheGameNoLongerHasIsKept() {
        PlayerCatchLog saved = PlayerCatchLog.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"species": {"gone:fish": {"areas": [{"dimension": "gone:world", "biome": "gone:river"}], "bonus_earned": true}}}""")).getOrThrow();
        assertEquals(List.of(area("gone:world", "gone:river")), saved.species().get(ResourceLocation.parse("gone:fish")).areas());
        assertEquals(saved, PlayerCatchLog.CODEC.parse(JsonOps.INSTANCE, PlayerCatchLog.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow()).getOrThrow());
        assertTrue(PlayerCatchLog.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"species\": {\"minecraft:cod\": 3}}")).isError());
    }
}
