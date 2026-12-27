package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Cuelebre;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Cuélebre in plain boxes, before its final art: the head where the entity is, the coils around its heap and a neck that
 * stretches between them. Every box is the same tinted cube. What it is about to do is read in the mouth, the throat and the
 * tip of the tail.
 */
public final class CuelebreRenderer extends EntityRenderer<Cuelebre> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("cuelebre"), "box");
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/cuelebre_plain.png");

    private static final int STONE = 0xFF858A80;
    private static final int DARK_STONE = 0xFF666B62;
    private static final int MOSS = 0xFF5F7A45;
    private static final int THROAT = 0xFFD9A857;
    private static final int OPEN_THROAT = 0xFFFFC83C;
    private static final int MOUTH = 0xFF9C3A34;
    private static final int TOOTH = 0xFFF2EEDC;
    private static final int EYE = 0xFFFFB020;

    private static final int NECK_PARTS = 18;
    private static final int COIL_PARTS = 26;
    private static final int TAIL_PARTS = 9;
    private static final double COIL_RADIUS = 2.9;
    /** Where on the ring the neck leaves the coils and the tail lies at rest, in degrees. */
    private static final float NECK_AT = 225.0f;
    private static final float TAIL_AT = 250.0f;
    private static final double TAIL_REACH = 5.5;
    /** The tail rises this far to the side of whoever it aims at, so it does not hide the boss from them. */
    private static final float TAIL_ASIDE = 40.0f;

    private final ModelPart box;

    public CuelebreRenderer(EntityRendererProvider.Context context) {
        super(context);
        box = context.bakeLayer(LAYER);
        shadowRadius = 0.8f;
    }

    /** One cube, a block wide, around its own middle. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("box", CubeListBuilder.create().texOffs(0, 0).addBox(-8, -8, -8, 16, 16, 16), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ResourceLocation getTextureLocation(Cuelebre boss) {
        return TEXTURE;
    }

    @Override
    public void render(Cuelebre boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(boss, yaw, partialTick, pose, buffers, light);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int overlay = OverlayTexture.pack(0.0f, boss.hurtTime > 0 || boss.deathTime > 0);
        float age = boss.stateAge() + partialTick;
        float time = boss.tickCount + partialTick;
        Cuelebre.State state = boss.state();

        Vec3 heap = boss.heap().subtract(boss.getPosition(partialTick));
        float headYaw = Mth.rotLerp(partialTick, boss.yRotO, boss.getYRot());
        float headPitch = Mth.lerp(partialTick, boss.xRotO, boss.getXRot());
        Vec3 forward = Vec3.directionFromRotation(0, headYaw);
        Vec3 head = headShift(boss, state, age, time, forward);
        int heapLight = LevelRenderer.getLightColor(boss.level(), BlockPos.containing(boss.home()));

        pose.pushPose();
        if (boss.deathTime > 0) {
            pose.scale(1.0f, Math.max(0.1f, 1.0f - (boss.deathTime + partialTick) / 20.0f), 1.0f);
        }
        Brush brush = new Brush(box, pose, buffer, overlay);
        coils(brush.lit(heapLight), heap);
        tail(brush, heap, state, boss.aim(), age, time);
        neck(brush.lit(light), heap, head.add(forward.scale(-0.55)).add(0, 0.75, 0), forward, boss.isOpen());
        pose.translate(head.x, head.y, head.z);
        pose.mulPose(Axis.YP.rotationDegrees(-headYaw));
        head(brush, state, age, time, headPitch);
        pose.popPose();
    }

    /** The bite darts out and back, the stuck head jerks, and at rest it breathes. */
    private static Vec3 headShift(Cuelebre boss, Cuelebre.State state, float age, float time, Vec3 forward) {
        return switch (state) {
            case BITE -> forward.scale(-0.6 * Math.min(1.0f, age / 10.0f));
            case SNAP -> forward.scale(2.4 * Mth.sin(Mth.PI * Math.min(1.0f, age / 8.0f))).add(0, -1.1 * Mth.sin(Mth.PI * Math.min(1.0f, age / 8.0f)), 0);
            case STUCK -> forward.scale(0.18 * Mth.sin(time * 1.4f));
            case REST, SWEEP, SWING, ALERT -> new Vec3(0, 0.08 * Mth.sin(time * 0.08f), 0);
            default -> Vec3.ZERO;
        };
    }

    private void head(Brush brush, Cuelebre.State state, float age, float time, float pitch) {
        PoseStack pose = brush.pose;
        float in = Math.min(1.0f, age / 8.0f);
        float gape = switch (state) {
            case BITE -> 55.0f * in;
            case SNAP -> 55.0f * (1.0f - Math.min(1.0f, age / 4.0f));
            case YAWN -> 65.0f * in;
            case ALERT -> 15.0f * in;
            case LUNGE -> 40.0f;
            case STUCK -> 25.0f + 10.0f * Mth.sin(time * 0.7f);
            default -> 3.0f + 2.0f * Mth.sin(time * 0.08f);
        };
        boolean open = state == Cuelebre.State.YAWN || state == Cuelebre.State.STUCK;
        pose.pushPose();
        pose.translate(0, 0.75, -0.4);
        pose.mulPose(Axis.XP.rotationDegrees(open ? -35.0f * in : pitch));
        if (open) {
            int shade = brush.light;
            brush.lit(LightTexture.FULL_BRIGHT).box(0, -0.32, 0.1, 0.95, 0.5, 0.95, OPEN_THROAT).lit(shade);
        } else {
            brush.box(0, -0.22, 0.05, 0.8, 0.4, 0.8, THROAT);
        }
        brush.box(0, 0.25, 0.45, 1.35, 0.6, 1.2, STONE);
        brush.box(0, 0.57, 0.35, 1.0, 0.12, 0.9, MOSS);
        brush.box(0, 0.17, 1.3, 1.0, 0.42, 0.7, STONE);
        brush.box(0, -0.05, 1.05, 0.85, 0.06, 1.1, MOUTH);
        for (int side = -1; side <= 1; side += 2) {
            int shade = brush.light;
            brush.lit(LightTexture.FULL_BRIGHT).box(side * 0.56, 0.42, 0.95, 0.3, 0.24, 0.3, EYE).lit(shade);
            brush.box(side * 0.5, 0.62, -0.3, 0.24, 0.24, 0.8, DARK_STONE);
            brush.box(side * 0.55, 0.78, -0.8, 0.18, 0.18, 0.6, DARK_STONE);
            brush.box(side * 0.38, -0.12, 1.5, 0.12, 0.28, 0.12, TOOTH);
        }
        pose.mulPose(Axis.XP.rotationDegrees(gape));
        brush.box(0, -0.2, 0.85, 1.05, 0.2, 1.5, DARK_STONE);
        brush.box(0, -0.08, 0.9, 0.8, 0.06, 1.3, MOUTH);
        brush.box(0, -0.33, 0.7, 0.7, 0.08, 0.9, MOSS);
        for (int side = -1; side <= 1; side += 2) {
            brush.box(side * 0.4, 0.02, 1.45, 0.1, 0.22, 0.1, TOOTH);
        }
        pose.popPose();
    }

    private static void neck(Brush brush, Vec3 heap, Vec3 nape, Vec3 forward, boolean open) {
        Vec3 from = heap.add(onRing(NECK_AT, COIL_RADIUS)).add(0, 0.4, 0);
        Vec3 up = from.add(0, 3.2, 0);
        Vec3 behind = nape.subtract(forward.scale(Math.min(3.0, nape.distanceTo(from) / 2.0)));
        Vec3 last = from;
        for (int i = 1; i <= NECK_PARTS; i++) {
            double t = i / (double) NECK_PARTS;
            Vec3 at = curve(from, up, behind, nape, t);
            double thick = Mth.lerp(t, 1.0, 0.75);
            brush.link(last, at, thick, i % 3 == 0 ? MOSS : STONE);
            // The pale underside, clear only while the throat can be reached.
            if (i > NECK_PARTS / 2) {
                brush.link(last.add(0, -0.12, 0), at.add(0, -0.12, 0), thick * 0.82, open ? OPEN_THROAT : THROAT);
            }
            last = at;
        }
    }

    private static void coils(Brush brush, Vec3 heap) {
        for (int i = 0; i < COIL_PARTS; i++) {
            float from = NECK_AT - 360.0f * i / COIL_PARTS;
            float to = NECK_AT - 360.0f * (i + 1) / COIL_PARTS;
            brush.link(heap.add(onRing(from, COIL_RADIUS)).add(0, 0.4, 0), heap.add(onRing(to, COIL_RADIUS)).add(0, 0.4, 0), 0.8,
                    i % 4 == 0 ? MOSS : STONE);
        }
    }

    /** At rest it lies along the coils. Before a sweep it slides to where it aims and its tip rises; then it swings flat across. */
    private static void tail(Brush brush, Vec3 heap, Cuelebre.State state, float aim, float age, float time) {
        Vec3 root = onRing(TAIL_AT, COIL_RADIUS);
        Vec3 tip = onRing(TAIL_AT + 45.0f, COIL_RADIUS + 1.2).add(0, 0.15 + 0.05 * Mth.sin(time * 0.1f), 0);
        if (state == Cuelebre.State.SWEEP || state == Cuelebre.State.SWING) {
            // A yaw of 0 looks to +Z, which is 90 degrees on the ring.
            float centre = aim + 90.0f;
            if (state == Cuelebre.State.SWEEP) {
                float slide = Math.min(1.0f, age / 6.0f);
                float rise = Mth.clamp((age - 3.0f) / 8.0f, 0.0f, 1.0f);
                float at = TAIL_AT + Mth.wrapDegrees(centre - TAIL_ASIDE - TAIL_AT) * slide;
                root = onRing(at, COIL_RADIUS);
                tip = onRing(at, COIL_RADIUS + 1.4 - 2.0 * rise).add(0, 0.2 + 3.2 * rise + 0.12 * rise * Mth.sin(time * 1.5f), 0);
            } else {
                float swing = Math.min(1.0f, age / 6.0f);
                root = onRing(centre, COIL_RADIUS);
                tip = onRing(centre + Mth.lerp(swing, -90.0f, 90.0f), TAIL_REACH).add(0, 0.5, 0);
            }
        }
        Vec3 from = heap.add(root).add(0, 0.4, 0);
        Vec3 end = heap.add(tip);
        Vec3 middle = from.lerp(end, 0.5).add(root.normalize().scale(0.8));
        Vec3 last = from;
        for (int i = 1; i <= TAIL_PARTS; i++) {
            double t = i / (double) TAIL_PARTS;
            Vec3 at = curve(from, middle, middle, end, t);
            brush.link(last, at, Mth.lerp(t, 0.75, 0.3), i == TAIL_PARTS ? THROAT : i % 3 == 0 ? MOSS : STONE);
            last = at;
        }
    }

    private static Vec3 onRing(float degrees, double radius) {
        return new Vec3(Mth.cos(degrees * Mth.DEG_TO_RAD) * radius, 0, Mth.sin(degrees * Mth.DEG_TO_RAD) * radius);
    }

    /** A Bézier curve from {@code a} to {@code d}. */
    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
        Vec3 ab = a.lerp(b, t);
        Vec3 bc = b.lerp(c, t);
        Vec3 cd = c.lerp(d, t);
        return ab.lerp(bc, t).lerp(bc.lerp(cd, t), t);
    }

    /** Draws tinted boxes with the same buffer. */
    private static final class Brush {
        private final ModelPart box;
        private final PoseStack pose;
        private final VertexConsumer buffer;
        private final int overlay;
        private int light;

        private Brush(ModelPart box, PoseStack pose, VertexConsumer buffer, int overlay) {
            this.box = box;
            this.pose = pose;
            this.buffer = buffer;
            this.overlay = overlay;
        }

        private Brush lit(int light) {
            this.light = light;
            return this;
        }

        /** A box around a point. */
        private Brush box(double x, double y, double z, double width, double height, double depth, int color) {
            pose.pushPose();
            pose.translate(x, y, z);
            pose.scale((float) width, (float) height, (float) depth);
            box.render(pose, buffer, light, overlay, color);
            pose.popPose();
            return this;
        }

        /** A box along the way from one point to the next, a little longer so no gap shows at the bends. */
        private void link(Vec3 from, Vec3 to, double thick, int color) {
            Vec3 way = to.subtract(from);
            pose.pushPose();
            pose.translate((from.x + to.x) / 2, (from.y + to.y) / 2, (from.z + to.z) / 2);
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(way.x, way.z)));
            pose.mulPose(Axis.XP.rotation((float) -Mth.atan2(way.y, way.horizontalDistance())));
            box(0, 0, 0, thick, thick, way.length() + thick * 0.35, color);
            pose.popPose();
        }
    }
}
