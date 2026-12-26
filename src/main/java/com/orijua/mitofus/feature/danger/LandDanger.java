package com.orijua.mitofus.feature.danger;

import com.orijua.mitofus.core.config.DangerNoticeBalance;
import com.orijua.mitofus.core.config.OutsideBalance.LevelRange;

/** How far the ordinary enemies of a land are above a player. */
public enum LandDanger {
    NONE, AMBER, RED;

    /** The middle of {@code land}, rounded down, against the player's highest class level. */
    public static LandDanger of(LevelRange land, int playerLevel, DangerNoticeBalance balance) {
        int above = (land.minLevel() + land.maxLevel()) / 2 - playerLevel;
        if (above > margin(playerLevel, balance.redMinLevels(), balance.redPercent())) {
            return RED;
        }
        return above > margin(playerLevel, balance.amberMinLevels(), balance.amberPercent()) ? AMBER : NONE;
    }

    private static int margin(int playerLevel, int minLevels, int percent) {
        return Math.max(minLevels, playerLevel * percent / 100);
    }
}
