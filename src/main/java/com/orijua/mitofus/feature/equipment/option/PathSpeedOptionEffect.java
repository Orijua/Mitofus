package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.Mitofus;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;

/**
 * Faster on path blocks while worn, e.g. the Pilgrim's Gambeson coat. The value is the speed bonus (0.1 = +10%).
 * Checked once a second; the modifier carries the equipment prefix, so taking the piece off clears it too. One piece of
 * a set carries it (two pieces with it would not add up).
 */
public record PathSpeedOptionEffect() implements OptionEffect {
    public static final MapCodec<PathSpeedOptionEffect> CODEC = MapCodec.unit(new PathSpeedOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.PATH_SPEED;
    }

    @Override
    public Component formatValue(float value) {
        return Component.literal(String.format("+%.1f%%", value * 100));
    }

    @Override
    public void tickWorn(ServerPlayer wearer, float value) {
        AttributeInstance speed = wearer.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        var id = Mitofus.id("equip_path_speed");
        speed.removeModifier(id);
        if (onPath(wearer)) {
            speed.addTransientModifier(new AttributeModifier(id, value, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** A path block is a little lower than a full block, so the player stands inside it or just on it. */
    public static boolean onPath(ServerPlayer player) {
        return player.level().getBlockState(player.getOnPos()).is(Blocks.DIRT_PATH)
                || player.level().getBlockState(player.blockPosition()).is(Blocks.DIRT_PATH);
    }
}
