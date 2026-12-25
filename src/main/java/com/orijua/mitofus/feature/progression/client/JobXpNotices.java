package com.orijua.mitofus.feature.progression.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * What the HUD says when a job gains XP: one line for each job, "+30 XP Farmer". Gains in a row add up in the same line, which
 * stays {@link #HOLD_MILLIS} after the last one and then fades. A new level adds a second line and stays longer. While a window
 * is open the lines wait, so work done in it is told when it closes.
 */
final class JobXpNotices {
    /** After joining or respawning, values this soon are the new player's data arriving, not gains. */
    static final long SETTLE_MILLIS = 2000;
    static final long FADE_IN_MILLIS = 100;
    static final long HOLD_MILLIS = 1200;
    static final long LEVEL_HOLD_MILLIS = 2100;
    static final long FADE_OUT_MILLIS = 500;
    static final long BUMP_MILLIS = 140;

    /** All the XP a job has earned and the level it is. */
    record Standing(int xp, int level) {
    }

    /** One job's line. {@code level} is the new level reached while it was on screen, or 0. */
    record Notice(ResourceLocation job, long amount, int level, long start, long last) {
        private Notice add(long gained, int newLevel, long now) {
            return new Notice(job, amount + gained, newLevel > 0 ? newLevel : level, start, now);
        }

        private Notice waiting(long now) {
            return new Notice(job, amount, level, start, now);
        }

        private long fadeStart() {
            return last + (level > 0 ? LEVEL_HOLD_MILLIS : HOLD_MILLIS);
        }

        private boolean over(long now) {
            return now >= fadeStart() + FADE_OUT_MILLIS;
        }

        float alpha(long now) {
            float in = (now - start) / (float) FADE_IN_MILLIS;
            float out = 1 - (now - fadeStart()) / (float) FADE_OUT_MILLIS;
            return Math.clamp(Math.min(in, out), 0, 1);
        }

        /** 1 at the moment of a gain, down to 0: the line jumps a little each time. */
        float bump(long now) {
            return Math.clamp(1 - (now - last) / (float) BUMP_MILLIS, 0, 1);
        }
    }

    private final Map<ResourceLocation, Standing> seen = new HashMap<>();
    private final List<Notice> notices = new ArrayList<>();
    private long settleUntil;

    /** For a new player: what they already have is not a gain. */
    void settle(long now) {
        seen.clear();
        notices.clear();
        settleUntil = now + SETTLE_MILLIS;
    }

    void update(long now, boolean windowOpen, Map<ResourceLocation, Standing> jobs) {
        notices.removeIf(notice -> notice.over(now));
        if (windowOpen) {
            notices.replaceAll(notice -> notice.waiting(now));
        }
        jobs.forEach((job, standing) -> {
            Standing before = seen.put(job, standing);
            if (before != null && now >= settleUntil && standing.xp > before.xp) {
                gain(job, standing.xp - before.xp, standing.level > before.level ? standing.level : 0, now);
            }
        });
        seen.keySet().retainAll(jobs.keySet());
    }

    private void gain(ResourceLocation job, long amount, int newLevel, long now) {
        for (int i = 0; i < notices.size(); i++) {
            if (notices.get(i).job.equals(job)) {
                notices.set(i, notices.get(i).add(amount, newLevel, now));
                return;
            }
        }
        notices.add(new Notice(job, amount, newLevel, now, now));
    }

    /** The lines to draw now, the oldest first. */
    List<Notice> shown() {
        return List.copyOf(notices);
    }
}
