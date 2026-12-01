package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * The daily offer of the shop tab: builds the state the tab shows and sends it. Everything is decided here, in the
 * server: the client says what it saw and the checks come before anything moves.
 */
public final class OfferService {
    private OfferService() {
    }

    public static long today(ServerPlayer player) {
        return TradeRules.day(player.serverLevel().getGameTime());
    }

    public static OfferState state(ServerPlayer player, Optional<Component> message) {
        long today = today(player);
        return new OfferState(today, OfferShop.freeSlots(player.getInventory()),
                OfferShop.offer(player.serverLevel(), today, OfferBalance.current(), TradeBalance.current()),
                player.getData(ModAttachments.OFFER_BOUGHT.get()).positionsOn(today), message);
    }

    /** Sends the open tab a fresh state with the message of the last action. */
    public static void send(ServerPlayer player, Optional<Component> message) {
        PacketDistributor.sendToPlayer(player, new OfferStatePayload(state(player, message)));
    }
}
