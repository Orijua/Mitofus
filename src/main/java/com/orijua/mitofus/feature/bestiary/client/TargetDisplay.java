package com.orijua.mitofus.feature.bestiary.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.feature.bestiary.TargetInfo;
import com.orijua.mitofus.feature.bestiary.Threat;
import com.orijua.mitofus.feature.mob.client.MobLevelNameTags;
import com.orijua.mitofus.feature.view.Observation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;

import java.util.Optional;
import javax.annotation.Nullable;

/**
 * The display over the one leveled creature the player aims at: its name (after its element, or "?" while it cannot be
 * identified), a health bar with no numbers and, at the bar's right end, the danger mark and the elite star. Every other
 * creature shows nothing. Aiming is the same as for observing ({@link Observation#lookedAt}), and what is shown is decided in
 * {@link TargetInfo}.
 */
public final class TargetDisplay {
    private static final int BAR_WIDTH = 60;
    private static final int BAR_TOP = 7;
    private static final int BAR_HEIGHT = 4;
    /** The marks are drawn in a box of this many pixels a side, one pixel lower than the bar's top allows. */
    private static final int MARK = 7;
    private static final int NAME_TOP = -4;
    private static final int PLATE = 0x90141210;
    private static final int BAR_BORDER = 0xFF2A2118;
    private static final int BAR_EMPTY = 0xFF4A3A34;
    private static final int BAR_FILL = 0xFFD0483E;
    private static final int BAR_LIGHT = 0xFFE67A6C;
    private static final int STAR_COLOR = 0xFFFFD700;
    /** Each layer is drawn a little nearer to the viewer than the one behind it. */
    private static final float LAYER = 0.02f;

    private static final String[] STAR = {
            "...#...",
            "...#...",
            "#######",
            ".#####.",
            "..###..",
            ".##.##.",
            ".#...#."};

    @Nullable
    private static Entity target;

    private TargetDisplay() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        target = minecraft.player == null || minecraft.level == null || minecraft.player.isSpectator() || !Minecraft.renderNames()
                ? null : Observation.lookedAt(minecraft.player);
    }

    public static void onRenderNameTag(RenderNameTagEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = event.getEntity();
        if (entity != target || minecraft.player == null) {
            return;
        }
        TargetInfo.of(minecraft.player, entity).ifPresent(info -> {
            Vec3 anchor = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getViewYRot(event.getPartialTick()));
            if (anchor != null) {
                event.setCanRender(TriState.FALSE);
                draw(event, anchor, info);
            }
        });
    }

    private static void draw(RenderNameTagEvent event, Vec3 anchor, TargetInfo info) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        Component name = name(event.getContent(), info);
        int textLeft = -font.width(name) / 2;
        int barLeft = -BAR_WIDTH / 2;
        int marksRight = barLeft + BAR_WIDTH + 3 + MARK + (info.elite() ? MARK + 2 : 0);

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(anchor.x, anchor.y + 0.5, anchor.z);
        pose.mulPose(minecraft.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.025f, -0.025f, 0.025f);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer quads = event.getMultiBufferSource().getBuffer(RenderType.textBackground());
        quad(quads, matrix, Math.min(textLeft, barLeft) - 2, NAME_TOP - 2, Math.max(-textLeft, marksRight) + 2, BAR_TOP + MARK, 0, PLATE);
        quad(quads, matrix, barLeft - 1, BAR_TOP - 1, barLeft + BAR_WIDTH + 1, BAR_TOP + BAR_HEIGHT + 1, 1, BAR_BORDER);
        quad(quads, matrix, barLeft, BAR_TOP, barLeft + BAR_WIDTH, BAR_TOP + BAR_HEIGHT, 2, BAR_EMPTY);
        float filled = barLeft + BAR_WIDTH * info.health();
        quad(quads, matrix, barLeft, BAR_TOP, filled, BAR_TOP + BAR_HEIGHT, 3, BAR_FILL);
        quad(quads, matrix, barLeft, BAR_TOP, filled, BAR_TOP + 1, 4, BAR_LIGHT);
        int markLeft = barLeft + BAR_WIDTH + 3;
        shape(quads, matrix, mark(info.threat()), markLeft, BAR_TOP - 2, color(info.threat()));
        if (info.elite()) {
            shape(quads, matrix, STAR, markLeft + MARK + 2, BAR_TOP - 2, STAR_COLOR);
        }
        pose.translate(0, 0, 5 * LAYER);
        font.drawInBatch(name, textLeft, NAME_TOP, 0xFFFFFFFF, false, pose.last().pose(), event.getMultiBufferSource(),
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static Component name(Component name, TargetInfo info) {
        Optional<MutableComponent> element = info.unidentified() ? Optional.of(Component.literal("?")) : MobLevelNameTags.icon(info.element());
        return element.<Component>map(icon -> Component.empty().append(icon).append(" ").append(name)).orElse(name);
    }

    /** Each band has its own shape, not only its own color: a dash, a dot, one chevron, two chevrons; a ring when unknown. */
    private static String[] mark(Threat threat) {
        return switch (threat) {
            case UNKNOWN -> new String[]{".......", "..###..", ".#...#.", ".#...#.", ".#...#.", "..###..", "......."};
            case WEAK -> new String[]{".......", ".......", ".......", ".#####.", ".#####.", ".......", "......."};
            case EVEN -> new String[]{".......", ".......", "..###..", "..###..", "..###..", ".......", "......."};
            case HARD -> new String[]{".......", "...#...", "..###..", ".##.##.", "##...##", ".......", "......."};
            case VERY_HARD -> new String[]{"...#...", "..###..", ".##.##.", "##.#.##", "..###..", ".##.##.", "##...##"};
        };
    }

    private static int color(Threat threat) {
        return switch (threat) {
            case UNKNOWN, WEAK -> 0xFFA8A8A8;
            case EVEN -> 0xFFFFFFFF;
            case HARD -> 0xFFFFB02E;
            case VERY_HARD -> 0xFFFF4B3E;
        };
    }

    private static void shape(VertexConsumer quads, Matrix4f matrix, String[] rows, int left, int top, int color) {
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) == '#') {
                    quad(quads, matrix, left + x, top + y, left + x + 1, top + y + 1, 1, color);
                }
            }
        }
    }

    private static void quad(VertexConsumer quads, Matrix4f matrix, float left, float top, float right, float bottom, int layer, int color) {
        float z = layer * LAYER;
        quads.addVertex(matrix, left, top, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(matrix, left, bottom, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(matrix, right, bottom, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        quads.addVertex(matrix, right, top, z).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }
}
