package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.mob.MobLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

import java.util.List;
import java.util.Optional;

/**
 * Shows "[Lv 5] Zombie" above leveled mobs near the player (gold "★ Elite" for elites), with the icon of the mob's element
 * in front when it has one (#403). The icons are glyphs added to the default font ({@code assets/minecraft/font/default.json},
 * from U+E9A0), not a font of their own: a client that replaces font rendering may draw an unknown font as boxes.
 */
public final class MobLevelNameTags {
    private static final double SHOW_DISTANCE = 16.0;
    /** The first glyph; the private-use block after it is ours. */
    private static final int FIRST_GLYPH = 0xE9A0;
    /** The elements, in the order of their glyphs from {@link #FIRST_GLYPH}. */
    private static final List<String> GLYPH_ORDER = List.of("fire", "water", "earth", "lightning", "light", "shadow");

    private MobLevelNameTags() {
    }

    public static void onRenderNameTag(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || Minecraft.getInstance().player == null
                || mob.distanceToSqr(Minecraft.getInstance().player) > SHOW_DISTANCE * SHOW_DISTANCE) {
            return;
        }
        MobLevel level = mob.getData(ModAttachments.MOB_LEVEL);
        if (!level.isLeveled()) {
            return;
        }
        Component text = level.elite()
                ? Component.translatable("entity.mitofus.elite_level", level.level(), event.getContent()).withStyle(ChatFormatting.GOLD)
                : Component.translatable("entity.mitofus.level", level.level(), event.getContent());
        event.setContent(icon(level.element()).map(icon -> (Component) icon.append(" ").append(text)).orElse(text));
        event.setCanRender(TriState.TRUE);
    }

    /** The glyph of {@code element}, white so the icon keeps its own colours; none for an element without a glyph. */
    static Optional<MutableComponent> icon(Optional<ResourceLocation> element) {
        return element.filter(id -> id.getNamespace().equals(Mitofus.MODID))
                .map(id -> GLYPH_ORDER.indexOf(id.getPath()))
                .filter(index -> index >= 0)
                .map(index -> Component.literal(String.valueOf((char) (FIRST_GLYPH + index))).withStyle(ChatFormatting.WHITE));
    }
}
