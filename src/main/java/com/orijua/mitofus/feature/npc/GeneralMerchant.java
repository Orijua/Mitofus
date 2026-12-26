package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.feature.economy.CommodityQuote;
import com.orijua.mitofus.feature.economy.CommodityService;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * The general merchant's counter, on the server. An order counts only if it names the window the player has open and that
 * window's merchant can still deal with them; the client never says which merchant it is. The equipment goes through the
 * same {@link TradeService} order as the Trade tab (one price, one pressure, one daily limit), the plain good through
 * {@link CommodityService}.
 */
public final class GeneralMerchant {
    private GeneralMerchant() {
    }

    /** Both alive, in the same Mitofus level and within reach. A merchant that was unloaded counts as gone. */
    public static boolean canDeal(GeneralMerchantNpc merchant, Player player) {
        return merchant.isAlive() && player.isAlive() && merchant.level() == player.level() && MitofusWorld.is(merchant.level())
                && merchant.distanceToSqr(player) <= QuestService.GIVER_REACH * QuestService.GIVER_REACH;
    }

    public static void open(ServerPlayer player, GeneralMerchantNpc merchant) {
        if (!canDeal(merchant, player)) {
            player.displayClientMessage(Component.translatable("message.mitofus.merchant.closed"), true);
            return;
        }
        CommodityQuote quote = CommodityService.quote(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new GeneralMerchantMenu(id, inventory, merchant, quote),
                merchant.getDisplayName()), buf -> CommodityQuote.STREAM_CODEC.encode(buf, quote));
    }

    /** The open window an order names, if it is really open and its merchant can still deal. */
    private static Optional<GeneralMerchantMenu> counter(ServerPlayer player, int containerId) {
        return player.containerMenu instanceof GeneralMerchantMenu menu && menu.containerId == containerId && menu.stillValid(player)
                ? Optional.of(menu) : Optional.empty();
    }

    /** Sells the chosen equipment; empty if the order was not for an open counter (nothing moves and nothing is said). */
    public static Optional<TradeService.Batch> sellGear(ServerPlayer player, MerchantGearPayload payload) {
        return counter(player, payload.containerId()).map(menu -> {
            TradeService.Batch batch = TradeService.sell(player, payload.order());
            answer(player, menu, TradeService.message(batch));
            return batch;
        });
    }

    /** Sells plain goods; empty if the order was not for an open counter (nothing moves and nothing is said). */
    public static Optional<CommodityService.Outcome> sellCommodity(ServerPlayer player, MerchantCommodityPayload payload) {
        return counter(player, payload.containerId()).map(menu -> {
            CommodityService.Outcome outcome = CommodityService.sell(player, payload.saleId(), payload.units(), payload.seen());
            answer(player, menu, CommodityService.message(outcome));
            return outcome;
        });
    }

    /**
     * After an order. The window has no slots, so the bag is sent whole: the client ignores single slots of the main bag while
     * another window is open.
     */
    private static void answer(ServerPlayer player, GeneralMerchantMenu menu, Optional<Component> message) {
        player.inventoryMenu.sendAllDataToRemote();
        sendState(player, menu, message);
    }

    /** Sends the quote of this moment, and what to say, to the open window. */
    static void sendState(ServerPlayer player, GeneralMerchantMenu menu, Optional<Component> message) {
        CommodityQuote quote = CommodityService.quote(player);
        menu.receive(quote, Optional.empty());
        PacketDistributor.sendToPlayer(player, new MerchantStatePayload(menu.containerId, quote, message));
    }
}
