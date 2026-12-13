package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.TarascaBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.world.TarascaHollow;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * La Tarasca digging out at the Tarasca's Hollow ({@link TarascaHollow}, #403): day or night, when a player comes near the
 * split boulder, the ground shakes and it digs out with a level above the player's (see {@link BossRising}). The numbers are
 * the {@code rising} part of {@code tarasca/default.json}.
 */
public final class TarascaRising {
    /** Reached by every player credited with a Tarasca kill; it solves the hollow's rumour. */
    public static final ResourceLocation DEFEATED = Mitofus.id("tarasca_defeated");
    private static final BlockParticleOption EARTH = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());

    public static final BossRising.Site SITE = new BossRising.Site(TarascaHollow.STONE_TAG, ModEntities.TARASCA,
            () -> TarascaBalance.current().rising(), false, "message.mitofus.tarasca_hollow_tremble", "message.mitofus.tarasca_hollow_rises",
            DEFEATED, SoundEvents.WARDEN_DIG, SoundEvents.RAVAGER_ROAR, EARTH, EARTH);

    private TarascaRising() {
    }

    /** Digs a healed, left-alone risen Tarasca back into the hollow. Returns whether it did. */
    public static boolean sinkIfLeft(Tarasca boss, int ticksSinceHurt) {
        return BossRising.sinkIfLeft(SITE, boss, ticksSinceHurt, EARTH, () -> { });
    }
}
