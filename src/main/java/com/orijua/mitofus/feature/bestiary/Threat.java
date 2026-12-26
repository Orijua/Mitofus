package com.orijua.mitofus.feature.bestiary;

import com.orijua.mitofus.core.config.BestiaryBalance;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.stream.Stream;

/**
 * How dangerous a creature's level is for the one looking at it. Display only: it changes no reward. {@link #UNKNOWN} is for
 * a player with no class yet, who has nothing to compare with.
 */
public enum Threat {
    UNKNOWN, WEAK, EVEN, HARD, VERY_HARD;

    /** The band of a creature of {@code level} for a viewer whose highest class level is {@code reference} (0: no class). */
    public static Threat of(int level, int reference, BestiaryBalance balance) {
        if (reference <= 0) {
            return UNKNOWN;
        }
        int even = Math.max(balance.evenMin(), reference * balance.evenPercent() / 100);
        int hard = Math.max(balance.hardMin(), reference * balance.hardPercent() / 100);
        int difference = level - reference;
        if (difference < -even) {
            return WEAK;
        }
        if (difference <= even) {
            return EVEN;
        }
        return difference <= hard ? HARD : VERY_HARD;
    }

    /** The highest level among all the player's branches, the set-aside ones too, so changing branch never moves the band; 0 with none. */
    public static int highestClassLevel(PlayerClasses classes) {
        return Stream.concat(classes.slots().stream(), classes.dormantBranches().stream()).mapToInt(ClassSlot::classLevel).max().orElse(0);
    }

    public Component label() {
        return Component.translatable("threat.mitofus." + name().toLowerCase(Locale.ROOT));
    }
}
