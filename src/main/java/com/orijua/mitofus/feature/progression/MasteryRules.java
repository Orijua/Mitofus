package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.config.MasteryBalance;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Pure rules of taking and changing a mastery; the screen shows the same answer the server gives. */
public final class MasteryRules {
    private MasteryRules() {
    }

    /** Why a mastery is refused, or OK. */
    public enum Check { OK, ALREADY, LEVEL_TOO_LOW, NO_PLACE, NOT_HELD, PLACE_FREE }

    /**
     * @param leaving the mastery that gives up its place, or empty to take a free one. Nobody pays for a change while a place is free
     * @param level   the level {@code profession} works at now
     * @param heir    the player earned its legendary form, which needs no level
     */
    public static Check check(PlayerProfessions held, ResourceLocation profession, Optional<ResourceLocation> leaving, int level, boolean heir,
                              MasteryBalance balance) {
        if (held.mastered(profession)) {
            return Check.ALREADY;
        }
        if (!heir && level < balance.capWithoutMastery()) {
            return Check.LEVEL_TOO_LOW;
        }
        boolean free = placeFree(held, balance);
        if (leaving.isEmpty()) {
            return free ? Check.OK : Check.NO_PLACE;
        }
        if (!held.mastered(leaving.get())) {
            return Check.NOT_HELD;
        }
        return free ? Check.PLACE_FREE : Check.OK;
    }

    public static boolean placeFree(PlayerProfessions held, MasteryBalance balance) {
        return held.masteries().size() < balance.masteries();
    }

    /** Gold coins the next change costs; taking a free place never costs anything. */
    public static int changeCost(PlayerProfessions held, MasteryBalance balance) {
        return held.masteryChanges() < balance.freeChanges() ? 0 : balance.changeCost();
    }
}
