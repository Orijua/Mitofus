package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.option.OptionEffect;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/** Connects the equipment components (rating, enhancement, options, requirements) to the game and the tooltip. */
public final class EquipmentEvents {
    private EquipmentEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EquipmentEvents::onEquipmentChange);
        gameBus.addListener(EquipmentEvents::onTooltip);
        gameBus.addListener(Makers::onGrindstone);
        gameBus.addListener(FoundBows::onLivingDrops);
        gameBus.addListener(EquipmentEvents::onDamageDealt);
        gameBus.addListener(EquipmentEvents::onAttack);
        gameBus.addListener(EquipmentEvents::onIncomingDamage);
        gameBus.addListener(EventPriority.LOWEST, EquipmentEvents::onBowHit);
        gameBus.addListener(EquipmentEvents::onPlayerTick);
        gameBus.addListener(EquipmentEvents::onShieldBlock);
        gameBus.addListener(EquipmentEvents::onUseStart);
        gameBus.addListener(EquipmentEvents::onKnockBack);
    }

    public static boolean meetsRequirements(Player player, ItemStack stack) {
        Optional<EquipRequirements> requirements = EquipLevels.requirements(stack);
        return requirements.isEmpty() || requirements.get().metBy(ProgressionService.statsForRequirements(player));
    }

    /** Same rule with stats already computed, to reuse one calculation across several items. */
    public static boolean meetsRequirements(PlayerStats stats, ItemStack stack) {
        Optional<EquipRequirements> requirements = EquipLevels.requirements(stack);
        return requirements.isEmpty() || requirements.get().metBy(stats);
    }

    /** Equipment can give stats too (stat options), so both the stat effects and the bonuses are re-applied. */
    private static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide) {
            ProgressionService.refreshEffects(player);
        }
    }

    /** Every option of the equipment the player wears where it counts and whose requirements they meet. */
    public static void forEachActiveOption(Player player, BiConsumer<OptionEffect, Float> action) {
        forEachActiveOption(player, EquipmentBonuses.wornEquipment(player), action);
    }

    private static void forEachActiveOption(Player player, List<ItemStack> equipment, BiConsumer<OptionEffect, Float> action) {
        PlayerStats stats = ProgressionService.statsForRequirements(player);
        for (ItemStack stack : equipment) {
            if (!meetsRequirements(stats, stack)) {
                continue;
            }
            for (RolledOption rolled : AppraisalService.activeOptions(stack)) {
                Definitions.get(player.level(), ModDatapackRegistries.ITEM_OPTION, rolled.option())
                        .ifPresent(def -> action.accept(def.effect(), rolled.value()));
            }
        }
    }

    /** Options that react to damage: blocking it as the wearer, or making the wearer's attacks hit harder. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer wearer) {
            forEachActiveOption(wearer, (effect, value) -> {
                if (!event.isCanceled()) {
                    effect.onWearerHurt(wearer, event, value);
                }
            });
        }
        if (!event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer attacker) {
            forEachActiveOption(attacker, attackEquipment(attacker, event.getSource()), (effect, value) ->
                    event.setAmount(effect.outgoingDamage(attacker, event.getEntity(), event.getAmount(), value)));
        }
    }

    /** What counts for the attacker's hit: what they wear, with the bow that shot the arrow (if any) in place of the item in hand. */
    private static List<ItemStack> attackEquipment(ServerPlayer attacker, DamageSource source) {
        List<ItemStack> worn = EquipmentBonuses.wornEquipment(attacker);
        return BowRarity.shooting(source).map(bow -> {
            List<ItemStack> equipment = new ArrayList<>(worn);
            equipment.removeIf(stack -> stack == attacker.getMainHandItem());
            equipment.add(bow);
            return equipment;
        }).orElse(worn);
    }

    /**
     * The arrow damage of a rated bow: the same points whatever the draw. It runs last, so no percentage (night damage, a
     * critical hit, a class passive) multiplies it; armor and shields act afterwards, as on the rest of the hit.
     */
    private static void onBowHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer archer) || event.getAmount() <= 0) {
            return;
        }
        BowRarity.shooting(event.getSource()).filter(bow -> meetsRequirements(archer, bow))
                .ifPresent(bow -> event.setAmount(event.getAmount() + (float) BowRarity.arrowDamage(bow)));
    }

    /** Once a second, options that act on their own while worn (Guadalete's fear). */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            forEachActiveOption(player, (effect, value) -> effect.tickWorn(player, value));
        }
    }

    /** Options of the shield being raised (a reflecting or all-sides shield), read from the item in use. */
    private static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer blocker) || !blocker.isUsingItem()) {
            return;
        }
        ItemStack shield = blocker.getUseItem();
        if (!meetsRequirements(blocker, shield)) {
            return;
        }
        for (RolledOption rolled : AppraisalService.activeOptions(shield)) {
            Definitions.get(blocker.level(), ModDatapackRegistries.ITEM_OPTION, rolled.option())
                    .ifPresent(def -> def.effect().onShieldBlock(blocker, event, rolled.value()));
        }
    }

    /**
     * A quick-raise shield (the Leather Adarga) starts its use countdown a few ticks in, so the vanilla rule "blocking
     * after 5 ticks of use" is met sooner for that item only. Direction and coverage stay the vanilla shield check.
     */
    private static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().canPerformAction(ItemAbilities.SHIELD_BLOCK)
                || !meetsRequirements(player, event.getItem())) {
            return;
        }
        int headStart = 0;
        for (RolledOption rolled : AppraisalService.activeOptions(event.getItem())) {
            headStart += Definitions.get(player.level(), ModDatapackRegistries.ITEM_OPTION, rolled.option())
                    .map(def -> def.effect().raiseHeadStart(rolled.value())).orElse(0);
        }
        if (headStart > 0) {
            event.setDuration(Math.max(1, event.getDuration() - headStart));
        }
    }

    /** A steady shield (the Tarasca Shell) held up keeps its holder in place: no knockback while it blocks. */
    private static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && steadied(player)) {
            event.setCanceled(true);
        }
    }

    /** True if the player is blocking with a shield that has a steady option and its requirements are met. */
    public static boolean steadied(ServerPlayer player) {
        if (!player.isBlocking()) {
            return false;
        }
        ItemStack shield = player.getUseItem();
        if (!meetsRequirements(player, shield)) {
            return false;
        }
        for (RolledOption rolled : AppraisalService.activeOptions(shield)) {
            if (Definitions.get(player.level(), ModDatapackRegistries.ITEM_OPTION, rolled.option())
                    .map(def -> def.effect().steadiesWhileRaised(rolled.value())).orElse(false)) {
                return true;
            }
        }
        return false;
    }

    /** Life steal and any other on-hit option, read from the bow that shot the arrow or else from the attacker's main hand. */
    private static void onDamageDealt(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getNewDamage() <= 0) {
            return;
        }
        ItemStack weapon = BowRarity.shooting(event.getSource()).orElseGet(attacker::getMainHandItem);
        if (!meetsRequirements(attacker, weapon)) {
            return;
        }
        boolean training = com.orijua.mitofus.feature.training.TrainingTargets.is(event.getEntity());
        for (RolledOption rolled : AppraisalService.activeOptions(weapon)) {
            Definitions.get(attacker.level(), ModDatapackRegistries.ITEM_OPTION, rolled.option())
                    .filter(def -> !training || def.effect().onlyAffectsTarget())
                    .ifPresent(def -> def.effect().onHit(attacker, event.getEntity(), event.getNewDamage(), rolled.value()));
        }
    }

    /** Fighting with an item whose requirements you don't meet is not allowed. */
    private static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!meetsRequirements(player, player.getMainHandItem())) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("message.mitofus.requirements_unmet"), true);
        }
    }

    private static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()),
                EquipmentTooltip.lines(stack, event.getContext().registries(), event.getEntity()));
    }
}
