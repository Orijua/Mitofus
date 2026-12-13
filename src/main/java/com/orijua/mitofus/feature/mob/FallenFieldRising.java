package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.world.FallenField;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Lord of the Bones rising on the Field of the Fallen ({@link FallenField}, #392 of the design repository): at night,
 * when a player comes near the cracked stone, it rises with a level above the player's (see {@link BossRising}, shared with
 * the other region bosses). The numbers are the {@code rising} part of {@code boss/bone_lord.json}.
 */
public final class FallenFieldRising {
    /** Entity tag of a Lord of the Bones that rose from a stone (and may sink back into it). */
    public static final String RISEN_TAG = BossRising.RISEN_TAG;
    /** Reached by every player credited with a Lord of the Bones kill; it solves the field's rumour. */
    public static final ResourceLocation DEFEATED = Mitofus.id("bone_lord_defeated");
    static final String REST_UNTIL = BossRising.REST_UNTIL;
    static final String RISING_AT = BossRising.RISING_AT;
    static final String BOSS = BossRising.BOSS;

    public static final BossRising.Site SITE = new BossRising.Site(FallenField.STONE_TAG, ModEntities.BONE_LORD,
            () -> BossBalance.boneLord().rising(), true, "message.mitofus.fallen_field_tremble", "message.mitofus.fallen_field_rises",
            DEFEATED, SoundEvents.WARDEN_EMERGE, SoundEvents.WITHER_SKELETON_AMBIENT, ParticleTypes.SOUL, ParticleTypes.SOUL_FIRE_FLAME);

    private FallenFieldRising() {
    }

    /** Night is from dusk (13000) to dawn (23000) of the day cycle. */
    public static boolean isNight(long dayTime) {
        return BossRising.isNight(dayTime);
    }

    /** One check of every field stone near {@code players} (the level's, or a test's), with {@code night} as the time of day. */
    public static void tick(ServerLevel level, List<? extends Player> players, boolean night) {
        BossRising.tick(SITE, level, players, night);
    }

    /** The field stones within {@code radius} blocks of a spot. */
    public static List<Marker> stonesNear(ServerLevel level, double x, double y, double z, double radius) {
        return BossRising.stonesNear(SITE, level, x, y, z, radius);
    }

    /** The Lord of the Bones that rose from {@code stone}, if it is alive and loaded. */
    public static Optional<BoneLord> bossOf(ServerLevel level, Marker stone) {
        return BossRising.bossOf(level, stone).filter(BoneLord.class::isInstance).map(BoneLord.class::cast);
    }

    /** Sinks a healed, left-alone risen Lord of the Bones back into its stone, with its guards. Returns whether it sank. */
    public static boolean sinkIfLeft(BoneLord boss, int ticksSinceHurt) {
        return BossRising.sinkIfLeft(SITE, boss, ticksSinceHurt, ParticleTypes.SOUL, () -> {
            for (Entity guard : new ArrayList<Entity>(boss.raisedGuards())) {
                guard.discard();
            }
        });
    }

    /** A risen Lord of the Bones fell: its stone rests. */
    public static void defeated(ServerLevel level, BoneLord boss) {
        BossRising.defeated(SITE, level, boss);
    }
}
