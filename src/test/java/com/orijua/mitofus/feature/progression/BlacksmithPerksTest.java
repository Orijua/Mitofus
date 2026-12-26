package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.config.JobPerkBalance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlacksmithPerksTest {
    private static final JobPerkBalance D = JobPerkBalance.DEFAULT;
    private static final String KEY = "screen.mitofus.blacksmith_perk.";

    /** "key[args]" of a text and what is appended to it, leaving out the separators. */
    private static List<String> keys(Component text) {
        return Stream.concat(Stream.of(text), text.getSiblings().stream())
                .filter(part -> part.getContents() instanceof TranslatableContents)
                .map(part -> (TranslatableContents) part.getContents())
                .map(part -> part.getKey().substring(KEY.length()) + List.of(part.getArgs()))
                .toList();
    }

    private static List<String> tooltip(int level) {
        return BlacksmithPerks.tooltip(D, level).stream().flatMap(line -> keys(line).stream()).toList();
    }

    @Test
    void eachPointIsSparedWithTheTiersChance() {
        int points = 200_000;
        for (JobPerkBalance.Tier tier : D.slowerWear()) {
            int worn = BlacksmithPerks.wear(points, tier.percent(), RandomSource.create(459));
            assertEquals(1 - tier.percent() / 100.0, worn / (double) points, 0.01, tier.percent() + " %");
        }
        assertEquals(0, BlacksmithPerks.wear(0, 35, RandomSource.create(1)));
        assertEquals(7, BlacksmithPerks.wear(7, 0, RandomSource.create(1)), "no perk, no change");
    }

    @Test
    void theProfileLineAndTheTooltipAgreeAtEveryMilestone() {
        assertEquals(List.of("earned[0, 3]", "next_level[25]"), keys(BlacksmithPerks.summary(D, 24)));
        assertEquals(List.of("none[]", "gear[]", "next[25, 15]", "level[]"), tooltip(24));

        assertEquals(List.of("earned[1, 3]", "wear[15]", "next_level[50]"), keys(BlacksmithPerks.summary(D, 25)));
        assertEquals(List.of("active[15]", "gear[]", "next_replaces[50, 25, 15]", "level[]"), tooltip(25));

        assertEquals(List.of("earned[2, 3]", "wear[25]", "next_level[100]"), keys(BlacksmithPerks.summary(D, 99)));
        assertEquals(List.of("active[25]", "gear[]", "next_replaces[100, 35, 25]", "level[]"), tooltip(99));

        assertEquals(List.of("earned[3, 3]", "wear[35]"), keys(BlacksmithPerks.summary(D, 100)));
        assertEquals(List.of("active[35]", "gear[]", "level[]"), tooltip(100));
    }
}
