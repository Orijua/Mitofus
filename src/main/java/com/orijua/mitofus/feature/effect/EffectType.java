package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.StringRepresentable;

import java.util.function.Supplier;

public enum EffectType implements StringRepresentable {
    AREA_DAMAGE("area_damage", () -> AreaDamageEffect.CODEC),
    SELF_BUFF("self_buff", () -> SelfBuffEffect.CODEC),
    STONE_SKIN("stone_skin", () -> StoneSkinEffect.CODEC),
    PROJECTILE("projectile", () -> ProjectileEffect.CODEC),
    AREA_BUFF("area_buff", () -> AreaBuffEffect.CODEC),
    ARROW_SHOT("arrow_shot", () -> ArrowShotEffect.CODEC),
    LEAP("leap", () -> LeapEffect.CODEC);

    public static final Codec<EffectType> CODEC = StringRepresentable.fromEnum(EffectType::values);

    private final String name;
    private final Supplier<MapCodec<? extends Effect>> codec;

    EffectType(String name, Supplier<MapCodec<? extends Effect>> codec) {
        this.name = name;
        this.codec = codec;
    }

    public MapCodec<? extends Effect> codec() {
        return codec.get();
    }

    /** Whether an effect of this kind hurts others (refused while the caster is stunned). */
    public boolean dealsDamage() {
        return switch (this) {
            case AREA_DAMAGE, PROJECTILE, ARROW_SHOT -> true;
            case SELF_BUFF, STONE_SKIN, AREA_BUFF, LEAP -> false;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
