package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.feature.mob.Cuelebre;
import com.orijua.mitofus.feature.world.CuelebreCave;
import net.minecraft.client.Minecraft;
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
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The Cuélebre, moss and rock: the head where the entity is, the rings of its body around the heap and a neck that stretches
 * between them. The pieces are those of {@link CuelebreMesh}; this lays each ring along its way. What it is about to do is
 * read in the mouth, the throat, the tip of the tail, the wings and the cone on the ground. The rubble of the closed gaps and
 * the red-hot stone of its ending are drawn here too, as they are no blocks.
 */
public final class CuelebreRenderer extends EntityRenderer<Cuelebre> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("cuelebre"), "main");
    /** A plain cube for the marks on the ground and the light of the open throat. */
    public static final ModelLayerLocation MARK_LAYER = new ModelLayerLocation(Mitofus.id("cuelebre"), "mark");
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/cuelebre.png");
    private static final ResourceLocation ROCK_TEXTURE = Mitofus.id("textures/entity/cuelebre_rock.png");
    private static final ResourceLocation MARK_TEXTURE = Mitofus.id("textures/entity/cuelebre_plain.png");
    private static final RenderType EYES = RenderType.eyes(Mitofus.id("textures/entity/cuelebre_eyes.png"));

    private static final int OPEN_THROAT = 0xFFFFC83C;
    private static final int CONE = 0xFFFFC83C;
    /** Its size: a pixel of the model is this many sixteenths of a block. */
    private static final float SCALE = 1.36f;
    private static final double PIXEL = SCALE / 16.0;
    private static final double OVERLAP = 0.3;

    private static final int NECK_PARTS = 12;
    private static final int COIL_PARTS = 24;
    /** The widest rings go around the heap over and over; the others taper into the tail. */
    private static final int WIDE_RINGS = 6;
    private static final int FIRST_TAIL_RING = 8;
    private static final int TAIL_PARTS = 9;
    private static final double COIL_RADIUS = 3.0;
    private static final double COIL_HEIGHT = 0.6;
    /** Where on the ring the neck leaves the coils and the tail lies at rest, in degrees. */
    private static final float NECK_AT = 225.0f;
    private static final float TAIL_AT = 250.0f;
    private static final double TAIL_REACH = 5.5;
    /** The tail rises this far to the side of whoever it aims at, so it does not hide the boss from them. */
    private static final float TAIL_ASIDE = 40.0f;
    /** Its roar at the end lasts until the stone is in, for the four seconds of the default data. */
    private static final float ENDING_ROAR = 20.0f;
    private static final int RUBBLE_ROCKS = 14;
    private static final List<BlockState> RUBBLE = List.of(Blocks.COBBLESTONE.defaultBlockState(), Blocks.TUFF.defaultBlockState(),
            Blocks.MOSSY_COBBLESTONE.defaultBlockState());

    private final ModelPart mark;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart lidLeft;
    private final ModelPart lidRight;
    private final ModelPart body;
    private final Wing left;
    private final Wing right;
    private final List<ModelPart> neck;
    private final List<ModelPart> coils;

    public CuelebreRenderer(EntityRendererProvider.Context context) {
        super(context);
        mark = context.bakeLayer(MARK_LAYER);
        ModelPart root = context.bakeLayer(LAYER);
        head = root.getChild("head");
        jaw = head.getChild("jaw");
        lidLeft = head.getChild("lidL");
        lidRight = head.getChild("lidR");
        body = root.getChild("body");
        left = new Wing(body.getChild("w1"), body.getChild("w1").getChild("v1"), 1);
        right = new Wing(body.getChild("w_1"), body.getChild("w_1").getChild("v_1"), -1);
        neck = IntStream.range(0, 5).mapToObj(i -> root.getChild("neck" + i)).toList();
        coils = IntStream.range(0, FIRST_TAIL_RING + TAIL_PARTS).mapToObj(i -> root.getChild("coil" + i)).toList();
        shadowRadius = 0.8f;
    }

    public static LayerDefinition createLayer() {
        return CuelebreMesh.create();
    }

    /** One cube, a block wide, around its own middle. */
    public static LayerDefinition createMarkLayer() {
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
        float age = boss.stateAge() + partialTick;
        float time = boss.tickCount + partialTick;
        Cuelebre.State state = boss.state();
        Vec3 at = boss.getPosition(partialTick);
        Vec3 heap = boss.heap().subtract(at);
        float headYaw = Mth.rotLerp(partialTick, boss.yRotO, boss.getYRot());
        Vec3 forward = Vec3.directionFromRotation(0, headYaw);
        Vec3 headAt = headShift(state, age, time, forward);
        int heapLight = LevelRenderer.getLightColor(boss.level(), BlockPos.containing(boss.home()));
        boolean open = boss.isOpen();

        poseHead(state, age, time);
        left.pose(boss.phase(), state, age, time);
        right.pose(boss.phase(), state, age, time);

        float rock = 0.0f;
        rubble(boss, heap, pose, buffers, heapLight);
        if (state == Cuelebre.State.ENDING) {
            float ending = (boss.deathTime + partialTick) / CuelebreBalance.current().defeat().endingTicks();
            hotStone(boss.inLair(CuelebreCave.FIRE.x, 0.4, CuelebreCave.FIRE.z).subtract(at), headAt.add(forward.scale(0.8)).add(0, 0.6, 0),
                    ending * 4.0f, pose, buffers);
            // From half of its ending it turns to rock, whole at three quarters.
            rock = Mth.clamp((ending - 0.5f) * 4.0f, 0.0f, 1.0f);
        }
        Brush marks = new Brush(mark, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MARK_TEXTURE)));
        cone(marks, boss, heap, state, age);

        PoseStack headPose = new PoseStack();
        headPose.last().pose().set(pose.last().pose());
        headPose.last().normal().set(pose.last().normal());
        headPose.translate(headAt.x, headAt.y + 0.75, headAt.z);
        headPose.mulPose(Axis.YP.rotationDegrees(-headYaw));
        headPose.translate(0, 0, -0.4);
        turnHead(headPose, state, age, time, Mth.lerp(partialTick, boss.xRotO, boss.getXRot()));
        if (open) {
            new Brush(mark, headPose, buffers.getBuffer(RenderType.entityCutoutNoCull(MARK_TEXTURE))).box(0, -0.42, 0.1, 0.75, 0.42, 0.8, OPEN_THROAT);
        }

        int overlay = OverlayTexture.pack(0.0f, boss.hurtTime > 0);
        Vec3 nape = headAt.add(forward.scale(-0.55)).add(0, 0.75, 0);
        VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        serpent(new Paint(pose, skin, overlay, 0xFFFFFFFF), headPose, heap, nape, forward, state, boss.aim(), age, time, heapLight, light);
        if (rock > 0) {
            VertexConsumer stone = buffers.getBuffer(RenderType.entityTranslucent(ROCK_TEXTURE));
            serpent(new Paint(pose, stone, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(Math.round(rock * 255), 0xFFFFFF)), headPose, heap, nape,
                    forward, state, boss.aim(), age, time, heapLight, light);
        }
        if (state != Cuelebre.State.SLEEP && rock == 0) {
            headPose.pushPose();
            asModel(headPose, 1.0f);
            head.render(headPose, buffers.getBuffer(EYES), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            headPose.popPose();
        }
    }

    /** Everything that is the serpent, once in its own skin and, as it turns to rock, again over it. */
    private void serpent(Paint paint, PoseStack headPose, Vec3 heap, Vec3 nape, Vec3 forward, Cuelebre.State state, float aim, float age, float time,
                         int heapLight, int light) {
        for (int i = 0; i < COIL_PARTS; i++) {
            Vec3 from = heap.add(onRing(NECK_AT - 360.0f * i / COIL_PARTS, COIL_RADIUS)).add(0, COIL_HEIGHT, 0);
            Vec3 to = heap.add(onRing(NECK_AT - 360.0f * (i + 1) / COIL_PARTS, COIL_RADIUS)).add(0, COIL_HEIGHT, 0);
            paint.ring(coils.get(i % WIDE_RINGS), from, to, coilLength(i % WIDE_RINGS), false, heapLight);
        }
        Vec3 root = heap.add(onRing(NECK_AT, COIL_RADIUS)).add(0, COIL_HEIGHT + 0.05, 0);
        Vec3 ahead = onRing(NECK_AT + 90.0f, 1.0);
        paint.ring(body, root.add(ahead.scale(-0.05)), root.add(ahead.scale(0.05)), 0, true, heapLight);
        tail(paint, heap, state, aim, age, time, heapLight);
        neck(paint, root, nape, forward, light);
        headPose.pushPose();
        asModel(headPose, 1.0f);
        head.render(headPose, paint.buffer, light, paint.overlay, paint.color);
        headPose.popPose();
    }

    private static double coilLength(int ring) {
        return ring < 12 ? 12 : 10;
    }

    /** From here on the pose is the model's: its y down and its front backwards. */
    private static void asModel(PoseStack pose, float stretch) {
        pose.mulPose(Axis.XP.rotationDegrees(180.0f));
        pose.scale(SCALE, SCALE, SCALE * stretch);
    }

    /** The bite darts out and back, the stuck head jerks, and at rest it breathes. */
    private static Vec3 headShift(Cuelebre.State state, float age, float time, Vec3 forward) {
        return switch (state) {
            // Up and back over the gold, so the opening mouth stays in sight from beside the heap.
            case BITE -> forward.scale(-0.4 * Math.min(1.0f, age / 10.0f)).add(0, 0.9 * Math.min(1.0f, age / 6.0f), 0);
            case HISS -> new Vec3(0, 0.6 * Math.min(1.0f, age / 12.0f), 0);
            case BREATH -> forward.scale(0.4).add(0, 0.5 + 0.05 * Mth.sin(time * 1.2f), 0);
            case WINGS -> forward.scale(-0.5 * Math.min(1.0f, age / 12.0f)).add(0, 0.8 * Math.min(1.0f, age / 12.0f), 0);
            case SLEEP, STIR -> new Vec3(0, -0.1 + 0.04 * Mth.sin(time * 0.04f), 0);
            case SNAP -> forward.scale(2.4 * Mth.sin(Mth.PI * Math.min(1.0f, age / 8.0f))).add(0, 0.9 - 2.0 * Mth.sin(Mth.HALF_PI * Math.min(1.0f, age / 4.0f)) * (1.0 - Math.max(0.0f, age - 4.0f) / 4.0f), 0);
            case STUCK -> forward.scale(0.18 * Mth.sin(time * 1.4f));
            case REST, SWEEP, SWING, ALERT -> new Vec3(0, 0.08 * Mth.sin(time * 0.08f), 0);
            default -> Vec3.ZERO;
        };
    }

    private void poseHead(Cuelebre.State state, float age, float time) {
        float in = Math.min(1.0f, age / 8.0f);
        float gape = switch (state) {
            case BITE -> 50.0f * in;
            case SNAP -> 50.0f * (1.0f - Math.min(1.0f, age / 4.0f));
            case YAWN -> 58.0f * in;
            case ALERT -> 15.0f * in;
            case LUNGE -> 40.0f;
            case STUCK -> 30.0f + 12.0f * Mth.sin(time * 0.7f);
            case HISS -> 12.0f * in;
            case BREATH -> 42.0f + 4.0f * Mth.sin(time * 1.2f);
            case WINGS, BEAT -> 20.0f;
            case SLEEP, STIR -> 0.0f;
            // It roars for the stone, then its mouth closes on it.
            case ENDING -> 55.0f * Mth.clamp(1.0f - (age - ENDING_ROAR) / 6.0f, 0.0f, 1.0f);
            default -> 6.0f + 2.0f * Mth.sin(time * 0.08f);
        };
        jaw.xRot = gape * Mth.DEG_TO_RAD;
        // Its throat swells with the breath before the hiss, and empties with it.
        float swell = state == Cuelebre.State.HISS ? 0.7f * Math.min(1.0f, age / 20.0f) : state == Cuelebre.State.BREATH ? 0.3f : 0.0f;
        for (int ring = 0; ring < neck.size(); ring++) {
            float size = 1.0f + swell * ring / (neck.size() - 1.0f);
            neck.get(ring).xScale = size;
            neck.get(ring).yScale = size;
        }
        // Asleep both eyes are shut; one opens before it wakes.
        lidRight.visible = state == Cuelebre.State.SLEEP || state == Cuelebre.State.STIR;
        lidLeft.visible = state == Cuelebre.State.SLEEP;
    }

    /** A yawn throws the head back and is calm; stuck, it stays low and wrenches from side to side. */
    private static void turnHead(PoseStack pose, Cuelebre.State state, float age, float time, float pitch) {
        float in = Math.min(1.0f, age / 8.0f);
        pose.mulPose(Axis.XP.rotationDegrees(switch (state) {
            case STUCK -> -12.0f * in;
            case YAWN -> -35.0f * in;
            case BITE, HISS -> -12.0f * in;
            case SLEEP, STIR, ENDING -> 0.0f;
            default -> pitch;
        }));
        if (state == Cuelebre.State.STUCK) {
            pose.mulPose(Axis.ZP.rotationDegrees(16.0f * Mth.sin(time * 0.9f)));
        }
        // Before the hiss its head trembles with the breath it gathers.
        if (state == Cuelebre.State.HISS) {
            pose.mulPose(Axis.ZP.rotationDegrees(4.0f * in * Mth.sin(time * 2.2f)));
        }
    }

    private void neck(Paint paint, Vec3 from, Vec3 nape, Vec3 forward, int light) {
        Vec3 up = from.add(onRing(NECK_AT + 90.0f, 0.8)).add(0, 2.8, 0);
        Vec3 behind = nape.subtract(forward.scale(Math.min(3.0, nape.distanceTo(from) / 2.0)));
        Vec3 last = from;
        for (int i = 1; i <= NECK_PARTS; i++) {
            Vec3 at = curve(from, up, behind, nape, i / (double) NECK_PARTS);
            int ring = (i - 1) * neck.size() / NECK_PARTS;
            paint.ring(neck.get(ring), last, at, ring == 0 ? 11 : ring == neck.size() - 1 ? 9 : 10, true, light);
            last = at;
        }
    }

    /** At rest it lies along the coils. Before a sweep it slides to where it aims and its tip rises; then it swings flat across. */
    private void tail(Paint paint, Vec3 heap, Cuelebre.State state, float aim, float age, float time, int light) {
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
        Vec3 from = heap.add(root).add(0, COIL_HEIGHT, 0);
        Vec3 end = heap.add(tip);
        Vec3 middle = from.lerp(end, 0.5).add(root.normalize().scale(0.8));
        Vec3 last = from;
        for (int i = 1; i <= TAIL_PARTS; i++) {
            double t = i / (double) TAIL_PARTS;
            Vec3 at = curve(from, middle, middle, end, t);
            int ring = FIRST_TAIL_RING + i - 1;
            paint.ring(coils.get(ring), last, at, coilLength(ring), false, light);
            last = at;
        }
    }

    /** The cone of its breath on the ground: its edge from the first moment, filled from the heap outwards as the warning runs. */
    private static void cone(Brush brush, Cuelebre boss, Vec3 heap, Cuelebre.State state, float age) {
        if (state != Cuelebre.State.HISS && state != Cuelebre.State.BREATH) {
            return;
        }
        CuelebreBalance.Hiss hiss = CuelebreBalance.current().phases().hiss();
        float filled = state == Cuelebre.State.HISS ? Math.min(1.0f, age / hiss.warningTicks()) : 1.0f;
        float centre = boss.aim() + 90.0f;
        float half = (float) hiss.arc() / 2;
        for (int side = -1; side <= 1; side += 2) {
            brush.panel(onGround(heap, centre + side * half, 3.4), onGround(heap, centre + side * half, hiss.range()), 0.14, CONE);
        }
        arc(brush, heap, centre, half, hiss.range(), 0.14);
        for (double radius = 4.0; radius < hiss.range(); radius += 1.5) {
            if (radius <= Mth.lerp(filled, 3.4, hiss.range())) {
                arc(brush, heap, centre, half, radius, 0.07);
            }
        }
    }

    private static void arc(Brush brush, Vec3 heap, float centre, float half, double radius, double wide) {
        int parts = Math.max(4, Math.round(half * 2 / 9));
        for (int i = 0; i < parts; i++) {
            brush.panel(onGround(heap, centre - half + 2 * half * i / parts, radius), onGround(heap, centre - half + 2 * half * (i + 1) / parts, radius),
                    wide, CONE);
        }
    }

    private static Vec3 onGround(Vec3 heap, float degrees, double radius) {
        return heap.add(onRing(degrees, radius)).add(0, 0.05, 0);
    }

    /** Rocks heaped in every closed gap, from side to side and higher than a player. */
    private static void rubble(Cuelebre boss, Vec3 heap, PoseStack pose, MultiBufferSource buffers, int light) {
        var gaps = boss.gaps();
        for (int i = 0; i < gaps.size(); i++) {
            if (!boss.isClosed(i)) {
                continue;
            }
            Cuelebre.Gap gap = gaps.get(i);
            Vec3 middle = heap.add(gap.center().subtract(boss.heap()));
            Vec3 across = new Vec3(-gap.out().z, 0, gap.out().x);
            for (int rock = 0; rock < RUBBLE_ROCKS; rock++) {
                double high = rock / (double) RUBBLE_ROCKS;
                double aside = (Math.floorMod(rock * 7, 5) / 2.0 - 1.0) * gap.halfWidth() * (0.8 - 0.35 * high);
                double along = (Math.floorMod(rock * 5, 7) / 3.0 - 1.0) * 0.6 * (1.0 - 0.5 * high);
                Vec3 at = middle.add(across.scale(aside)).add(gap.out().scale(along)).add(0, 0.35 + 1.9 * high, 0);
                block(RUBBLE.get(rock % RUBBLE.size()), at, 0.95f - 0.35f * (float) high, rock * 47.0f, pose, buffers, light);
            }
        }
    }

    private static void block(BlockState state, Vec3 at, float size, float turn, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.XP.rotationDegrees(turn * 0.25f % 20.0f));
        pose.scale(size, size, size);
        pose.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY,
                net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
        pose.popPose();
    }

    /** The stone of the fire jumps by itself into its mouth; {@code way} is 1 when it gets there. */
    private static void hotStone(Vec3 fire, Vec3 mouth, float way, PoseStack pose, MultiBufferSource buffers) {
        if (way < 1.0f) {
            block(Blocks.MAGMA_BLOCK.defaultBlockState(), fire.lerp(mouth, way).add(0, 2.5 * Mth.sin(Mth.PI * way), 0), 0.45f, way * 400.0f, pose,
                    buffers, LightTexture.FULL_BRIGHT);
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

    /** Turns the pose so that its z looks along {@code way}. */
    private static void look(PoseStack pose, Vec3 way) {
        pose.mulPose(Axis.YP.rotation((float) Mth.atan2(way.x, way.z)));
        pose.mulPose(Axis.XP.rotation((float) -Mth.atan2(way.y, way.horizontalDistance())));
    }

    /**
     * One of its wings: an arm and a hand with torn skin. Folded on its back until the third phase, then half open; wide open as a
     * warning, and swept forward by the beat. {@code side} is 1 for the left one.
     */
    private record Wing(ModelPart arm, ModelPart hand, int side) {
        private void pose(int phase, Cuelebre.State state, float age, float time) {
            boolean resting = phase < 3 || state == Cuelebre.State.ENDING || state == Cuelebre.State.SLEEP || state == Cuelebre.State.STIR;
            float open = resting ? 0.0f : 0.8f + 0.05f * Mth.sin(time * 0.1f);
            float sweep = 0.0f;
            if (state == Cuelebre.State.WINGS) {
                open = Mth.lerp(Math.min(1.0f, age / 10.0f), 0.8f, 1.35f);
            } else if (state == Cuelebre.State.BEAT) {
                open = 1.2f;
                sweep = Mth.sin(Mth.PI * Math.min(1.0f, age / 8.0f));
            }
            // Folded and open as in the approved drawing.
            arm.setRotation(Mth.lerp(open, -0.5f, -1.0f) + 1.3f * sweep, side * Mth.lerp(open, -1.15f, -0.1f), side * (Mth.lerp(open, -0.25f, -1.0f) + 0.9f * sweep));
            hand.setRotation(0.0f, side * Mth.lerp(open, -0.55f, -0.35f), side * Mth.lerp(open, 0.0f, 0.4f));
            float size = Mth.lerp(Math.min(1.0f, open), 1.0f, 1.5f);
            arm.xScale = size;
            arm.yScale = size;
            arm.zScale = size;
        }
    }

    /** Draws the pieces of the model in one skin. */
    private record Paint(PoseStack pose, VertexConsumer buffer, int overlay, int color) {
        /**
         * A ring from one point to the next, stretched to reach a little further so no gap shows at the bends. {@code pixels} is its own
         * length, or 0 to keep it. The rings of the neck go {@code forward}, to the front of the model; the others to its back.
         */
        private void ring(ModelPart part, Vec3 from, Vec3 to, double pixels, boolean forward, int light) {
            Vec3 way = to.subtract(from);
            float stretch = pixels == 0 ? 1.0f : (float) ((way.length() + OVERLAP) / (pixels * PIXEL));
            pose.pushPose();
            pose.translate(from.x, from.y, from.z);
            look(pose, way);
            if (forward) {
                asModel(pose, stretch);
            } else {
                pose.mulPose(Axis.ZP.rotationDegrees(180.0f));
                pose.scale(SCALE, SCALE, SCALE * stretch);
            }
            part.render(pose, buffer, light, overlay, color);
            pose.popPose();
        }
    }

    /** Draws tinted boxes that shine in the dark. */
    private record Brush(ModelPart box, PoseStack pose, VertexConsumer buffer) {
        /** A box around a point. */
        private void box(double x, double y, double z, double width, double height, double depth, int color) {
            pose.pushPose();
            pose.translate(x, y, z);
            pose.scale((float) width, (float) height, (float) depth);
            box.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
            pose.popPose();
        }

        /** A flat strip from one point to the next. */
        private void panel(Vec3 from, Vec3 to, double wide, int color) {
            Vec3 way = to.subtract(from);
            pose.pushPose();
            pose.translate((from.x + to.x) / 2, (from.y + to.y) / 2, (from.z + to.z) / 2);
            look(pose, way);
            box(0, 0, 0, wide, 0.05, way.length(), color);
            pose.popPose();
        }
    }
}
