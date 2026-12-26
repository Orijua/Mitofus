package com.orijua.mitofus.feature.tailoring;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.quest.goal.JobActivity;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.function.Predicate;

/**
 * Pays the tailor's work: garments made in a crafting grid and wear taken off them with cloth at a vanilla anvil. Which garments count
 * and for how much is in {@code job_xp/tailor.json}. The quests' own count of repairs is apart ({@link JobActivity}).
 */
public final class TailoringService {
    public static final ResourceLocation TAILOR = Mitofus.id("tailor");
    /** A garment was made. Only the tailor hears it. A mended one has the vanilla anvil's own sound, so it gets no other. */
    public static final ResourceLocation GARMENT_MADE_CUE = Mitofus.id("profession/garment_made");

    private TailoringService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(TailoringService::onCrafted);
        gameBus.addListener(TailoringService::onAnvilRepair);
    }

    /**
     * The game posts this once each time a result is taken and paid for, with the grid still full: every garment of a shift-click has
     * its own, and one that found no room has none. A garment made out of another one (the grid repair of two worn ones) is not new.
     */
    private static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack made = event.getCrafting();
            Predicate<JobXpBalance.Reward> counts = reward -> reward.counts(made) && !holds(event.getInventory(), reward::counts);
            ProfessionService.worked(player, JobXpBalance.Activity.GARMENT_CRAFTED, made.getCount(), counts);
            if (ProfessionService.counts(player, TAILOR, JobXpBalance.Activity.GARMENT_CRAFTED, counts)) {
                VfxEvents.toSelfOnce(player, GARMENT_MADE_CUE);
            }
        }
    }

    private static boolean holds(Container grid, Predicate<ItemStack> garment) {
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            if (garment.test(grid.getItem(slot))) {
                return true;
            }
        }
        return false;
    }

    /** The game posts this once when the result of a vanilla anvil is taken and paid for, with both inputs still in place. */
    private static void onAnvilRepair(AnvilRepairEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            int mended = mended(event.getLeft(), event.getRight(), event.getOutput());
            if (mended > 0) {
                ProfessionService.worked(player, JobXpBalance.Activity.GARMENT_MENDED, mended, reward -> reward.counts(event.getLeft()));
            }
        }
    }

    /**
     * The wear {@code material} took off {@code worn}, or 0 if it is not what the piece is mended with: renaming, enchanting and joining
     * two worn pieces are not mending. A shift-clicked result has already left {@code result} empty when the event comes; then it is
     * what the anvil always gives, up to a quarter of the durability per piece of material.
     */
    private static int mended(ItemStack worn, ItemStack material, ItemStack result) {
        if (material.isEmpty() || !worn.isDamaged() || !worn.getItem().isValidRepairItem(worn, material)) {
            return 0;
        }
        if (result.isEmpty()) {
            return Math.min(worn.getDamageValue(), worn.getMaxDamage() / 4 * material.getCount());
        }
        return JobActivity.repaired(worn, result) ? worn.getDamageValue() - result.getDamageValue() : 0;
    }
}
