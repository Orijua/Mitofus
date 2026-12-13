package com.orijua.mitofus.feature.sancho;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.Goal;
import com.orijua.mitofus.feature.quest.goal.MilestoneGoal;
import com.orijua.mitofus.feature.quest.goal.PlayerCounters;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import java.util.Optional;
import java.util.Set;

/**
 * Reading Sancho's rare book: the reader becomes Sancho's successor, but goes back to level 1 with
 * every stat point and every skill of the old class gone, and {@link SanchoStory#BONUS_POINTS} extra points to spend. Smithing
 * experience stays. Sancho's legacy is completed on the spot, which grants the legendary job, Guadalete's blueprint and, through its
 * milestone, the title "One Who Became a Legend". The legacy is checked first: a second book is refused untouched
 * (nothing is spent or reset) once the legacy is done, or if it can't be started or completed by reading (a datapack that
 * gives it a giver, another goal or a final-class requirement). It only works in Mitofus: in the real world the book is
 * refused untouched, since the reset is destructive.
 */
public final class OrbeAurifero {
    private OrbeAurifero() {
    }

    /** Reads the book the player carries (and spends it); false if they carry none or the legacy can't be taken. */
    public static boolean read(ServerPlayer player) {
        return read(player, Definitions.get(player.level(), ModDatapackRegistries.QUEST, SanchoStory.LEGACY));
    }

    /** {@link #read(ServerPlayer)} with the legacy's definition given: the loaded one in play; tests pass their own. */
    public static boolean read(ServerPlayer player, Optional<QuestDefinition> legacy) {
        Inventory inventory = player.getInventory();
        int slot = -1;
        for (int i = 0; i < inventory.getContainerSize() && slot < 0; i++) {
            if (inventory.getItem(i).is(ModItems.ORBE_AURIFERO.get())) {
                slot = i;
            }
        }
        if (slot < 0) {
            return false;
        }
        if (QuestService.get(player).isCompleted(SanchoStory.LEGACY)) {
            player.displayClientMessage(Component.translatable("message.mitofus.sancho_book_already_read"), false);
            return false;
        }

        PlayerQuests quests = QuestService.get(player);
        if (!quests.isDiscovered(SanchoStory.LEGACY)) {
            player.setData(ModAttachments.PLAYER_QUESTS, quests.discover(SanchoStory.LEGACY));
        }
        if (!QuestService.get(player).isActive(SanchoStory.LEGACY)) {
            QuestService.accept(player, SanchoStory.LEGACY);
        }
        if (!QuestService.get(player).isActive(SanchoStory.LEGACY)) {
            Mitofus.LOGGER.warn("{} can't start Sancho's legacy: the book is left unread", player.getGameProfile().getName());
            return false;
        }
        PlayerStats before = ProgressionService.get(player);
        PlayerStats fresh = PlayerStats.starting(com.orijua.mitofus.core.config.Balance.current());
        PlayerStats after = fresh.withProgress(1, 0, fresh.freePoints() + SanchoStory.BONUS_POINTS).withSmithingXp(before.smithingXp());
        if (legacy.isEmpty() || !completesOnReading(player, legacy.get(), after)) {
            Mitofus.LOGGER.warn("{} can't complete Sancho's legacy by reading: the book is left unread", player.getGameProfile().getName());
            player.displayClientMessage(Component.translatable("message.mitofus.sancho_book_cannot_read"), false);
            return false;
        }

        inventory.removeItem(slot, 1);
        ProgressionService.set(player, after);
        player.setData(ModAttachments.PLAYER_SKILLS, PlayerSkills.EMPTY);

        GoalTracker.milestone(player, SanchoStory.READ);
        QuestService.Result claimed = QuestService.claim(player, SanchoStory.LEGACY);
        if (claimed != QuestService.Result.SUCCESS) {
            Mitofus.LOGGER.error("{} read Sancho's book but the legacy was not completed: {}", player.getGameProfile().getName(), claimed);
        }
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));

        player.displayClientMessage(Component.translatable("message.mitofus.read_orbe"), false);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.6f);
        return true;
    }

    /**
     * Whether claiming the active legacy right after reading would succeed, checked before anything is spent: it must have no giver
     * (it is claimed where the player stands), fit the reader once back at level 1, and have its goal met once the reading milestone counts.
     */
    static boolean completesOnReading(ServerPlayer player, QuestDefinition legacy, PlayerStats after) {
        PlayerQuests quests = QuestService.get(player);
        Integer stored = quests.active().get(SanchoStory.LEGACY);
        if (stored == null || legacy.giver().isPresent()
                || !legacy.fitsFinalClass(Set.copyOf(player.getData(ModAttachments.PLAYER_CLASSES).classIds()), after.level())) {
            return false;
        }
        Goal goal = legacy.goalFor(SanchoStory.LEGACY, quests);
        PlayerCounters counters = player.getData(ModAttachments.PLAYER_COUNTERS).increment(MilestoneGoal.counterKey(SanchoStory.READ));
        return QuestService.progress(goal, stored, counters, after) >= goal.target();
    }
}
