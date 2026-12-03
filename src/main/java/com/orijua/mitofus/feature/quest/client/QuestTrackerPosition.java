package com.orijua.mitofus.feature.quest.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Where the quest panel sits, kept in this client's own config file (mitofus-client.toml).
 * Stored as fractions of the free screen space, so the panel stays visible at any resolution or GUI scale.
 */
public final class QuestTrackerPosition {
    /** Gap kept between the panel and the screen edge; also the default top-left offset. */
    public static final int MARGIN = 4;

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue X;
    private static final ModConfigSpec.DoubleValue Y;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Quest panel position, 0 = left/top edge, 1 = right/bottom edge.").push("quest_tracker");
        X = builder.defineInRange("x", 0.0, 0.0, 1.0);
        Y = builder.defineInRange("y", 0.0, 0.0, 1.0);
        builder.pop();
        SPEC = builder.build();
    }

    private QuestTrackerPosition() {
    }

    /** Left edge for a panel of the given width on a screen of the given width. */
    public static int left(int screenWidth, int panelWidth) {
        return toPixels(get(X), screenWidth, panelWidth);
    }

    public static int top(int screenHeight, int panelHeight) {
        return toPixels(get(Y), screenHeight, panelHeight);
    }

    /** Remembers a dragged position, given as the panel's top-left pixel. */
    public static void set(int left, int top, int screenWidth, int screenHeight, int panelWidth, int panelHeight) {
        if (!SPEC.isLoaded()) {
            return;
        }
        X.set(toFraction(left, screenWidth, panelWidth));
        Y.set(toFraction(top, screenHeight, panelHeight));
        SPEC.save();
    }

    public static void reset() {
        if (!SPEC.isLoaded()) {
            return;
        }
        X.set(0.0);
        Y.set(0.0);
        SPEC.save();
    }

    static int toPixels(double fraction, int screen, int panel) {
        int free = Math.max(0, screen - panel - 2 * MARGIN);
        return MARGIN + (int) Math.round(Math.clamp(fraction, 0.0, 1.0) * free);
    }

    static double toFraction(int pixel, int screen, int panel) {
        int free = screen - panel - 2 * MARGIN;
        if (free <= 0) {
            return 0.0;
        }
        return Math.clamp((pixel - MARGIN) / (double) free, 0.0, 1.0);
    }

    private static double get(ModConfigSpec.DoubleValue value) {
        return SPEC.isLoaded() ? value.get() : 0.0;
    }
}
