package com.orijua.mitofus.feature.mob;

/** When a mob's armor is shown to the player: whenever it has some, in every world. */
public final class MobArmorRules {
    private MobArmorRules() {
    }

    public static boolean showArmor(int armor) {
        return armor > 0;
    }
}
