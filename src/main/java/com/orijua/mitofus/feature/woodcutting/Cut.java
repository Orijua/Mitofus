package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.config.WoodcuttingBalance;

import java.util.ArrayList;
import java.util.List;

/**
 * One cut in progress, on the server's own clock: pure state, so the block and the unit tests run it the same way. Every strike has its
 * turn and is taken once; the cut is finished with the last one and lost if a turn goes by without a strike. Nothing here is saved.
 */
public final class Cut {
    /** A strike that arrives this many ticks after its turn still counts, if the next one is not open yet, so the cut is not lost by a hair. */
    static final int LATE_TICKS = 5;

    private final int round;
    private final WoodcuttingBalance.Cutting rhythm;
    private final int delay;
    private final List<Double> scores = new ArrayList<>();
    private int ticks;

    /**
     * @param round the number that tells this cut from any other
     * @param delay the ticks the player's connection takes, measured by the server; made up for only up to {@code max_delay_ticks}
     */
    public Cut(int round, WoodcuttingBalance.Cutting rhythm, int delay) {
        this.round = round;
        this.rhythm = rhythm;
        this.delay = Math.clamp(delay, 0, rhythm.maxDelayTicks());
    }

    public int round() {
        return round;
    }

    /** The rhythm it started with and keeps to the end, whatever the data says since. */
    public WoodcuttingBalance.Cutting rhythm() {
        return rhythm;
    }

    /** The ticks since it started. */
    public int ticks() {
        return ticks;
    }

    public int strikesDone() {
        return scores.size();
    }

    public double lastScore() {
        return scores.isEmpty() ? 0 : scores.getLast();
    }

    public boolean finished() {
        return scores.size() >= rhythm.strikes();
    }

    public void tick() {
        ticks++;
    }

    /** The ticks since strike {@code strike}'s turn started, on the server's own clock. */
    private int inTurn(int strike) {
        return ticks - strike * rhythm.strikeTicks();
    }

    /**
     * How long after its turn ends strike {@code strike} is still taken: the player's delay and {@link #LATE_TICKS}, but never once the next
     * strike can be taken, so no instant belongs to two strikes.
     */
    private int grace(int strike) {
        int grace = delay + LATE_TICKS;
        return strike + 1 < rhythm.strikes() ? Math.min(grace, rhythm.opensAt()) : grace;
    }

    /** Whether the turn of the next strike went by without it. */
    public boolean missed() {
        return !finished() && inTurn(scores.size()) >= rhythm.strikeTicks() + grace(scores.size());
    }

    /**
     * The player struck.
     *
     * @return whether it was taken: only in this cut, only the next strike and only in its turn, so a repeated, late or early one does nothing
     */
    public boolean strike(int round, int strike) {
        // The opening is not brought forward by the delay: a press made once it opened can only get here later than that.
        if (round != this.round || finished() || strike != scores.size() || inTurn(strike) < rhythm.opensAt() || missed()) {
            return false;
        }
        scores.add(rhythm.score(Math.max(inTurn(strike) - delay, rhythm.opensAt())));
        return true;
    }

    /** How well it was cut, 0-1: the average of its strikes. */
    public double precision() {
        return scores.stream().mapToDouble(Double::doubleValue).sum() / rhythm.strikes();
    }
}
