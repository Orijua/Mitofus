package com.orijua.mitofus.feature.guide;

import com.orijua.mitofus.core.config.GuideBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What a new player is told so they never start blind (#346 step 1): a short welcome with the helm and the K key on
 * their first join, a "press K" hint in the action bar until they open the character window, and a pointer to the
 * village chief on their first arrival in Covadonga. Texts are in the lang files; the hint numbers in
 * {@link GuideBalance}.
 */
public final class FirstStepsGuide {
    public static final String STATUS_KEY = "key.mitofus.status";

    private FirstStepsGuide() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(FirstStepsGuide::onPlayerTick);
    }

    /** The welcome of a player's first join, sent once with the starter helm. */
    public static void welcome(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.mitofus.guide.welcome"));
        player.sendSystemMessage(Component.translatable("message.mitofus.guide.helm"));
        player.sendSystemMessage(Component.translatable("message.mitofus.guide.k", Component.keybind(STATUS_KEY)));
    }

    /** The pointer of the first arrival in Covadonga: whom to talk to first. */
    public static void firstArrival(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.mitofus.guide.chief"));
    }

    /** The player opened the character window: the hint stops for good. */
    public static void statusOpened(ServerPlayer player) {
        GuideState state = state(player);
        if (!state.statusOpened()) {
            player.setData(ModAttachments.GUIDE.get(), state.opened());
        }
    }

    public static GuideState state(ServerPlayer player) {
        return player.getData(ModAttachments.GUIDE.get());
    }

    /** Shows the hint if it is due now; returns whether it showed. */
    public static boolean tickHint(ServerPlayer player) {
        GuideState state = state(player);
        if (!GuideRules.kHintDue(state, GuideBalance.current(), player.tickCount)) {
            return false;
        }
        player.setData(ModAttachments.GUIDE.get(), state.hinted());
        player.displayClientMessage(Component.translatable("message.mitofus.guide.k_hint", Component.keybind(STATUS_KEY)), true);
        return true;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tickHint(player);
        }
    }
}
