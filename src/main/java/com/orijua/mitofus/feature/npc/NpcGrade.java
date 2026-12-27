package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.core.config.ApprenticeBalance;

/**
 * An NPC's growth grade. It says how an NPC grows, never what trade he has or how well he
 * works it: normal NPCs stop early, semi-named ones grow further but still stop, and named ones (gold name, like Nuno)
 * grow without limit, like a player. Super named (the legends) stay out of reach for now.
 * <p>
 * For apprentices it is rolled at hiring: {@link ApprenticeBalance#namedChance()} named,
 * {@link ApprenticeBalance#semiNamedChance()} semi-named, the rest normal. It only touches growth: how much each
 * piece teaches him and the highest level he can reach, both in {@link ApprenticeBalance.Growth}.
 */
public enum NpcGrade {
    NORMAL,
    SEMI_NAMED,
    NAMED;

    /** Experience gained is multiplied by this. */
    public double xpMultiplier() {
        return growth().xpMultiplier();
    }

    /** The highest level he can reach ({@link Integer#MAX_VALUE}: none). */
    public int levelCap() {
        return growth().levelCap().orElse(Integer.MAX_VALUE);
    }

    private ApprenticeBalance.Grade growth() {
        ApprenticeBalance.Growth growth = ApprenticeBalance.current().growth();
        return switch (this) {
            case NORMAL -> growth.normal();
            case SEMI_NAMED -> growth.semiNamed();
            case NAMED -> growth.named();
        };
    }

    /** The grade a roll in [0, 1) gives: by default 1 % named, 9 % semi-named, 90 % normal. */
    public static NpcGrade roll(double roll01) {
        ApprenticeBalance balance = ApprenticeBalance.current();
        if (roll01 < balance.namedChance()) {
            return NAMED;
        }
        return roll01 < balance.namedChance() + balance.semiNamedChance() ? SEMI_NAMED : NORMAL;
    }
}
