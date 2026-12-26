package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.feature.form.FormService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What a player fought with: the six equipment slots and the worn form. Wear and a loaded crossbow do not make it another one. */
record Loadout(List<ItemStack> equipment, Optional<ResourceLocation> form) {
    static Loadout of(ServerPlayer player) {
        List<ItemStack> equipment = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipment.add(plain(player.getItemBySlot(slot)));
        }
        return new Loadout(equipment, FormService.forms(player).equipped());
    }

    boolean matches(ServerPlayer player) {
        return sameAs(of(player));
    }

    boolean sameAs(Loadout other) {
        if (!form.equals(other.form) || equipment.size() != other.equipment.size()) {
            return false;
        }
        for (int i = 0; i < equipment.size(); i++) {
            if (!ItemStack.isSameItemSameComponents(equipment.get(i), other.equipment.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code weapon} (the one that shot an arrow) is one of the two held at the start. */
    boolean holds(ItemStack weapon) {
        ItemStack shot = plain(weapon);
        return ItemStack.isSameItemSameComponents(shot, equipment.get(EquipmentSlot.MAINHAND.ordinal()))
                || ItemStack.isSameItemSameComponents(shot, equipment.get(EquipmentSlot.OFFHAND.ordinal()));
    }

    private static ItemStack plain(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.remove(DataComponents.DAMAGE);
        copy.remove(DataComponents.CHARGED_PROJECTILES);
        return copy;
    }
}
