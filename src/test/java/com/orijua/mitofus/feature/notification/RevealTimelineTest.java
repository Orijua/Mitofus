package com.orijua.mitofus.feature.notification;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevealTimelineTest {
    @Test
    void theRevealFadesInHoldsAndFadesOutInFiveSeconds() {
        assertEquals(0f, RevealTimeline.alpha(0));
        assertEquals(1f, RevealTimeline.alpha(RevealTimeline.FADE_IN_MS));
        assertEquals(1f, RevealTimeline.alpha(3000));
        assertTrue(RevealTimeline.alpha(4800) < 0.5f, "fading at the end");
        assertEquals(0f, RevealTimeline.alpha(RevealTimeline.TOTAL_MS));
        assertTrue(RevealTimeline.done(5000) && !RevealTimeline.done(4999));
    }

    @Test
    void theBranchesGatherAndVanishWhenTheyMeet() {
        assertEquals(0f, RevealTimeline.branchesAlpha(100), "not yet");
        assertEquals(0f, RevealTimeline.gathered(RevealTimeline.GATHER_START_MS), "still at their corners");
        float half = RevealTimeline.gathered((RevealTimeline.GATHER_START_MS + RevealTimeline.MEET_MS) / 2);
        assertTrue(half > 0 && half < 0.5f, "eased in: slow first, " + half);
        assertEquals(1f, RevealTimeline.gathered(RevealTimeline.MEET_MS), "met");
        assertEquals(0f, RevealTimeline.branchesAlpha(RevealTimeline.MEET_MS), "gone into the flash");
    }

    @Test
    void theFlashIsThreeFallingStepsAndNeverRepeats() {
        long meet = RevealTimeline.MEET_MS;
        assertEquals(0f, RevealTimeline.flash(meet - 1));
        assertEquals(1f, RevealTimeline.flash(meet));
        assertEquals(0.5f, RevealTimeline.flash(meet + 50));
        assertEquals(0.25f, RevealTimeline.flash(meet + 100));
        for (long ms = meet + 150; ms < RevealTimeline.TOTAL_MS; ms += 10) {
            assertEquals(0f, RevealTimeline.flash(ms), "no flash at " + ms);
        }
    }

    @Test
    void theNameIsWrittenLetterByLetterAfterTheFlash() {
        assertEquals(0, RevealTimeline.letters(RevealTimeline.TITLE_MS - 1, 7));
        assertEquals(1, RevealTimeline.letters(RevealTimeline.TITLE_MS, 7));
        assertEquals(7, RevealTimeline.letters(3000, 7), "whole by then");
        assertFalse(RevealTimeline.branchLine(2000));
        assertTrue(RevealTimeline.branchLine(RevealTimeline.BRANCH_LINE_MS));
    }
}
