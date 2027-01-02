package com.orijua.mitofus.feature.quest.client;

import com.orijua.mitofus.feature.board.ClientBoardState;
import com.orijua.mitofus.core.client.ListNav;
import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.TextFit;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestActionPayload;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.GradeQuestRules;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.QuestJournal;
import com.orijua.mitofus.feature.quest.QuestTurnIn;
import com.orijua.mitofus.feature.quest.QuestsSeenPayload;
import com.orijua.mitofus.feature.quest.goal.DeliverGoal;
import com.orijua.mitofus.feature.quest.goal.Goal;
import com.orijua.mitofus.feature.rumor.RumorDefinition;
import com.orijua.mitofus.feature.rumor.Rumors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

/**
 * The quests the player has taken ({@link QuestJournal}): on the left, grouped by who gives them, the active ones (and the
 * quests without a giver they set aside, to take up again) or the completed history; on the right the chosen quest with its
 * goal, progress, rewards and buttons. A third section is the Journal of rumors heard from NPCs. Quests not taken yet are not
 * listed: they are found in the world.
 */
public class QuestsTab extends MitofusTab {
    private static final int PANEL_WIDTH = 340;
    private static final int SECTION_WIDTH = 78;
    private static final int LIST_TOP = 19;
    /** Width of the quest list on a roomy window; a narrow one gives it less, keeping room for the details. */
    private static final int LIST_WIDTH = 150;
    private static final int MIN_LIST_WIDTH = 96;
    private static final int MOVE_BUTTON_HEIGHT = 16;
    private static final int ROW = 11;
    /** How far each branch of a chain is indented. */
    private static final int INDENT = 8;
    private static final int DETAIL_GAP = 10;
    private static final int ITEM = 18;
    /** Lines of story shown in the detail; the rest is in the hover. */
    private static final int STORY_LINES = 2;
    /** The detail's buttons at the bottom and a gap over them. */
    private static final int BUTTONS = 18;

    private static final int GUIDE = 0x70C9B070;
    private static final int SELECTED = 0x50FFFFFF;
    private static final int HOVERED = 0x25FFFFFF;
    private static final int DIVIDER = 0x60C9B070;

    enum Section {
        ACTIVE, COMPLETED, RUMORS;

        /** The text shown when the section has nothing to list. */
        String emptyKey() {
            return "screen.mitofus.no_quests_" + name().toLowerCase();
        }
    }

    private enum Kind { GROUP, QUEST, RUMOR }

    /**
     * A line of the list. A group folds what is under it ({@code foldKey}); a quest or a rumor (its
     * id in {@code quest}) can be chosen.
     * {@code depth} is the indent inside its group; {@code mark} goes before the text ("✔", "»", "○"); {@code right} is
     * drawn at the end of the line (an accepted quest shows its live progress there instead).
     */
    private record Line(Kind kind, Component text, int color, @Nullable ResourceLocation quest, int depth, String mark,
                        Component right, int rightColor, String foldKey) {
    }

    // What the player was looking at, kept while the game runs.
    private static Section section = Section.ACTIVE;
    @Nullable
    private static ResourceLocation selected;
    @Nullable
    private static ResourceLocation selectedRumor;
    /** Folded groups, and finished chains that are unfolded (they start folded). */
    private static final Set<String> TOGGLED = new HashSet<>();

    private final List<Line> lines = new ArrayList<>();
    /** Made once the tab knows its height; a new one (back to the top) for each section. */
    @Nullable
    private ScrollList scroll;
    private boolean dirty;
    private PlayerQuests shownState;
    /** The rumors heard and which of them were solved when the list was built. */
    private List<ResourceLocation> shownRumors = List.of();
    private Set<ResourceLocation> shownSolved = Set.of();
    @Nullable
    private Button claimButton;
    /**
     * Discoveries that were unseen when this tab was first shown. They keep their "New!" mark while the
     * window stays open, even though the server already counts them as seen.
     */
    private Set<ResourceLocation> newWhenOpened;
    /** The items carried for the delivery on show, counted once a tick and not on every frame. */
    private int carried;
    @Nullable
    private DeliverGoal carriedFor;
    private int carriedTick;
    /** The height this view last asked for (see {@link #contentHeight}). */
    private int shownMinHeight;

    public QuestsTab() {
        super(Component.translatable("tab.mitofus.quests"));
    }

    /** "Quests •" while there are discoveries the player hasn't looked at yet. */
    @Override
    public Component title() {
        Component title = super.title();
        return QuestService.get(player()).hasNew() ? title.copy().append(Component.literal(" •").withStyle(ChatFormatting.GOLD)) : title;
    }

    @Override
    public int panelWidth() {
        return PANEL_WIDTH;
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        shownState = QuestService.get(player());
        if (newWhenOpened == null) {
            newWhenOpened = shownState.discovered().stream().filter(shownState::isNew).collect(Collectors.toSet());
            if (!newWhenOpened.isEmpty()) {
                PacketDistributor.sendToServer(QuestsSeenPayload.INSTANCE);
            }
        }
        buildLines();
        if (scroll == null) {
            scroll = new ScrollList(visibleRows());
        }
        scroll.setVisibleRows(visibleRows());
        scroll.clamp(lines.size());

        for (Section each : Section.values()) {
            Component label = Component.translatable("screen.mitofus.quest_section_" + each.name().toLowerCase());
            Component shown = UiStyle.ellipsize(font(), label, sectionWidth() - 6);
            MitofusButton button = (MitofusButton) Button.builder(shown, b -> {
                        section = each;
                        scroll = new ScrollList(visibleRows());
                        dirty = true;
                    })
                    .bounds(left + each.ordinal() * (sectionWidth() + 2), top, sectionWidth(), 14)
                    .tooltip(shown == label ? null : Tooltip.create(label))
                    .build(MitofusButton::new);
            if (each == section) {
                button.select();
            }
            addWidget.accept(button);
        }
        // Below the list: opens the screen where the on-screen quest panel is dragged to a new place.
        Component move = Component.translatable("screen.mitofus.quest_tracker_move");
        Component moveShown = UiStyle.ellipsize(font(), move, listWidth() - 6);
        addWidget.accept(Button.builder(moveShown,
                        b -> Minecraft.getInstance().setScreen(new QuestTrackerMoveScreen(Minecraft.getInstance().screen)))
                .bounds(left, top + height - MOVE_BUTTON_HEIGHT, listWidth(), MOVE_BUTTON_HEIGHT)
                .tooltip(moveShown == move ? null : Tooltip.create(move))
                .build(MitofusButton::new));
        addDetailButtons(addWidget);
    }

    /** The list of the open section, and the chosen quest kept (or a sensible one picked) among its lines. */
    private void buildLines() {
        lines.clear();
        List<Definitions.Entry<QuestDefinition>> all = Definitions.all(player().level(), ModDatapackRegistries.QUEST);
        Map<ResourceLocation, QuestDefinition> byId = new HashMap<>();
        List<QuestJournal.Entry> quests = new ArrayList<>();
        for (Definitions.Entry<QuestDefinition> entry : all) {
            byId.put(entry.id(), entry.value());
            quests.add(new QuestJournal.Entry(entry.id(), groupKey(entry.value())));
        }
        QuestJournal.View view = QuestJournal.build(quests, shownState);

        switch (section) {
            case ACTIVE -> {
                view.active().forEach(group -> addGroup("active/", group.key(), group.quests(), byId));
                if (!view.setAside().isEmpty()) {
                    addGroup("aside/", "screen.mitofus.quest_set_aside", view.setAside(), byId);
                }
            }
            case COMPLETED -> view.completed().forEach(group -> addGroup("done/", group.key(), group.quests(), byId));
            case RUMORS -> {
                addRumors();
                return;
            }
        }

        List<ResourceLocation> shown = lines.stream().filter(line -> line.kind() == Kind.QUEST).map(Line::quest).toList();
        if (selected == null || !shown.contains(selected)) {
            selected = shown.stream().filter(shownState::isActive).findFirst().orElse(shown.isEmpty() ? null : shown.getFirst());
        }
    }

    /** The rumors heard, under who told them (the same groups as their quests): ? still a secret, ✔ found. */
    private void addRumors() {
        shownRumors = Rumors.heard(player());
        Map<String, List<ResourceLocation>> byGroup = new LinkedHashMap<>();
        Set<ResourceLocation> solved = new HashSet<>();
        for (ResourceLocation id : shownRumors) {
            Definitions.get(player().level(), ModDatapackRegistries.RUMOR, id).ifPresent(rumor -> {
                byGroup.computeIfAbsent(groupKey(rumor), key -> new ArrayList<>()).add(id);
                if (Rumors.solved(player(), rumor)) {
                    solved.add(id);
                }
            });
        }
        shownSolved = solved;
        byGroup.forEach((group, ids) -> {
            lines.add(new Line(Kind.GROUP, Component.translatable(group), UiStyle.HEADING, null, 0, "", Component.empty(), 0, ""));
            for (ResourceLocation id : ids) {
                RumorDefinition rumor = Definitions.get(player().level(), ModDatapackRegistries.RUMOR, id).orElseThrow();
                boolean found = solved.contains(id);
                lines.add(new Line(Kind.RUMOR, rumor.text(), found ? UiStyle.MUTED : UiStyle.TEXT, id, 0, found ? "✔" : "?",
                        Component.empty(), 0, ""));
            }
        });
        List<ResourceLocation> shown = lines.stream().filter(line -> line.kind() == Kind.RUMOR).map(Line::quest).toList();
        if (selectedRumor == null || !shown.contains(selectedRumor)) {
            selectedRumor = shown.isEmpty() ? null : shown.getLast();
        }
    }

    private static String groupKey(RumorDefinition rumor) {
        ResourceLocation npc = BuiltInRegistries.ENTITY_TYPE.getKey(rumor.givers().getFirst());
        return "quest." + npc.getNamespace() + ".group." + npc.getPath();
    }

    private Optional<RumorDefinition> selectedRumor() {
        return selectedRumor == null ? Optional.empty() : Definitions.get(player().level(), ModDatapackRegistries.RUMOR, selectedRumor);
    }

    /** The chosen rumor: who tells it, all of it, and whether its secret was found. */
    private void renderRumorDetail(GuiGraphics graphics, ResourceLocation id, RumorDefinition rumor) {
        int x = detailX();
        int detailWidth = left + width - x;
        int y = top + LIST_TOP;
        graphics.drawString(font(), Component.translatable("screen.mitofus.npc_rumor"), x, y, UiStyle.HEADING);
        y += 10;
        Component teller = Component.translatable("screen.mitofus.rumor_from", Component.translatable(groupKey(rumor)));
        for (FormattedCharSequence line : font().split(teller, detailWidth)) {
            graphics.drawString(font(), line, x, y, UiStyle.GOLD);
            y += 10;
        }
        y += 3;
        for (FormattedCharSequence line : font().split(rumor.text().copy().withStyle(ChatFormatting.ITALIC), detailWidth)) {
            graphics.drawString(font(), line, x, y, UiStyle.TEXT);
            y += 10;
        }
        y += 4;
        boolean found = shownSolved.contains(id);
        graphics.drawString(font(), Component.translatable(found ? "screen.mitofus.rumor_solved" : "screen.mitofus.rumor_open"),
                x, y, found ? UiStyle.GOOD : UiStyle.MUTED);
    }

    /** A group heading, foldable, and its quests; a quest done more than once shows how often. */
    private void addGroup(String foldPrefix, String key, List<ResourceLocation> ids, Map<ResourceLocation, QuestDefinition> byId) {
        String fold = foldPrefix + key;
        boolean folded = TOGGLED.contains(fold);
        lines.add(new Line(Kind.GROUP, Component.translatable(key), UiStyle.HEADING, null, 0, folded ? "▸" : "▾",
                Component.empty(), 0, fold));
        if (folded) {
            return;
        }
        for (ResourceLocation id : ids) {
            int times = shownState.timesCompleted(id);
            if (isNew(id)) {
                addQuest(id, byId.get(id), 0, newMark(), UiStyle.GOLD);
            } else {
                addQuest(id, byId.get(id), 0, times > 1 ? Component.literal("×" + times) : Component.empty(), UiStyle.MUTED);
            }
        }
    }

    /** A quest line: ✔ done, » accepted, ○ set aside, to take up again (grey when its class can't). */
    private void addQuest(ResourceLocation id, QuestDefinition quest, int depth, Component right, int rightColor) {
        String mark;
        int color;
        if (shownState.isActive(id)) {
            mark = "»";
            color = UiStyle.GOLD;
        } else if (shownState.isCompleted(id) && !quest.repeatable()) {
            mark = "✔";
            color = UiStyle.GOOD;
        } else {
            mark = "○";
            color = classAllows(quest) ? UiStyle.TEXT : UiStyle.MUTED;
        }
        lines.add(new Line(Kind.QUEST, quest.name(), color, id, depth, mark, right, rightColor, ""));
    }

    /** Accept or Claim (only quests without a giver: the rest are dealt with at the NPC), follow on the HUD, abandon. */
    private void addDetailButtons(Consumer<AbstractWidget> addWidget) {
        claimButton = null;
        Optional<QuestDefinition> found = selectedQuest();
        if (found.isEmpty() || section == Section.RUMORS) {
            return;
        }
        ResourceLocation id = selected;
        QuestDefinition quest = found.get();
        int x = detailX();
        int y = top + height - 16;
        boolean active = shownState.isActive(id);
        if (!quest.hasPlace(ClientBoardState.state())) {
            if (active) {
                Button claim = Button.builder(Component.translatable("screen.mitofus.quest_claim"),
                                b -> press(id, quest, QuestActionPayload.Action.CLAIM))
                        .bounds(x, y, 60, 16).build(MitofusButton::new);
                claim.active = isDone(id, quest);
                claimButton = claim;
                addWidget.accept(claim);
                x += 62;
            } else if (QuestService.canAccept(player(), id, quest)) {
                addWidget.accept(Button.builder(Component.translatable("screen.mitofus.quest_accept"),
                                b -> press(id, quest, QuestActionPayload.Action.ACCEPT))
                        .bounds(x, y, 60, 16).build(MitofusButton::new));
                x += 62;
            }
        }
        if (active) {
            boolean tracked = shownState.isTracked(id);
            Button track = Button.builder(Component.translatable(tracked ? "screen.mitofus.quest_untrack"
                                    : "screen.mitofus.quest_track"),
                            b -> PacketDistributor.sendToServer(new QuestActionPayload(id, QuestActionPayload.Action.TRACK)))
                    .bounds(x, y, 70, 16)
                    .tooltip(Tooltip.create(Component.translatable("screen.mitofus.quest_track_tooltip", PlayerQuests.MAX_TRACKED)))
                    .build(MitofusButton::new);
            track.active = tracked || shownState.tracked().size() < PlayerQuests.MAX_TRACKED;
            addWidget.accept(track);
            addWidget.accept(Button.builder(Component.literal("✖"), b -> abandon(id, quest))
                    .bounds(left + width - 16, y, 16, 16)
                    .tooltip(Tooltip.create(Component.translatable("screen.mitofus.quest_abandon")))
                    .build(MitofusButton::new));
        }
    }

    /** Abandoning a quest that would lose the progress made (it is not a chain quest) asks first; otherwise it is dropped at once. */
    private void abandon(ResourceLocation id, QuestDefinition quest) {
        Runnable send = () -> PacketDistributor.sendToServer(new QuestActionPayload(id, QuestActionPayload.Action.ABANDON));
        if (!QuestService.losesProgress(player(), Definitions.all(player().level(), ModDatapackRegistries.QUEST), id, quest)) {
            send.run();
            return;
        }
        Integer stored = shownState.active().get(id);
        int progress = stored == null ? 0 : QuestService.progress(player(), id, quest, stored);
        Component message = Component.translatable("screen.mitofus.confirm_abandon_progress", quest.name(), progress,
                quest.goalFor(id, shownState).target());
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(minecraft.screen,
                Component.translatable("screen.mitofus.confirm_abandon_title"), message, send));
    }

    /** Claiming a quest that gives a class fills a slot for good, so it asks first. */
    private static void press(ResourceLocation id, QuestDefinition quest, QuestActionPayload.Action action) {
        Runnable send = () -> PacketDistributor.sendToServer(new QuestActionPayload(id, action));
        Optional<Component> newClass = quest.classReward().flatMap(QuestsTab::className);
        if (action != QuestActionPayload.Action.CLAIM || newClass.isEmpty()) {
            send.run();
            return;
        }
        Component message = Component.translatable("screen.mitofus.confirm_class_first", newClass.get());
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(minecraft.screen,
                Component.translatable("screen.mitofus.confirm_class_title"), message, send));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY) {
        Line line = lineAt(mouseX, mouseY);
        if (line == null) {
            return false;
        }
        switch (line.kind()) {
            case GROUP -> {
                if (line.foldKey().isEmpty()) {
                    return false;
                }
                if (!TOGGLED.remove(line.foldKey())) {
                    TOGGLED.add(line.foldKey());
                }
            }
            case QUEST -> selected = line.quest();
            case RUMOR -> selectedRumor = line.quest();
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        return true;
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        return scroll.scroll(wheel, lines.size());
    }

    /** Up / Down move the selection, Page Up / Page Down scroll the list, Enter claims the chosen quest when it is done. */
    @Override
    public boolean keyPressed(int keyCode, int modifiers) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_DOWN -> {
                return moveSelection(1);
            }
            case GLFW.GLFW_KEY_UP -> {
                return moveSelection(-1);
            }
            case GLFW.GLFW_KEY_PAGE_DOWN -> {
                return scroll.page(1, lines.size());
            }
            case GLFW.GLFW_KEY_PAGE_UP -> {
                return scroll.page(-1, lines.size());
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (claimButton != null && claimButton.active) {
                    claimButton.onPress();
                    return true;
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    /** Moves the chosen quest (or rumor) to the previous or next one that can be chosen, scrolling it into view. */
    private boolean moveSelection(int delta) {
        Kind wanted = section == Section.RUMORS ? Kind.RUMOR : Kind.QUEST;
        ResourceLocation current = wanted == Kind.RUMOR ? selectedRumor : selected;
        List<Integer> choosable = new ArrayList<>();
        int at = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).kind() == wanted) {
                if (lines.get(i).quest().equals(current)) {
                    at = choosable.size();
                }
                choosable.add(i);
            }
        }
        int target = ListNav.move(at, delta, choosable.size());
        if (target < 0 || target == at) {
            return false;
        }
        int lineIndex = choosable.get(target);
        ResourceLocation chosen = lines.get(lineIndex).quest();
        if (wanted == Kind.RUMOR) {
            selectedRumor = chosen;
        } else {
            selected = chosen;
        }
        scroll.reveal(lineIndex, lines.size());
        return true;
    }

    /** Rebuild when the quests changed, a section or fold was clicked, or the chosen quest's Claim became possible. */
    @Override
    public boolean needsRebuild() {
        if (dirty) {
            dirty = false;
            return true;
        }
        if (!QuestService.get(player()).equals(shownState)) {
            return true;
        }
        if (section == Section.RUMORS && (!Rumors.heard(player()).equals(shownRumors) || shownRumors.stream().anyMatch(id ->
                shownSolved.contains(id) != Definitions.get(player().level(), ModDatapackRegistries.RUMOR, id)
                        .map(rumor -> Rumors.solved(player(), rumor)).orElse(false)))) {
            return true;
        }
        // A longer status may need a taller view.
        if (shownMinHeight != Math.max(MIN_HEIGHT, activeDetailHeight(width))) {
            return true;
        }
        return claimButton != null && selected != null && selectedQuest().isPresent()
                && claimButton.active != isDone(selected, selectedQuest().get());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        int listTop = top + LIST_TOP;
        graphics.fill(left + listWidth() + DETAIL_GAP / 2, listTop - 2, left + listWidth() + DETAIL_GAP / 2 + 1, top + height, DIVIDER);
        if (lines.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, listTop, listWidth(), visibleRows() * ROW,
                    Component.translatable(section.emptyKey()), MitofusEmptyState.Kind.EMPTY);
        }
        Line hovered = lineAt(mouseX, mouseY);
        int y = listTop;
        for (int i = scroll.first(); i < scroll.end(lines.size()); i++) {
            renderLine(graphics, lines.get(i), y, lines.get(i) == hovered, mouseX, mouseY);
            y += ROW;
        }
        scroll.renderBar(graphics, left + listWidth() + 1, listTop, visibleRows() * ROW, lines.size());
        if (section == Section.RUMORS) {
            selectedRumor().ifPresent(rumor -> renderRumorDetail(graphics, selectedRumor, rumor));
        } else {
            selectedQuest().ifPresent(quest -> renderDetail(graphics, selected, quest, mouseX, mouseY));
        }
    }

    private void renderLine(GuiGraphics graphics, Line line, int y, boolean hovered, int mouseX, int mouseY) {
        if (line.kind() == Kind.QUEST && line.quest().equals(selected) || line.kind() == Kind.RUMOR && line.quest().equals(selectedRumor)) {
            graphics.fill(left, y - 1, left + listWidth(), y + ROW - 1, SELECTED);
        } else if (hovered && line.kind() != Kind.GROUP || hovered && !line.foldKey().isEmpty()) {
            graphics.fill(left, y - 1, left + listWidth(), y + ROW - 1, HOVERED);
        }
        int x = left + 1;
        if (line.kind() == Kind.QUEST || line.kind() == Kind.RUMOR) {
            // The chain's guide line, then the step's mark.
            int guide = left + 4 + line.depth() * INDENT;
            graphics.fill(guide, y - 1, guide + 1, y + ROW - 1, GUIDE);
            graphics.fill(guide + 1, y + 3, guide + 4, y + 4, GUIDE);
            x = guide + 6;
        }
        int markColor = line.kind() == Kind.GROUP ? UiStyle.HEADING : line.color();
        graphics.drawString(font(), line.mark(), x, y, markColor);
        x += font().width(line.mark()) + 3;

        Component right = line.right();
        int rightColor = line.rightColor();
        Integer stored = line.kind() == Kind.QUEST ? shownState.active().get(line.quest()) : null;
        if (stored != null) {
            // Live: kills and forges move it without the quest state changing.
            QuestDefinition quest = Definitions.get(player().level(), ModDatapackRegistries.QUEST, line.quest()).orElseThrow();
            int progress = QuestService.progress(player(), line.quest(), quest, stored);
            int target = quest.goalFor(line.quest(), shownState).target();
            right = Component.literal(progress + "/" + target);
            rightColor = progress >= target ? UiStyle.GOOD : UiStyle.MUTED;
        }
        int rightWidth = font().width(right);
        int room = left + listWidth() - 3 - rightWidth - x - (rightWidth > 0 ? 4 : 0);
        String full = line.text().getString();
        String shown = font().plainSubstrByWidth(full, room);
        boolean cut = shown.length() < full.length();
        if (cut) {
            shown = font().plainSubstrByWidth(full, room - font().width("…")) + "…";
        }
        graphics.drawString(font(), shown, x, y, line.color());
        if (rightWidth > 0) {
            graphics.drawString(font(), right, left + listWidth() - 3 - rightWidth, y, rightColor);
        }
        if (cut && hovered) {
            deferTooltip(List.of(line.text().getVisualOrderText()));
        }
    }

    /** The chosen quest: name, where to go, story, goal and progress, requirements, rewards. Buttons sit at the bottom. */
    private void renderDetail(GuiGraphics graphics, ResourceLocation id, QuestDefinition quest, int mouseX, int mouseY) {
        int x = detailX();
        int detailWidth = left + width - x;
        int y = top + LIST_TOP;
        for (FormattedCharSequence line : font().split(quest.name(), detailWidth)) {
            graphics.drawString(font(), line, x, y, UiStyle.HEADING);
            y += 10;
        }
        List<Component> hoverText = new ArrayList<>();
        // A board commission's place stays unsaid until the server has told where the board stands.
        if (QuestTurnIn.route(quest, ClientBoardState.known()) == QuestTurnIn.Route.PLACE) {
            // One line; the full hint is in the hover.
            Component hint = quest.giverHint(ClientBoardState.state()).orElseThrow();
            graphics.drawString(font(), UiStyle.ellipsize(font(), hint, detailWidth), x, y, UiStyle.GOLD);
            if (font().width(hint) > detailWidth && mouseX >= x && mouseX < x + detailWidth && mouseY >= y && mouseY < y + 10) {
                hoverText.add(hint);
            }
            y += 10;
        }
        Integer stored = shownState.active().get(id);
        List<FormattedCharSequence> goalLines = font().split(quest.goalFor(id, shownState).describe(), detailWidth);
        List<FormattedCharSequence> statusLines = statusLines(id, quest, detailWidth);
        // An active quest's next step matters more than its story, which gives up a line on a short window.
        int storyLines = stored == null ? STORY_LINES : QuestUi.storyLines(STORY_LINES, top + height - BUTTONS - y - 3,
                belowStory(id, quest, detailWidth), 10);
        // The story is cut to two lines ("…" when there is more); the whole story is in the hover over it.
        y += 3;
        int storyTop = y;
        List<String> story = font().getSplitter().splitLines(quest.description(), detailWidth, Style.EMPTY).stream()
                .map(FormattedText::getString).toList();
        List<String> shownStory = TextFit.clampLines(story, storyLines, detailWidth, font()::width);
        for (String line : shownStory) {
            graphics.drawString(font(), line, x, y, UiStyle.MUTED);
            y += 10;
        }
        boolean storyCut = story.size() > storyLines;
        if (storyCut && mouseX >= x && mouseX < x + detailWidth && mouseY >= storyTop && mouseY < y) {
            hoverText.add(quest.description());
        }
        y += 3;
        for (FormattedCharSequence line : goalLines) {
            graphics.drawString(font(), line, x, y, UiStyle.TEXT);
            y += 10;
        }

        if (stored != null) {
            int progress = QuestService.progress(player(), id, quest, stored);
            int target = quest.goalFor(id, shownState).target();
            boolean done = progress >= target;
            // Said in words for a delivery, so it is not taken for what the player carries (#1091).
            Component count = !done && quest.goalFor(id, shownState) instanceof DeliverGoal
                    ? Component.translatable("screen.mitofus.quest_delivered", progress, target) : Component.literal(progress + "/" + target);
            int barWidth = detailWidth - font().width(count) - 6;
            UiStyle.bar(graphics, x + 1, y + 2, barWidth, 5, target == 0 ? 1 : (float) progress / target, QuestUi.barColor(done));
            graphics.drawString(font(), count, x + barWidth + 5, y, done ? UiStyle.GOOD : UiStyle.TEXT);
            y += 12;
            int statusColor = QuestUi.statusColor(status(id, quest, stored));
            for (FormattedCharSequence line : statusLines) {
                graphics.drawString(font(), line, x, y, statusColor);
                y += 10;
            }
        } else if (shownState.keptProgress(id).isPresent()) {
            y = drawWrapped(graphics, Component.translatable("screen.mitofus.quest_progress_kept"), x, y, detailWidth, UiStyle.MUTED);
        } else if (shownState.isCompleted(id)) {
            Component completed = quest.repeatable()
                    ? Component.translatable("screen.mitofus.quest_completed_times", shownState.timesCompleted(id))
                    : Component.translatable("screen.mitofus.quest_completed");
            graphics.drawString(font(), Component.literal("✔ ").append(completed), x, y, UiStyle.GOOD);
            y += 12;
        }
        Optional<Component> requiredClass = classAllows(quest) ? Optional.empty() : quest.requiredClass().flatMap(QuestsTab::className);
        if (requiredClass.isPresent()) {
            y = drawWrapped(graphics, Component.translatable("screen.mitofus.quest_requires_class", requiredClass.get()), x, y, detailWidth, UiStyle.BAD);
        }
        if (!shownState.isActive(id) && !shownState.isCompleted(id)) {
            Optional<GradeQuestRules.Check> blocked = QuestService.gradeCheck(player(), quest)
                    .filter(check -> check == GradeQuestRules.Check.LEVEL_TOO_LOW || check == GradeQuestRules.Check.TREE_INCOMPLETE);
            if (blocked.isPresent()) {
                y = drawWrapped(graphics, gradeBlockedText(quest, blocked.get()), x, y, detailWidth, UiStyle.BAD);
            }
        }

        y += 2;
        graphics.drawString(font(), Component.translatable("screen.mitofus.quest_rewards"), x, y, UiStyle.MUTED);
        y += 10;
        int rewardX = x;
        if (quest.xpReward() > 0) {
            Component xp = Component.translatable("hud.mitofus.xp_gain", quest.xpReward());
            graphics.drawString(font(), xp, rewardX, y + 5, UiStyle.GOOD);
            rewardX += font().width(xp) + 4;
        }
        ItemStack hoveredItem = ItemStack.EMPTY;
        for (ItemStack reward : quest.itemRewards()) {
            graphics.renderItem(reward, rewardX, y);
            graphics.renderItemDecorations(font(), reward, rewardX, y);
            if (mouseX >= rewardX && mouseX < rewardX + 16 && mouseY >= y && mouseY < y + 16) {
                hoveredItem = reward;
            }
            rewardX += ITEM;
        }
        y += ITEM;
        Optional<Component> newClass = quest.classReward().flatMap(QuestsTab::className);
        if (newClass.isPresent()) {
            drawWrapped(graphics, Component.translatable("screen.mitofus.quest_class_reward", newClass.get()), x, y, detailWidth, UiStyle.GOLD);
        }
        if (!hoveredItem.isEmpty()) {
            deferTooltip(Screen.getTooltipFromItem(Minecraft.getInstance(), hoveredItem).stream().map(Component::getVisualOrderText).toList());
        } else if (!hoverText.isEmpty()) {
            deferTooltip(hoverText.stream().flatMap(text -> font().split(text, 220).stream()).toList());
        }
    }

    /** What an active quest needs next (see {@link QuestTurnIn}). */
    private QuestTurnIn.Status status(ResourceLocation id, QuestDefinition quest, int stored) {
        Goal goal = quest.goalFor(id, shownState);
        int missing = goal.target() - QuestService.progress(player(), id, quest, stored);
        boolean delivering = missing > 0 && goal instanceof DeliverGoal;
        return QuestTurnIn.status(missing <= 0, delivering ? missing : 0, delivering ? carried((DeliverGoal) goal) : 0,
                QuestTurnIn.requirement(QuestTurnIn.missingRequirements(player(), quest)), QuestTurnIn.route(quest, ClientBoardState.known()));
    }

    private Component statusText(ResourceLocation id, QuestDefinition quest, int stored, QuestTurnIn.Status status) {
        String key = QuestUi.statusKey(status);
        return switch (status) {
            case IN_PROGRESS, CARRYING -> {
                if (!(quest.goalFor(id, shownState) instanceof DeliverGoal goal)) {
                    yield Component.translatable(key);
                }
                yield QuestTurnIn.deliveryText(goal.target() - QuestService.progress(player(), id, quest, stored), carried(goal));
            }
            case REQUIREMENTS -> Component.translatable(key, ComponentUtils.formatList(
                    QuestTurnIn.missingRequirements(player(), quest).orElse(List.of()), Component.literal(", ")));
            case RETURN -> Component.translatable(key, Component.translatable(groupKey(quest)));
            case CLAIM, CHECK -> Component.translatable(key);
        };
    }

    private List<FormattedCharSequence> statusLines(ResourceLocation id, QuestDefinition quest, int detailWidth) {
        Integer stored = shownState.active().get(id);
        return stored == null ? List.of() : font().split(statusText(id, quest, stored, status(id, quest, stored)), detailWidth);
    }

    /** Height of an active quest's detail from the end of its story to the end of its rewards. */
    private int belowStory(ResourceLocation id, QuestDefinition quest, int detailWidth) {
        int wrapped = font().split(quest.goalFor(id, shownState).describe(), detailWidth).size() + statusLines(id, quest, detailWidth).size();
        if (!classAllows(quest)) {
            wrapped += quest.requiredClass().flatMap(QuestsTab::className)
                    .map(name -> font().split(Component.translatable("screen.mitofus.quest_requires_class", name), detailWidth).size()).orElse(0);
        }
        wrapped += quest.classReward().flatMap(QuestsTab::className)
                .map(name -> font().split(Component.translatable("screen.mitofus.quest_class_reward", name), detailWidth).size()).orElse(0);
        return 3 + 10 * wrapped + 12 + 2 + 10 + ITEM;
    }

    /** Height at which the chosen active quest, with one line of story, ends above its buttons; 0 for any other. */
    private int activeDetailHeight(int width) {
        Optional<QuestDefinition> quest = selectedQuest();
        if (section == Section.RUMORS || quest.isEmpty() || !QuestService.get(player()).isActive(selected)) {
            return 0;
        }
        shownState = QuestService.get(player());
        int detailWidth = width - listWidth(width) - DETAIL_GAP;
        int place = QuestTurnIn.route(quest.get(), ClientBoardState.known()) == QuestTurnIn.Route.PLACE ? 10 : 0;
        return LIST_TOP + 10 * font().split(quest.get().name(), detailWidth).size() + place + 3 + 10
                + belowStory(selected, quest.get(), detailWidth) + BUTTONS;
    }

    private int carried(DeliverGoal goal) {
        int tick = player().tickCount;
        if (carriedFor != goal || carriedTick != tick) {
            carried = QuestTurnIn.carried(player().getInventory(), goal);
            carriedFor = goal;
            carriedTick = tick;
        }
        return carried;
    }

    /** Draws {@code text} wrapped to {@code maxWidth}; returns the y under it. */
    private int drawWrapped(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        for (FormattedCharSequence line : font().split(text, maxWidth)) {
            graphics.drawString(font(), line, x, y, color);
            y += 10;
        }
        return y;
    }

    @Nullable
    private Line lineAt(double mouseX, double mouseY) {
        int listTop = top + LIST_TOP;
        if (mouseX < left || mouseX >= left + listWidth() || mouseY < listTop - 1) {
            return null;
        }
        int index = scroll.first() + (int) ((mouseY - listTop + 1) / ROW);
        return index < scroll.end(lines.size()) ? lines.get(index) : null;
    }

    private Optional<QuestDefinition> selectedQuest() {
        return selected == null ? Optional.empty() : Definitions.get(player().level(), ModDatapackRegistries.QUEST, selected);
    }

    private int visibleRows() {
        return (height - LIST_TOP - MOVE_BUTTON_HEIGHT - 2) / ROW;
    }

    private int detailX() {
        return left + listWidth() + DETAIL_GAP;
    }

    private boolean isNew(ResourceLocation id) {
        return newWhenOpened.contains(id);
    }

    private static Component newMark() {
        return Component.translatable("screen.mitofus.quest_new");
    }

    /** Shortest body that still shows the list, the details and their buttons; a shorter window scrolls the view. */
    private static final int MIN_HEIGHT = 150;

    @Override
    public int contentHeight(int width, int visible) {
        shownMinHeight = Math.max(MIN_HEIGHT, activeDetailHeight(width));
        return Math.max(visible, shownMinHeight);
    }

    /** The quest list keeps its own wheel scrolling; elsewhere the wheel moves the whole view. */
    @Override
    public boolean scrollsAt(double mouseX, double mouseY) {
        return mouseX >= left && mouseX < left + listWidth() && mouseY >= top + LIST_TOP - 1 && mouseY < top + LIST_TOP + visibleRows() * ROW;
    }

    /** The list takes 45% of the width, between {@link #MIN_LIST_WIDTH} and {@link #LIST_WIDTH}. */
    private int listWidth() {
        return listWidth(width);
    }

    private static int listWidth(int width) {
        return Math.clamp(width * 45 / 100, MIN_LIST_WIDTH, LIST_WIDTH);
    }

    /** The four section buttons share the width when it is short. */
    private int sectionWidth() {
        return Math.min(SECTION_WIDTH, (width - 3 * 2) / Section.values().length);
    }

    /** An accepted quest whose goal is reached, ready to claim here or at its giver. */
    @Override
    public boolean needsAttention() {
        for (Map.Entry<ResourceLocation, Integer> active : QuestService.get(player()).active().entrySet()) {
            Optional<QuestDefinition> quest = Definitions.get(player().level(), ModDatapackRegistries.QUEST, active.getKey());
            if (quest.isPresent() && QuestService.progress(player(), active.getKey(), quest.get(), active.getValue())
                    >= QuestService.goal(player(), active.getKey(), quest.get()).target()) {
                return true;
            }
        }
        return false;
    }

    private boolean isDone(ResourceLocation id, QuestDefinition quest) {
        Integer stored = QuestService.get(player()).active().get(id);
        return stored != null && QuestService.progress(player(), id, quest, stored) >= QuestService.goal(player(), id, quest).target();
    }

    /** What exactly a grade quest still needs: the class level to reach (with the player's own) or the talents to buy. */
    private static Component gradeBlockedText(QuestDefinition quest, GradeQuestRules.Check check) {
        if (check == GradeQuestRules.Check.LEVEL_TOO_LOW && quest.gradeQuest().isPresent() && quest.requiredClass().isPresent()) {
            int needed = quest.gradeQuest().get().from().levelToRankUp();
            int has = player().getData(ModAttachments.PLAYER_CLASSES).slots().stream()
                    .filter(slot -> slot.classId().equals(quest.requiredClass().get())).mapToInt(slot -> slot.classLevel()).max().orElse(0);
            return Component.translatable("screen.mitofus.quest_grade_level_too_low", needed, has, className(quest.requiredClass().get()).orElse(Component.empty()));
        }
        return Component.translatable("screen.mitofus.quest_grade_" + check.name().toLowerCase());
    }

    private static boolean classAllows(QuestDefinition quest) {
        return quest.allowsClass(Set.copyOf(player().getData(ModAttachments.PLAYER_CLASSES).classIds()));
    }

    /**
     * What a quest is grouped under: its giver ("quest.&lt;namespace&gt;.group.&lt;npc&gt;", e.g. "Smith · Covadonga"), the
     * secret class quests, or general adventure. A translation key, drawn as the group's heading.
     */
    private static String groupKey(QuestDefinition quest) {
        if (quest.atBoard(ClientBoardState.state())) {
            return "quest.mitofus.group.commission_board";
        }
        if (quest.giver().isPresent()) {
            ResourceLocation npc = BuiltInRegistries.ENTITY_TYPE.getKey(quest.giver().get());
            return "quest." + npc.getNamespace() + ".group." + npc.getPath();
        }
        return quest.isHidden() || quest.requiredClass().isPresent()
                ? "screen.mitofus.quest_group_class" : "screen.mitofus.quest_group_general";
    }

    private static Optional<Component> className(ResourceLocation classId) {
        return Definitions.get(player().level(), ModDatapackRegistries.PLAYER_CLASS, classId).map(PlayerClassDefinition::name);
    }
}
