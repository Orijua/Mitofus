package com.orijua.mitofus.feature.guide;

import com.orijua.mitofus.core.config.GuideBalance;

/** The pure rules of the first-steps guide, apart from the game so they can be unit tested. */
public final class GuideRules {
    private GuideRules() {
    }

    /** Whether the "press K" hint shows on this tick of the player: every interval, until K is used or the hints run out. */
    public static boolean kHintDue(GuideState state, GuideBalance balance, int playerTicks) {
        if (state.statusOpened() || state.kHintsShown() >= balance.kHintTimes() || playerTicks <= 0) {
            return false;
        }
        return playerTicks % (balance.kHintIntervalSeconds() * 20) == 0;
    }
}
