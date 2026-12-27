package com.orijua.mitofus.feature.cooking;

import com.orijua.mitofus.core.config.CookingBalance;

/**
 * One dish being cooked, on the server's own clock: pure state, so the menu and the unit tests run it the same way. It only says when the
 * dish is done and how well it was made; it holds no ingredient and nothing here is saved.
 */
public final class Cooking {
    /** The fire has levels from 0 to this; at the middle one the heat stays as it is. */
    public static final int MAX_FIRE = 4;
    public static final int STEADY_FIRE = MAX_FIRE / 2;

    private final CookingBalance balance;
    private final boolean byHand;
    private final int delay;
    private int ticks;
    private double heat;
    private int fire = STEADY_FIRE;
    private int untouched;
    private int rightTicks;
    private int takenOffAt = -1;

    /** @param delay the ticks the player's connection takes, measured by the server; made up for only up to {@code max_delay_ticks} */
    public Cooking(CookingBalance balance, boolean byHand, int delay) {
        this.balance = balance;
        this.byHand = byHand;
        this.delay = Math.clamp(delay, 0, balance.byHand().maxDelayTicks());
        this.heat = byHand ? balance.byHand().startHeat() : 0;
    }

    /** The numbers it started with. */
    public CookingBalance balance() {
        return balance;
    }

    public boolean byHand() {
        return byHand;
    }

    public int ticks() {
        return ticks;
    }

    /** 0-100. */
    public double heat() {
        return heat;
    }

    public int fire() {
        return fire;
    }

    public void tick() {
        if (done()) {
            return;
        }
        ticks++;
        if (!byHand) {
            return;
        }
        CookingBalance.ByHand rules = balance.byHand();
        if (++untouched >= rules.fireLastsFor()) {
            fire = Math.max(0, fire - 1);
            untouched = 0;
        }
        heat = Math.clamp(heat + (fire - STEADY_FIRE) * rules.heatStep(), 0, 100);
        if (ticks > rules.heatCountsAt() && rules.rightHeat(heat)) {
            rightTicks++;
        }
    }

    /** Turns the fire {@code change} levels up or down. @return false if it cannot go further, or nobody is cooking by hand */
    public boolean turnFire(int change) {
        int turned = Math.clamp(fire + change, 0, MAX_FIRE);
        if (!byHand || done() || turned == fire) {
            return false;
        }
        fire = turned;
        untouched = 0;
        return true;
    }

    /** Takes the pot off the fire, once. @return false if it is too early or nobody is cooking by hand */
    public boolean takeOff() {
        int opensAt = balance.byHand().opensAt();
        if (!byHand || done() || ticks < opensAt) {
            return false;
        }
        // Judged by what the cook saw, never before it could be taken off.
        takenOffAt = Math.max(ticks - delay, opensAt);
        return true;
    }

    /** Whether there is a dish: it was taken off, or its time is over. */
    public boolean done() {
        return takenOffAt >= 0 || ticks >= (byHand ? balance.byHand().endsAt() : balance.automaticTicks());
    }

    /** How well it was cooked by hand, 0-1: half for the heat and half for the moment. 0 for the pot on its own. */
    public double precision() {
        if (!byHand) {
            return 0;
        }
        CookingBalance.ByHand rules = balance.byHand();
        double kept = ticks <= rules.heatCountsAt() ? 0 : rightTicks / (double) (ticks - rules.heatCountsAt());
        return (kept + (takenOffAt < 0 ? 0 : rules.timing(takenOffAt))) / 2;
    }
}
