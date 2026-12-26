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
import net.minecraft.world.entity.MobCategory;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;

/**
 * The player's own bestiary: how many species they studied and what comes next on top, a grid with the portrait of each studied
 * species on the left, hostile ones apart from peaceful ones, and on the right what is known of the chosen one. A species with
 * no written entry says only what was observed.
 */
public class BestiaryTab extends MitofusTab {
    private static final int LINE = 10;
    /** The grid scrolls by this height: a heading takes one, a row of tiles {@link #TILE_UNITS}. */
    private static final int UNIT = 14;
    private static final int TILE_UNITS = 4;
    private static final int TILE_WIDTH = 54;
    private static final int TILE_HEIGHT = 52;
    private static final int TILE_GAP = 4;
    /** Room right of the grid for its scroll bar, and before the card. */
    private static final int GAP = 10;
    /** The heading and one row of tiles always fit: on a shorter window the whole view scrolls. */
    private static final int MIN_UNITS = 1 + TILE_UNITS;
    private static final int UNITS_PER_NOTCH = 2;
    private static final int PORTRAIT = 72;
    /** Less room than this beside the portrait and the name goes under it. */
    private static final int MIN_NAME_WIDTH = 60;
    private static final int PADDING = 6;
    private static final int BORDER = 0xFF7D6E46;
    private static final int INSIDE = 0xFF1B2B28;
    private static final int LIT = 0xFF33544B;
    private static final int DIVIDER = 0x60C9B070;
    /** In front of a portrait, which has depth. */
    private static final int ABOVE_PORTRAIT = 200;

    private static final Component CHARACTERS = Component.translatable("screen.mitofus.bestiary.characters");

    /** A line of the card: under a {@code title}, or plain in {@code color}. */
    private record Text(@Nullable Component title, Component text, int color) {
    }

    /** One row of the grid: the heading of a group, or the tiles of up to a row of species; {@code unit} is where it starts. */
    private record Row(int unit, @Nullable Component heading, List<ResourceLocation> tiles) {
        int units() {
            return heading != null ? 1 : TILE_UNITS;
        }
    }

    /** The species last looked at, kept while the game runs. */
    @Nullable
    private static ResourceLocation selected;

    private final ScrollList scroll = new ScrollList(1);
    private final CreaturePortraits portraits = new CreaturePortraits();
    private List<ResourceLocation> species = List.of();
    private List<Row> rows = List.of();
    /** Whether the grid already went to the species chosen the last time. */
    private boolean opened;
    private PlayerBestiary shown = PlayerBestiary.EMPTY;

    public BestiaryTab() {
        super(Component.translatable("tab.mitofus.bestiary"));
    }

    private void load(int width) {
        shown = Bestiary.get(player());
        species = shown.species().stream().map(PlayerBestiary.Species::id).sorted(Comparator.comparing((ResourceLocation id) -> !hostile(id))
                .thenComparing(id -> name(id).getString(), String.CASE_INSENSITIVE_ORDER)).toList();
        if (!species.isEmpty() && !species.contains(selected)) {
            selected = species.getFirst();
        }
        rows = new ArrayList<>();
        addGroup("hostile", species.stream().filter(BestiaryTab::hostile).toList(), columns(width));
        addGroup("peaceful", species.stream().filter(id -> !hostile(id)).toList(), columns(width));
    }

    private void addGroup(String key, List<ResourceLocation> group, int columns) {
        if (group.isEmpty()) {
            return;
        }
        rows.add(new Row(units(), Component.translatable("screen.mitofus.bestiary.group." + key, group.size()), List.of()));
        for (int i = 0; i < group.size(); i += columns) {
            rows.add(new Row(units(), null, group.subList(i, Math.min(group.size(), i + columns))));
        }
    }

    private int units() {
        return rows.isEmpty() ? 0 : rows.getLast().unit() + rows.getLast().units();
    }

    @Override
    public int contentHeight(int width, int visible) {
        load(width);
        if (species.isEmpty()) {
            return visible;
        }
        return Math.max(visible, gridTop(width) + Math.max(card(null, selected, 0, 0, cardWidth(width)), MIN_UNITS * UNIT));
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        load(width);
        scroll.setVisibleRows(PanelFit.rows(height - gridTop(width), UNIT));
        scroll.clamp(units());
        if (!opened && !species.isEmpty()) {
            opened = true;
            reveal(selected);
        }
    }

    @Override
    public boolean needsRebuild() {
        // Attachments are replaced when they change, so the same object means nothing changed.
        return Bestiary.get(player()) != shown;
    }

    private static Component name(ResourceLocation id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(EntityType::getDescription).orElse(Component.literal(id.toString()));
    }

    private static boolean hostile(ResourceLocation id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).filter(type -> type.getCategory() == MobCategory.MONSTER).isPresent();
    }

    private Component progress() {
        int needed = BestiaryBalance.current().elementSpecies();
        return shown.count() < needed ? Component.translatable("screen.mitofus.bestiary.progress", shown.count(), needed)
                : Component.translatable("screen.mitofus.bestiary.progress_done", shown.count());
    }

    private int gridTop(int width) {
        return (font().split(progress(), width).size() + font().split(CHARACTERS, width).size()) * LINE + 4;
    }

    private static int columns(int width) {
        return Math.max(1, (width * 55 / 100 + TILE_GAP) / (TILE_WIDTH + TILE_GAP));
    }

    private static int gridWidth(int width) {
        return columns(width) * (TILE_WIDTH + TILE_GAP) - TILE_GAP;
    }

    private static int cardWidth(int width) {
        return width - gridWidth(width) - GAP;
    }

    private List<ResourceLocation> elements(ResourceLocation id) {
        return shown.find(id).map(PlayerBestiary.Species::elements).orElse(List.of());
    }

    /** The elements seen on {@code id} that the player can tell, each with its icon. */
    private List<Component> knownElements(ResourceLocation id) {
        if (!Bestiary.identifiesElements(player())) {
            return List.of();
        }
        return elements(id).stream().<Component>map(element -> {
            MutableComponent line = Component.empty();
            MobLevelNameTags.icon(Optional.of(element)).ifPresent(icon -> line.append(icon).append(" "));
            return line.append(Definitions.get(player().level(), ModDatapackRegistries.ELEMENT_TYPE, element).map(ElementTypeDefinition::name)
                    .orElse(Component.literal(element.toString())));
        }).toList();
    }

    /** What is known of {@code id} besides its elements: only what was observed and the facts written for it. */
    private List<Text> facts(ResourceLocation id) {
        List<Text> lines = new ArrayList<>();
        if (!elements(id).isEmpty() && !Bestiary.identifiesElements(player())) {
            lines.add(new Text(null, Component.translatable("screen.mitofus.bestiary.elements_unknown"), UiStyle.MUTED));
        }
        Optional<BestiaryEntryDefinition> entry = Bestiary.entry(player(), id);
        entry.flatMap(BestiaryEntryDefinition::habitat).ifPresent(fact ->
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.habitat"), fact, UiStyle.TEXT)));
        entry.flatMap(BestiaryEntryDefinition::resources).ifPresent(fact ->
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.resources"), fact, UiStyle.TEXT)));
        entry.flatMap(BestiaryEntryDefinition::breeding).ifPresent(fact ->
                lines.add(new Text(Component.translatable("screen.mitofus.bestiary.breeding"), fact, UiStyle.TEXT)));
        if (entry.isEmpty()) {
            lines.add(new Text(null, Component.translatable("screen.mitofus.bestiary.no_facts"), UiStyle.MUTED));
        }
        return lines;
    }

    /** The species whose tile is under the pointer, or null. */
    @Nullable
    private ResourceLocation tileAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - left;
        int y = (int) Math.floor(mouseY) - top - gridTop(width);
        if (!onGrid(mouseX, mouseY) || x % (TILE_WIDTH + TILE_GAP) >= TILE_WIDTH) {
            return null;
        }
        int column = x / (TILE_WIDTH + TILE_GAP);
        int inside = y + scroll.first() * UNIT;
        for (Row row : rows) {
            int below = inside - row.unit() * UNIT;
            if (below >= 0 && below < TILE_HEIGHT && column < row.tiles().size()) {
                return row.tiles().get(column);
            }
        }
        return null;
    }

    private boolean onGrid(double mouseX, double mouseY) {
        double y = mouseY - top - gridTop(width);
        return mouseX >= left && mouseX < left + gridWidth(width) && y >= 0 && y < scroll.visibleRows() * UNIT;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY) {
        ResourceLocation tile = tileAt(mouseX, mouseY);
        if (tile == null) {
            return false;
        }
        selected = tile;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        return true;
    }

    @Override
    public boolean scrollsAt(double mouseX, double mouseY) {
        return onGrid(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        boolean moved = false;
        for (int i = 0; i < UNITS_PER_NOTCH; i++) {
            moved |= scroll.scroll(wheel, units());
        }
        return moved;
    }

    /** The arrows move the selection over the grid, Page Up / Page Down scroll it. */
    @Override
    public boolean keyPressed(int keyCode, int modifiers) {
        return switch (keyCode) {
            case GLFW.GLFW_KEY_RIGHT -> select(ListNav.move(species.indexOf(selected), 1, species.size()));
            case GLFW.GLFW_KEY_LEFT -> select(ListNav.move(species.indexOf(selected), -1, species.size()));
            case GLFW.GLFW_KEY_DOWN -> moveRow(1);
            case GLFW.GLFW_KEY_UP -> moveRow(-1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> scroll.page(1, units());
            case GLFW.GLFW_KEY_PAGE_UP -> scroll.page(-1, units());
            default -> false;
        };
    }

    /** To the tile above or below, or the last one of a shorter row. */
    private boolean moveRow(int delta) {
        List<Row> tiles = rows.stream().filter(row -> row.heading() == null).toList();
        for (int i = 0; i < tiles.size(); i++) {
            int column = tiles.get(i).tiles().indexOf(selected);
            if (column >= 0) {
                int next = i + delta;
                if (next < 0 || next >= tiles.size()) {
                    return false;
                }
                List<ResourceLocation> row = tiles.get(next).tiles();
                return select(species.indexOf(row.get(Math.min(column, row.size() - 1))));
            }
        }
        return false;
    }

    private boolean select(int index) {
        if (index < 0 || species.get(index).equals(selected)) {
            return false;
        }
        selected = species.get(index);
        reveal(selected);
        return true;
    }

    private void reveal(ResourceLocation id) {
        rows.stream().filter(row -> row.tiles().contains(id)).findFirst().ifPresent(row -> {
            scroll.reveal(row.unit() + TILE_UNITS - 1, units());
            // With the heading above the first row of a group, when there is room for both.
            scroll.reveal(rows.get(rows.indexOf(row) - 1).heading() != null && scroll.visibleRows() > TILE_UNITS ? row.unit() - 1 : row.unit(), units());
        });
    }

    /** Writes {@code text} (only measures it with no {@code graphics}). Returns where the next line goes. */
    private int draw(@Nullable GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        for (FormattedCharSequence line : font().split(text, maxWidth)) {
            if (graphics != null) {
                graphics.drawString(font(), line, x, y, color);
            }
            y += LINE;
        }
        return y;
    }

    private static void box(GuiGraphics graphics, int x, int y, int width, int height, boolean lit, int border) {
        graphics.fill(x, y, x + width, y + height, border);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, lit ? LIT : INSIDE);
    }

    private void tile(GuiGraphics graphics, ResourceLocation id, int x, int y, boolean hovered) {
        boolean chosen = id.equals(selected);
        box(graphics, x, y, TILE_WIDTH, TILE_HEIGHT, chosen || hovered, chosen ? UiStyle.LINE_BRIGHT : BORDER);
        portraits.draw(graphics, id, x + 3, y + 3, TILE_WIDTH - 6, TILE_HEIGHT - 14);
        Component name = name(id);
        Component fitted = UiStyle.ellipsize(font(), name, TILE_WIDTH - 4);
        graphics.drawString(font(), fitted, x + (TILE_WIDTH - font().width(fitted)) / 2, y + TILE_HEIGHT - 10, UiStyle.TEXT);
        if (hovered && fitted != name) {
            deferTooltip(List.of(name.getVisualOrderText()));
        }
        if (Bestiary.identifiesElements(player())) {
            MutableComponent icons = Component.empty();
            elements(id).forEach(element -> MobLevelNameTags.icon(Optional.of(element)).ifPresent(icons::append));
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, ABOVE_PORTRAIT);
            graphics.drawString(font(), icons, x + TILE_WIDTH - 3 - font().width(icons), y + 3, UiStyle.TEXT);
            graphics.pose().popPose();
        }
    }

    /** The card of {@code id} (only measured with no {@code graphics}). Returns its height. */
    private int card(@Nullable GuiGraphics graphics, ResourceLocation id, int x, int y, int cardWidth) {
        int inner = cardWidth - 2 * PADDING;
        int portrait = Math.min(PORTRAIT, cardWidth * 2 / 5);
        if (graphics != null) {
            box(graphics, x + PADDING, y + PADDING, portrait, portrait, true, BORDER);
            portraits.draw(graphics, id, x + PADDING + 2, y + PADDING + 2, portrait - 4, portrait - 4);
        }
        boolean beside = inner - portrait - PADDING >= MIN_NAME_WIDTH;
        int textX = x + PADDING + (beside ? portrait + PADDING : 0);
        int textWidth = beside ? inner - portrait - PADDING : inner;
        int textY = y + PADDING + (beside ? 2 : portrait + 4);
        textY = draw(graphics, name(id), textX, textY, textWidth, UiStyle.HEADING) + 2;
        textY = draw(graphics, Component.translatable(hostile(id) ? "screen.mitofus.bestiary.hostile" : "screen.mitofus.bestiary.peaceful"),
                textX, textY, textWidth, hostile(id) ? UiStyle.BAD : UiStyle.GOOD) + 2;
        for (Component element : knownElements(id)) {
            textY = draw(graphics, element, textX, textY, textWidth, UiStyle.TEXT) + 2;
        }
        textY = Math.max(textY, y + PADDING + portrait) + 3;
        if (graphics != null) {
            graphics.fill(x + PADDING, textY, x + cardWidth - PADDING, textY + 1, DIVIDER);
        }
        textY += 5;
        for (Text fact : facts(id)) {
            if (fact.title() != null) {
                textY = draw(graphics, fact.title(), x + PADDING, textY, inner, UiStyle.HEADING);
            }
            textY = draw(graphics, fact.text(), x + PADDING, textY, inner, fact.color()) + 4;
        }
        return textY - y;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        draw(graphics, CHARACTERS, left, draw(graphics, progress(), left, top, width, UiStyle.HEADING), width, UiStyle.MUTED);
        int gridTop = top + gridTop(width);
        if (species.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, gridTop, width, height - gridTop(width),
                    Component.translatable("screen.mitofus.bestiary.empty", Component.keybind(Bestiary.SNEAK_KEY)), MitofusEmptyState.Kind.EMPTY);
            return;
        }
        int gridWidth = gridWidth(width);
        int gridHeight = scroll.visibleRows() * UNIT;
        ResourceLocation hovered = tileAt(mouseX, mouseY);
        graphics.enableScissor(left, gridTop, left + gridWidth, gridTop + gridHeight);
        for (Row row : rows) {
            if (row.unit() + row.units() <= scroll.first() || row.unit() >= scroll.end(units())) {
                continue;
            }
            int y = gridTop + (row.unit() - scroll.first()) * UNIT;
            if (row.heading() != null) {
                Component heading = UiStyle.ellipsize(font(), row.heading(), gridWidth);
                graphics.drawString(font(), heading, left, y + 2, UiStyle.HEADING);
                graphics.fill(left + font().width(heading) + 5, y + 6, left + gridWidth, y + 7, DIVIDER);
            }
            for (int i = 0; i < row.tiles().size(); i++) {
                ResourceLocation id = row.tiles().get(i);
                tile(graphics, id, left + i * (TILE_WIDTH + TILE_GAP), y, id.equals(hovered));
            }
        }
        graphics.disableScissor();
        scroll.renderBar(graphics, left + gridWidth + 2, gridTop, gridHeight, units());
        int cardX = left + gridWidth + GAP;
        box(graphics, cardX, gridTop, cardWidth(width), height - gridTop(width), false, BORDER);
        card(graphics, selected, cardX, gridTop, cardWidth(width));
    }
}
