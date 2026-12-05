package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.skill.CounterWindow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * A counter: true only while the caster's block window is open (see skill.CounterWindow) and the context's target is the
 * attacker whose blow was blocked, alive, in sight (no solid block in between), within {@code max_distance} blocks and
 * someone the caster may hit. A refused counter costs nothing (conditions are checked before anything is spent). A real block
 * opens the window for {@code window_ticks}, e.g. {"type": "after_block", "window_ticks": 30, "max_distance": 4.5}.
 */
public record AfterBlockCondition(int windowTicks, double maxDistance) implements Condition {
    public static final MapCodec<AfterBlockCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 200).fieldOf("window_ticks").forGetter(AfterBlockCondition::windowTicks),
            Codec.doubleRange(1, 16).fieldOf("max_distance").forGetter(AfterBlockCondition::maxDistance)
    ).apply(instance, AfterBlockCondition::new));

    @Override
    public ConditionType type() {
        return ConditionType.AFTER_BLOCK;
    }

    @Override
    public boolean test(EffectContext context) {
        if (!(context.caster() instanceof ServerPlayer player) || context.target().isEmpty()) {
            return false;
        }
        LivingEntity target = context.target().get();
        return CounterWindow.attacker(player).filter(attacker -> attacker == target).isPresent()
                && player.distanceTo(target) <= maxDistance
                && EffectTargets.canAffect(player, target)
                && EffectTargets.canSee(player, target);
    }
}
