package com.orijua.mitofus.feature.form;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElementVfxTest {
    private static final ElementVfx STEPS = new ElementVfx(Optional.empty(), Optional.empty(), List.of(
            new ElementVfx.AuraStep(1, ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_1")),
            new ElementVfx.AuraStep(30, ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_2")),
            new ElementVfx.AuraStep(60, ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_3")),
            new ElementVfx.AuraStep(100, ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_4"))));

    @Test
    void theStepIsHowManyStepLevelsTheFormReached() {
        assertEquals(1, STEPS.step(1));
        assertEquals(1, STEPS.step(29));
        assertEquals(2, STEPS.step(30));
        assertEquals(3, STEPS.step(99));
        assertEquals(4, STEPS.step(100));
        assertEquals(0, ElementVfx.NONE.step(100));
    }

    @Test
    void eachStepNamesItsCueAndOtherStepsNone() {
        assertEquals(Optional.of(ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_3")), STEPS.auraCue(3));
        assertTrue(STEPS.auraCue(0).isEmpty());
        assertTrue(STEPS.auraCue(5).isEmpty());
    }

    @Test
    void stepsOutOfOrderAreRejected() {
        var json = JsonParser.parseString("{\"aura_steps\": [{\"level\": 30, \"cue\": \"mitofus:a\"}, {\"level\": 1, \"cue\": \"mitofus:b\"}]}");
        assertTrue(ElementVfx.CODEC.parse(JsonOps.INSTANCE, json).isError());
    }

    @Test
    void aBossAuraFollowsThePhaseAndKeepsTheLastOne() {
        ResourceLocation two = ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_2");
        ResourceLocation four = ResourceLocation.fromNamespaceAndPath("mitofus", "aura/fire_4");
        ElementVfx vfx = new ElementVfx(Optional.empty(), Optional.empty(), List.of(), Optional.empty(), List.of(two, four));
        assertEquals(Optional.of(two), vfx.bossAuraCue(1));
        assertEquals(Optional.of(four), vfx.bossAuraCue(2));
        assertEquals(Optional.of(four), vfx.bossAuraCue(3));
        assertTrue(vfx.bossAuraCue(0).isEmpty());
        assertTrue(ElementVfx.NONE.bossAuraCue(1).isEmpty());
    }

    @Test
    void strongHitAndBossAuraAreReadFromJson() {
        var json = JsonParser.parseString("{\"strong_hit\": \"mitofus:matchup/strong_fire\", \"boss_aura\": [\"mitofus:aura/fire_2\"]}");
        ElementVfx vfx = ElementVfx.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(Optional.of(ResourceLocation.fromNamespaceAndPath("mitofus", "matchup/strong_fire")), vfx.strongHit());
        assertEquals(1, vfx.bossAura().size());
    }
}
