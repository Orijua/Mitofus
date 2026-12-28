package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.core.config.PortalBalance;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;

/**
 * The helm that crosses to Mitofus without a portal (Mitofus-docs#1000): hold right-click for a moment to go and, inside
 * Mitofus, to come back to where you came from. Letting go stops it. It stays in the inventory. The attuned helm, made with
 * the Ender Lens on a smithing table, connects from every dimension; the basic one, from the overworld only, has no recipe
 * and stays for whoever has it and for testing.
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
        if (!MitofusWorld.is(level) && !VrHelmetRules.connectsFrom(level.dimension() == Level.OVERWORLD, attuned)) {
            if (player instanceof ServerPlayer serverPlayer) {
                VrHelmetService.report(serverPlayer, VrHelmetService.Result.NOT_OVERWORLD);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return PortalBalance.current().helmTicks();
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            VrHelmetService.use(player, attuned);
        }
        return stack;
    }

    /** The smithing table copies what the diamond helmet had (rarity, options, enchantments); none of it belongs on the helm. */
    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        for (DataComponentType<?> type : stack.getComponentsPatch().entrySet().stream().map(Map.Entry::getKey).toList()) {
            restore(stack, type);
        }
        if (name != null) {
            stack.set(DataComponents.CUSTOM_NAME, name);
        }
    }

    private static <T> void restore(ItemStack stack, DataComponentType<T> type) {
        stack.set(type, stack.getPrototype().get(type));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = attuned ? "item.mitofus.attuned_helmet.tooltip" : "item.mitofus.helmet.tooltip";
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
