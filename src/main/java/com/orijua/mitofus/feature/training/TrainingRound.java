package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.core.config.TrainingBalance;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** The running tally of one round: only sums what it is told, with no game state, so it can be tested on its own. */
public final class TrainingRound {
    /**
     * What a finished round came to.
     *
     * @param strongest  damage of the hardest single hit
     * @param byElement  damage of the direct hits that carried an element
     * @param plain      damage of the direct hits with none
     * @param overTime   damage of bleeding, burning, poison and fire the player caused
     * @param comparable false when the equipment or the form changed during the round
     */
    public record Result(TrainingBalance.Profile profile, int seconds, double damage, int hits, int criticals, double strongest,
                  Map<ResourceLocation, Double> byElement, double plain, double overTime, boolean comparable) {
        /** Damage per second of the whole window, pauses included. */
        public double dps() {
            return damage / seconds;
        }

        /** Whether both rounds measured the same thing, so that only the player's equipment, form and play differ. */
        public boolean equivalentTo(Result other) {
            return comparable && other.comparable && seconds == other.seconds && profile.equals(other.profile);
        }
    }

    private final TrainingBalance.Profile profile;
    private final int seconds;
    private final long start;
    private final Map<ResourceLocation, Double> byElement = new TreeMap<>();
    private double plain;
    private double overTime;
    private int hits;
    private int criticals;
    private double strongest;
    private boolean comparable = true;

    TrainingRound(TrainingBalance.Profile profile, int seconds, long start) {
        this.profile = profile;
        this.seconds = seconds;
        this.start = start;
    }

    /** Whether the window has closed at game time {@code now}. */
    boolean over(long now) {
        return age(now) >= seconds * 20L;
    }

    long age(long now) {
        return now - start;
    }

    /** Whole seconds left at {@code now}, counting the one in progress. */
    int secondsLeft(long now) {
        return (int) Math.max(0, Math.ceilDiv(start + seconds * 20L - now, 20L));
    }

    /** Damage per second so far; the first second counts as a whole one, so the first blow does not read as a huge figure. */
    double dpsAt(long now) {
        return result().damage() / Math.clamp((now - start) / 20.0, 1, seconds);
    }

    void hit(double damage, Optional<ResourceLocation> element, boolean critical) {
        hits++;
        strongest = Math.max(strongest, damage);
        if (critical) {
            criticals++;
        }
        if (element.isPresent()) {
            byElement.merge(element.get(), damage, Double::sum);
        } else {
            plain += damage;
        }
    }

    /** Damage over time counts as damage, but its ticks are not hits. */
    void tick(double damage) {
        overTime += damage;
    }

    void notComparable() {
        comparable = false;
    }

    Result result() {
        double damage = plain + overTime + byElement.values().stream().mapToDouble(Double::doubleValue).sum();
        return new Result(profile, seconds, damage, hits, criticals, strongest, Map.copyOf(byElement), plain, overTime, comparable);
    }
}
