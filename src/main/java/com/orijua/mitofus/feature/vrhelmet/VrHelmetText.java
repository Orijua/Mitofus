package com.orijua.mitofus.feature.vrhelmet;

import java.util.Locale;

/** How the VR helmet screens and debug commands write numbers, so the same amount reads the same everywhere. */
public final class VrHelmetText {
    private VrHelmetText() {
    }

    /** A time as "mm:ss" ("30:00", "1440:00" for a day), the same in every locale; a negative time is "00:00". */
    public static String clock(int seconds) {
        long total = Math.max(0, seconds);
        return String.format(Locale.ROOT, "%02d:%02d", total / 60, total % 60);
    }
}
