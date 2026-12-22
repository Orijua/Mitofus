package com.orijua.mitofus.feature.fishing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NbtOps;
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

    /** A log with made-up fish and areas, {@code prefix} on every id, until nothing more fits. */
    private static PlayerCatchLog full(int speciesCount, String prefix) {
        PlayerCatchLog log = PlayerCatchLog.EMPTY;
        for (int i = 0; ; i++) {
            PlayerCatchLog next = log.caught(ResourceLocation.parse(prefix + "f" + i % speciesCount), area(prefix + "d", prefix + "b" + i));
            if (next == log) {
                return log;
            }
            log = next;
        }
    }

    @Test
    void theLogStaysBoundedAndTheBiggestOneCanBeSavedAndSent() {
        String longName = "test:" + "x".repeat(200);
        for (PlayerCatchLog log : List.of(full(1, "a:"), full(4000, "a:"), full(20, "minecraft:some_name_"), full(20, longName))) {
            assertTrue(log.size() <= PlayerCatchLog.MAX_SIZE && log.size() > PlayerCatchLog.MAX_SIZE - 1000, "full: " + log.size());
            assertEquals(log, PlayerCatchLog.CODEC.parse(NbtOps.INSTANCE, PlayerCatchLog.CODEC.encodeStart(NbtOps.INSTANCE, log).getOrThrow()).getOrThrow());
            ByteBuf sent = Unpooled.buffer();
            PlayerCatchLog.STREAM_CODEC.encode(sent, log);
            assertTrue(sent.readableBytes() < 512 * 1024, "half of the game's limit for one message at most: " + sent.readableBytes());
            assertEquals(log, PlayerCatchLog.STREAM_CODEC.decode(sent));
            PlayerCatchLog marked = log.withBonusEarned(log.species().keySet().iterator().next());
            assertEquals(log.size(), marked.size(), "marking a discovery always fits");
        }
        assertTrue(full(20, "minecraft:some_name_").species().values().stream().mapToInt(entry -> entry.areas().size()).sum() > 1000, "room for a big modpack");
    }

    @Test
    void aSavedLogOverTheLimitIsRefused() {
        JsonObject species = new JsonObject();
        for (int i = 0; i < 4000; i++) {
            species.add("test:fish_" + i, new JsonObject());
        }
        JsonObject log = new JsonObject();
        log.add("species", species);
        assertTrue(PlayerCatchLog.CODEC.parse(JsonOps.INSTANCE, log).isError());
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
