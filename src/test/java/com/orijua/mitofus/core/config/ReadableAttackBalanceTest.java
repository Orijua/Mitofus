package com.orijua.mitofus.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The readable attacks' file, {@code readable_attack/default.json}: it says what DEFAULT says and refuses bad numbers (#575). */
class ReadableAttackBalanceTest {
    private static final ReadableAttackBalance D = ReadableAttackBalance.DEFAULT;
    private static final ResourceLocation OVERWORLD = ResourceLocation.withDefaultNamespace("overworld");
    private static final ResourceLocation MITOFUS = ResourceLocation.fromNamespaceAndPath("mitofus", "mitofus");

    private static JsonObject shipped() throws IOException {
        try (InputStream in = ReadableAttackBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/readable_attack/default.json")) {
            assertTrue(in != null, "readable_attack/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void shippedFileSaysWhatTheDefaultsSay() throws IOException {
        assertEquals(D, ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(D, ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE,
                ReadableAttackBalance.CODEC.encodeStart(JsonOps.INSTANCE, D).getOrThrow()).getOrThrow());
    }

    private static ReadableAttackBalance.Melee profile(ReadableAttackBalance balance, String entity) {
        return balance.meleeFor(ResourceLocation.withDefaultNamespace(entity)).orElseThrow();
    }

    private static JsonObject melee(JsonObject json, int index) {
        return json.getAsJsonArray("melee").get(index).getAsJsonObject();
    }

    @Test
    void theTrialSheet() {
        ReadableAttackBalance.Melee zombie = profile(D, "zombie");
        ReadableAttackBalance.Melee wolf = profile(D, "wolf");
        assertAll(
                () -> assertEquals(13, zombie.windupTicks(), "zombie: 0.65 s of warning"),
                () -> assertEquals(10, zombie.recoveryTicks()),
                () -> assertEquals(2.6, zombie.startDistance()),
                () -> assertEquals(9, zombie.advanceTicks()),
                () -> assertEquals(2.5, zombie.lungeBlocks()),
                () -> assertEquals(4, zombie.strikeTicks()),
                () -> assertEquals(50, zombie.arcDegrees()),
                () -> assertEquals(1.0, zombie.knockbackResistance()),
                () -> assertEquals(13, wolf.windupTicks(), "wolf: 0.65 s of warning"),
                () -> assertEquals(8, wolf.recoveryTicks()),
                () -> assertEquals(8, wolf.advanceTicks()),
                () -> assertEquals(1.4, zombie.advanceSpeed()),
                () -> assertEquals(1.0, zombie.lead()),
                () -> assertEquals(1.3, wolf.advanceSpeed()),
                () -> assertEquals(1.0, wolf.lead()),
                () -> assertEquals(50, wolf.arcDegrees()),
                () -> assertEquals(0, wolf.knockbackResistance(), "a wolf is light"),
                () -> assertEquals(List.of("minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"),
                        zombie.entities().stream().map(ResourceLocation::toString).toList()),
                () -> assertEquals(List.of("minecraft:wolf"), wolf.entities().stream().map(ResourceLocation::toString).toList()),
                () -> assertTrue(D.meleeFor(ResourceLocation.withDefaultNamespace("drowned")).isEmpty(), "a mob in no profile keeps its attack"),
                () -> assertEquals(List.of("minecraft:skeleton", "minecraft:stray"),
                        D.archer().entities().stream().map(ResourceLocation::toString).toList()));
    }

    /** Without the optional fields: vanilla reach, no advance, no lunge, one tick to land, all round, pushed as always (#575). */
    @Test
    void aProfileWithoutTheOptionalFieldsStandsStill() throws IOException {
        JsonObject json = shipped();
        for (String field : List.of("start_distance", "advance_ticks", "lunge_blocks", "strike_ticks", "arc_degrees", "knockback_resistance", "advance_speed", "lead")) {
            melee(json, 0).remove(field);
        }
        ReadableAttackBalance.Melee plain = profile(ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), "zombie");
        ReadableAttackBalance.Melee zombie = profile(D, "zombie");
        assertEquals(new ReadableAttackBalance.Melee(zombie.entities(), 13, 10, zombie.sound(), zombie.volume(), zombie.pitch(), 0, 0, 0, 1, 360, 0, 1, 0), plain);
        assertFalse(plain.fixesDirection(), "it keeps turning to its target");
    }

    @Test
    void everyWorldUnlessTheListNamesSome() throws IOException {
        assertTrue(D.appliesIn(OVERWORLD) && D.appliesIn(MITOFUS), "no list: every world");
        JsonObject json = shipped();
        JsonArray only = new JsonArray();
        only.add("mitofus:mitofus");
        json.add("dimensions", only);
        ReadableAttackBalance narrowed = ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertTrue(narrowed.appliesIn(MITOFUS));
        assertFalse(narrowed.appliesIn(OVERWORLD));
        json.remove("dimensions");
        assertTrue(ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().appliesIn(OVERWORLD), "the list is optional");
    }

    @Test
    void refusesBadNumbers() throws IOException {
        assertRefused("a 3-tick warning", json -> melee(json, 0).addProperty("windup_ticks", 3));
        assertRefused("a 61-tick warning", json -> melee(json, 1).addProperty("windup_ticks", 61));
        assertRefused("a fractional warning", json -> melee(json, 0).addProperty("windup_ticks", 20.5));
        assertRefused("a negative recovery", json -> melee(json, 1).addProperty("recovery_ticks", -1));
        assertRefused("a recovery beyond the limit", json -> melee(json, 0).addProperty("recovery_ticks", 61));
        assertRefused("a silent sound", json -> json.getAsJsonObject("archer").addProperty("volume", 0));
        assertRefused("a pitch out of range", json -> melee(json, 1).addProperty("pitch", 3));
        assertRefused("a start from too far", json -> melee(json, 0).addProperty("start_distance", 4.1));
        assertRefused("a negative start", json -> melee(json, 0).addProperty("start_distance", -0.1));
        assertRefused("an advance longer than the warning", json -> melee(json, 0).addProperty("advance_ticks", 16));
        assertRefused("a lunge beyond the limit", json -> melee(json, 0).addProperty("lunge_blocks", 3.1));
        assertRefused("a hit with no tick to land", json -> melee(json, 0).addProperty("strike_ticks", 0));
        assertRefused("a hit that lands for too long", json -> melee(json, 0).addProperty("strike_ticks", 11));
        assertRefused("a front too narrow", json -> melee(json, 1).addProperty("arc_degrees", 9));
        assertRefused("a front of more than a turn", json -> melee(json, 1).addProperty("arc_degrees", 361));
        assertRefused("more than all the knockback", json -> melee(json, 0).addProperty("knockback_resistance", 1.1));
        assertRefused("an advance too fast", json -> melee(json, 0).addProperty("advance_speed", 2.1));
        assertRefused("an aim beyond the target's path", json -> melee(json, 0).addProperty("lead", 1.1));
        assertRefused("a mob in two profiles", json -> melee(json, 1).getAsJsonArray("entities").add("minecraft:husk"));
        assertRefused("no melee", json -> json.remove("melee"));
        assertRefused("no sound", json -> json.getAsJsonObject("archer").remove("sound"));
    }
}
