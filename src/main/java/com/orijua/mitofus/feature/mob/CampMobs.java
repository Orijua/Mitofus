package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.feature.progression.ProgressionService;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The creatures of the camps around Covadonga (feature.world.CovadongaCamps). A structure places them without the
 * spawn event that levels other mobs, so they get their level and elite roll here, the first time they join the world,
 * from the nearest player as in Mitofus. Den wolves also hunt players who come near, which vanilla wolves never do; the
 * trail pack's wolves hunt only as the trail tells them.
 */
public final class CampMobs {
    /** Entity tag of every camp creature. */
    public static final String CAMP = Mitofus.MODID + ".camp";
    /** Entity tag of a den wolf: hostile to players. */
    public static final String DEN_WOLF = Mitofus.MODID + ".den_wolf";
    /**
     * Entity tag of a wolf of the explorer's trail pack (feature.world.ExplorerTrail): it picks no prey of its own and calls
     * no other wolf; the trail decides whom it notices, calls and lets go of.
     */
    public static final String TRAIL_WOLF = Mitofus.MODID + ".trail_wolf";
    private static final double PLAYER_RANGE = 128.0;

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

    /** Levels a camp creature once (a saved level is kept; a trail wolf is never an elite) and makes a den wolf hostile (goals are not saved, so every join). */
    public static void prepare(Mob mob) {
        if (!MobLevelService.get(mob).isLeveled()) {
            Player nearest = mob.level().getNearestPlayer(mob, PLAYER_RANGE);
            int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
            MobBalance balance = MobBalance.current();
            MobLevel level = MobLevelRules.roll(balance, playerLevel, mob.getRandom());
            if (mob.getTags().contains(TRAIL_WOLF)) {
                level = new MobLevel(level.level(), false);
            }
            MobLevelService.assign(mob, level, balance);
        }
        if (mob instanceof Wolf wolf && wolf.getTags().contains(DEN_WOLF) && !wolf.isTame()) {
            wolf.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(wolf, Player.class, true));
        }
        if (mob instanceof Wolf wolf && wolf.getTags().contains(TRAIL_WOLF)) {
            wolf.targetSelector.removeAllGoals(goal -> true);
        }
    }
}
