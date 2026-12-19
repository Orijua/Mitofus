package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

import java.util.Optional;

/**
 * A blocked blow sends part of its damage back to the attacker, e.g. the Taifa Rodela at night:
 * {"type": "reflect_on_block", "night_only": true}. The value is the share sent back (0.2 = 20%). An optional
 * {@code vfx.hit} cue plays on the shield's holder when the damage sent back lands. After a reflection the holder
 * cannot reflect again for {@code cooldown} ticks (0 = no rest); the shield still blocks normally meanwhile. The rest is kept
 * on the holder, not as an item cooldown, because an item cooldown would also stop the shield from being raised.
 */
public record ReflectOnBlockOptionEffect(boolean nightOnly, int cooldown, Optional<Vfx> vfx) implements OptionEffect {
    public static final MapCodec<ReflectOnBlockOptionEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("night_only", false).forGetter(ReflectOnBlockOptionEffect::nightOnly),
            Codec.intRange(0, 12_000).optionalFieldOf("cooldown", 0).forGetter(ReflectOnBlockOptionEffect::cooldown),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(ReflectOnBlockOptionEffect::vfx)
    ).apply(instance, ReflectOnBlockOptionEffect::new));

    @Override
    public OptionEffectType type() {
        return OptionEffectType.REFLECT_ON_BLOCK;
    }

    @Override
    public Component formatValue(float value) {
        return nightOnly
                ? Component.translatable("option.mitofus.at_night", String.format("%.0f%%", value * 100))
                : Component.literal(String.format("%.0f%%", value * 100));
    }

    /** Game tick until which the holder does not reflect, in its persistent data. */
    private static final String REST_UNTIL_TAG = "mitofus_reflect_rest_until";

    @Override
    public void onShieldBlock(ServerPlayer blocker, LivingShieldBlockEvent event, float value) {
        if (!event.getBlocked() || (nightOnly && !blocker.level().isNight())) {
            return;
        }
        long now = blocker.level().getGameTime();
        if (now < blocker.getPersistentData().getLong(REST_UNTIL_TAG)) {
            return;
        }
        if (event.getDamageSource().getEntity() instanceof LivingEntity attacker && attacker != blocker && attacker.isAlive()) {
            float back = event.getBlockedDamage() * value;
            if (back > 0 && attacker.hurt(blocker.damageSources().thorns(blocker), back)) {
                if (cooldown > 0) {
                    blocker.getPersistentData().putLong(REST_UNTIL_TAG, now + cooldown);
                }
                // On the shield's holder, where the blow was turned back.
                vfx.flatMap(Vfx::hit).ifPresent(cue -> VfxEvents.on(blocker, cue, blocker));
            }
        }
    }
}
