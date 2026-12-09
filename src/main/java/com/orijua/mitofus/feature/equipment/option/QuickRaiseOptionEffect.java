package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;

/**
 * The shield starts blocking sooner after it is raised, e.g. the Leather Adarga. The value is the head start in game
 * ticks: a plain shield blocks after 5 ticks, so 2 makes it block after 3. Coverage and the block itself stay vanilla.
 */
public record QuickRaiseOptionEffect() implements OptionEffect {
    public static final MapCodec<QuickRaiseOptionEffect> CODEC = MapCodec.unit(new QuickRaiseOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.QUICK_RAISE;
    }

    @Override
    public Component formatValue(float value) {
        return Component.translatable("option.mitofus.quick_raise.value", Math.round(value));
    }

    @Override
    public int raiseHeadStart(float value) {
        return Math.round(value);
    }
}
