package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.core.config.TrainingBalance;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The sums of a training round and which rounds may be compared. */
class TrainingRoundTest {
    private static final TrainingBalance.Profile NEUTRAL = TrainingBalance.DEFAULT.profile("neutral");
    private static final ResourceLocation FIRE = ResourceLocation.fromNamespaceAndPath("mitofus", "fire");

    @Test
    void damageIsSplitByWhereItCameFromAndTheWholeWindowCounts() {
        TrainingRound round = new TrainingRound(NEUTRAL, 15, 1000);
        round.hit(10, Optional.empty(), false);
        round.hit(5, Optional.of(FIRE), true);
        round.hit(7, Optional.of(FIRE), false);
        round.tick(1);
        round.tick(1);
        TrainingRound.Result result = round.result();
        assertEquals(24, result.damage());
        assertEquals(3, result.hits(), "ticks are not hits");
        assertEquals(1, result.criticals());
        assertEquals(10, result.strongest());
        assertEquals(Map.of(FIRE, 12.0), result.byElement());
        assertEquals(10, result.plain());
        assertEquals(2, result.overTime());
        assertEquals(24 / 15.0, result.dps(), 1e-9, "pauses are part of the window");
    }

    @Test
    void theWindowClosesAfterItsSeconds() {
        TrainingRound round = new TrainingRound(NEUTRAL, 15, 1000);
        assertFalse(round.over(1299));
        assertTrue(round.over(1300));
    }

    @Test
    void theLiveFiguresFollowTheRound() {
        TrainingRound round = new TrainingRound(NEUTRAL, 15, 1000);
        round.hit(30, Optional.empty(), false);
        assertEquals(15, round.secondsLeft(1000));
        assertEquals(30, round.dpsAt(1000), "the first second counts whole");
        assertEquals(10, round.dpsAt(1060));
        assertEquals(12, round.secondsLeft(1060));
        assertEquals(1, round.secondsLeft(1299));
        assertEquals(0, round.secondsLeft(1300));
        assertEquals(round.result().dps(), round.dpsAt(1300), "it ends on the result");
    }

    @Test
    void onlyTheSameTargetAndTimeWithUnchangedEquipmentCompare() {
        TrainingRound.Result first = new TrainingRound(NEUTRAL, 15, 0).result();
        assertTrue(first.equivalentTo(new TrainingRound(NEUTRAL, 15, 500).result()));
        assertFalse(first.equivalentTo(new TrainingRound(NEUTRAL, 20, 0).result()), "another length");
        assertFalse(first.equivalentTo(new TrainingRound(TrainingBalance.DEFAULT.profile("armored"), 15, 0).result()), "another target");
        TrainingRound changed = new TrainingRound(NEUTRAL, 15, 0);
        changed.notComparable();
        assertFalse(first.equivalentTo(changed.result()), "the equipment changed");
        assertFalse(changed.result().equivalentTo(first));
    }

    @Test
    void profilesGoRoundInOrderAndAnUnknownOneIsTheFirst() {
        TrainingBalance data = TrainingBalance.DEFAULT;
        assertEquals(List.of("armored", "elemental", "neutral"),
                List.of(data.after("neutral").id(), data.after("armored").id(), data.after("elemental").id()));
        assertEquals("neutral", data.profile("gone").id());
        assertEquals("armored", data.after("").id(), "a new dummy starts at the first");
    }
}
