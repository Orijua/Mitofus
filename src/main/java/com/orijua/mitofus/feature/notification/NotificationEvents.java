package com.orijua.mitofus.feature.notification;

import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import com.orijua.mitofus.feature.progression.ClassChangedEvent;
import com.orijua.mitofus.feature.progression.LevelUpEvent;
import com.orijua.mitofus.feature.progression.TitleEarnedEvent;
import com.orijua.mitofus.feature.quest.QuestCompletedEvent;
import com.orijua.mitofus.feature.quest.QuestDiscoveredEvent;
import com.orijua.mitofus.feature.smithing.ItemForgedEvent;
import com.orijua.mitofus.feature.talent.TalentRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Turns domain events into Mitofus system windows on the player's screen. The chat messages stay as a log. */
public final class NotificationEvents {
    /** Test seam: when set, every window sent is also handed to it. Game tests only. */
    private static java.util.function.Consumer<SystemNotification> recorder;

    private NotificationEvents() {
    }

    /** Records every window sent while {@code body} runs. For game tests. */
    public static void recording(java.util.function.Consumer<SystemNotification> sink, Runnable body) {
        java.util.function.Consumer<SystemNotification> previous = recorder;
        recorder = sink;
        try {
            body.run();
        } finally {
            recorder = previous;
        }
    }

    private static void deliver(ServerPlayer player, SystemNotification notification) {
        if (recorder != null) {
            recorder.accept(notification);
        }
        PacketDistributor.sendToPlayer(player, new SystemNotificationPayload(notification));
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(NotificationEvents::onLevelUp);
        gameBus.addListener(NotificationEvents::onTitleEarned);
        gameBus.addListener(NotificationEvents::onQuestCompleted);
        gameBus.addListener(NotificationEvents::onClassChanged);
        gameBus.addListener(NotificationEvents::onQuestDiscovered);
        gameBus.addListener(NotificationEvents::onForged);
    }

    private static void onLevelUp(LevelUpEvent event) {
        int points = (event.newLevel() - event.previousLevel()) * Balance.current().statPointsPerLevel();
        send(event.player(), Kind.LEVEL_UP, List.of(
                Component.translatable("notification.mitofus.level_up.body", event.newLevel()),
                Component.translatable("notification.mitofus.level_up.points", points),
                Component.translatable("notification.mitofus.level_up.talent_points",
                        TalentRules.pointsEarned(event.newLevel() - event.previousLevel()))));
    }

    private static void onTitleEarned(TitleEarnedEvent event) {
        Definitions.get(event.player().level(), ModDatapackRegistries.TITLE, event.title()).ifPresent(title -> {
            if (title.rare()) {
                sendGrand(event.player(), Kind.RARE_TITLE, nameAndDescription(title.name(), title.description()), new ItemStack(Items.NAME_TAG));
            } else {
                send(event.player(), Kind.TITLE, nameAndDescription(title.name(), title.description()));
            }
        });
    }

    /** A Legendary (or Ancestral) piece out of the anvil is a big moment. */
    private static void onForged(ItemForgedEvent event) {
        if (event.rating().ordinal() >= ItemRating.LEGENDARY.ordinal()) {
            sendGrand(event.player(), Kind.LEGENDARY_ITEM, List.of(
                    Component.translatable("notification.mitofus.legendary_item.body", event.forged().getHoverName(), event.rating().displayName())),
                    event.forged().copyWithCount(1));
        }
    }

    /** The grand window, with the icon rising like a totem; nearby players hear it too. */
    public static void sendGrand(ServerPlayer player, Kind kind, List<Component> lines, ItemStack icon) {
        deliver(player, new SystemNotification(kind, lines, Optional.of(icon)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static void onQuestCompleted(QuestCompletedEvent event) {
        Definitions.get(event.player().level(), ModDatapackRegistries.QUEST, event.quest()).ifPresent(quest ->
                send(event.player(), Kind.QUEST, List.of(quest.name())));
    }

    private static void onClassChanged(ClassChangedEvent event) {
        // A trio formed: the reveal says it all, so the ordinary class window is left out.
        if (event.finalClassFormed() && sendFinalClass(event.player())) {
            return;
        }
        // A class nobody can pick (hidden, earned by a secret quest) is a big moment.
        Definitions.get(event.player().level(), ModDatapackRegistries.PLAYER_CLASS, event.playerClass()).ifPresent(playerClass -> {
            if (playerClass.selectable()) {
                send(event.player(), Kind.CLASS, nameAndDescription(playerClass.name(), playerClass.description()));
            } else {
                sendGrand(event.player(), Kind.HIDDEN_CLASS, nameAndDescription(playerClass.name(), playerClass.description()),
                        new ItemStack(Items.NETHER_STAR));
            }
        });
    }

    /**
     * The final class reveal of the trio the player holds: the screen reveal for them, the light and sound for the players
     * around. @return false (nothing sent) when the player's branches are not a named trio
     */
    public static boolean sendFinalClass(ServerPlayer player) {
        var level = player.level();
        List<net.minecraft.resources.ResourceLocation> held = com.orijua.mitofus.feature.progression.ClassService.classes(player).classIds();
        Optional<Component> name = com.orijua.mitofus.feature.combination.CombinationText.finalClass(level, held);
        if (name.isEmpty()) {
            return false;
        }
        List<Component> lines = new ArrayList<>(List.of(name.get()));
        held.forEach(branch -> lines.add(com.orijua.mitofus.feature.combination.CombinationText.branchName(level, branch)));
        send(player, Kind.FINAL_CLASS, lines);
        com.orijua.mitofus.feature.vfx.VfxEvents.finalClassToOthers(player);
        return true;
    }

    private static void onQuestDiscovered(QuestDiscoveredEvent event) {
        Definitions.get(event.player().level(), ModDatapackRegistries.QUEST, event.quest()).ifPresent(quest ->
                send(event.player(), Kind.QUEST_DISCOVERED, nameAndDescription(quest.name(), quest.description())));
    }

    private static List<Component> nameAndDescription(Component name, Component description) {
        List<Component> lines = new ArrayList<>(List.of(name));
        if (!description.getString().isEmpty()) {
            lines.add(description);
        }
        return lines;
    }

    public static void send(ServerPlayer player, Kind kind, List<Component> lines) {
        deliver(player, new SystemNotification(kind, lines));
    }
}
