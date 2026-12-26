package com.orijua.mitofus.feature.farming;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FarmingBalance;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** The rank of what a learned farmer harvests: one roll per plant, by the earned farmer level. Only potatoes so far. */
public final class CropQuality {
    public static final ResourceLocation FARMER = Mitofus.id("farmer");

    private CropQuality() {
    }

    /**
     * Gives all the potatoes of one ripe plant the same rank, or none. It changes neither how many there are nor any other drop, and
     * leaves alone a potato that another mod has marked with data of its own. Call it before the harvest is paid, so that the level is
     * the one the farmer had.
     */
    public static void rollHarvest(ServerPlayer player, BlockDropsEvent event) {
        if (event.isCanceled() || !event.getState().is(Blocks.POTATOES) || !ProfessionService.earnsXp(player)) {
            return;
        }
        List<ItemEntity> potatoes = event.getDrops().stream().filter(drop -> ordinaryPotato(drop.getItem())).toList();
        int level = ProfessionService.level(player, FARMER).map(ProfessionLevel::level).orElse(0);
        if (potatoes.isEmpty() || level <= 0) {
            return;
        }
        FarmingBalance.current().potato().rank(level, player.getRandom().nextDouble()).ifPresent(rank ->
                potatoes.forEach(drop -> drop.setItem(new ItemStack(ModItems.RANKED_POTATOES.get(rank).get(), drop.getItem().getCount()))));
    }

    private static boolean ordinaryPotato(ItemStack stack) {
        return stack.is(Items.POTATO) && stack.getComponentsPatch().isEmpty();
    }
}
