package com.orijua.mitofus.core.client;

import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModItems;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * The one look of every ranked material: layer 1 of its model in the color of its rank. On the icon that layer is one mark for each rank,
 * and everywhere else a glowing outline.
 */
public final class RankColors {
    private static final int LAYER = 1;
    private static final int OPAQUE = 0xFF000000;

    private RankColors() {
    }

    public static void register(RegisterColorHandlersEvent.Item event) {
        for (MaterialRank rank : MaterialRank.values()) {
            event.register((stack, layer) -> layer == LAYER ? OPAQUE | rank.color() : -1,
                    ModItems.RANKED_PLANKS.get(rank), ModItems.RANKED_POTATOES.get(rank), ModItems.RANKED_BAKED_POTATOES.get(rank),
                    ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.get(rank));
        }
    }
}
