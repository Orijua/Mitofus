package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.effect.status.StatusService;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

import java.util.Optional;

/**
 * A hit gives a status to every enemy around the target, then the weapon rests, e.g. the Bell Mace's stun:
 * {"type": "area_effect", "effect": "mitofus:stunned", "duration": 10, "cooldown": 160}. The value is the radius in
 * blocks. The rest is the weapon's item cooldown, so it shows on the hotbar. An optional {@code vfx.hit} cue plays once on
 * the struck target when at least one enemy got the status.
 */
public record AreaEffectOptionEffect(Holder<MobEffect> effect, int duration, int amplifier, int cooldown, Optional<Vfx> vfx) implements OptionEffect {
    public static final MapCodec<AreaEffectOptionEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(AreaEffectOptionEffect::effect),
            Codec.intRange(1, 72_000).fieldOf("duration").forGetter(AreaEffectOptionEffect::duration),
            Codec.intRange(0, 9).optionalFieldOf("amplifier", 0).forGetter(AreaEffectOptionEffect::amplifier),
            Codec.intRange(0, 12_000).optionalFieldOf("cooldown", 0).forGetter(AreaEffectOptionEffect::cooldown),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(AreaEffectOptionEffect::vfx)
    ).apply(instance, AreaEffectOptionEffect::new));

    @Override
    public OptionEffectType type() {
        return OptionEffectType.AREA_EFFECT;
    }

    @Override
    public Component formatValue(float value) {
        return Component.translatable("option.mitofus.blocks", String.format("%.0f", value));
    }

    @Override
    public void onHit(ServerPlayer attacker, LivingEntity target, float damageDealt, float value) {
        if (OptionCooldowns.resting(attacker)) {
            return;
        }
        boolean applied = false;
        for (LivingEntity enemy : attacker.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(value),
                e -> e instanceof Enemy && e.isAlive() && e.distanceTo(target) <= value)) {
            applied |= StatusService.refresh(enemy, new MobEffectInstance(effect, duration, amplifier), attacker);
        }
        if (applied) {
            // Once per proc, on the struck target, however many enemies it reached.
            vfx.flatMap(Vfx::hit).ifPresent(cue -> VfxEvents.on(attacker, cue, target));
        }
        OptionCooldowns.rest(attacker, cooldown);
    }
}
