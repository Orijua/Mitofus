package com.orijua.mitofus.feature.vrhelmet;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The helmet, the door to Mitofus (Mitofus-docs#331): right-click to go to Mitofus and, inside Mitofus, back to where you
 * came from. It stays in the inventory. The basic helmet connects from the overworld only; the attuned helmet (upgraded
 * with the Ender Lens on a smithing table) also connects from the Nether and the End.
 */
public class HelmetItem extends Item {
    private final boolean attuned;

    public HelmetItem(boolean attuned, Properties properties) {
        super(properties);
        this.attuned = attuned;
    }

    /** Whether this helmet connects from any dimension of the real world, not only the overworld. */
    public boolean attuned() {
        return attuned;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            VrHelmetService.use(serverPlayer, attuned);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = attuned ? "item.mitofus.attuned_helmet.tooltip" : "item.mitofus.helmet.tooltip";
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
