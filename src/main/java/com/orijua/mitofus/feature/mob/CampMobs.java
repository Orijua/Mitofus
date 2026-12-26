package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The creatures of the camps around Covadonga (feature.world.CovadongaCamps). A structure places them without the
 * spawn event that levels other mobs, so they get their level and elite roll here, the first time they join the world,
 * from the nearest player (the camps keep this rule; ordinary spawns in Mitofus use the biome table). Den wolves also hunt players who come near, which vanilla wolves never do.
 */
public final class CampMobs {
    /** Entity tag of every camp creature. */
    public static final String CAMP = Mitofus.MODID + ".camp";
    /** Entity tag of a den wolf: hostile to players. */
    public static final String DEN_WOLF = Mitofus.MODID + ".den_wolf";

    private CampMobs() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(CampMobs::onJoin);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !mob.getTags().contains(CAMP)) {
            return;
        }
        prepare(mob);
    }

    /** Levels a camp creature once (a saved level is kept) and makes a den wolf hostile (goals are not saved, so every join). */
    public static void prepare(Mob mob) {
        MobLevelEvents.levelByNearestPlayer(mob);
        if (mob instanceof Wolf wolf && wolf.getTags().contains(DEN_WOLF) && !wolf.isTame()) {
            wolf.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(wolf, Player.class, true));
        }
    }
}
