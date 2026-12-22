package com.orijua.mitofus.feature.woodcutting.client;

import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.WoodcuttingBalance;
import com.orijua.mitofus.feature.woodcutting.CuttingBlockEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The rhythm of the player's own cut, under the crosshair while they look at the block: a mark crosses the bar once per strike and the
 * axe should fall as it passes the bright zone. Everything can be read with the sound off.
 */
public final class CuttingHudLayer implements LayeredDraw.Layer {
    private static final int WIDTH = 120;
    private static final int HEIGHT = 6;
    /** From the crosshair to the bar. */
    private static final int BELOW = 22;
    private static final int GOOD_ZONE = 0x8096E68C;
    private static final int PERFECT_ZONE = 0xFFFFD700;
    private static final int MARK = 0xFFFFFFFF;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || !(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof CuttingBlockEntity block)) {
            return;
        }
        block.viewOf(minecraft.player).ifPresent(view -> bar(graphics, minecraft, block, view, deltaTracker.getGameTimeDeltaPartialTick(false)));
    }

    private static void bar(GuiGraphics graphics, Minecraft minecraft, CuttingBlockEntity block, CuttingBlockEntity.View view, float partialTick) {
        WoodcuttingBalance.Cutting rhythm = WoodcuttingBalance.current().cutting();
        int left = (graphics.guiWidth() - WIDTH) / 2;
        int top = graphics.guiHeight() / 2 + BELOW;
        float now = block.viewTicks() + partialTick;
        int turn = Math.min((int) now / rhythm.strikeTicks(), rhythm.strikes() - 1);
        float inTurn = Math.min(now - turn * rhythm.strikeTicks(), rhythm.strikeTicks());

        UiStyle.bar(graphics, left, top, WIDTH, HEIGHT, 0, MARK);
        zone(graphics, left, top, rhythm, rhythm.goodTicks(), GOOD_ZONE);
        zone(graphics, left, top, rhythm, rhythm.perfectTicks(), PERFECT_ZONE);
        // Struck already in this turn: the mark waits for the next one.
        boolean waiting = view.strikesDone() > turn;
        if (!waiting) {
            int x = at(left, rhythm, inTurn);
            graphics.fill(x - 1, top - 3, x + 1, top + HEIGHT + 3, MARK);
        }
        Component title = Component.translatable("hud.mitofus.cutting.strike", Math.min(view.strikesDone() + 1, rhythm.strikes()), rhythm.strikes());
        graphics.drawCenteredString(minecraft.font, title, left + WIDTH / 2, top - 13, UiStyle.HEADING);
        if (view.strikesDone() > 0) {
            double score = view.lastScore();
            String key = score >= 1 ? "perfect" : score >= 0.5 ? "good" : "weak";
            // Beside the bar: under it is where the game writes its own messages.
            graphics.drawString(minecraft.font, Component.translatable("hud.mitofus.cutting." + key), left + WIDTH + 6, top - 1,
                    score >= 1 ? UiStyle.GOLD : score >= 0.5 ? UiStyle.GOOD : UiStyle.BAD);
        }
    }

    private static int at(int left, WoodcuttingBalance.Cutting rhythm, float tick) {
        return left + Math.round(WIDTH * Math.clamp(tick / rhythm.strikeTicks(), 0f, 1f));
    }

    private static void zone(GuiGraphics graphics, int left, int top, WoodcuttingBalance.Cutting rhythm, int ticks, int color) {
        graphics.fill(at(left, rhythm, rhythm.hitAt() - ticks), top, at(left, rhythm, rhythm.hitAt() + ticks), top + HEIGHT, color);
    }
}
