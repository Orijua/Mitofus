package com.orijua.mitofus.feature.bestiary.client;

import com.orijua.mitofus.core.client.ListNav;
import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.PanelFit;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.BestiaryBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.bestiary.Bestiary;
import com.orijua.mitofus.feature.bestiary.BestiaryEntryDefinition;
import com.orijua.mitofus.feature.bestiary.PlayerBestiary;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.mob.client.MobLevelNameTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;

/**
 * The player's own bestiary: how many species they studied and what comes next on top, the studied species by name on the left
 * and, on the right, what is known of the chosen one. A species with no written entry says only what was observed.
 */
public class BestiaryTab extends MitofusTab {
    private static final int LINE = 10;
    private static final int ROW = 11;
    private static final int GAP = 10;
    private static final int LIST_WIDTH = 150;
    private static final int MIN_LIST_WIDTH = 84;
    /** Rows of the list that always fit: on a shorter window the whole view scrolls. */
    private static final int MIN_ROWS = 5;
    private static final int SELECTED = 0x50FFFFFF;
    private static final int HOVERED = 0x25FFFFFF;
    private static final int DIVIDER = 0x60C9B070;

    private static final Component CHARACTERS = Component.translatable("screen.mitofus.bestiary.characters");

    private record Text(Component text, int color) {
    }

    /** The species last looked at, kept while the game runs. */
    @Nullable
    private static ResourceLocation selected;

    private final ScrollList scroll = new ScrollList(1);
    private List<PlayerBestiary.Species> species = List.of();
    private PlayerBestiary shown = PlayerBestiary.EMPTY;

    public BestiaryTab() {
        super(Component.translatable("tab.mitofus.bestiary"));
    }

    private void load() {
        shown = Bestiary.get(player());
        species = shown.species().stream().sorted(Comparator.comparing(each -> name(each.id()).getString(), String.CASE_INSENSITIVE_ORDER)).toList();
        if (!species.isEmpty() && (selected == null || shown.find(selected).isEmpty())) {
            selected = species.getFirst().id();
        }
    }

    @Override
    public int contentHeight(int width, int visible) {
        load();
        if (species.isEmpty()) {
            return visible;
        }
        int detail = detail(selected).stream().mapToInt(text -> font().split(text.text(), detailWidth(width)).size() * LINE + 2).sum();
        return Math.max(visible, listTop(width) + Math.max(detail, MIN_ROWS * ROW));
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        load();
        scroll.setVisibleRows(PanelFit.rows(height - listTop(width), ROW));
        scroll.clamp(species.size());
    }

    @Override
    public boolean needsRebuild() {
        // Attachments are replaced when they change, so the same object means nothing changed.
        return Bestiary.get(player()) != shown;
    }

    private static Component name(ResourceLocation id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(EntityType::getDescription).orElse(Component.literal(id.toString()));
    }

    private Component progress() {
        int needed = BestiaryBalance.current().elementSpecies();
        return shown.count() < needed ? Component.translatable("screen.mitofus.bestiary.progress", shown.count(), needed)
                : Component.translatable("screen.mitofus.bestiary.progress_done", shown.count());
    }

    private int listTop(int width) {
        return (font().split(progress(), width).size() + font().split(CHARACTERS, width).size()) * LINE + 4;
    }

    private static int listWidth(int width) {
        return Math.clamp(width * 40 / 100, MIN_LIST_WIDTH, LIST_WIDTH);
    }

    private static int detailWidth(int width) {
        return width - listWidth(width) - GAP;
    }

    /** What is known of {@code id}: only what was observed and the facts written for it. */
    private List<Text> detail(ResourceLocation id) {
        List<Text> lines = new ArrayList<>();
        lines.add(new Text(name(id), UiStyle.HEADING));
        List<ResourceLocation> elements = shown.find(id).map(PlayerBestiary.Species::elements).orElse(List.of());
        if (!elements.isEmpty()) {
            if (Bestiary.identifiesElements(player())) {
                MutableComponent seen = Component.empty();
                for (ResourceLocation element : elements) {
                    seen.append(seen.getSiblings().isEmpty() ? "" : ", ");
                    MobLevelNameTags.icon(Optional.of(element)).ifPresent(icon -> seen.append(icon).append(" "));
                    seen.append(Definitions.get(player().level(), ModDatapackRegistries.ELEMENT_TYPE, element).map(ElementTypeDefinition::name)
                            .orElse(Component.literal(element.toString())));
                }
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.elements", seen), UiStyle.TEXT));
            } else {
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.elements_unknown"), UiStyle.MUTED));
            }
        }
        Optional<BestiaryEntryDefinition> entry = Bestiary.entry(player(), id);
        entry.flatMap(BestiaryEntryDefinition::habitat).ifPresent(fact ->
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.habitat", fact), UiStyle.TEXT)));
        entry.flatMap(BestiaryEntryDefinition::resources).ifPresent(fact ->
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.resources", fact), UiStyle.TEXT)));
        entry.flatMap(BestiaryEntryDefinition::breeding).ifPresent(fact ->
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.breeding", fact), UiStyle.TEXT)));
        if (entry.isEmpty()) {
            lines.add(new Text(Component.translatable("screen.mitofus.bestiary.no_facts"), UiStyle.MUTED));
        }
        return lines;
    }

    private int rowAt(double mouseX, double mouseY) {
        int y = (int) Math.floor(mouseY) - top - listTop(width);
        if (mouseX < left || mouseX >= left + listWidth(width) || y < 0 || y >= scroll.visibleRows() * ROW) {
            return -1;
        }
        int index = scroll.first() + y / ROW;
        return index < scroll.end(species.size()) ? index : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY) {
        int row = rowAt(mouseX, mouseY);
        if (row < 0) {
            return false;
        }
        selected = species.get(row).id();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        return true;
    }

    @Override
    public boolean scrollsAt(double mouseX, double mouseY) {
        return rowAt(mouseX, mouseY) >= 0;
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        return scroll.scroll(wheel, species.size());
    }

    /** Up / Down move the selection, Page Up / Page Down scroll the list. */
    @Override
    public boolean keyPressed(int keyCode, int modifiers) {
        return switch (keyCode) {
            case GLFW.GLFW_KEY_DOWN -> moveSelection(1);
            case GLFW.GLFW_KEY_UP -> moveSelection(-1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> scroll.page(1, species.size());
            case GLFW.GLFW_KEY_PAGE_UP -> scroll.page(-1, species.size());
            default -> false;
        };
    }

    private boolean moveSelection(int delta) {
        int current = species.stream().map(PlayerBestiary.Species::id).toList().indexOf(selected);
        int next = ListNav.move(current, delta, species.size());
        if (next < 0 || next == current) {
            return false;
        }
        selected = species.get(next).id();
        scroll.reveal(next, species.size());
        return true;
    }

    private int draw(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        for (FormattedCharSequence line : font().split(text, maxWidth)) {
            graphics.drawString(font(), line, x, y, color);
            y += LINE;
        }
        return y;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        draw(graphics, CHARACTERS, left, draw(graphics, progress(), left, top, width, UiStyle.HEADING), width, UiStyle.MUTED);
        int listTop = top + listTop(width);
        if (species.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, listTop, width, height - listTop(width),
                    Component.translatable("screen.mitofus.bestiary.empty", Component.keybind(Bestiary.SNEAK_KEY)), MitofusEmptyState.Kind.EMPTY);
            return;
        }
        int listWidth = listWidth(width);
        int hovered = rowAt(mouseX, mouseY);
        for (int i = scroll.first(); i < scroll.end(species.size()); i++) {
            int y = listTop + (i - scroll.first()) * ROW;
            ResourceLocation id = species.get(i).id();
            if (id.equals(selected) || i == hovered) {
                graphics.fill(left, y, left + listWidth - 5, y + ROW, id.equals(selected) ? SELECTED : HOVERED);
            }
            Component name = name(id);
            Component fitted = UiStyle.ellipsize(font(), name, listWidth - 9);
            graphics.drawString(font(), fitted, left + 2, y + 2, UiStyle.TEXT);
            if (i == hovered && fitted != name) {
                deferTooltip(List.of(name.getVisualOrderText()));
            }
        }
        scroll.renderBar(graphics, left + listWidth - 3, listTop, scroll.visibleRows() * ROW, species.size());
        int x = left + listWidth + GAP;
        graphics.fill(x - GAP / 2, listTop, x - GAP / 2 + 1, top + height - 2, DIVIDER);
        int y = listTop + 2;
        for (Text text : detail(selected)) {
            y = draw(graphics, text.text(), x, y, detailWidth(width), text.color()) + 2;
        }
    }
}
