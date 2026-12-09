package com.orijua.mitofus.feature.skill.client;

import com.orijua.mitofus.MitofusClient;
import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusCard;
import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.PanelFit;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.feature.talent.SkillVariants;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.talent.TalentEffects;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.effect.PassiveDefinition;
import com.orijua.mitofus.feature.effect.ActiveTraits;
import com.orijua.mitofus.feature.skill.MasteryText;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SlotRules;
import com.orijua.mitofus.feature.skill.SkillDefinition;
import org.lwjgl.glfw.GLFW;
import com.orijua.mitofus.feature.form.FormDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * One list of everything the player can do: active skills (with one button per slot key to equip them; press again to
 * unequip) and then the passives of their class (always on, no slot). A tag marks each row and a filter button cycles
 * all / active / passive.
 */
public class SkillsTab extends MitofusTab {
    private static final int ROW = 22;
    private static final int LIST_TOP = 16;
    private static final int FILTER_WIDTH = 74;
    private static final int ASSIGN_WIDTH = 110;

    /** Which rows the list shows; the button cycles it. */
    enum Filter {
        ALL("screen.mitofus.skills_filter_all"),
        ACTIVE("screen.mitofus.skills_filter_active"),
        PASSIVE("screen.mitofus.skills_filter_passive");

        private final String key;

        Filter(String key) {
            this.key = key;
        }

        Filter next() {
            return values()[(ordinal() + 1) % values().length];
        }

        boolean showsActive() {
            return this != PASSIVE;
        }

        boolean showsPassive() {
            return this != ACTIVE;
        }
    }

    /** An active skill (with its id, for the slot buttons) or a passive (id null). */
    private record Entry(ResourceLocation id, Component name, Component description, ItemStack icon, Component detail) {
        boolean passive() {
            return id == null;
        }
    }

    private record Row(Entry entry) {
    }

    private final List<Row> rows = new ArrayList<>();
    private final ScrollList scroll = new ScrollList(1);
    private Filter filter = Filter.ALL;
    private boolean dirty;
    private int shownCount;
    private int shownLearnedCount;
    private int shownPassiveCount;
    private int visibleRows = 1;

    public SkillsTab() {
        super(Component.translatable("tab.mitofus.skills"));
    }

    private static PlayerSkills skills() {
        return player().getData(ModAttachments.PLAYER_SKILLS);
    }

    /** Actives first, then passives, as the filter allows. */
    private List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        if (filter.showsActive()) {
            for (ResourceLocation id : skills().learned()) {
                // A chosen variant shows its own name, text and icon; cost and mastery stay those of the base skill.
                Optional<SkillDefinition> shown = SkillVariants.shown(player(), id);
                Definitions.get(player().level(), ModDatapackRegistries.SKILL, id).ifPresent(skill ->
                        result.add(new Entry(id, shown.orElse(skill).name(), shown.orElse(skill).description(), shown.orElse(skill).iconStack(),
                                skill.costLine(false, TalentEffects.tuning(player(), id)).copy().append(" · ").append(MasteryText.full(player().getData(ModAttachments.SKILL_MASTERY).level(id))))));
            }
        }
        if (filter.showsPassive()) {
            for (PassiveDefinition passive : ActiveTraits.active(player())) {
                result.add(new Entry(null, passive.name(), passive.description(), passive.iconStack(),
                        Component.translatable("screen.mitofus.skill_always_on")));
            }
        }
        return result;
    }

    /** The form each form skill comes from, built when the tab is laid out. */
    private java.util.Map<net.minecraft.resources.ResourceLocation, FormDefinition> formSkills = java.util.Map.of();

    private Optional<FormDefinition> fromForm(net.minecraft.resources.ResourceLocation skill) {
        return Optional.ofNullable(formSkills.get(skill));
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        formSkills = new java.util.HashMap<>();
        com.orijua.mitofus.core.registry.Definitions.all(player().level(), com.orijua.mitofus.core.registry.ModDatapackRegistries.FORM)
                .forEach(form -> form.value().activeSkills().forEach(skill -> formSkills.put(skill, form.value())));
        rows.clear();
        dirty = false;
        visibleRows = PanelFit.rows(height - LIST_TOP, ROW);
        scroll.setVisibleRows(visibleRows);
        shownLearnedCount = skills().learned().size();
        shownPassiveCount = ActiveTraits.active(player()).size();
        addWidget.accept(Button.builder(Component.translatable(filter.key), b -> {
            filter = filter.next();
            scroll.clamp(0);
            dirty = true;
        }).bounds(left + width - FILTER_WIDTH, top - 4, FILTER_WIDTH, 14).build(MitofusButton::new));
        // Placing skills on the bars has its own window, so this list only shows skills.
        addWidget.accept(Button.builder(Component.translatable("screen.mitofus.skill_assign_bars"),
                        b -> Minecraft.getInstance().setScreen(new SkillBarsScreen(Minecraft.getInstance().screen)))
                .bounds(left + width - FILTER_WIDTH - 4 - ASSIGN_WIDTH, top - 4, ASSIGN_WIDTH, 14).build(MitofusButton::new));

        List<Entry> entries = entries();
        shownCount = entries.size();
        scroll.clamp(entries.size());
        for (int i = scroll.first(); i < scroll.end(entries.size()); i++) {
            Entry entry = entries.get(i);
            rows.add(new Row(entry));
        }
    }

    private int rowY(int index) {
        return top + LIST_TOP + index * ROW;
    }

    /** The slot this skill sits in (0-based), or -1. */
    private static int slotOf(ResourceLocation skill) {
        return skills().slots().indexOf(Optional.of(skill));
    }

    /** "Slot 3" (page and number) or "Slot: none". */
    private static Component slotLabel(ResourceLocation skill) {
        int slot = slotOf(skill);
        return slot < 0 ? Component.translatable("screen.mitofus.skill_slot_none")
                : Component.translatable("screen.mitofus.skill_slot", slot / SlotRules.PAGE_SIZE + 1, slot % SlotRules.PAGE_SIZE + 1);
    }

    @Override
    public boolean needsRebuild() {
        return dirty || skills().learned().size() != shownLearnedCount
                || ActiveTraits.active(player()).size() != shownPassiveCount;
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        return scroll.scroll(wheel, shownCount);
    }

    /** Page Up / Page Down scroll the list a page at a time. */
    @Override
    public boolean keyPressed(int keyCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            return scroll.page(1, shownCount);
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP) {
            return scroll.page(-1, shownCount);
        }
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        // The heading only where the two buttons on the right leave room for it (the view tab already names it).
        int headingRoom = width - FILTER_WIDTH - 4 - ASSIGN_WIDTH - 6;
        Component heading = Component.translatable("screen.mitofus.skills_header");
        if (font().width(heading) <= headingRoom) {
            UiStyle.heading(graphics, font(), heading, left, top);
        }
        if (rows.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, top + LIST_TOP, width, height - LIST_TOP,
                    Component.translatable("screen.mitofus.no_skills"), MitofusEmptyState.Kind.EMPTY);
            return;
        }
        Row hovered = null;
        int cardWidth = width - 6;
        for (int i = 0; i < rows.size(); i++) {
            Entry entry = rows.get(i).entry();
            int y = rowY(i);
            boolean over = mouseX >= left && mouseX < left + cardWidth && mouseY >= y - 2 && mouseY < y + ROW - 4;
            // Active skills get a blue stripe and passives a green one: no text tag needed.
            // A skill that comes from the worn form takes the color of the form's type instead.
            int stripe = fromForm(entry.id()).flatMap(form -> com.orijua.mitofus.core.registry.Definitions.get(player().level(),
                    com.orijua.mitofus.core.registry.ModDatapackRegistries.ELEMENT_TYPE, form.type()))
                    .map(type -> 0xFF000000 | type.color()).orElse(entry.passive() ? UiStyle.GOOD : UiStyle.MANA);
            MitofusCard.draw(graphics, left, y - 2, cardWidth, ROW - 2, stripe,
                    MitofusCard.state(over, false, false));
            graphics.renderItem(entry.icon(), left + 4, y + 1);
            int textLeft = left + 24;
            int slotWidth = 0;
            if (!entry.passive()) {
                // Where it is placed, for reading only: the assigning is done in its own window.
                Component slot = slotLabel(entry.id());
                slotWidth = font().width(slot) + 6;
                UiStyle.text(graphics, font(), slot, left + cardWidth - slotWidth + 3, y, slotOf(entry.id()) < 0 ? UiStyle.MUTED : UiStyle.GOOD);
            }
            int textWidth = cardWidth - 24 - slotWidth - 4;
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), entry.name(), textWidth), textLeft, y, UiStyle.TEXT);
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), entry.description(), cardWidth - 28), textLeft, y + 10, UiStyle.MUTED);
            if (over) {
                hovered = rows.get(i);
            }
        }
        scroll.renderBar(graphics, left + width + 3, top + LIST_TOP - 2, visibleRows * ROW - 4, shownCount);
        if (hovered != null) {
            // The full description, then the cost and mastery that used to crowd the row.
            // The kind (active or passive) is also written there, so the stripe color is never the only cue.
            Component kind = Component.translatable(hovered.entry().passive() ? "screen.mitofus.skill_tag_passive" : "screen.mitofus.skill_tag_active");
            Component tooltip = kind.copy();
            Optional<FormDefinition> form = fromForm(hovered.entry().id());
            if (form.isPresent()) {
                tooltip = tooltip.copy().append(" · ").append(Component.translatable("screen.mitofus.skill_from_form", form.get().name()));
            }
            tooltip = tooltip.copy().append("\n").append(hovered.entry().description()).append("\n").append(hovered.entry().detail());
            graphics.renderTooltip(font(), font().split(tooltip, 200), mouseX, mouseY);
        }
    }
}
