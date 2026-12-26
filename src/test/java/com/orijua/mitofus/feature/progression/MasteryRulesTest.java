package com.orijua.mitofus.feature.progression;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.core.config.MasteryBalance;
import com.orijua.mitofus.feature.progression.MasteryRules.Check;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MasteryRulesTest {
    private static final MasteryBalance BALANCE = MasteryBalance.DEFAULT;
    private static final ResourceLocation FARMER = ResourceLocation.fromNamespaceAndPath("mitofus", "farmer");
    private static final ResourceLocation FISHER = ResourceLocation.fromNamespaceAndPath("mitofus", "fisher");
    private static final ResourceLocation TAILOR = ResourceLocation.fromNamespaceAndPath("mitofus", "tailor");
    private static final PlayerProfessions NONE = PlayerProfessions.EMPTY;
    private static final PlayerProfessions TWO = NONE.withMastery(FARMER).withMastery(FISHER);

    private static Check take(PlayerProfessions held, ResourceLocation profession, int level) {
        return MasteryRules.check(held, profession, Optional.empty(), level, false, BALANCE);
    }

    private static Check change(PlayerProfessions held, ResourceLocation leaving, ResourceLocation profession, int level) {
        return MasteryRules.check(held, profession, Optional.of(leaving), level, false, BALANCE);
    }

    @Test
    void aFreePlaceNeedsOnlyTheLevel() {
        assertEquals(Check.LEVEL_TOO_LOW, take(NONE, FARMER, 49));
        assertEquals(Check.OK, take(NONE, FARMER, 50));
        assertEquals(Check.OK, take(NONE.withMastery(FARMER), FISHER, 50));
        assertEquals(Check.ALREADY, take(TWO, FISHER, 100));
        assertEquals(Check.NO_PLACE, take(TWO, TAILOR, 50));
        assertEquals(Check.OK, MasteryRules.check(NONE, FARMER, Optional.empty(), 0, true, BALANCE), "a legendary form needs no level");
    }

    @Test
    void aChangeNeedsAMasteryThatLeavesAndNoFreePlace() {
        assertEquals(Check.OK, change(TWO, FARMER, TAILOR, 50));
        assertEquals(Check.LEVEL_TOO_LOW, change(TWO, FARMER, TAILOR, 49));
        assertEquals(Check.NOT_HELD, change(TWO, TAILOR, ResourceLocation.parse("a:b"), 50));
        assertEquals(Check.ALREADY, change(TWO, FARMER, FARMER, 50));
        assertEquals(Check.PLACE_FREE, change(NONE.withMastery(FARMER), FARMER, TAILOR, 50), "never paid while a place is free");
    }

    @Test
    void theFirstChangeIsFreeAndTheNextOnesCost() {
        assertEquals(0, MasteryRules.changeCost(TWO, BALANCE), "taking the first two is no change");
        PlayerProfessions changed = TWO.withChangedMastery(FISHER, TAILOR);
        assertEquals(List.of(FARMER, TAILOR), changed.masteries());
        assertEquals(50, MasteryRules.changeCost(changed, BALANCE));
        assertEquals(50, MasteryRules.changeCost(changed.withChangedMastery(TAILOR, FISHER), BALANCE));
    }

    @Test
    void xpStopsAtTheLimitAndNeverGoesDown() {
        PlayerProfessions near = NONE.withXp(FARMER, 24_995);
        assertEquals(25_000, near.addXp(FARMER, 10, 25_000).xp(FARMER));
        PlayerProfessions above = NONE.withXp(FARMER, 100_000);
        assertSame(above, above.addXp(FARMER, 10, 25_000), "what was earned before stays");
        assertSame(near, near.addXp(FARMER, 0, 25_000));
        assertEquals(Integer.MAX_VALUE, NONE.withXp(FARMER, 5).addXp(FARMER, Integer.MAX_VALUE, Integer.MAX_VALUE).xp(FARMER), "and never wraps around");
        assertEquals(10, NONE.addXp(FISHER, 10, 25_000).xp(FISHER), "with no step to learn it");
    }

    @Test
    void anOldSaveHasNoMasteriesAndTheNewFieldsRoundTrip() {
        PlayerProfessions old = PlayerProfessions.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"xp\": {\"mitofus:farmer\": 640}}")).getOrThrow();
        assertEquals(new PlayerProfessions(Map.of(FARMER, 640)), old);
        assertTrue(old.masteries().isEmpty() && old.legendary().isEmpty() && old.masteryChanges() == 0);
        assertEquals("{\"xp\":{\"mitofus:farmer\":640}}", PlayerProfessions.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow().toString(),
                "and is written back as it was");

        PlayerProfessions full = TWO.withXp(FARMER, 7).withLegendary(TAILOR).withChangedMastery(FISHER, TAILOR);
        assertEquals(full, PlayerProfessions.CODEC.parse(JsonOps.INSTANCE, PlayerProfessions.CODEC.encodeStart(JsonOps.INSTANCE, full).getOrThrow()).getOrThrow());
    }

    @Test
    void startingPointsAreMadeUpOnlyOnce() {
        PlayerStats old = PlayerStats.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"level": 9, "xp": 1, "free_points": 1, "strength": 4, "stamina": 0, "agility": 0, "intelligence": 0, "dexterity": 0}""")).getOrThrow();
        PlayerStats raised = old.withStartingPoints(5);
        assertEquals(4, raised.freePoints());
        assertSame(raised, raised.withStartingPoints(5));
        assertSame(raised, raised.withStartingPoints(2), "a lower number takes nothing back");
        assertSame(raised, raised.withStartingPoints(5), "nor gives it again afterwards");
        assertEquals(raised, PlayerStats.CODEC.parse(JsonOps.INSTANCE, PlayerStats.CODEC.encodeStart(JsonOps.INSTANCE, raised).getOrThrow()).getOrThrow());
    }
}
