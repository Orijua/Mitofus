package com.orijua.mitofus.feature.tailoring;

import com.orijua.mitofus.core.config.TailoringBalance;
import com.orijua.mitofus.core.registry.ModArmorMaterials;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.function.Function;

/** Cloth armor whose values are read from {@link TailoringBalance}, so a reload changes them; the rest is ordinary armor. */
public final class ClothGarmentItem extends ArmorItem {
    private final Function<TailoringBalance, TailoringBalance.Garment> garment;

    public ClothGarmentItem(Type type, Function<TailoringBalance, TailoringBalance.Garment> garment) {
        super(ModArmorMaterials.CLOTH, type, new Properties().durability(garment.apply(TailoringBalance.DEFAULT).durability()));
        this.garment = garment;
    }

    private TailoringBalance.Garment values() {
        return garment.apply(TailoringBalance.current());
    }

    /** Never the number stored in the stack: joining two worn garments in the grid writes one there, which would outlive a reload. */
    @Override
    public int getMaxDamage(ItemStack stack) {
        return stack.has(DataComponents.MAX_DAMAGE) ? values().durability() : 0;
    }

    @Override
    public int getDefense() {
        return values().armor();
    }

    @Override
    public int getEnchantmentValue() {
        return values().enchantability();
    }

    /** With the id vanilla armor uses for the slot, so it is taken off like any other. */
    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        return ItemAttributeModifiers.builder().add(Attributes.ARMOR,
                new AttributeModifier(ResourceLocation.withDefaultNamespace("armor." + getType().getName()), getDefense(), AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.bySlot(getEquipmentSlot())).build();
    }
}
