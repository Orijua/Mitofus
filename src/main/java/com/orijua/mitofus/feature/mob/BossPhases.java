package com.orijua.mitofus.feature.mob;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;

import java.util.function.IntConsumer;

/**
 * The three phases of a boss's fight, the part that every boss repeats: they only go up during a fight, one at a time, go back
 * to the first once it is healed, colour its bar and are saved. What each phase does is the boss's own.
 */
final class BossPhases {
    static final int LAST = 3;
    private static final String TAG = "Phase";

    private final ServerBossEvent bar;
    private final BossEvent.BossBarColor second;
    private int phase = 1;

    /** The bar is white in the first phase, {@code second} in the next and red in the last. */
    BossPhases(ServerBossEvent bar, BossEvent.BossBarColor second) {
        this.bar = bar;
        this.second = second;
    }

    int now() {
        return phase;
    }

    /** Its health now asks for phase {@code reached}: {@code entered} runs for each phase it passes, in order. Never goes down. */
    void reach(int reached, IntConsumer entered) {
        while (phase < Math.min(reached, LAST)) {
            set(phase + 1);
            entered.accept(phase);
        }
    }

    /** The next fight starts from the first phase. */
    void calm() {
        set(1);
    }

    void save(CompoundTag tag) {
        tag.putInt(TAG, phase);
    }

    /** The saved phase, or {@code missing} for a save that has none. */
    void load(CompoundTag tag, int missing) {
        set(tag.contains(TAG) ? Math.clamp(tag.getInt(TAG), 1, LAST) : missing);
    }

    private void set(int phase) {
        this.phase = phase;
        bar.setColor(phase >= LAST ? BossEvent.BossBarColor.RED : phase == 2 ? second : BossEvent.BossBarColor.WHITE);
    }
}
