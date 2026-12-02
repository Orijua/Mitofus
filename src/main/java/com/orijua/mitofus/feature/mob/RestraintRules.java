package com.orijua.mitofus.feature.mob;

/** The rules of the restraint of a stunned player as pure functions: no Minecraft, no clock. */
public final class RestraintRules {
    /** Blocks a held player may drift before the server puts them back where the hold began. */
    public static final double LEEWAY = 1.0;

    /** Root package of the mod's classes; its own screens are recognised by it. */
    public static final String MOD_PACKAGE = "com.orijua.mitofus.";

    private RestraintRules() {
    }

    /** Whether a held player has moved too far from where the hold began: horizontally, or upwards (a jump). Falling is fine. */
    public static boolean driftedTooFar(double dx, double dy, double dz, double leeway) {
        return dx * dx + dz * dz > leeway * leeway || dy > leeway;
    }

    /**
     * Whether the client closes the screen it has open (like pressing Escape) while the player is held still: only when they are
     * restrained and the screen is one of those that close. System screens (chat, pause, death, connecting, options...) are
     * never touched. Without a screen there is nothing to close.
     */
    public static boolean shouldCloseScreen(boolean restrained, boolean screenOpen, boolean protectedScreen) {
        return restrained && screenOpen && !protectedScreen;
    }

    /**
     * Whether a screen is left open while the player is held still: only containers (the inventory included) and the mod's
     * own screens (class name inside {@link #MOD_PACKAGE}) close; anything else (chat, pause, system) is protected.
     * A missing or empty name is protected.
     */
    public static boolean isProtectedScreen(boolean isContainerScreen, String className) {
        if (isContainerScreen) {
            return false;
        }
        return className == null || !className.startsWith(MOD_PACKAGE);
    }
}
