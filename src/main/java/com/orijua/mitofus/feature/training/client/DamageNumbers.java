package com.orijua.mitofus.feature.training.client;

import com.orijua.mitofus.feature.training.TrainingHitPayload;
import com.orijua.mitofus.feature.vfx.VfxRules;
import com.orijua.mitofus.feature.vfx.client.HitText;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * The damage of each of the player's own blows on a training dummy, over the dummy as it lands. The numbers rise and fade like
 * the critical word ({@link HitText}); they start beside each other, a critical one above that word and
 * the others clear of it.
 */
public final class DamageNumbers {
    private static final int DURATION = 24;
    /** Oldest numbers give way: a fast weapon with fire and bleeding stays readable. */
    private static final int MAX = 12;
    /** How far a number rises in its life and how far it starts from the middle, in GUI pixels. */
    private static final int RISE = 26;
    private static final int CRITICAL_START = 20;
    private static final int[] COLUMNS = {0, 30, -30, 15, -15};
    private static final int CRITICAL_COLOR = 0xFF5B45;
    private static final int OVER_TIME_COLOR = 0xFFC46B;

    private static final class Number {
        final TrainingHitPayload hit;
        final Component text;
        final int color;
        final int column;
        final VfxRules.TextClock clock = new VfxRules.TextClock();
        double age;
        Vector4f window;

        Number(TrainingHitPayload hit, int column) {
            this.hit = hit;
            this.column = column;
            text = Component.literal(String.format(Locale.ROOT, "%.1f", hit.damage()) + (hit.critical() ? "!" : ""))
                    .withStyle(Style.EMPTY.withBold(hit.critical()));
            color = hit.color() != TrainingHitPayload.NO_ELEMENT ? hit.color()
                    : hit.critical() ? CRITICAL_COLOR : hit.overTime() ? OVER_TIME_COLOR : hit.color();
        }
    }

    private static final Deque<Number> NUMBERS = new ArrayDeque<>();
    private static ClientLevel level;
    private static long ticks;
    private static int next;

    private DamageNumbers() {
    }

    public static void show(TrainingHitPayload hit) {
        if (level != Minecraft.getInstance().level) {
            level = Minecraft.getInstance().level;
            NUMBERS.clear();
        }
        if (NUMBERS.size() >= MAX) {
            NUMBERS.removeFirst();
        }
        next = NUMBERS.isEmpty() ? 0 : (next + 1) % COLUMNS.length;
        if (COLUMNS[next] == 0 && NUMBERS.stream().anyMatch(number -> number.hit.critical())) {
            next++;
        }
        NUMBERS.addLast(new Number(hit, hit.critical() ? 0 : COLUMNS[next]));
    }

    /** Once per client tick. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isPaused()) {
            ticks++;
        }
        if (level != null && level != minecraft.level) {
            level = null;
            NUMBERS.clear();
        }
    }

    public static void onLevelRendered(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (NUMBERS.isEmpty() || level == null || minecraft.player == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        double now = ticks + event.getPartialTick().getGameTimeDeltaPartialTick(true);
        double eyes = minecraft.player.getEyePosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).y;
        NUMBERS.removeIf(number -> {
            number.age = number.clock.age(now);
            Entity dummy = level.getEntity(number.hit.dummy());
            if (number.age >= DURATION || dummy == null) {
                return true;
            }
            Vec3 at = dummy.position();
            number.window = HitText.onWindow(event, new Vec3(at.x, VfxRules.textHeight(at.y + dummy.getBbHeight(), eyes), at.z));
            return false;
        });
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui) {
            return;
        }
        double pixels = minecraft.getWindow().getGuiScale();
        for (Number number : NUMBERS) {
            if (number.window == null) {
                continue;
            }
            float scale = (float) VfxRules.textScale(number.age) * (number.hit.critical() ? 1.8f : number.hit.overTime() ? 1 : 1.5f);
            double rise = RISE * number.age / DURATION + (number.hit.critical() ? CRITICAL_START : 0);
            graphics.pose().pushPose();
            graphics.pose().translate(number.window.x / pixels + number.column, number.window.y / pixels - rise, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(minecraft.font, number.text, -(minecraft.font.width(number.text) / 2), -4,
                    VfxRules.textAlpha(number.age, DURATION) << 24 | number.color, true);
            graphics.pose().popPose();
        }
    }
}
