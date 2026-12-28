package com.orijua.mitofus.feature.portal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.PortalBalance;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.portal.CrossingRules;
import com.orijua.mitofus.feature.vfx.VfxRules;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import com.orijua.mitofus.feature.vrhelmet.HelmetItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;

/**
 * The crossing as the traveller sees it: red and gold close in from the edges while they stand in a portal or hold the helm,
 * fill the screen while the other world loads ({@link CrossingScreen}) and open from the centre on it. Stepping out takes it
 * back. Client only; the server counts its own time.
 */
public final class CrossingEffect {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/gui/vfx/crossing.png");
    private static final int WIDTH = 128;
    private static final int HEIGHT = 72;
    private static final int COLUMNS = 6;
    private static final int ROWS = 6;
    /** How long the light waits, covering everything, for the other world. */
    private static final int MAX_FULL_TICKS = 200;
    private static final int STEPPED_OUT = 10;

    private static float charge;
    private static int fullTicks;
    /** The trip did not come: the light goes away until the player steps out or lets go. */
    private static boolean spent;
    private static int openingLeft;
    private static long ticks;

    private CrossingEffect() {
    }

    public static void tick() {
        ticks++;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            charge = 0;
            openingLeft = 0;
            return;
        }
        if (openingLeft > 0) {
            openingLeft--;
            charge = 0;
            return;
        }
        int total = total(player);
        if (spent) {
            charge = CrossingRules.charge(charge, 0);
            spent = total > 0 || charge > 0;
            return;
        }
        if (charge >= 1) {
            // The first trip can take the server some seconds; whoever steps out waits only a moment.
            fullTicks += total > 0 ? 1 : STEPPED_OUT;
            spent = fullTicks > MAX_FULL_TICKS;
            return;
        }
        fullTicks = 0;
        if (total > 0 && charge == 0) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forLocalAmbience(SoundEvents.BEACON_ACTIVATE, 0.8f, 0.6f));
        }
        charge = CrossingRules.charge(charge, total);
    }

    /** How many ticks what the player is doing takes to cross; 0 if they are not crossing. */
    private static int total(LocalPlayer player) {
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof HelmetItem) {
            return PortalBalance.current().helmTicks();
        }
        AABB box = player.getBoundingBox().deflate(1.0E-7);
        boolean inside = !player.isOnPortalCooldown() && player.canUsePortal(false)
                && player.level().getBlockStates(box).anyMatch(state -> state.is(ModBlocks.PORTAL.get()));
        return inside ? PortalBalance.current().portalTicks() : 0;
    }

    /** The other world is there: the light opens on it. */
    static void open() {
        charge = 0;
        openingLeft = CrossingRules.OPENING_TICKS;
    }

    /** The GUI layer, over the world and the HUD. */
    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        // Off keeps the crossing without the moving light; the loading screen still shows it, held still.
        if (VfxSettings.impactFrames() == VfxRules.ImpactFrames.OFF) {
            return;
        }
        int frame = openingLeft > 0 ? CrossingRules.openingFrame(openingLeft) : CrossingRules.closingFrame(charge);
        if (frame >= CrossingRules.CLOSING_FRAMES) {
            full(graphics);
        } else if (frame >= 0) {
            draw(graphics, frame);
        }
    }

    /** The whole screen of light, turning slowly. */
    static void full(GuiGraphics graphics) {
        boolean still = VfxSettings.impactFrames() == VfxRules.ImpactFrames.OFF;
        draw(graphics, CrossingRules.CLOSING_FRAMES + (still ? 0 : (int) (ticks / 2 % CrossingRules.LOOP_FRAMES)));
    }

    private static void draw(GuiGraphics graphics, int frame) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(TEXTURE, 0, 0, graphics.guiWidth(), graphics.guiHeight(), frame % COLUMNS * WIDTH, frame / COLUMNS * HEIGHT,
                WIDTH, HEIGHT, WIDTH * COLUMNS, HEIGHT * ROWS);
        RenderSystem.disableBlend();
    }
}
