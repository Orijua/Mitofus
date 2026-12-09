package com.orijua.mitofus.feature.economy.client;

import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.economy.Wallet;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The player's money as small coin icons with their amounts (only the coins that are not zero, copper if all are). */
public final class WalletRow {
    private static final int COIN_ICON = 9;

    private WalletRow() {
    }

    /**
     * Draws the wallet from ({@code x}, {@code y}), shrunk (down to half size) to fit {@code maxWidth}. Returns its
     * tooltip when the mouse is over it, else null.
     */
    @Nullable
    public static Component render(GuiGraphics graphics, Font font, Player player, int x, int y, int maxWidth, int mouseX, int mouseY) {
        long copper = Wallet.totalCopper(player);
        long[] coins = Money.coinsOfCopper(copper);
        Item[] icons = {ModItems.DIAMOND_COIN.get(), ModItems.GOLD_COIN.get(), ModItems.IRON_COIN.get(), ModItems.COPPER_COIN.get()};
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < coins.length; i++) {
            if (coins[i] > 0L) {
                shown.add(i);
            }
        }
        if (shown.isEmpty()) {
            shown.add(3);
        }
        int width = -5;
        for (int i : shown) {
            width += COIN_ICON + 2 + font.width(Money.format(coins[i])) + 5;
        }
        float scale = width <= maxWidth ? 1.0f : Math.max(0.5f, maxWidth / (float) Math.max(1, width));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0f);
        graphics.pose().scale(scale, scale, 1.0f);
        int coinX = 0;
        for (int i : shown) {
            graphics.pose().pushPose();
            graphics.pose().translate(coinX, -1, 0.0f);
            graphics.pose().scale(COIN_ICON / 16.0f, COIN_ICON / 16.0f, 1.0f);
            graphics.renderFakeItem(new ItemStack(icons[i]), 0, 0);
            graphics.pose().popPose();
            String amount = Money.format(coins[i]);
            UiStyle.text(graphics, font, Component.literal(amount), coinX + COIN_ICON + 2, 0, UiStyle.GOLD);
            coinX += COIN_ICON + 2 + font.width(amount) + 5;
        }
        graphics.pose().popPose();
        float localX = (mouseX - x) / scale;
        float localY = (mouseY - y) / scale;
        if (localX >= 0 && localX < width && localY >= -3 && localY < 10) {
            return Component.translatable("screen.mitofus.money.tooltip", MoneyText.copper(copper));
        }
        return null;
    }
}
