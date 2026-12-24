package com.orijua.mitofus.feature.equipment.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Draws the aura of a rated item: the pixels of {@link AuraPattern} around a flat item, as thick as the item itself, or one
 * outline behind a solid model.
 */
final class RatingAura {
    static final RenderType FLAT = RenderType.create("mitofus_rating_aura", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096,
            state().setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(false));
    /** Only the faces turned away from the camera, so what shows is the rim around the model. */
    static final RenderType SOLID = RenderType.create("mitofus_rating_outline", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096,
            state().setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                    .setTexturingState(new RenderStateShard.TexturingStateShard("mitofus_back_faces",
                            () -> GL11.glCullFace(GL11.GL_FRONT), () -> GL11.glCullFace(GL11.GL_BACK)))
                    .createCompositeState(false));

    /** Where the pixels of a flat picture are in the model: its top left corner, the size of a pixel, and its two sides. */
    private record PixelArea(float left, float top, float pixel, float back, float front) {
    }

    private static final PixelArea ITEM_PIXELS = new PixelArea(0, 1, 1f / AuraPattern.ITEM, 7.5f / 16, 8.5f / 16);
    /** The plate of the shield model, 12x22 pixels in the middle of the picture; the first one is at (1, 1) of its texture. */
    private static final PixelArea PLATE_PIXELS = new PixelArea(-1, 1, 1f / 16, 1f / 16, 2f / 16);
    private static final int PLATE_WIDTH = 12;
    private static final int PLATE_HEIGHT = 22;
    private static final int PLATE_X = (AuraPattern.ITEM - PLATE_WIDTH) / 2;
    private static final int PLATE_Y = (AuraPattern.ITEM - PLATE_HEIGHT) / 2;
    /** Stars may cover the item: this far in front of it. */
    private static final float ABOVE = 0.004f;
    private static final float OUTLINE = 0.5f / 16;
    private static final float OUTLINE_FIRST_PERSON = 0.3f / 16;
    private static final int OUTLINE_ALPHA = 0xE0;
    private static final int OUTLINE_ALPHA_FIRST_PERSON = 0xA0;
    private static final int PULSE_MILLIS = 900;
    /** Pixels of the gleam texture, and how many of them an item texture spans. */
    private static final float GLEAM_WIDTH = 128;
    private static final float GLEAM_HEIGHT = 32;
    private static final double DEFAULT_STRENGTH = 0.75;

    private static final Map<BakedModel, Shape> SHAPES = new WeakHashMap<>();

    private RatingAura() {
    }

    private static RenderType.CompositeState.CompositeStateBuilder state() {
        return RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                .setCullState(RenderStateShard.CULL);
    }

    /** The shape of a baked model, worked out once; reloading resources makes new models. */
    static Shape shape(BakedModel model) {
        return SHAPES.computeIfAbsent(model, Shape::of);
    }

    /** The silhouette of a shield whose plate is see-through outside its outline, from its 64x64 texture. */
    static int[] plate(NativeImage texture) {
        return AuraPattern.rings((x, y) -> x >= PLATE_X && x < PLATE_X + PLATE_WIDTH && y >= PLATE_Y && y < PLATE_Y + PLATE_HEIGHT
                && FastColor.ABGR32.alpha(texture.getPixelRGBA(x - PLATE_X + 1, y - PLATE_Y + 1)) > 0);
    }

    static void drawPlate(RatingGlints.Drawing item, PoseStack.Pose pose, int[] rings) {
        drawPixels(item, pose, rings, PLATE_PIXELS);
    }

    /** Takes the vertices of a custom renderer and draws the light of its model, and its outline if {@code outlined}. */
    static VertexConsumer around(RatingGlints.Drawing item, PoseStack.Pose pose, boolean outlined) {
        return new ModelEffect(outlined ? item.buffers().getBuffer(SOLID) : null, item.gleam() == null ? null : item.buffers().getBuffer(item.gleam()),
                item, pose, new Matrix4f(pose.pose()).invert());
    }

    /** The player's glint strength option also dims the aura; it is never brighter than designed. */
    private static int dim(int argb, float by) {
        double strength = Math.min(1, Minecraft.getInstance().options.glintStrength().get() / DEFAULT_STRENGTH);
        return (int) ((argb >>> 24) * strength * by) << 24 | argb & 0xFFFFFF;
    }

    private static int outlineColor(ItemRating rating, boolean firstPerson) {
        boolean low = RatingGlints.millis() / PULSE_MILLIS % 2 == 1;
        return dim((firstPerson ? OUTLINE_ALPHA_FIRST_PERSON : OUTLINE_ALPHA) << 24 | rating.color() & 0xFFFFFF, low ? 0.75f : 1);
    }

    /** One face of the model, pushed out and widened by {@code by} on every side. */
    private static void outline(VertexConsumer to, PoseStack.Pose pose, Vector3f[] face, float by, int color) {
        Vector3f along = new Vector3f(face[1]).sub(face[0]).normalize();
        Vector3f across = new Vector3f(face[2]).sub(face[1]).normalize();
        Vector3f out = new Vector3f(along).cross(across);
        if (!out.isFinite()) {
            return; // a face with no area
        }
        Vector3f middle = new Vector3f(face[0]).add(face[1]).add(face[2]).add(face[3]).mul(0.25f);
        for (Vector3f corner : face) {
            Vector3f from = new Vector3f(corner).sub(middle);
            Vector3f moved = new Vector3f(corner).fma(by, out)
                    .fma(by * Math.signum(from.dot(along)), along)
                    .fma(by * Math.signum(from.dot(across)), across);
            to.addVertex(pose, moved).setColor(color);
        }
    }

    private static void drawPixels(RatingGlints.Drawing item, PoseStack.Pose pose, int[] rings, PixelArea area) {
        int size = AuraPattern.SIZE;
        int[] picture = AuraPattern.paint(rings, item.rating(), RatingGlints.millis() / AuraPattern.STEP_MILLIS % AuraPattern.LOOP_STEPS);
        VertexConsumer to = item.buffers().getBuffer(FLAT);
        for (int i = 0; i < picture.length; i++) {
            // In first person the item fills the screen, so the aura is fainter and shorter.
            if (picture[i] == 0 || item.firstPerson() && rings[i] == 4) {
                continue;
            }
            int color = dim(picture[i], item.firstPerson() ? 0.625f : 1);
            float x0 = area.left + (i % size - AuraPattern.BORDER) * area.pixel;
            float x1 = x0 + area.pixel;
            float y1 = area.top - (i / size - AuraPattern.BORDER) * area.pixel;
            float y0 = y1 - area.pixel;
            float over = rings[i] == 0 ? ABOVE : 0;
            float front = area.front + over;
            float back = area.back - over;
            quad(to, pose, color, x0, y0, front, x1, y0, front, x1, y1, front, x0, y1, front);
            quad(to, pose, color, x1, y0, back, x0, y0, back, x0, y1, back, x1, y1, back);
            if (rings[i] == 0) {
                continue;
            }
            if (isOpen(picture, rings, i - 1)) {
                quad(to, pose, color, x0, y0, back, x0, y0, front, x0, y1, front, x0, y1, back);
            }
            if (isOpen(picture, rings, i + 1)) {
                quad(to, pose, color, x1, y0, front, x1, y0, back, x1, y1, back, x1, y1, front);
            }
            if (isOpen(picture, rings, i - size)) {
                quad(to, pose, color, x0, y1, front, x1, y1, front, x1, y1, back, x0, y1, back);
            }
            if (isOpen(picture, rings, i + size)) {
                quad(to, pose, color, x0, y0, back, x1, y0, back, x1, y0, front, x0, y0, front);
            }
        }
    }

    private static boolean isOpen(int[] picture, int[] rings, int i) {
        return i < 0 || i >= picture.length || picture[i] == 0 && rings[i] != 0;
    }

    private static void quad(VertexConsumer to, PoseStack.Pose pose, int color, float... corners) {
        for (int i = 0; i < corners.length; i += 3) {
            to.addVertex(pose, corners[i], corners[i + 1], corners[i + 2]).setColor(color);
        }
    }

    /** What the effect needs to know of a baked model: {@code rings} for a flat item, {@code faces} for a solid one. */
    record Shape(Set<TextureAtlasSprite> sprites, @Nullable int[] rings, List<Vector3f[]> faces) {
        static Shape of(BakedModel model) {
            RandomSource random = RandomSource.create(42);
            List<BakedQuad> quads = new ArrayList<>(model.getQuads(null, null, random));
            for (Direction side : Direction.values()) {
                quads.addAll(model.getQuads(null, side, random));
            }
            Set<TextureAtlasSprite> sprites = new LinkedHashSet<>();
            List<Vector3f[]> faces = new ArrayList<>();
            for (BakedQuad quad : quads) {
                sprites.add(quad.getSprite());
                faces.add(corners(quad));
            }
            return faces.stream().anyMatch(Shape::isFlatFront)
                    ? new Shape(sprites, AuraPattern.rings((x, y) -> sprites.stream().anyMatch(sprite -> solid(sprite.contents(), x, y))), List.of())
                    : new Shape(sprites, null, faces);
        }

        private static Vector3f[] corners(BakedQuad quad) {
            int[] data = quad.getVertices();
            int size = data.length / 4;
            Vector3f[] corners = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                corners[i] = new Vector3f(Float.intBitsToFloat(data[i * size]), Float.intBitsToFloat(data[i * size + 1]), Float.intBitsToFloat(data[i * size + 2]));
            }
            return corners;
        }

        /** Vanilla gives a flat item one full 16x16 front face. */
        private static boolean isFlatFront(Vector3f[] face) {
            Vector3f min = new Vector3f(face[0]);
            Vector3f max = new Vector3f(face[0]);
            for (Vector3f corner : face) {
                min.min(corner);
                max.max(corner);
            }
            return max.x - min.x > 0.99f && max.y - min.y > 0.99f && Math.abs(min.z - ITEM_PIXELS.front) < 0.01f && Math.abs(max.z - ITEM_PIXELS.front) < 0.01f;
        }

        private static boolean solid(SpriteContents sprite, int x, int y) {
            return !sprite.isTransparent(0, x * sprite.width() / AuraPattern.ITEM, y * sprite.height() / AuraPattern.ITEM);
        }

        void draw(RatingGlints.Drawing item, PoseStack.Pose pose) {
            if (rings != null) {
                drawPixels(item, pose, rings, ITEM_PIXELS);
                return;
            }
            VertexConsumer to = item.buffers().getBuffer(SOLID);
            int color = outlineColor(item.rating(), item.firstPerson());
            faces.forEach(face -> outline(to, pose, face, item.firstPerson() ? OUTLINE_FIRST_PERSON : OUTLINE, color));
        }

        /** Sends the model's vertices to the light, laid on the item's own pixels instead of the texture atlas. */
        VertexConsumer onItsPixels(VertexConsumer gleam) {
            return new ItemPixels(gleam, sprites);
        }
    }

    /** Position and texture only, whatever the renderer sends. */
    private interface PositionOnly extends VertexConsumer {
        @Override
        default VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        default VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        default VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        default VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    private record ItemPixels(VertexConsumer gleam, Set<TextureAtlasSprite> sprites) implements PositionOnly {
        private static final float EDGE = 0.01f;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            gleam.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            for (TextureAtlasSprite sprite : sprites) {
                float x = (u - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                float y = (v - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
                if (x > -EDGE && x < 1 + EDGE && y > -EDGE && y < 1 + EDGE) {
                    gleam.setUv(x * AuraPattern.ITEM / GLEAM_WIDTH, y);
                    return this;
                }
            }
            gleam.setUv(0, 0);
            return this;
        }
    }

    /** For models drawn by code: every four vertices are a face, seen from the pose the renderer started with. */
    private static final class ModelEffect implements PositionOnly {
        @Nullable
        private final VertexConsumer outline;
        @Nullable
        private final VertexConsumer gleam;
        private final PoseStack.Pose pose;
        private final Matrix4f toModel;
        private final float width;
        private final int color;
        private final Vector3f[] face = new Vector3f[4];
        private int corners;

        private ModelEffect(@Nullable VertexConsumer outline, @Nullable VertexConsumer gleam, RatingGlints.Drawing item, PoseStack.Pose pose, Matrix4f toModel) {
            this.outline = outline;
            this.gleam = gleam;
            this.pose = pose;
            this.toModel = toModel;
            this.width = item.firstPerson() ? OUTLINE_FIRST_PERSON : OUTLINE;
            this.color = outlineColor(item.rating(), item.firstPerson());
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            Vector3f corner = toModel.transformPosition(new Vector3f(x, y, z));
            if (gleam != null) {
                gleam.addVertex(x, y, z).setUv(corner.x * 16 / GLEAM_WIDTH, -corner.y * 16 / GLEAM_HEIGHT);
            }
            face[corners++] = corner;
            if (corners == 4) {
                corners = 0;
                if (outline != null) {
                    outline(outline, pose, face, width, color);
                }
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }
    }
}
