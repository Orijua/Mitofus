package com.orijua.mitofus.feature.weapon.client;

import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.weapon.SignatureCrossbowItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;

/** The model properties of the named weapons: the crossbow draws with its own (longer) charge time. */
public final class WeaponItemProperties {
    private WeaponItemProperties() {
    }

    public static void register() {
        Item crossbow = ModItems.WATCHTOWER_CROSSBOW.get();
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("pull"), (stack, level, entity, seed) ->
                entity == null || CrossbowItem.isCharged(stack) ? 0.0f
                        : (float) (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks())
                        / SignatureCrossbowItem.chargeDuration(stack, entity));
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("pulling"), (stack, level, entity, seed) ->
                entity != null && entity.isUsingItem() && entity.getUseItem() == stack && !CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("charged"), (stack, level, entity, seed) ->
                CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
        ItemProperties.register(crossbow, ResourceLocation.withDefaultNamespace("firework"), (stack, level, entity, seed) -> {
            ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
            return charged != null && charged.contains(Items.FIREWORK_ROCKET) ? 1.0f : 0.0f;
        });
    }
}
