package com.orijua.mitofus.feature.weapon.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.weapon.SignatureBowItem;
import com.orijua.mitofus.feature.weapon.SignatureCrossbowItem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.List;

/** Model properties and renderers of the named weapons: draw states, raised shields, aging stages and cast looks. */
public final class WeaponItemProperties {
    private WeaponItemProperties() {
    }

    public static void register() {
        Item crossbow = ModItems.WATCHTOWER_CROSSBOW.get();
        ItemProperties.register(crossbow, mc("pull"), (stack, level, entity, seed) ->
                entity == null || CrossbowItem.isCharged(stack) ? 0.0f
                        : (float) (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks())
                        / SignatureCrossbowItem.chargeDuration(stack, entity));
        ItemProperties.register(crossbow, mc("pulling"), (stack, level, entity, seed) ->
                entity != null && entity.isUsingItem() && entity.getUseItem() == stack && !CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
        ItemProperties.register(crossbow, mc("charged"), (stack, level, entity, seed) ->
                CrossbowItem.isCharged(stack) ? 1.0f : 0.0f);
        ItemProperties.register(crossbow, mc("firework"), (stack, level, entity, seed) -> {
            ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
            return charged != null && charged.contains(Items.FIREWORK_ROCKET) ? 1.0f : 0.0f;
        });

        for (Item bow : List.of(ModItems.GREEN_WICKER_BOW.get(), ModItems.FALCONERS_BOW.get())) {
            ItemProperties.register(bow, mc("pull"), (stack, level, entity, seed) ->
                    entity == null || entity.getUseItem() != stack ? 0.0f
                            : (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) * SignatureBowItem.drawSpeed(stack) / 20.0f);
            ItemProperties.register(bow, mc("pulling"), (stack, level, entity, seed) ->
                    entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
        }

        for (Item shield : shields()) {
            ItemProperties.register(shield, mc("blocking"), (stack, level, entity, seed) ->
                    entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
        }

        for (Item worn : List.of(ModItems.SHEPHERDS_CUDGEL.get(), ModItems.WALL_PAVISE.get())) {
            ItemProperties.register(worn, Mitofus.id("worn"), (stack, level, entity, seed) -> SignatureDefinition.isWorn(stack) ? 1.0f : 0.0f);
        }

        // The cast look (the Almond Staff in blossom) while a held-look cue plays on its holder.
        ItemProperties.register(ModItems.ALMOND_STAFF.get(), Mitofus.id("casting"), (stack, level, entity, seed) ->
                com.orijua.mitofus.feature.vfx.client.HeldLooks.casting(stack, entity));

        // The liquid in the Alchemist's Staff: 0 empty, 1 Water, 2 Fire.
        ItemProperties.register(ModItems.ALCHEMISTS_STAFF.get(), Mitofus.id("flask"), (stack, level, entity, seed) ->
                SignatureDefinition.flaskFill(stack).map(fill -> fill.element().equals(Mitofus.id("water")) ? 1.0f
                        : fill.element().equals(Mitofus.id("fire")) ? 2.0f : 0.0f).orElse(0.0f));

        for (Item aging : List.of(ModItems.RIVERBANK_FALCATA.get(), ModItems.RIVERBANK_HARNESS_HELMET.get(),
                ModItems.RIVERBANK_HARNESS_CHESTPLATE.get(), ModItems.RIVERBANK_HARNESS_LEGGINGS.get(),
                ModItems.RIVERBANK_HARNESS_BOOTS.get())) {
            ItemProperties.register(aging, Mitofus.id("aging"), (stack, level, entity, seed) -> SignatureDefinition.agingStage(stack));
        }
    }

    /** The named shields draw with {@link ShieldItemRenderer}. */
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new ShieldItemRenderer();
                }
                return renderer;
            }
        }, shields().toArray(Item[]::new));
    }

    private static List<Item> shields() {
        return List.of(ModItems.TAIFA_RODELA.get(), ModItems.LEATHER_ADARGA.get(), ModItems.WALL_PAVISE.get(), ModItems.TARASCA_SHELL.get());
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }
}
