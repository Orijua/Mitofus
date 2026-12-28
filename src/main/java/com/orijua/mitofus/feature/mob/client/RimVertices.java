package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/**
 * Turns a model's boxes into a rim around them: every box grows by {@code width} blocks on all sides and only the faces
 * that look away from the camera are kept, so the body in front covers them and just their edge shows. It takes
 * positions relative to the camera, as entities are drawn, and needs no texture or model of its own.
 */
final class RimVertices implements VertexConsumer {
    /** How far the rim is moved away from the camera, in blocks, so it does not draw lines where two boxes of a body meet. */
    private static final float BEHIND = 0.12f;

    private final VertexConsumer delegate;
    private final float width;
    private final Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private final Vector3f normal = new Vector3f();
    private int count;
    private int color;
    private int overlay;
    private int light;

    RimVertices(VertexConsumer delegate, float width) {
        this.delegate = delegate;
        this.width = width;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        corners[count].set(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        color = alpha << 24 | red << 16 | green << 8 | blue;
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        overlay = u | v << 16;
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        light = u | v << 16;
        return this;
    }

    /** The last element of a vertex: the fourth one completes the face. */
    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        normal.set(x, y, z);
        if (++count == 4) {
            count = 0;
            face();
        }
        return this;
    }

    private void face() {
        if (normal.dot(corners[0]) <= 0) {
            return;
        }
        Vector3f[] grown = grow(corners, normal, width);
        for (Vector3f corner : grown) {
            // Straight away from the camera: the same spot on the screen, a little deeper.
            corner.mul(1 + BEHIND / Math.max(corner.length(), BEHIND));
            // An upward normal keeps the flat color: the shader would shade the rim by its side otherwise.
            delegate.addVertex(corner.x, corner.y, corner.z, color, 0.5f, 0.5f, overlay, light, 0, 1, 0);
        }
    }

    /** The face of the same box with {@code width} more on every side: moved out along its normal and longer at both ends. */
    static Vector3f[] grow(Vector3f[] face, Vector3f normal, float width) {
        Vector3f along = side(face[0], face[1], width);
        Vector3f across = side(face[1], face[2], width);
        Vector3f out = new Vector3f(normal).mul(width);
        return new Vector3f[] {
                new Vector3f(face[0]).add(out).sub(along).sub(across),
                new Vector3f(face[1]).add(out).add(along).sub(across),
                new Vector3f(face[2]).add(out).add(along).add(across),
                new Vector3f(face[3]).add(out).sub(along).add(across)};
    }

    private static Vector3f side(Vector3f from, Vector3f to, float width) {
        Vector3f side = new Vector3f(to).sub(from);
        // A flat box (a fin, an ear) has faces with no width: nothing to grow along.
        return side.lengthSquared() < 1.0E-10f ? side.zero() : side.normalize(width);
    }
}
