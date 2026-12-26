/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.orijua.mitofus.feature.vfx.VfxRules.Intensity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VfxRulesTest {
    private static final double[] RANDOMS = {0.0, 0.25, 0.5, 0.75, 0.999};

    @Test
    void mediumDrawsExactlyTheWrittenCountWhateverTheRandom() {
        // Parity with the server particles a cue replaced: the default settings draw the counts as written.
        for (int count : new int[]{1, 6, 13}) {
            for (double random : RANDOMS) {
                assertEquals(count, VfxRules.scaledCount(count, 0, false, Intensity.MEDIUM, true, random));
            }
        }
    }

    @Test
    void aDrawnSlashWaitsForTheWindUpAndIsGoneAtTwiceItsDuration() {
        assertEquals(-1, VfxRules.slashFrame(0, 5));
        assertEquals(-1, VfxRules.slashFrame(0.9, 5));
        assertEquals(0, VfxRules.slashFrame(1, 5));
        assertEquals(VfxRules.SLASH_FRAMES - 1, VfxRules.slashFrame(9.9, 5));
        assertEquals(-1, VfxRules.slashFrame(10, 5));
        int previous = 0;
        for (double ticks = 1; ticks < 10; ticks += 0.25) {
            int frame = VfxRules.slashFrame(ticks, 5);
            assertTrue(frame == previous || frame == previous + 1, "no frame is skipped at " + ticks);
            previous = frame;
        }
    }

    @Test
    void aDrawnSlashLeavesTheWeaponTouchesTheReachAndNeverPassesIt() {
        assertTrue(VfxRules.slashReach(0) < 0.5, "it starts near the weapon");
        assertEquals(1, VfxRules.slashReach(0.5), 1e-9);
        assertTrue(VfxRules.slashReach(1) < 1, "it draws back at the end");
        for (int i = 0; i <= 100; i++) {
            assertTrue(VfxRules.slashReach(i / 100.0) <= 1 + 1e-9, "the strike reaches no further than this");
        }
    }

    @Test
    void offDrawsNothingButTheEssentialMinimum() {
        assertEquals(0, VfxRules.scaledCount(6, 0, false, Intensity.OFF, true, 0.5));
        assertEquals(2, VfxRules.scaledCount(6, 2, false, Intensity.OFF, true, 0.5));
        assertEquals(2, VfxRules.scaledCount(6, 2, true, Intensity.OFF, true, 0.5));
    }

    @Test
    void hiddenEffectsKeepOnlyTheEssentialMinimum() {
        assertEquals(0, VfxRules.scaledCount(6, 0, false, Intensity.HIGH, false, 0.5));
        assertEquals(1, VfxRules.scaledCount(6, 1, false, Intensity.HIGH, false, 0.5));
    }

    @Test
    void lowDropsSecondaryLayersAndScalesTheRest() {
        assertEquals(0, VfxRules.scaledCount(6, 0, true, Intensity.LOW, true, 0.0));
        // 6 * 25/60 = 2.5: two or three, three half of the time.
        assertEquals(2, VfxRules.scaledCount(6, 0, false, Intensity.LOW, true, 0.75));
        assertEquals(3, VfxRules.scaledCount(6, 0, false, Intensity.LOW, true, 0.25));
        assertEquals(1, VfxRules.scaledCount(6, 1, true, Intensity.LOW, true, 0.0), "the essential minimum survives");
    }

    @Test
    void highDrawsMoreThanMediumAndNeverBelowTheEssentialMinimum() {
        // 6 * 100/60 = 10.
        assertEquals(10, VfxRules.scaledCount(6, 0, false, Intensity.HIGH, true, 0.5));
        assertEquals(1, VfxRules.scaledCount(1, 1, false, Intensity.LOW, true, 0.99));
    }

    @Test
    void yawAndPitchGiveTheDirectionBack() {
        double[][] directions = {{0, 0, 1}, {1, 0, 0}, {-0.6, 0, -0.8}, {0, -1, 0}, {0.48, 0.6, 0.64}};
        for (double[] d : directions) {
            double[] back = VfxRules.direction(VfxRules.yaw(d[0], d[2]), VfxRules.pitch(d[1]));
            for (int i = 0; i < 3; i++) {
                assertEquals(d[i], back[i], 1e-5, "axis " + i + " of " + java.util.Arrays.toString(d));
            }
        }
    }

    /** A follow layer's points cover the whole step of each tick and join the next one without repeating a point. */
    @Test
    void aFastArrowLeavesAnEvenLine() {
        assertEquals(0, VfxRules.stepBack(0, 1), "one point: where the entity is, as a layer without points");
        double speed = 3;
        List<Double> line = new ArrayList<>();
        for (int tick = 1; tick <= 3; tick++) {
            for (int point = 2; point >= 0; point--) {
                line.add(tick * speed - speed * VfxRules.stepBack(point, 3));
            }
        }
        assertEquals(List.of(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0), line);
    }

    @Test
    void minecraftConventions() {
        // Yaw 0 looks south (+Z), yaw 90 looks west (-X); positive pitch looks down.
        assertArrayEquals(new double[]{0, 0, 1}, VfxRules.direction(0, 0), 1e-9);
        assertArrayEquals(new double[]{-1, 0, 0}, VfxRules.direction(90, 0), 1e-9);
        assertTrue(VfxRules.direction(0, 45)[1] < 0);
    }

    private static double angleDegrees(double[] a, double[] b) {
        double dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))));
    }

    @Test
    void theArcSpansTheWholeConeAtItsEnds() {
        double[] look = {0, 0, 1};
        double[][] normal = VfxRules.arcDirections(0, 0, 1, 140, 0, 14);
        assertEquals(15, normal.length);
        assertEquals(70, angleDegrees(normal[0], look), 1e-9);
        assertEquals(70, angleDegrees(normal[normal.length - 1], look), 1e-9);
        assertEquals(140, angleDegrees(normal[0], normal[normal.length - 1]), 1e-9, "the two ends are a whole cone apart");
        double[][] greatsword = VfxRules.arcDirections(0, 0, 1, 180, 0, 18);
        assertEquals(90, angleDegrees(greatsword[0], look), 1e-9, "the widened sweep reaches straight to the sides");
        assertTrue(normal[normal.length - 1][0] < 0, "the right end is on the right: facing +Z, that is -X");
    }

    @Test
    void theArcIsMadeOfUnitDirectionsThatFollowYawAndPitch() {
        double[] look = VfxRules.direction(50, -30);
        double[][] arc = VfxRules.arcDirections(look[0], look[1], look[2], 140, 0, 14);
        for (double[] d : arc) {
            assertEquals(1.0, Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), 1e-9);
            assertTrue(angleDegrees(d, look) <= 70 + 1e-9, "every point is inside the cone");
        }
        assertEquals(0, angleDegrees(arc[arc.length / 2], look), 1e-9, "the middle of the arc is the look direction");
        assertTrue(arc[0][1] > 0, "looking up, the whole arc is raised");
    }

    @Test
    void lookingStraightUpStillDrawsTheWholeArc() {
        double[][] arc = VfxRules.arcDirections(0, 1, 0, 140, 0, 14);
        assertEquals(15, arc.length);
        assertEquals(140, angleDegrees(arc[0], arc[arc.length - 1]), 1e-9);
    }

    @Test
    void tiltLiftsTheRightEndAndKeepsTheCone() {
        double[] look = {0, 0, 1};
        double[][] tilted = VfxRules.arcDirections(0, 0, 1, 140, 20, 14);
        assertTrue(tilted[tilted.length - 1][1] > 0 && tilted[0][1] < 0, "right end up, left end down");
        assertEquals(70, angleDegrees(tilted[0], look), 1e-9, "the cone is the same size");
        assertEquals(140, angleDegrees(tilted[0], tilted[tilted.length - 1]), 1e-9);
    }

    @Test
    void theTrailSweepsInThenItsTailFollowsOut() {
        assertArrayEquals(new double[]{0, 0}, VfxRules.trailSpan(0, 4), 1e-12);
        assertArrayEquals(new double[]{0, 0.5}, VfxRules.trailSpan(2, 4), 1e-12, "half way: the head is in the middle");
        assertArrayEquals(new double[]{0, 1}, VfxRules.trailSpan(4, 4), 1e-12, "the whole arc");
        assertArrayEquals(new double[]{0.5, 1}, VfxRules.trailSpan(6, 4), 1e-12, "the tail follows");
        assertArrayEquals(new double[]{1, 1}, VfxRules.trailSpan(8, 4), 1e-12, "gone after twice the duration");
        assertTrue(VfxRules.arcSegments(40) >= 4 && VfxRules.arcSegments(180) == 30);
    }

    @Test
    void trailsAreDecorativeAndTrimmedInFirstPerson() {
        assertFalse(VfxRules.drawTrail(Intensity.OFF, true), "Off draws no trail");
        assertFalse(VfxRules.drawTrail(Intensity.HIGH, false), "hidden effects draw no trail");
        assertTrue(VfxRules.drawTrail(Intensity.LOW, true), "Low keeps the trail");
        assertEquals(0.55, VfxRules.trailInner(0.55, false), 1e-12);
        assertEquals(0.8, VfxRules.trailInner(0.55, true), 1e-12, "own trail in first person: outer band only");
    }

    @Test
    void impactFramesNeverFlashMoreThanAboutThreeTimesASecond() {
        assertTrue(VfxRules.impactFrameAllowed(100, -1000));
        assertFalse(VfxRules.impactFrameAllowed(106, 100), "six ticks after the last one: too soon");
        assertTrue(VfxRules.impactFrameAllowed(107, 100));
        assertTrue(20.0 / VfxRules.IMPACT_FRAME_GAP < 3, "under three flashes a second");
    }

    @Test
    void aStrongerImpactFrameInTheSameTickReplacesTheWeakerOne() {
        assertTrue(VfxRules.impactFrameAllowed(100, 100, 4, 3), "a big skill after a finisher on the same hit");
        assertFalse(VfxRules.impactFrameAllowed(100, 100, 3, 4), "a finisher after a big skill keeps the big one");
        assertFalse(VfxRules.impactFrameAllowed(101, 100, 4, 3), "a tick later the flash limit holds");
        assertTrue(VfxRules.impactFrameAllowed(107, 100, 3, 4));
    }

    @Test
    void aWeakerShakeNeverCutsAStrongerOneShort() {
        assertFalse(VfxRules.shakeReplaces(0.5, 1.5), "a critical's shake under a big skill's");
        assertTrue(VfxRules.shakeReplaces(1.5, 0.5));
        assertTrue(VfxRules.shakeReplaces(0.5, 0), "a new shake once the last one is over");
    }

    @Test
    void subtleImpactFramesAreShorterAndHalfAsStrong() {
        assertEquals(2, VfxRules.ImpactFrames.SUBTLE.frames(3));
        assertEquals(3, VfxRules.ImpactFrames.FULL.frames(3));
        assertEquals(0, VfxRules.ImpactFrames.OFF.frames(3));
        assertEquals(128, VfxRules.flashAlpha(0, 3, 1f));
        assertEquals(64, VfxRules.flashAlpha(1, 3, 1f));
        assertEquals(0, VfxRules.flashAlpha(2, 3, 1f), "no flash on the last frame");
        assertEquals(64, VfxRules.flashAlpha(0, 2, 0.5f));
        assertEquals(0, VfxRules.flashAlpha(1, 2, 0.5f));
    }

    @Test
    void theShakeDiesOutEvenly() {
        assertEquals(1.2, VfxRules.shake(1.2, 0, 4), 1e-12);
        assertEquals(0.6, VfxRules.shake(1.2, 2, 4), 1e-12);
        assertEquals(0, VfxRules.shake(1.2, 4, 4), 1e-12);
        assertEquals(0, VfxRules.shake(1.2, 1, 0), 1e-12);
    }

    @Test
    void ringsGoAllTheWayRoundOnTheLevel() {
        double[][] ring = VfxRules.ringDirections(48);
        assertEquals(49, ring.length);
        assertArrayEquals(ring[0], ring[48], 1e-9, "closed");
        for (double[] d : ring) {
            assertEquals(0, d[1], 1e-12);
            assertEquals(1, Math.hypot(d[0], d[2]), 1e-12);
        }
    }

    @Test
    void aRingBandTravelsOutAndThinsAtTheEdge() {
        assertArrayEquals(new double[]{0.1, 0.5}, VfxRules.ringRadii(0, 0.5, 0.4, false), 1e-12, "outwards: the outer edge leads");
        assertArrayEquals(new double[]{0.6, 1.0}, VfxRules.ringRadii(0, 1, 0.4, false), 1e-12);
        assertArrayEquals(new double[]{0.8, 1.0}, VfxRules.ringRadii(0.8, 1, 0.4, false), 1e-12, "the tail thins it");
        assertArrayEquals(new double[]{0.5, 0.9}, VfxRules.ringRadii(0, 0.5, 0.4, true), 1e-12, "inwards: the inner edge leads");
        assertArrayEquals(new double[]{0.0, 0.2}, VfxRules.ringRadii(0.8, 1, 0.4, true), 1e-12);
    }

    @Test
    void lineMatchesTheOldSweepPoints() {
        // The old sweep drew three points at a quarter, a half and three quarters of the reach.
        assertEquals(3.5 / 4, VfxRules.lineDistance(1, 3, 3.5), 1e-12);
        assertEquals(3.5 / 2, VfxRules.lineDistance(2, 3, 3.5), 1e-12);
        assertEquals(3.5 * 3 / 4, VfxRules.lineDistance(3, 3, 3.5), 1e-12);
    }

    @Test
    void bodyLayerScalesWithIntensityAndNeverPassesFull() {
        assertEquals(0.5f, VfxRules.overlayAlpha(0.5f, Intensity.MEDIUM, true), 1e-6);
        assertEquals(0.5f * 25 / 60, VfxRules.overlayAlpha(0.5f, Intensity.LOW, true), 1e-6);
        assertEquals(1.0f, VfxRules.overlayAlpha(0.7f, Intensity.HIGH, true), 1e-6);
        assertEquals(0f, VfxRules.overlayAlpha(0.7f, Intensity.OFF, true), 1e-6);
        assertEquals(0f, VfxRules.overlayAlpha(0.7f, Intensity.HIGH, false), 1e-6);
    }

    @Test
    void auraPlaysOncePerIntervalAndPlayersAreOutOfStep() {
        int plays = 0;
        for (long tick = 0; tick < 60; tick++) {
            if (VfxRules.auraDue(tick, 7, 6)) {
                plays++;
            }
        }
        assertEquals(10, plays);
        assertTrue(VfxRules.auraDue(-7 + 12, 7, 6));
        assertFalse(VfxRules.auraDue(0, 7, 6) && VfxRules.auraDue(0, 8, 6));
    }

    @Test
    void theHitTextDropsInBouncesOnceAndSettles() {
        assertEquals(1.7, VfxRules.textScale(0), 1e-12);
        assertEquals(1.3, VfxRules.textScale(0.75), 1e-12);
        assertEquals(0.9, VfxRules.textScale(1.5), 1e-12);
        assertEquals(1.05, VfxRules.textScale(3), 1e-12);
        assertEquals(1, VfxRules.textScale(4), 1e-12);
        assertEquals(1, VfxRules.textScale(15.9), 1e-12);
        assertEquals(6, VfxRules.textTilt(2.9), 1e-12);
        assertEquals(0, VfxRules.textTilt(3), 1e-12);
    }

    @Test
    void theHitTextFadesInThreeEqualStepsAndIsGoneAtItsEnd() {
        assertEquals(255, VfxRules.textAlpha(0, 16));
        assertEquals(255, VfxRules.textAlpha(11.99, 16));
        assertEquals(0xC0, VfxRules.textAlpha(12, 16));
        assertEquals(0xC0, VfxRules.textAlpha(13.3, 16));
        assertEquals(0x80, VfxRules.textAlpha(13.4, 16));
        assertEquals(0x40, VfxRules.textAlpha(14.7, 16));
        assertEquals(0x40, VfxRules.textAlpha(15.99, 16));
        assertEquals(0, VfxRules.textAlpha(16, 16));
    }

    @Test
    void theHitTextStaysNearTheAttackersEyesOnALargeTarget() {
        assertEquals(66.45, VfxRules.textHeight(65.95, 65.62), 1e-9, "a zombie: half a block above its head");
        assertEquals(66.72, VfxRules.textHeight(70, 65.62), 1e-9, "a giant: 1.1 blocks above the eyes");
    }

    @Test
    void theNextCriticalRestartsTheHitText() {
        VfxRules.TextClock clock = new VfxRules.TextClock();
        assertEquals(0, clock.age(100.4), 1e-12, "the first frame shows it from the start");
        assertEquals(10, clock.age(110.4), 1e-12);
        clock.restart();
        assertEquals(0, clock.age(111), 1e-12);
        assertEquals(2, clock.age(113), 1e-12);
    }

    @Test
    void onlyDrawnLettersAreJoined() {
        char j = VfxRules.LETTER_JOINER;
        assertEquals("¡" + j + "C" + j + "r" + j + "í" + j + "t" + j + "i" + j + "c" + j + "o" + j + "!", VfxRules.joinLetters("¡Crítico!"));
        assertEquals("Kr" + j + "i" + j + "t", VfxRules.joinLetters("Krit"), "K is not in the sheet: it keeps its space");
    }

    @Test
    void aHitReactionPushesFastReboundsOnceAndSettles() {
        assertEquals(0, VfxRules.leanCurve(0), 1e-12);
        assertEquals(Math.sin(Math.PI / 4), VfxRules.leanCurve(0.1), 1e-12);
        assertEquals(1, VfxRules.leanCurve(0.2), 1e-9);
        // Upright a third of the way back, past it at two thirds, and still at the end.
        assertEquals(0, VfxRules.leanCurve(0.2 + 0.8 / 3), 1e-9);
        assertEquals(-1 / 3.0, VfxRules.leanCurve(0.2 + 0.8 * 2 / 3), 1e-9);
        assertEquals(0, VfxRules.leanCurve(1), 1e-12);
        assertEquals(0, VfxRules.leanCurve(0.99999), 1e-4);
        assertEquals(0, VfxRules.leanCurve(1.5), 1e-12);
    }

    @Test
    void theBodySquashesOnlyWhileItLeansAway() {
        assertEquals(0.07, VfxRules.leanSquash(0.07, 1), 1e-12);
        assertEquals(0.035, VfxRules.leanSquash(0.07, 0.5), 1e-12);
        assertEquals(0, VfxRules.leanSquash(0.07, -0.3), 1e-12);
    }

    @Test
    void bossesAndHugeEnemiesLeanHalf() {
        assertEquals(1, VfxRules.leanStrength(false, 0.6, 1.95), "a zombie");
        assertEquals(1, VfxRules.leanStrength(false, 1.4, 2.7), "an iron golem");
        assertEquals(1, VfxRules.leanStrength(false, 0.6, 2.9), "an enderman");
        assertEquals(0.5, VfxRules.leanStrength(false, 1.95, 2.2), "a ravager");
        assertEquals(0.5, VfxRules.leanStrength(false, 3.6, 12), "a giant");
        assertEquals(0.5, VfxRules.leanStrength(true, 0.6, 1.95), "a boss of any size");
    }

    @Test
    void aHitPushesAwayAndToTheAttackersLeft() {
        double half = Math.sqrt(0.5);
        // Looking south (+Z), left is east (+X); looking east, left is north (-Z).
        assertArrayEquals(new double[]{half, half}, VfxRules.leanDirection(0, 2), 1e-12);
        assertArrayEquals(new double[]{half, -half}, VfxRules.leanDirection(3, 0), 1e-12);
        assertEquals(1, Math.hypot(VfxRules.leanDirection(0, 0)[0], VfxRules.leanDirection(0, 0)[1]), 1e-12);
    }

    @Test
    void aNewHitRestartsTheReactionInsteadOfAddingUp() {
        VfxRules.LeanClock first = new VfxRules.LeanClock(100);
        assertEquals(0, first.age(100.6), 1e-12, "the first frame shows it from the start");
        assertEquals(3, first.age(103.6), 1e-12);
        VfxRules.LeanClock second = new VfxRules.LeanClock(103);
        assertEquals(0, second.age(103.6), 1e-12);
        assertEquals(1, VfxRules.leanCurve(second.age(105.4) / 9), 1e-9, "its peak is one full lean, whatever the first still had");
        assertEquals(19, new VfxRules.LeanClock(100).age(120), 1e-12, "a target first drawn much later has settled");
    }
}
