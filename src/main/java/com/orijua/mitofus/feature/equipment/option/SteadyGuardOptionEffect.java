package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;

/**
 * While the shield is raised, its holder is not knocked back, e.g. the Tarasca Shell (#403): a charge or a blow still
 * lands on the shield, but the holder keeps their footing. The value is unused (1).
 */
public record SteadyGuardOptionEffect() implements OptionEffect {
    public static final MapCodec<SteadyGuardOptionEffect> CODEC = MapCodec.unit(new SteadyGuardOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.STEADY_GUARD;
    }

    @Override
    public Component formatValue(float value) {
        return Component.empty();
    }

    @Override
    public boolean steadiesWhileRaised(float value) {
        return true;
    }
}
