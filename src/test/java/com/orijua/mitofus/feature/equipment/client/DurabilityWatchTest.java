package com.orijua.mitofus.feature.equipment.client;

import com.orijua.mitofus.feature.equipment.DurabilityLevel;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static com.orijua.mitofus.feature.equipment.DurabilityLevel.CRITICAL;
import static com.orijua.mitofus.feature.equipment.DurabilityLevel.LOW;
import static com.orijua.mitofus.feature.equipment.DurabilityLevel.NONE;
import static net.minecraft.world.entity.EquipmentSlot.CHEST;
import static net.minecraft.world.entity.EquipmentSlot.HEAD;
import static net.minecraft.world.entity.EquipmentSlot.MAINHAND;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DurabilityWatchTest {
    private static final long GAP = DurabilityWatch.GAP_MS;
    private static final long DURATION = DurabilityWatch.DURATION_MS;
    /** Like the real clock, far from 0. */
    private static final long START = 1_000_000;

    private final DurabilityWatch watch = new DurabilityWatch();
    private final Map<EquipmentSlot, DurabilityLevel> slots = new EnumMap<>(EquipmentSlot.class);

    @BeforeEach
    void startHealthy() {
        for (EquipmentSlot slot : new EquipmentSlot[]{HEAD, CHEST, MAINHAND}) {
            slots.put(slot, NONE);
        }
        at(0);
    }

    /** One tick at {@code time} with the slots as they are; returns what the notice says then. */
    private Map<EquipmentSlot, DurabilityLevel> at(long time) {
        watch.update(START + time, slots);
        return shown(time);
    }

    private Map<EquipmentSlot, DurabilityLevel> shown(long time) {
        return watch.notice(START + time).map(DurabilityWatch.Notice::slots).orElse(Map.of());
    }

    private Map<EquipmentSlot, DurabilityLevel> set(long time, EquipmentSlot slot, DurabilityLevel level) {
        slots.put(slot, level);
        return at(time);
    }

    private void unwatched(long time) {
        watch.update(START + time, null);
        assertEquals(Map.of(), shown(time), "nothing while not watching");
    }

    @Test
    void tellsOnceWhenASlotGetsWorseAndForTwoSeconds() {
        assertEquals(Map.of(MAINHAND, LOW), set(50, MAINHAND, LOW));
        assertEquals(Map.of(MAINHAND, LOW), at(50 + DURATION - 1));
        assertEquals(Map.of(), at(50 + DURATION));
        assertEquals(Map.of(), at(50 + 10 * GAP), "the same state is not news");
        assertEquals(Map.of(MAINHAND, CRITICAL), set(100 + 10 * GAP, MAINHAND, CRITICAL));
    }

    @Test
    void slotsOfTheSameTickShareANotice() {
        slots.put(HEAD, LOW);
        slots.put(MAINHAND, CRITICAL);
        assertEquals(Map.of(HEAD, LOW, MAINHAND, CRITICAL), at(50));
    }

    @Test
    void oneNoticeEveryFiveSecondsAndNoneWaits() {
        set(50, HEAD, LOW);
        assertEquals(Map.of(HEAD, LOW), set(100, CHEST, LOW), "a later slot does not join the one on the screen");
        assertEquals(Map.of(), set(50 + GAP - 1, MAINHAND, LOW));
        assertEquals(Map.of(), at(50 + GAP), "what was missed is not told later");
        assertEquals(Map.of(MAINHAND, CRITICAL), set(51 + GAP, MAINHAND, CRITICAL), "a new change is");
    }

    @Test
    void swappingWornToolsQuicklyTellsOnce() {
        int notices = 0;
        boolean before = false;
        for (long time = 50; time < 50 + GAP; time += 50) {
            boolean now = !set(time, MAINHAND, time / 50 % 2 == 1 ? LOW : NONE).isEmpty();
            notices += now && !before ? 1 : 0;
            before = now;
        }
        assertEquals(1, notices);
    }

    @Test
    void anotherWornPieceInALowSlotIsNotNews() {
        set(50, MAINHAND, LOW);
        assertEquals(Map.of(), at(GAP * 2));
        assertEquals(Map.of(), set(GAP * 2 + 50, MAINHAND, LOW));
    }

    @Test
    void repairClearsTheNoticeAndAllowsALaterOne() {
        slots.put(HEAD, LOW);
        set(50, MAINHAND, CRITICAL);
        assertEquals(Map.of(HEAD, LOW, MAINHAND, LOW), set(100, MAINHAND, LOW), "repaired up to low");
        assertEquals(Map.of(HEAD, LOW), set(150, MAINHAND, NONE));
        assertEquals(Map.of(), set(200, HEAD, NONE));
        assertEquals(Map.of(MAINHAND, LOW), set(50 + GAP, MAINHAND, LOW));
    }

    @Test
    void joiningWithWornGearIsSilent() {
        DurabilityWatch fresh = new DurabilityWatch();
        fresh.update(START, null);
        fresh.update(START + 50, Map.of(HEAD, CRITICAL, MAINHAND, LOW));
        assertEquals(true, fresh.notice(START + 50).isEmpty());
        fresh.update(START + 100, Map.of(HEAD, CRITICAL, MAINHAND, CRITICAL));
        assertEquals(Map.of(MAINHAND, CRITICAL), fresh.notice(START + 100).orElseThrow().slots());
    }

    /** A window, F1, creative, another world, or the setting turned off. */
    @Test
    void whatHappensWhileNotWatchingIsNotTold() {
        set(50, HEAD, LOW);
        unwatched(100);
        assertEquals(Map.of(), at(150), "the notice it cut does not come back");
        unwatched(GAP * 2);
        assertEquals(Map.of(), set(GAP * 2 + 50, MAINHAND, CRITICAL));
        assertEquals(Map.of(CHEST, LOW), set(GAP * 2 + 100, CHEST, LOW), "the next real change is told");
    }

    @Test
    void notWatchingForAMomentDoesNotSkipTheFiveSeconds() {
        set(50, HEAD, LOW);
        unwatched(100);
        at(150);
        assertEquals(Map.of(), set(200, MAINHAND, LOW));
    }
}
