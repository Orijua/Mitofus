package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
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

    /** Pilgrim's Gambeson: a padded coat with the armor of chainmail; its hunger and path bonuses are in its signature. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PILGRIMS_GAMBESON = ARMOR_MATERIALS.register("pilgrims_gambeson",
            () -> new ArmorMaterial(new EnumMap<>(Map.of(
                    ArmorItem.Type.BOOTS, 1, ArmorItem.Type.LEGGINGS, 4, ArmorItem.Type.CHESTPLATE, 5,
                    ArmorItem.Type.HELMET, 2, ArmorItem.Type.BODY, 4)),
                    12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.WHITE_WOOL),
                    List.of(new ArmorMaterial.Layer(Mitofus.id("pilgrims_gambeson"))), 0.0f, 0.0f));

    /** Riverbank Harness: the armor of iron; it gains more as it oxidizes (signature), and each stage has its own look. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> RIVERBANK_HARNESS = ARMOR_MATERIALS.register("riverbank_harness",
            () -> new ArmorMaterial(new EnumMap<>(Map.of(
                    ArmorItem.Type.BOOTS, 2, ArmorItem.Type.LEGGINGS, 5, ArmorItem.Type.CHESTPLATE, 6,
                    ArmorItem.Type.HELMET, 2, ArmorItem.Type.BODY, 5)),
                    9, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(Items.COPPER_INGOT),
                    List.of(new ArmorMaterial.Layer(Mitofus.id("riverbank_harness"))), 0.0f, 0.0f));

    /**
     * Cloth, the family of the tailor's ordinary garments: mended with wool of any color. The armor, durability and enchantability of
     * each garment come from {@code tailoring/default.json} (see tailoring.ClothGarmentItem), not from here.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CLOTH = ARMOR_MATERIALS.register("cloth",
            () -> new ArmorMaterial(Map.of(), 0, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(ItemTags.WOOL),
                    List.of(new ArmorMaterial.Layer(Mitofus.id("cloth"))), 0.0f, 0.0f));

    private ModArmorMaterials() {
    }
}
