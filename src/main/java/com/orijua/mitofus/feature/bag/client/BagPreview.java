package com.orijua.mitofus.feature.bag.client;

import com.mojang.datafixers.util.Either;
import com.orijua.mitofus.core.config.MaterialsBagBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.bag.BagContents;
import com.orijua.mitofus.feature.bag.BagOccupancy;
import com.orijua.mitofus.feature.bag.BagPreviewKey;
import com.orijua.mitofus.feature.bag.MaterialsBag;
import com.orijua.mitofus.feature.bag.MaterialsBagItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** How a materials bag looks: its cord and patch in its color and, with the cursor on it, its used slots and what the player keeps in it. */
public final class BagPreview {
    private static final int DYE_LAYER = 1;

    /** The last contents shown and what they were read from. */
    private static BagPreviewKey lastKey;
    private static BagContents lastContents;

    private BagPreview() {
    }

    public static void registerColor(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == DYE_LAYER ? MaterialsBagItem.color(stack).getTextureDiffuseColor() : -1, ModItems.MATERIALS_BAG.get());
    }

    public static void registerTooltip(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(Preview.class, Tooltip::new);
    }

    /** Forgets the last contents shown, on leaving a world. */
    public static void clear() {
        lastKey = null;
        lastContents = null;
    }

    /** Under the name, in any window: how many slots are used and, unless the bag is empty, what is in them. */
    public static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack stack = event.getItemStack();
        if (player == null || !stack.is(ModItems.MATERIALS_BAG.get())) {
            return;
        }
        BagContents contents = contents(player, MaterialsBagItem.color(stack));
        List<Either<FormattedText, TooltipComponent>> added = new ArrayList<>();
        for (Component line : BagOccupancy.lines(contents, MaterialsBagBalance.current().rows() * Tooltip.COLUMNS)) {
            added.add(Either.left(line.copy().withStyle(ChatFormatting.GRAY)));
        }
        if (contents != null && !contents.shown().isEmpty()) {
            added.add(Either.right(new Preview(contents)));
        }
        event.getTooltipElements().addAll(Math.min(1, event.getTooltipElements().size()), added);
    }

    /** What the bags of that color hold, or null while the server has not sent it. Never {@code getData}, which would make an empty bag up. */
    @Nullable
    private static BagContents contents(LocalPlayer player, DyeColor color) {
        MaterialsBag bag = player.getExistingDataOrNull(ModAttachments.MATERIALS_BAG);
        if (bag == null) {
            return null;
        }
        List<MaterialsBag.Entry> entries = bag.of(color);
        int rows = MaterialsBagBalance.current().rows();
        if (lastKey == null || !lastKey.matches(player.getUUID(), color, rows, entries)) {
            lastKey = new BagPreviewKey(player.getUUID(), color, rows, entries);
            lastContents = BagContents.read(player.registryAccess(), entries);
        }
        return lastContents;
    }

    private record Preview(BagContents contents) implements TooltipComponent {
    }

    /** The slots as they are in the bag's window, drawn like the vanilla bundle's. */
    private record Tooltip(Preview preview) implements ClientTooltipComponent {
        private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/bundle/slot");
        private static final int COLUMNS = 9;
        private static final int SLOT_WIDTH = 18;
        private static final int SLOT_HEIGHT = 20;
        private static final int MARGIN = 2;

        @Override
        public int getHeight() {
            return preview.contents().slots() / COLUMNS * SLOT_HEIGHT + MARGIN;
        }

        @Override
        public int getWidth(Font font) {
            return COLUMNS * SLOT_WIDTH;
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            for (int slot = 0; slot < preview.contents().slots(); slot++) {
                int left = x + slot % COLUMNS * SLOT_WIDTH;
                int top = y + slot / COLUMNS * SLOT_HEIGHT;
                graphics.blitSprite(SLOT, left, top, SLOT_WIDTH, SLOT_HEIGHT);
                ItemStack stack = preview.contents().shown().get(slot);
                if (stack != null) {
                    graphics.renderItem(stack, left + 1, top + 1, slot);
                    graphics.renderItemDecorations(font, stack, left + 1, top + 1);
                }
            }
        }
    }
}
