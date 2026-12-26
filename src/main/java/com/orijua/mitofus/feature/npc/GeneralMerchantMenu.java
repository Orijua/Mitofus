package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.core.registry.ModMenus;
import com.orijua.mitofus.feature.economy.CommodityQuote;
import com.orijua.mitofus.feature.economy.CommodityService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * The general merchant's window: no slots, only the quote for the plain good that the server keeps up to date (a sale, a new
 * day or a reload changes it). Several players can have the same merchant open. It closes when the merchant can no longer deal.
 */
public class GeneralMerchantMenu extends AbstractContainerMenu {
    /** The merchant and the customer, on the server; null on the client. */
    private final GeneralMerchantNpc merchant;
    private final ServerPlayer customer;
    private CommodityQuote quote;
    private Optional<Component> message = Optional.empty();

    /** Server-side. */
    public GeneralMerchantMenu(int containerId, Inventory inventory, GeneralMerchantNpc merchant, CommodityQuote quote) {
        super(ModMenus.GENERAL_MERCHANT.get(), containerId);
        this.merchant = merchant;
        this.customer = (ServerPlayer) inventory.player;
        this.quote = quote;
    }

    /** Client-side constructor, called by the MenuType when the server opens the menu: reads the first quote. */
    public GeneralMerchantMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        super(ModMenus.GENERAL_MERCHANT.get(), containerId);
        this.merchant = null;
        this.customer = null;
        this.quote = CommodityQuote.STREAM_CODEC.decode(buf);
    }

    /** The last quote the server gave; what it says stays until the next order ({@link #clearMessage}). */
    public void receive(CommodityQuote quote, Optional<Component> message) {
        this.quote = quote;
        if (message.isPresent()) {
            this.message = message;
        }
    }

    public CommodityQuote quote() {
        return quote;
    }

    public Optional<Component> message() {
        return message;
    }

    /** On the client, when a new order goes out: the answer to the previous one no longer applies. */
    public void clearMessage() {
        message = Optional.empty();
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (customer == null) {
            return;
        }
        // This window has no slots of the bag, and only the open window is kept in step: the bag needs its own update.
        customer.inventoryMenu.broadcastChanges();
        if (!CommodityService.quote(customer).equals(quote)) {
            GeneralMerchant.sendState(customer, this, Optional.empty());
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return merchant == null || GeneralMerchant.canDeal(merchant, player);
    }
}
