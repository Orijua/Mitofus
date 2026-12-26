package com.orijua.mitofus.feature.region;

import net.minecraft.util.Mth;

/**
 * What the body of a Lobishome is doing, for its animation and its particles. Only the client ticks it: it changes nothing
 * in the fight.
 */
public final class LobishomeMotion {
    /** How long each gesture lasts, in ticks. */
    public static final int CLAW = 11;
    public static final int LANDING = 7;
    public static final int ROAR = 17;
    public static final int HOWL = 60;

    /** It has to be this long in the air to land with its weight: a step down does not count. */
    private static final int FALL = 2;
    private static final int NEVER = 1000;

    private float leap;
    private float oldLeap;
    private float hunt;
    private float oldHunt;
    private float reach;
    private float oldReach;
    private float climb;
    private float oldClimb;
    private int airborne;
    private int sinceClaw = NEVER;
    private int sinceLanding = NEVER;
    private int sinceRoar = NEVER;
    private int sinceHowl = NEVER;
    private int clawSide = 1;

    /**
     * @param grounded    on the ground, in water or held still
     * @param climbed     how much it rose in this tick, in blocks
     * @param hunting     it is after a prey
     * @param preyInReach something is right in front of its claws
     */
    void tick(boolean grounded, float climbed, boolean hunting, boolean preyInReach) {
        oldLeap = leap;
        oldHunt = hunt;
        oldReach = reach;
        oldClimb = climb;
        leap = approach(leap, !grounded, 0.34f, 0.34f);
        hunt = approach(hunt, hunting, 0.2f, 0.2f);
        reach = approach(reach, hunting && preyInReach, 0.2f, 0.12f);
        climb = Mth.lerp(0.5f, climb, grounded ? 0 : climbed);
        sinceClaw = next(sinceClaw);
        sinceLanding = next(sinceLanding);
        sinceRoar = next(sinceRoar);
        sinceHowl = next(sinceHowl);
        if (grounded && airborne > FALL) {
            sinceLanding = 0;
        }
        airborne = grounded ? 0 : airborne + 1;
    }

    private static float approach(float value, boolean on, float up, float down) {
        return Mth.clamp(on ? value + up : value - down, 0, 1);
    }

    private static int next(int since) {
        return Math.min(since + 1, NEVER);
    }

    /** A blow with the other hand. */
    void claw() {
        sinceClaw = 0;
        clawSide = -clawSide;
    }

    void roar() {
        sinceRoar = 0;
        sinceHowl = NEVER;
    }

    void howl() {
        sinceHowl = 0;
    }

    /** 0 on the ground, 1 in the middle of a leap. */
    public float leap(float partialTick) {
        return Mth.lerp(partialTick, oldLeap, leap);
    }

    /** 0 calm, 1 after a prey. */
    public float hunt(float partialTick) {
        return Mth.lerp(partialTick, oldHunt, hunt);
    }

    /** 1 when its prey is right in front of its claws. */
    public float reach(float partialTick) {
        return Mth.lerp(partialTick, oldReach, reach);
    }

    /** How fast it goes up, in blocks per tick; negative when it falls. */
    public float climb(float partialTick) {
        return Mth.lerp(partialTick, oldClimb, climb);
    }

    /** The hand of the last blow: 1 left, -1 right. */
    public int clawSide() {
        return clawSide;
    }

    // How far each gesture is, from 0; it is over at 1.

    public float claw(float partialTick) {
        return (sinceClaw + partialTick) / CLAW;
    }

    public float landing(float partialTick) {
        return (sinceLanding + partialTick) / LANDING;
    }

    public float roar(float partialTick) {
        return (sinceRoar + partialTick) / ROAR;
    }

    public float howl(float partialTick) {
        return (sinceHowl + partialTick) / HOWL;
    }

    /** Whether it touched the ground in this tick after a leap or a fall. */
    public boolean justLanded() {
        return sinceLanding == 0;
    }

    /** Whether it struck since the last tick. */
    public boolean justClawed() {
        return sinceClaw == 1;
    }
}
