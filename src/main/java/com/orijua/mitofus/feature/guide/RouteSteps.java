package com.orijua.mitofus.feature.guide;

import com.orijua.mitofus.Mitofus;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;

/**
 * The route into Mitofus, shown as advancements ({@code data/mitofus/advancement/route/}): each one tells how to take the next
 * step. Most are granted by the game's own triggers; this class grants the rest and says how to build the arch when the
 * blaze rod is found.
 */
public final class RouteSteps {
    public static final ResourceLocation BLAZE_ROD = Mitofus.id("route/blaze_rod");
    /** Granted here, when the player lights an arch. */
    public static final ResourceLocation PORTAL = Mitofus.id("route/portal");
    public static final String CRITERION = "done";

    private RouteSteps() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(RouteSteps::onEarned);
    }

    public static void done(ServerPlayer player, ResourceLocation step) {
        AdvancementHolder advancement = player.server.getAdvancements().get(step);
        if (advancement != null) {
            player.getAdvancements().award(advancement, CRITERION);
        }
    }

    private static void onEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getAdvancement().id().equals(BLAZE_ROD) && event.getEntity() instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.translatable("message.mitofus.guide.portal"));
        }
    }
}
