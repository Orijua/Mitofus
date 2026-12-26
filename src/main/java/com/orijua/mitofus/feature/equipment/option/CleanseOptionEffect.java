package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Comparator;

/**
 * While held, removes one harmful status (the longest) as soon as one lands, then rests, e.g. the Jet Wand.
 * The value is the rest in seconds; it shows as the item cooldown.
 */
public record CleanseOptionEffect() implements OptionEffect {
    /** Played for the wearer when a status was really removed. */
    public static final ResourceLocation CUE = Mitofus.id("option/cleanse");
    public static final MapCodec<CleanseOptionEffect> CODEC = MapCodec.unit(new CleanseOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.CLEANSE;
    }

    @Override
    public Component formatValue(float value) {
        return Component.translatable("option.mitofus.every_seconds", String.format("%.0f", value));
    }

    @Override
    public void tickWorn(ServerPlayer wearer, float value) {
        if (OptionCooldowns.resting(wearer)) {
            return;
        }
        wearer.getActiveEffects().stream()
                .filter(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                .max(Comparator.comparingInt(MobEffectInstance::getDuration))
                .ifPresent(effect -> {
                    boolean removed = wearer.removeEffect(effect.getEffect());
                    OptionCooldowns.rest(wearer, Math.round(value * 20));
                    if (removed) {
                        VfxEvents.toSelf(wearer, CUE);
                    }
                });
    }
}
