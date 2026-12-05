package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Less hunger while worn, e.g. the Pilgrim's Gambeson. The value is the share of new exhaustion given back
 * (0.2 = 20%). One piece of a set carries it (two pieces with it would not add up). Checked once a second: the exhaustion gained since the last
 * check is reduced (a spent hunger point, when exhaustion wraps past 4, is counted too).
 */
public record HungerReductionOptionEffect() implements OptionEffect {
    public static final MapCodec<HungerReductionOptionEffect> CODEC = MapCodec.unit(new HungerReductionOptionEffect());
    /** Exhaustion seen at the last check, per player; transient (a restart only loses one second). */
    private static final Map<UUID, Float> LAST = new WeakHashMap<>();

    @Override
    public OptionEffectType type() {
        return OptionEffectType.HUNGER_REDUCTION;
    }

    @Override
    public Component formatValue(float value) {
        return Component.literal(String.format("-%.0f%%", value * 100));
    }

    @Override
    public void tickWorn(ServerPlayer wearer, float value) {
        FoodData food = wearer.getFoodData();
        float now = food.getExhaustionLevel();
        Float last = LAST.get(wearer.getUUID());
        if (last != null) {
            float gained = gained(last, now);
            if (gained > 0) {
                now = Math.max(0, now - gained * value);
                food.setExhaustion(now);
            }
        }
        LAST.put(wearer.getUUID(), now);
    }

    /** Exhaustion gained between two checks; it wraps by 4 each time a hunger or saturation point is spent. */
    public static float gained(float last, float now) {
        return now >= last ? now - last : now + 4.0f - last;
    }
}
