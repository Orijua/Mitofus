package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.save.PreservedAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Optional;

/**
 * The jobs that are learned once and keep their own level (those with a {@code job_xp} file, see {@link JobXpBalance}): the only place
 * that writes {@link PlayerProfessions}. Taking the job teaches it for good; from then on its work gives XP whatever the current job
 * is. The bonuses and skills of the current job are not decided here ({@link ClassService}).
 */
public final class ProfessionService {
    private static final String ATTACHMENT = "player_professions";

    private ProfessionService() {
    }

    public static PlayerProfessions get(Player player) {
        return player.getData(ModAttachments.PLAYER_PROFESSIONS);
    }

    public static Optional<JobXpBalance> balance(Player player, ResourceLocation job) {
        return Definitions.get(player.level(), ModDatapackRegistries.JOB_XP, job);
    }

    /** The earned level of {@code job}, or empty if it has none or the player has not learned it. Works on both sides. */
    public static Optional<ProfessionLevel> level(Player player, ResourceLocation job) {
        Integer xp = get(player).xp().get(job);
        if (xp == null) {
            return Optional.empty();
        }
        return balance(player, job).flatMap(balance -> definition(player, job)
                .map(definition -> ProfessionLevel.of(xp, definition.maxLevel(), balance)));
    }

    /** Whether {@code job} is learned for good when taken. The job itself says so, so a missing {@code job_xp} file loses no learning. */
    private static boolean learnable(ServerPlayer player, ResourceLocation job) {
        return balance(player, job).isPresent() || definition(player, job).filter(JobDefinition::earnedLevel).isPresent();
    }

    private static Optional<JobDefinition> definition(Player player, ResourceLocation job) {
        return Definitions.get(player.level(), ModDatapackRegistries.JOB, job);
    }

    /**
     * Whether taking {@code job} must wait because the player's saved professions could not be read (they are told): it would be paid
     * for but not learned.
     */
    static boolean learningBlocked(ServerPlayer player, ResourceLocation job) {
        return learnable(player, job) && PreservedAttachments.blocked(player, ATTACHMENT);
    }

    /** Teaches {@code job} for good if it has a level of its own; learning it again changes nothing. */
    static void learn(ServerPlayer player, ResourceLocation job) {
        if (learnable(player, job)) {
            store(player, get(player).learn(job));
        }
    }

    /** At login: a player who already held the job before it had a level of its own has learned it. No other job is assumed. */
    static void learnCurrentJob(ServerPlayer player) {
        ClassService.currentJob(player).ifPresent(job -> learn(player, job));
    }

    /**
     * A finished piece of work on {@code state}: its XP goes to every learned job that counts it and still exists, the same in every world. Only a real
     * player in Survival or Adventure earns it, not a machine acting as one.
     */
    public static void worked(ServerPlayer player, JobXpBalance.Activity activity, BlockState state) {
        if (player instanceof FakePlayer || !player.gameMode.isSurvival()) {
            return;
        }
        PlayerProfessions professions = get(player);
        for (ResourceLocation job : professions.xp().keySet()) {
            if (definition(player, job).isEmpty()) {
                continue;
            }
            JobXpBalance.Reward reward = balance(player, job).map(balance -> balance.activities().get(activity)).orElse(null);
            if (reward != null && state.is(reward.blocks())) {
                professions = professions.addXp(job, reward.xp());
            }
        }
        store(player, professions);
    }

    /** Saves a change, unless the original could not be read: nothing may be written beside a value that is not the real one. */
    private static void store(ServerPlayer player, PlayerProfessions professions) {
        if (!professions.equals(get(player)) && !PreservedAttachments.unresolved(player, ATTACHMENT)) {
            player.setData(ModAttachments.PLAYER_PROFESSIONS, professions);
        }
    }
}
