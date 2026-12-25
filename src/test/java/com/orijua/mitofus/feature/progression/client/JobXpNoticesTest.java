package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.progression.client.JobXpNotices.Notice;
import com.orijua.mitofus.feature.progression.client.JobXpNotices.Standing;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobXpNoticesTest {
    private static final ResourceLocation FARMER = Mitofus.id("farmer");
    private static final ResourceLocation BLACKSMITH = Mitofus.id("blacksmith");
    private static final long T = 100_000;

    private final JobXpNotices notices = new JobXpNotices();

    @BeforeEach
    void anOldFarmer() {
        notices.settle(T - JobXpNotices.SETTLE_MILLIS);
        farmer(T, 100, 3);
    }

    @Test
    void whatThePlayerAlreadyHadIsNotAGain() {
        notices.settle(T);
        farmer(T, 0, 0);
        farmer(T + 500, 100, 3);
        assertTrue(notices.shown().isEmpty(), "the saved XP arrives a moment after the player");
        farmer(T + JobXpNotices.SETTLE_MILLIS, 110, 3);
        assertEquals(10, only().amount());
    }

    @Test
    void gainsInARowAddUpAndThenGo() {
        farmer(T + 100, 110, 3);
        farmer(T + 1000, 120, 3);
        assertEquals(20, only().amount());
        assertEquals(FARMER, only().job());
        long last = T + 1000;
        assertEquals(1, only().alpha(last + JobXpNotices.HOLD_MILLIS), 1e-4);
        assertEquals(0.5, only().alpha(last + JobXpNotices.HOLD_MILLIS + JobXpNotices.FADE_OUT_MILLIS / 2), 1e-4);
        long over = last + JobXpNotices.HOLD_MILLIS + JobXpNotices.FADE_OUT_MILLIS;
        farmer(over, 120, 3);
        assertTrue(notices.shown().isEmpty());
        farmer(over + 100, 130, 3);
        assertEquals(10, only().amount(), "a new count");
    }

    @Test
    void aNewLevelIsToldAndStaysLonger() {
        farmer(T + 100, 110, 4);
        farmer(T + 200, 120, 4);
        assertEquals(4, only().level());
        assertEquals(1, only().alpha(T + 200 + JobXpNotices.LEVEL_HOLD_MILLIS), 1e-4);
    }

    @Test
    void aGainInsideAWindowWaitsUntilItCloses() {
        notices.update(T + 100, true, Map.of(FARMER, new Standing(110, 3)));
        long closed = T + 60_000;
        for (long now = T + 200; now <= closed; now += 1000) {
            notices.update(now, true, Map.of(FARMER, new Standing(110, 3)));
        }
        farmer(closed, 110, 3);
        assertEquals(10, only().amount());
        assertEquals(1, only().alpha(closed), 1e-4);
    }

    @Test
    void eachJobHasItsOwnLine() {
        Map<ResourceLocation, Standing> before = Map.of(FARMER, new Standing(100, 3), BLACKSMITH, new Standing(50, 1));
        notices.update(T + 50, false, before);
        notices.update(T + 100, false, Map.of(FARMER, new Standing(110, 3), BLACKSMITH, new Standing(80, 1)));
        assertEquals(2, notices.shown().size());
    }

    @Test
    void learningOrLosingXpSaysNothing() {
        notices.update(T + 100, false, Map.of(FARMER, new Standing(40, 1), BLACKSMITH, new Standing(500, 5)));
        assertTrue(notices.shown().isEmpty());
    }

    private void farmer(long now, int xp, int level) {
        notices.update(now, false, Map.of(FARMER, new Standing(xp, level)));
    }

    private Notice only() {
        List<Notice> shown = notices.shown();
        assertEquals(1, shown.size());
        return shown.getFirst();
    }
}
