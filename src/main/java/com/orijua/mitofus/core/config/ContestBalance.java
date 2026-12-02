package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

import java.util.Locale;

/**
 * The tunable numbers of the production contest against Mencia in Eibar (quest «Velasco's contest»), in the story data.
 * The mod's own design.
 *
 * @param timeLimitMinutes minutes of game time to forge the one piece by hand (whole minutes: the messages say minutes)
 * @param rivalMinScore    fewest points Mencia can score
 * @param rivalMaxScore    most points Mencia can score (not below the fewest)
 * @param contestLoss      what losing the contest does
 */
public record ContestBalance(int timeLimitMinutes, int rivalMinScore, int rivalMaxScore, ContestLoss contestLoss) {
    /**
     * What losing the contest against Mencia does: {@link #FAIL} closes the quest for good (the Levante keeps the
     * smithy), {@link #REMATCH} lets the player try again the next game day, and {@link #AUTO} fails it in a
     * single-player world and gives a rematch in a shared one.
     */
    public enum ContestLoss {
        AUTO, FAIL, REMATCH;

        /** In the data: {@code "auto"}, {@code "fail"} or {@code "rematch"}. */
        public static final Codec<ContestLoss> CODEC = Codec.STRING.comapFlatMap(name -> {
            for (ContestLoss loss : values()) {
                if (loss.name().toLowerCase(Locale.ROOT).equals(name)) {
                    return DataResult.success(loss);
                }
            }
            return DataResult.error(() -> "contest_loss must be auto, fail or rematch: " + name);
        }, loss -> loss.name().toLowerCase(Locale.ROOT));
    }

    public static final int MAX_MINUTES = 60;
    /** A Ancestral piece forged perfectly scores 5 * 100 + 100. */
    public static final int MAX_SCORE = 600;

    public static final ContestBalance DEFAULT = new ContestBalance(5, 150, 300);

    /** The time and Mencia's range, with the default loss rule. */
    public ContestBalance(int timeLimitMinutes, int rivalMinScore, int rivalMaxScore) {
        this(timeLimitMinutes, rivalMinScore, rivalMaxScore, ContestLoss.AUTO);
    }

    public ContestBalance {
        if (timeLimitMinutes < 1 || timeLimitMinutes > MAX_MINUTES) {
            throw new IllegalArgumentException("timeLimitMinutes must be between 1 and " + MAX_MINUTES + ": " + timeLimitMinutes);
        }
        if (rivalMinScore < 0 || rivalMinScore > MAX_SCORE || rivalMaxScore < 0 || rivalMaxScore > MAX_SCORE) {
            throw new IllegalArgumentException("Mencia's scores must be between 0 and " + MAX_SCORE);
        }
        if (rivalMinScore > rivalMaxScore) {
            throw new IllegalArgumentException("rivalMinScore must not be above rivalMaxScore: " + rivalMinScore + " > " + rivalMaxScore);
        }
        if (contestLoss == null) {
            throw new IllegalArgumentException("contestLoss is missing");
        }
    }

    /** A copy with a different {@link #contestLoss}, so a test can try each way of losing. */
    public ContestBalance withContestLoss(ContestLoss loss) {
        return new ContestBalance(timeLimitMinutes, rivalMinScore, rivalMaxScore, loss);
    }

    /** The shape of {@code data/mitofus/mitofus/story/default.json}. */
    public static final Codec<ContestBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("contest_minutes").forGetter(ContestBalance::timeLimitMinutes),
            BalanceData.WHOLE.fieldOf("rival_min_score").forGetter(ContestBalance::rivalMinScore),
            BalanceData.WHOLE.fieldOf("rival_max_score").forGetter(ContestBalance::rivalMaxScore),
            ContestLoss.CODEC.fieldOf("contest_loss").forGetter(ContestBalance::contestLoss)
    ).apply(instance, ContestBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile ContestBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static ContestBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.STORY, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(ContestBalance balance, Runnable action) {
        ContestBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
