package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Pieces that age with blows (Riverbank Falcata and Harness): a weapon counts the blows it lands, armor the blows its
 * wearer takes from a creature. A honeycomb clicked onto the piece in the inventory waxes it, which freezes its stage.
 * Counting works in every world: it only changes the look and the stage the options read. Blows on a training dummy do not count.
 */
public final class Aging {
    private Aging() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(Aging::onDamage);
    }

    public static boolean ages(ItemStack stack) {
        return !stack.isEmpty() && SignatureDefinition.of(stack.getItem()).flatMap(SignatureDefinition::aging).isPresent();
    }

    /** One more blow on {@code stack}, if it ages and is not waxed. */
    public static void hit(ItemStack stack) {
        if (ages(stack)) {
            AgingState state = stack.getOrDefault(ModDataComponents.AGING, AgingState.NEW);
            if (!state.waxed()) {
                stack.set(ModDataComponents.AGING, state.hit());
            }
        }
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) {
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && event.getSource().getDirectEntity() == attacker
                && !com.orijua.mitofus.feature.training.TrainingTargets.is(event.getEntity())) {
            hit(attacker.getMainHandItem());
        }
        if (event.getEntity() instanceof ServerPlayer wearer && event.getSource().getEntity() != null) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.isArmor()) {
                    hit(wearer.getItemBySlot(slot));
                }
            }
        }
    }

    /** A honeycomb clicked onto an unwaxed aging piece waxes it and is used up. Returns whether it was taken. */
    public static boolean tryWax(ItemStack stack, ItemStack other, ClickAction action, Player player) {
        if (action != ClickAction.PRIMARY || !other.is(Items.HONEYCOMB) || !ages(stack)) {
            return false;
        }
        AgingState state = stack.getOrDefault(ModDataComponents.AGING, AgingState.NEW);
        if (state.waxed()) {
            return false;
        }
        stack.set(ModDataComponents.AGING, state.wax());
        other.consume(1, player);
        player.level().playSound(player, player.blockPosition(), SoundEvents.HONEYCOMB_WAX_ON, SoundSource.PLAYERS, 1.0f, 1.0f);
        return true;
    }
}
