package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Armor materials of the named armor sets; the worn texture is textures/models/armor/<id>_layer_1/2.png. */
public final class ModArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Mitofus.MODID);

    /** Frontier Mail: the armor of iron, chain sound; its arrow protection comes from its signature JSON. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> FRONTIER_MAIL = ARMOR_MATERIALS.register("frontier_mail",
            () -> new ArmorMaterial(new EnumMap<>(Map.of(
                    ArmorItem.Type.BOOTS, 2, ArmorItem.Type.LEGGINGS, 5, ArmorItem.Type.CHESTPLATE, 6,
                    ArmorItem.Type.HELMET, 2, ArmorItem.Type.BODY, 5)),
                    9, SoundEvents.ARMOR_EQUIP_CHAIN, () -> Ingredient.of(Items.IRON_INGOT),
                    List.of(new ArmorMaterial.Layer(Mitofus.id("frontier_mail"))), 0.0f, 0.0f));

    private ModArmorMaterials() {
    }
}
