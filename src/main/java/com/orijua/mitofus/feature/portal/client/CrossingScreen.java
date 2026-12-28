package com.orijua.mitofus.feature.portal.client;

import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;

import java.util.function.BooleanSupplier;

/** The loading screen of a trip to or from Mitofus: the light of the crossing instead of the game's own background. */
public final class CrossingScreen extends ReceivingLevelScreen {
    /** Long enough to be seen when the other world is already loaded. */
    private static final int MIN_TICKS = 10;
    private int shown;

    private CrossingScreen(BooleanSupplier levelReceived, Reason reason) {
        super(levelReceived, reason);
    }

    public static void register(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(MitofusWorld.LEVEL, CrossingScreen::new);
        event.registerOutgoingEffect(MitofusWorld.LEVEL, CrossingScreen::new);
    }

    @Override
    public void tick() {
        if (++shown >= MIN_TICKS) {
            super.tick();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CrossingEffect.full(graphics);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CrossingEffect.full(graphics);
    }

    @Override
    public void onClose() {
        super.onClose();
        CrossingEffect.open();
    }
}
