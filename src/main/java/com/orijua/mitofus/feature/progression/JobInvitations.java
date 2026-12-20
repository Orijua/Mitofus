package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import javax.annotation.Nullable;

/**
 * Jobs an artisan teaches after their trial (Ferrán and the blacksmith job first). A job with a {@code learn_quest} is closed to the
 * Profile until the player completes that quest; the completed quest is the artisan's invitation, kept for good, and the player
 * accepts it at the artisan when they choose. Accepting goes through the ordinary job rules ({@link ClassService#chooseJob} for a
 * first job, {@link ClassService#changeJob} otherwise: the first change free, then the job's {@code change_cost}). Nothing new is
 * saved: the invitation is read from the quests and the current job. Every check reads state the client also has, so the
 * windows show the same answer the server gives.
 */
public final class JobInvitations {
    private JobInvitations() {
    }

    /** Whether a player with these quests may choose or change to {@code job}: it names no trial, or the trial is completed. */
    public static boolean invited(JobDefinition job, PlayerQuests quests) {
        return job.learnQuest().map(quests::isCompleted).orElse(true);
    }

    public static boolean invited(Player player, JobDefinition job) {
        return invited(job, QuestService.get(player));
    }

    /**
     * The job {@code npc} invites the player to learn now: a selectable job whose trial is one of {@code npc}'s quests, completed,
     * that is not the player's job already. Empty while the player holds a legendary job, so it is never offered as a downgrade.
     */
    public static Optional<Definitions.Entry<JobDefinition>> offered(Player player, EntityType<?> npc) {
        PlayerClasses classes = player.getData(ModAttachments.PLAYER_CLASSES);
        boolean legendary = classes.job().flatMap(job -> Definitions.get(player.level(), ModDatapackRegistries.JOB, job))
                .map(JobDefinition::legendary).orElse(false);
        if (legendary) {
            return Optional.empty();
        }
        PlayerQuests quests = QuestService.get(player);
        return Definitions.all(player.level(), ModDatapackRegistries.JOB).stream()
                .filter(entry -> entry.value().selectable() && classes.job().filter(entry.id()::equals).isEmpty())
                .filter(entry -> entry.value().learnQuest().filter(quests::isCompleted)
                        .flatMap(quest -> Definitions.get(player.level(), ModDatapackRegistries.QUEST, quest))
                        .filter(quest -> quest.isGivenBy(npc)).isPresent())
                .findFirst();
    }

    /**
     * The player accepts the invitation to learn {@code jobId} at {@code npc}: refused unless that NPC is alive, within reach and
     * offers that job now ({@link #offered}). Then the ordinary rules apply, so a second click (the job is already theirs) or a purse
     * that cannot pay changes nothing and keeps the invitation.
     */
    public static boolean learn(ServerPlayer player, @Nullable Entity npc, ResourceLocation jobId) {
        if (npc == null || !npc.isAlive() || npc.distanceToSqr(player) > QuestService.GIVER_REACH * QuestService.GIVER_REACH) {
            return false;
        }
        Optional<Definitions.Entry<JobDefinition>> offer = offered(player, npc.getType());
        if (offer.isEmpty() || !offer.get().id().equals(jobId)) {
            return false;
        }
        return ClassService.classes(player).job().isEmpty() ? ClassService.chooseJob(player, jobId) : ClassService.changeJob(player, jobId);
    }

    /** Where the player learns {@code jobId}: its "job.&lt;namespace&gt;.&lt;path&gt;.learn_hint" line. */
    public static Component hint(ResourceLocation jobId) {
        return Component.translatable("job." + jobId.getNamespace() + "." + jobId.getPath() + ".learn_hint");
    }
}
