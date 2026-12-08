package com.orijua.mitofus.feature.guide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Where a player is in the first-steps guide.
 *
 * @param statusOpened whether they have opened the character window with its key at least once
 * @param kHintsShown  how many "press K" hints they have seen
 */
public record GuideState(boolean statusOpened, int kHintsShown) {
    public static final GuideState NEW = new GuideState(false, 0);

    public static final Codec<GuideState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("status_opened", false).forGetter(GuideState::statusOpened),
            Codec.INT.optionalFieldOf("k_hints_shown", 0).forGetter(GuideState::kHintsShown)
    ).apply(instance, GuideState::new));

    public GuideState opened() {
        return new GuideState(true, kHintsShown);
    }

    public GuideState hinted() {
        return new GuideState(statusOpened, kHintsShown + 1);
    }
}
