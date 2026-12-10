package com.orijua.mitofus.feature.quest.goal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.progression.PlayerStats;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

import java.util.Optional;

/**
 * Kill {@code count} mobs, optionally of one {@code entity} type, and optionally only kills made at night. {@code hostile}
 * counts only kills worth full XP (monsters, neutral mobs and bosses; see ProgressionEvents.kindOf) in any world, and
 * ignores the other two filters. {@code arrow_from} counts only kills by an arrow shot from at least that many blocks away
 * (see GoalTracker); with {@code hostile} it counts only hostile ones, and it ignores the other filters.
 */
public record KillGoal(Optional<EntityType<?>> entity, int count, boolean atNight, boolean hostile, Optional<Integer> arrowFrom) implements Goal {
    /** The counter of hostile kills, in any world. */
    public static final String HOSTILE_KEY = "kill_hostile";

    public static final MapCodec<KillGoal> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().optionalFieldOf("entity").forGetter(KillGoal::entity),
            Codec.intRange(1, 100_000).fieldOf("count").forGetter(KillGoal::count),
            Codec.BOOL.optionalFieldOf("at_night", false).forGetter(KillGoal::atNight),
            Codec.BOOL.optionalFieldOf("hostile", false).forGetter(KillGoal::hostile),
            Codec.intRange(1, 256).optionalFieldOf("arrow_from").forGetter(KillGoal::arrowFrom)
    ).apply(instance, KillGoal::new));

    public KillGoal(Optional<EntityType<?>> entity, int count) {
        this(entity, count, false);
    }

    public KillGoal(Optional<EntityType<?>> entity, int count, boolean atNight) {
        this(entity, count, atNight, false, Optional.empty());
    }

    /** The counter of kills by an arrow from {@code blocks} or more away; hostile ones only when {@code hostile}. */
    public static String arrowKey(int blocks, boolean hostile) {
        return (hostile ? "kill_hostile_arrow/" : "kill_arrow/") + blocks;
    }

    public static String counterKey(Optional<EntityType<?>> entity) {
        return counterKey(entity, false);
    }

    /** Night kills count twice: once in the normal counters and once in these {@code kill_night} ones. */
    public static String counterKey(Optional<EntityType<?>> entity, boolean atNight) {
        String base = atNight ? "kill_night" : "kill";
        return entity.map(type -> base + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(type)).orElse(base);
    }

    @Override
    public GoalType type() {
        return GoalType.KILL;
    }

    @Override
    public int target() {
        return count;
    }

    @Override
    public int progress(PlayerCounters counters, PlayerStats stats) {
        if (arrowFrom.isPresent()) {
            return counters.get(arrowKey(arrowFrom.get(), hostile));
        }
        return counters.get(hostile ? HOSTILE_KEY : counterKey(entity, atNight));
    }

    @Override
    public Component describe() {
        if (arrowFrom.isPresent()) {
            return Component.translatable(hostile ? "goal.mitofus.kill_hostile_arrow" : "goal.mitofus.kill_arrow", count, arrowFrom.get());
        }
        if (hostile) {
            return Component.translatable("goal.mitofus.kill_hostile", count);
        }
        String suffix = atNight ? "_night" : "";
        return entity.map(type -> Component.translatable("goal.mitofus.kill_entity" + suffix, count, type.getDescription()))
                .orElse(Component.translatable("goal.mitofus.kill" + suffix, count));
    }
}
