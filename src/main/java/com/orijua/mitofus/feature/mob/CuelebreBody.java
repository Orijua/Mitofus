package com.orijua.mitofus.feature.mob;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the body of the {@link Cuelebre} lies: the coils around its heap, the neck that stretches from them to the head and the
 * tail. The renderer draws its rings along these lines and the {@link CuelebrePart}s that take blows lie on them, so what is
 * seen is what is hit. Every line goes from its first point to its last, with the {@code heap} where the caller counts from.
 */
public final class CuelebreBody {
    public static final int NECK_RINGS = 12;
    public static final int COIL_RINGS = 24;
    public static final int TAIL_RINGS = 9;
    private static final double COIL_RADIUS = 3.0;
    private static final double COIL_HEIGHT = 0.6;
    /** Where on the ring the neck leaves the coils and the tail lies at rest, in degrees. */
    private static final float NECK_AT = 225.0f;
    private static final float TAIL_AT = 250.0f;
    private static final double TAIL_REACH = 5.5;
    /** The tail rises this far to the side of whoever it aims at, so it does not hide the boss from them. */
    private static final float TAIL_ASIDE = 40.0f;

    /** One part for this many rings, and half as thick as the rings are drawn. */
    private static final int COIL_RINGS_A_PART = 2;
    private static final int NECK_RINGS_A_PART = 1;
    private static final int TAIL_RINGS_A_PART = 3;
    private static final double COIL_THICK = 0.55;
    private static final double NECK_THICK = 0.45;
    private static final double TAIL_THICK = 0.3;
    static final int COIL_PARTS = COIL_RINGS / COIL_RINGS_A_PART;
    static final int PARTS = COIL_PARTS + NECK_RINGS / NECK_RINGS_A_PART + TAIL_RINGS / TAIL_RINGS_A_PART;

    private CuelebreBody() {
    }

    /** A point around the heap. A yaw of 0 looks to +Z, which is 90 degrees here. */
    public static Vec3 onRing(float degrees, double radius) {
        return new Vec3(Mth.cos(degrees * Mth.DEG_TO_RAD) * radius, 0, Mth.sin(degrees * Mth.DEG_TO_RAD) * radius);
    }

    public static List<Vec3> coils(Vec3 heap) {
        List<Vec3> line = new ArrayList<>();
        for (int i = 0; i <= COIL_RINGS; i++) {
            line.add(heap.add(onRing(NECK_AT - 360.0f * i / COIL_RINGS, COIL_RADIUS)).add(0, COIL_HEIGHT, 0));
        }
        return line;
    }

    /** Where the neck leaves the coils. */
    public static Vec3 shoulders(Vec3 heap) {
        return heap.add(onRing(NECK_AT, COIL_RADIUS)).add(0, COIL_HEIGHT + 0.05, 0);
    }

    /** Which way the shoulders look. */
    public static Vec3 ahead() {
        return onRing(NECK_AT + 90.0f, 1.0);
    }

    /** Where the neck meets a head at {@code head} that looks {@code forward}. */
    public static Vec3 nape(Vec3 head, Vec3 forward) {
        return head.add(forward.scale(-0.55)).add(0, 0.75, 0);
    }

    public static List<Vec3> neck(Vec3 heap, Vec3 nape, Vec3 forward) {
        Vec3 from = shoulders(heap);
        Vec3 up = from.add(onRing(NECK_AT + 90.0f, 0.8)).add(0, 2.8, 0);
        Vec3 behind = nape.subtract(forward.scale(Math.min(3.0, nape.distanceTo(from) / 2.0)));
        return curve(from, up, behind, nape, NECK_RINGS);
    }

    /** At rest it lies along the coils. Before a sweep it slides to where it aims and its tip rises; then it swings flat across. */
    public static List<Vec3> tail(Vec3 heap, Cuelebre.State state, float aim, float age, float time) {
        Vec3 root = onRing(TAIL_AT, COIL_RADIUS);
        Vec3 tip = onRing(TAIL_AT + 45.0f, COIL_RADIUS + 1.2).add(0, 0.15 + 0.05 * Mth.sin(time * 0.1f), 0);
        float centre = aim + 90.0f;
        if (state == Cuelebre.State.SWEEP) {
            float slide = Math.min(1.0f, age / 6.0f);
            float rise = Mth.clamp((age - 3.0f) / 8.0f, 0.0f, 1.0f);
            float at = TAIL_AT + Mth.wrapDegrees(centre - TAIL_ASIDE - TAIL_AT) * slide;
            root = onRing(at, COIL_RADIUS);
            tip = onRing(at, COIL_RADIUS + 1.4 - 2.0 * rise).add(0, 0.2 + 3.2 * rise + 0.12 * rise * Mth.sin(time * 1.5f), 0);
        } else if (state == Cuelebre.State.SWING) {
            float swing = Math.min(1.0f, age / 6.0f);
            root = onRing(centre, COIL_RADIUS);
            tip = onRing(centre + Mth.lerp(swing, -90.0f, 90.0f), TAIL_REACH).add(0, 0.5, 0);
        }
        Vec3 from = heap.add(root).add(0, COIL_HEIGHT, 0);
        Vec3 end = heap.add(tip);
        Vec3 middle = from.lerp(end, 0.5).add(root.normalize().scale(0.8));
        return curve(from, middle, middle, end, TAIL_RINGS);
    }

    /** The boxes of its {@link #PARTS} parts now: the coils, the neck and the tail, in that order. */
    static List<AABB> boxes(Cuelebre boss) {
        Vec3 forward = Vec3.directionFromRotation(0, boss.getYRot());
        List<AABB> boxes = new ArrayList<>();
        along(boxes, coils(boss.heap()), COIL_RINGS_A_PART, COIL_THICK);
        along(boxes, neck(boss.heap(), nape(boss.position(), forward), forward), NECK_RINGS_A_PART, NECK_THICK);
        along(boxes, tail(boss.heap(), boss.state(), boss.aim(), boss.stateAge(), 0), TAIL_RINGS_A_PART, TAIL_THICK);
        return boxes;
    }

    private static void along(List<AABB> boxes, List<Vec3> line, int rings, double thick) {
        for (int i = 0; i + rings < line.size(); i += rings) {
            boxes.add(new AABB(line.get(i), line.get(i + rings)).inflate(thick));
        }
    }

    /** A Bézier curve from {@code a} to {@code d}, in {@code parts} parts. */
    private static List<Vec3> curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int parts) {
        List<Vec3> line = new ArrayList<>();
        for (int i = 0; i <= parts; i++) {
            double t = i / (double) parts;
            Vec3 bc = b.lerp(c, t);
            line.add(a.lerp(b, t).lerp(bc, t).lerp(bc.lerp(c.lerp(d, t), t), t));
        }
        return line;
    }
}
