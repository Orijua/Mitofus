package com.orijua.mitofus.feature.fishing.client;

import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.fishing.FishingService;
import com.orijua.mitofus.feature.fishing.PlayerCatchLog;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.text.WordUtils;

import java.util.Comparator;
import java.util.List;

/** The player's own catches: each species once, with the areas where they caught it. It says nothing about what is still to be found. */
public class CatchLogTab extends MitofusTab {
    private static final int LINE = 11;
    private static final int HEADING = 14;
    private static final int SLOT = 18;
    private static final int TEXT_LEFT = SLOT + 6;
    private static final int GAP = 6;

    public CatchLogTab() {
        super(Component.translatable("tab.mitofus.catch_log"));
    }

    private record Row(ItemStack icon, Component name, List<FormattedCharSequence> areas) {
        int height() {
            return Math.max(SLOT, LINE * (1 + areas.size())) + GAP;
        }
    }

    private static List<Row> rows(int width) {
        return FishingService.log(player()).species().entrySet().stream()
                .map(entry -> row(entry.getKey(), entry.getValue(), Math.max(1, width - TEXT_LEFT)))
                .sorted(Comparator.comparing(row -> row.name().getString(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static Row row(ResourceLocation id, PlayerCatchLog.Entry entry, int width) {
        // A fish whose mod is gone keeps its entry, under its id.
        ItemStack icon = BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        return new Row(icon, icon.isEmpty() ? Component.literal(id.toString()) : icon.getHoverName(), entry.areas().stream()
                .flatMap(area -> font().split(areaName(area), width).stream()).toList());
    }

    private static Component areaName(PlayerCatchLog.Area area) {
        return Component.translatable("screen.mitofus.catch_log.area", named("biome", area.biome()), named("dimension", area.dimension()));
    }

    /** The name of a biome or dimension; one without a translation is shown from its id ("mod:old_river" is "Old River"). */
    private static Component named(String type, ResourceLocation id) {
        return Component.translatableWithFallback(id.toLanguageKey(type), WordUtils.capitalize(id.getPath().replace('_', ' ').replace('/', ' ')));
    }

    @Override
    public int contentHeight(int width, int visible) {
        return Math.max(visible, HEADING + rows(width).stream().mapToInt(Row::height).sum());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Row> rows = rows(width);
        if (rows.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, top, width, height, Component.translatable("screen.mitofus.catch_log.empty"),
                    MitofusEmptyState.Kind.EMPTY);
            return;
        }
        UiStyle.heading(graphics, font(), Component.translatable("screen.mitofus.catch_log.species", rows.size()), left, top);
        int y = top + HEADING;
        for (Row row : rows) {
            UiStyle.slot(graphics, left, y);
            graphics.renderItem(row.icon(), left + 1, y + 1);
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), row.name(), width - TEXT_LEFT), left + TEXT_LEFT, y, UiStyle.TEXT);
            int areaY = y + LINE;
            for (FormattedCharSequence line : row.areas()) {
                graphics.drawString(font(), line, left + TEXT_LEFT, areaY, UiStyle.MUTED);
                areaY += LINE;
            }
            y += row.height();
        }
    }
}
