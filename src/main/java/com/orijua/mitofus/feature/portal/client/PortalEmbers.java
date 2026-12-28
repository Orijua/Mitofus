package com.orijua.mitofus.feature.portal.client;

import com.orijua.mitofus.core.registry.ModParticles;
import com.orijua.mitofus.feature.portal.PortalBlock;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The embers and golden motes that drift out of a portal, and its low hum. Client only. */
public final class PortalEmbers {
    private PortalEmbers() {
    }

    public static void spawn(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(300) == 0) {
            level.playLocalSound(pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5f, 0.6f, false);
        }
        if (random.nextFloat() >= 0.5f * VfxSettings.intensity().factor()) {
            return;
        }
        boolean acrossX = state.getValue(PortalBlock.AXIS) == Direction.Axis.X;
        double across = random.nextDouble();
        double out = 0.5 + (random.nextBoolean() ? 0.25 : -0.25);
        double drift = (out - 0.5) * 0.08;
        level.addParticle(random.nextInt(3) == 0 ? ModParticles.LIGHT_MOTE.get() : ModParticles.FIRE_EMBER.get(),
                pos.getX() + (acrossX ? across : out), pos.getY() + random.nextDouble(), pos.getZ() + (acrossX ? out : across),
                acrossX ? 0 : drift, 0.02, acrossX ? drift : 0);
    }
}
