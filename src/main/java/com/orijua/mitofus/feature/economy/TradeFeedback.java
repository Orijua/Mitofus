package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The sound of a finished order (a sale, the daily offer or Smith's shop), heard only by the player who made it. One per
 * order, however many pieces it moved, and sent after the result is final: it never changes it.
 */
public final class TradeFeedback {
    public static final ResourceLocation DONE = Mitofus.id("trade/done");
    public static final ResourceLocation REFUSED = Mitofus.id("trade/refused");

    private TradeFeedback() {
    }

    public static void play(ServerPlayer player, boolean done) {
        VfxEvents.toSelf(player, done ? DONE : REFUSED);
    }
}
