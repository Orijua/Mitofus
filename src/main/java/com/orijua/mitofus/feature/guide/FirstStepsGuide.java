package com.orijua.mitofus.feature.guide;

import com.orijua.mitofus.core.config.GuideBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What a new player is told so they never start blind: one line on their first join with where to go, and a "press K" hint
 * in the action bar until they open the character window. The rest of the way is told by {@link RouteSteps}. Texts are in the lang files; the hint numbers in
 * {@link GuideBalance}.
 */
public final class FirstStepsGuide {
    public static final String STATUS_KEY = "key.mitofus.status";

    private FirstStepsGuide() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(FirstStepsGuide::onPlayerTick);
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                welcomeIfFirstTime(player);
            }
        });
    }

    /** The one line of a player's first join: where to go. Returns whether it was sent now. */
    public static boolean welcomeIfFirstTime(ServerPlayer player) {
        if (player.getData(ModAttachments.WELCOMED.get())) {
            return false;
        }
        player.setData(ModAttachments.WELCOMED.get(), true);
        player.sendSystemMessage(Component.translatable("message.mitofus.guide.welcome", Component.keybind("key.advancements")));
        return true;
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
