package com.orijua.mitofus.feature.effect;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The Stone Skin pilot (#305) lives only in the optional test pack (tools/stone-skin-pilot): the mod's own data keeps the
 * legacy Stonewarden alone, and the pack holds the approved pilot values.
 */
class StoneSkinPilotDataTest {
    private static final Path PACK = Path.of("tools/stone-skin-pilot/data/mitofus/mitofus");

    private static JsonObject read(String file) throws IOException {
        return JsonParser.parseString(Files.readString(PACK.resolve(file))).getAsJsonObject();
    }

    @Test
    void theDefaultDataHasNoPilotFormOrActiveSkill() {
        assertNull(getClass().getResourceAsStream("/data/mitofus/mitofus/form/stonewarden_pilot.json"), "pilot form shipped");
        assertNull(getClass().getResourceAsStream("/data/mitofus/mitofus/skill/stone_skin_active.json"), "pilot skill shipped");
        assertNotNull(getClass().getResourceAsStream("/data/mitofus/mitofus/form/stonewarden.json"), "legacy Stonewarden kept");
        assertNotNull(getClass().getResourceAsStream("/data/mitofus/mitofus/passive/stone_skin.json"), "legacy passive kept");
    }

    @Test
    void thePackHoldsTheApprovedPilotValues() throws IOException {
        JsonObject skill = read("skill/stone_skin_active.json");
        assertEquals(0, skill.get("mana_cost").getAsInt(), "no mana cost");
        assertEquals(300, skill.get("cooldown_ticks").getAsInt(), "15-second cooldown");
        Effect effect = Effect.CODEC.parse(JsonOps.INSTANCE, skill.getAsJsonArray("effects").get(0)).getOrThrow();
        StoneSkinEffect stoneSkin = (StoneSkinEffect) effect;
        assertEquals(60, stoneSkin.durationTicks(), "armed for 3 seconds");
        assertEquals(0.3f, stoneSkin.reduction(), 1e-6, "30% off one hit");

        JsonObject form = read("form/stonewarden_pilot.json");
        assertEquals("mitofus:earth", form.get("type").getAsString());
        assertEquals("mitofus:stone_skin_active", form.getAsJsonArray("skills").get(0).getAsString());
    }
}
