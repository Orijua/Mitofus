package com.orijua.mitofus.feature.effect;

/** Pure maths of the effects, with no Minecraft types so unit tests can reach it. */
public final class EffectRules {
    private EffectRules() {
    }

    /** Smallest dot product between the look direction and the direction to a target that is still inside the cone. */
    public static double coneMinDot(double coneDegrees) {
        return Math.cos(Math.toRadians(coneDegrees / 2));
    }

    /** Inside the range and the cone; a target closer than one block counts from any angle. */
    public static boolean inCone(double distance, double dot, double range, double minDot) {
        return distance <= range && (distance < 1.0 || dot >= minDot);
    }

    /** Weapon damage times multiplier and the STR/DEX scaling. */
    public static float areaDamage(double attack, double multiplier, double strengthScaling, double dexterityScaling,
                                   int strength, int dexterity) {
        return (float) (attack * multiplier * (1.0 + strengthScaling * strength + dexterityScaling * dexterity));
    }

    /** Sideways offset of projectile {@code index} out of {@code count}, symmetric around the look direction. */
    public static double projectileSpread(int index, int count) {
        return (index - (count - 1) / 2.0) * 0.08;
    }

    /**
     * Unit directions that draw a slash arc across a cone, from one edge to the other, about every {@code stepDegrees}.
     * The arc lies in the plane of the look direction and the horizontal direction square to it, so it follows yaw and
     * pitch; both ends are exactly at plus and minus half the cone. Looking straight up or down, that side is +X.
     */
    public static double[][] arcDirections(double lookX, double lookY, double lookZ, double coneDegrees, double stepDegrees) {
        double rightX = -lookZ;
        double rightZ = lookX;
        double horizontal = Math.sqrt(rightX * rightX + rightZ * rightZ);
        if (horizontal < 1e-6) {
            rightX = 1;
            rightZ = 0;
        } else {
            rightX /= horizontal;
            rightZ /= horizontal;
        }
        int segments = Math.max(2, (int) Math.round(coneDegrees / stepDegrees));
        double half = Math.toRadians(coneDegrees / 2);
        double[][] directions = new double[segments + 1][];
        for (int i = 0; i <= segments; i++) {
            double angle = -half + 2 * half * i / segments;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            directions[i] = new double[]{cos * lookX + sin * rightX, cos * lookY, cos * lookZ + sin * rightZ};
        }
        return directions;
    }
}
