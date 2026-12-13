package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.core.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * What is lent for a quest only lives while that quest is active. Reclaiming on abandon, complete or fail only reaches
 * what the player carries at that moment; this guard closes the rest: a loan that ends up in an inventory whose quest
 * is not active (picked up from a chest or the ground, taken from another player, brought back by a failed quest in the
 * real world) disappears. It runs in every world, like the quests.
 */
public final class LoanGuard {
    /** How often the guard looks. */
    static final int CHECK_TICKS = 20;

    private LoanGuard() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_TICKS == 0) {
                purge(player);
            }
        });
    }

    /** Removes the loans of quests that are not active for the player. Returns how many stacks were removed or trimmed. */
    public static int purge(ServerPlayer player) {
        return purge(player, quest -> Definitions.get(player.level(), ModDatapackRegistries.QUEST, quest)
                .map(QuestDefinition::loanedItems).orElse(List.of()));
    }

    /**
     * {@link #purge(ServerPlayer)} with what each quest lends given by {@code loansOf}, so tests can lend stackable
     * items that no shipped quest lends.
     */
    public static int purge(ServerPlayer player, Function<ResourceLocation, List<ItemStack>> loansOf) {
        PlayerQuests quests = QuestService.get(player);
        ResourceLocation[] first = new ResourceLocation[1];
        Map<ResourceLocation, List<ItemStack>> allowed = new HashMap<>();
        int removed = QuestService.sweep(player, stack -> {
            ResourceLocation loan = stack.get(ModDataComponents.LOANED_FOR);
            if (loan == null) {
                return 0;
            }
            int excess = quests.isActive(loan)
                    ? excess(allowed.computeIfAbsent(loan, id -> allowance(loansOf.apply(id))), stack)
                    : stack.getCount();
            if (excess > 0 && first[0] == null) {
                first[0] = loan;
            }
            return excess;
        });
        if (removed > 0) {
            Component name = Definitions.get(player.level(), ModDatapackRegistries.QUEST, first[0])
                    .map(QuestDefinition::name).orElse(Component.literal(first[0].toString()));
            player.displayClientMessage(Component.translatable("message.mitofus.quest_loan_returned", name), false);
        }
        return removed;
    }

    /** What an active quest still justifies: a copy of each lent stack, whose count goes down as stacks are found. */
    private static List<ItemStack> allowance(List<ItemStack> loaned) {
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack loan : loaned) {
            left.add(loan.copy());
        }
        return left;
    }

    /**
     * How many items of {@code stack} are beyond what the quest lends, using up {@code left}: a loan split into several
     * stacks is counted together, and only what goes over the lent amount is a duplicate (the old sword picked up again
     * after abandoning and re-accepting, say). Public for tests.
     */
    public static int excess(List<ItemStack> left, ItemStack stack) {
        int missing = stack.getCount();
        for (ItemStack allowance : left) {
            if (missing == 0) {
                break;
            }
            if (!allowance.isEmpty() && ItemStack.isSameItem(allowance, stack)) {
                int used = Math.min(missing, allowance.getCount());
                allowance.shrink(used);
                missing -= used;
            }
        }
        return missing;
    }
}
