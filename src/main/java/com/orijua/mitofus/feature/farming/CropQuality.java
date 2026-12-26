package com.orijua.mitofus.feature.farming;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FarmingBalance;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The rank of what a learned farmer harvests: one roll per plant, by the earned farmer level. Only potatoes so far. */
public final class CropQuality {
    public static final ResourceLocation FARMER = Mitofus.id("farmer");

    /** A plant came out ranked: only its farmer hears it, and not again until the rest in {@link FarmingBalance} is over. */
    public static final ResourceLocation RANKED_HARVEST_CUE = Mitofus.id("profession/ranked_harvest");

    /** The ranked potatoes about to fall, by plant. Only the server thread touches it, and it is empty between one tick and the next. */
    private static final List<RankedPlant> FALLING = new ArrayList<>();
    /** The server tick of each farmer's last cue. Never saved: after a rejoin the next one simply plays. */
    private static final Map<ServerPlayer, Integer> LAST_CUE = new WeakHashMap<>();

    private record RankedPlant(ServerPlayer farmer, List<ItemEntity> potatoes) {
    }

    private CropQuality() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, CropQuality::onFalling);
        gameBus.addListener((ServerTickEvent.Post event) -> FALLING.clear());
        gameBus.addListener((ServerStoppedEvent event) -> {
            FALLING.clear();
            LAST_CUE.clear();
        });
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
        FarmingBalance.current().potato().rank(level, player.getRandom().nextDouble()).ifPresent(rank -> {
            potatoes.forEach(drop -> drop.setItem(new ItemStack(ModItems.RANKED_POTATOES.get(rank).get(), drop.getItem().getCount())));
            FALLING.add(new RankedPlant(player, potatoes));
        });
    }

    /** Another mod can still take the drops over after the roll, so the cue waits until the first potato of the plant is really in the world. */
    private static void onFalling(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || FALLING.isEmpty() || !(event.getEntity() instanceof ItemEntity potato)) {
            return;
        }
        for (RankedPlant plant : FALLING) {
            if (plant.potatoes().stream().anyMatch(drop -> drop == potato)) {
                FALLING.remove(plant);
                cue(plant.farmer());
                return;
            }
        }
    }

    private static void cue(ServerPlayer farmer) {
        int now = farmer.server.getTickCount();
        Integer last = LAST_CUE.get(farmer);
        if (last == null || now - last >= FarmingBalance.current().rankedHarvestCueRestSeconds() * SharedConstants.TICKS_PER_SECOND) {
            LAST_CUE.put(farmer, now);
            VfxEvents.toSelf(farmer, RANKED_HARVEST_CUE);
        }
    }

    private static boolean ordinaryPotato(ItemStack stack) {
        return stack.is(Items.POTATO) && stack.getComponentsPatch().isEmpty();
    }
}
