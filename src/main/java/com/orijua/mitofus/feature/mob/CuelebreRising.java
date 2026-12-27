package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.world.CuelebreCave;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * The Cuélebre in its cave ({@link CuelebreCave}): it lies asleep on its gold, and day or night, when a player comes near the
 * heap, the coins tinkle, one eye opens and it wakes with a level above the player's (see {@link BossRising}). The numbers are
 * the {@code rising} part of {@code cuelebre/default.json}.
 */
public final class CuelebreRising {
    /** Reached by every player credited with its defeat; it settles the rumour of its cave. */
    public static final ResourceLocation DEFEATED = Mitofus.id("cuelebre_defeated");
    /** It is there asleep for whoever is this close: further than anybody sees it from the mouth of the cave. */
    private static final double SLEEP_RANGE = 40.0;

    private static final BlockParticleOption GOLD = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RAW_GOLD_BLOCK.defaultBlockState());

    public static final BossRising.Site SITE = new BossRising.Site(CuelebreCave.STONE_TAG, ModEntities.CUELEBRE,
            () -> CuelebreBalance.current().rising(), false, "message.mitofus.cuelebre_stirs", "message.mitofus.cuelebre_wakes", DEFEATED,
            SoundEvents.CHAIN_STEP, SoundEvents.RAVAGER_ROAR, GOLD, GOLD, SLEEP_RANGE);

    private CuelebreRising() {
    }
}
