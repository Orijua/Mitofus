package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Armor that ages with the blows its wearer takes and can be waxed (see {@link Aging}). Each stage has its own worn
 * texture: textures/models/armor/<material><suffix>_layer_1/2.png with the suffixes below (stage 0 has none).
 */
public class AgingArmorItem extends ArmorItem {
    private final String material;
    private final List<String> stageSuffixes;

    public AgingArmorItem(Holder<ArmorMaterial> material, String materialName, List<String> stageSuffixes, Type type, Properties properties) {
        super(material, type, properties);
        this.material = materialName;
        this.stageSuffixes = stageSuffixes;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        return Aging.tryWax(stack, other, action, player);
    }

    @Override
    @Nullable
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        int stage = Math.min(SignatureDefinition.agingStage(stack), stageSuffixes.size() - 1);
        return Mitofus.id("textures/models/armor/" + material + stageSuffixes.get(stage) + "_layer_" + (innerModel ? 2 : 1) + ".png");
    }
}
