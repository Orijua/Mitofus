package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

/**
 * The raised shield blocks blows from every side, not only from the front, e.g. the Wall Pavise (which also roots its
 * holder in place). Damage no shield can stop is not blocked. The value is unused (1).
 */
public record BlockAllSidesOptionEffect() implements OptionEffect {
    public static final MapCodec<BlockAllSidesOptionEffect> CODEC = MapCodec.unit(new BlockAllSidesOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.BLOCK_ALL_SIDES;
    }

    @Override
    public Component formatValue(float value) {
        return Component.empty();
    }

    @Override
    public void onShieldBlock(ServerPlayer blocker, LivingShieldBlockEvent event, float value) {
        if (!event.getBlocked() && blocker.isUsingItem() && event.getDamageSource().getDirectEntity() != null
                && !event.getDamageSource().is(DamageTypeTags.BYPASSES_SHIELD)) {
            event.setBlocked(true);
        }
    }
}
