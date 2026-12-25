package com.orijua.mitofus.feature.quest.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusCard;
import com.orijua.mitofus.core.client.MitofusStyledScreen;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.board.BoardQuestPayload;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.dialogue.NpcDialogue;
import com.orijua.mitofus.feature.dialogue.client.NpcGreetings;
import com.orijua.mitofus.feature.npc.ChiefWalkPayload;
import com.orijua.mitofus.feature.npc.NpcTradePayload;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.progression.ClassSlotRules;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.JobInvitations;
import com.orijua.mitofus.feature.progression.LearnJobPayload;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.quest.NpcQuestPayload;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.DeliverGoal;
import com.orijua.mitofus.feature.quest.goal.Goal;
import com.orijua.mitofus.feature.rumor.Rumors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * An NPC's quest window (right-click on Smith or the village chief): what the NPC says to the player, when it has dialogue
 * data ({@link NpcDialogue}), then the quests it gives that the player can accept or
 * has active, each with Accept, Deliver or Claim, and under them today's rumor (see {@link Rumors}). A merchant also
 * gets a Trade button, and an artisan whose trial the player completed a button to learn the job (see {@link JobInvitations});
 * the chief, the branch change and his welcome walk. Quests with a giver can only be
 * dealt with here; the server checks it again (QuestService.atGiver).
 * <p>
 * The commission board's window is the same list for the board's commissions, all alike and in data order: no rumor and
 * no other button.
 */
public final class NpcQuestScreen extends Screen implements MitofusStyledScreen {
    private static final int WIDTH = 270;
    private static final int PADDING = 10;
    private static final int ROW = 30;
    /** Under the title block: a small label, the title and a gap (see {@link UiStyle#titleBlock}). */
    private static final int HEADER_HEIGHT = UiStyle.KICKER_HEIGHT + UiStyle.TITLE_HEIGHT + 2;
    private static final int MAX_ROWS = 5;
    private static final int BUTTON_WIDTH = 64;
    private static final int MAX_RUMOR_LINES = 4;
    private static final int MAX_DIALOGUE_LINES = 3;

    private record Row(Definitions.Entry<QuestDefinition> quest, Button button, NpcQuestPayload.Action action) {
    }

    @Nullable
    private final Entity npc;
    /** The commission board this window belongs to, instead of an NPC. */
    @Nullable
    private final BlockPos board;
    private final boolean merchant;
    /** The village chief also offers to make the player a resident of his village. */
    private final boolean resident;
    private final List<Row> rows = new ArrayList<>();
    private List<FormattedCharSequence> rumor = List.of();
    /** The NPC's line for this player, under its name; empty for the board and for an NPC with no dialogue data. */
    private List<FormattedCharSequence> dialogue = List.of();
    private PlayerQuests shownState;
    /** The board state the rows were built for: the chief posting or a board destroyed changes what this window offers. */
    private BoardState shownBoard;
    /** The job this NPC invites the player to learn, as the buttons were built: learning it or changing job changes the window. */
    private Optional<ResourceLocation> shownOffer = Optional.empty();
    private int left;
    private int top;
    private int panelHeight;

    private NpcQuestScreen(Entity npc, boolean merchant, boolean resident) {
        super(npc.getDisplayName());
        this.npc = npc;
        this.board = null;
        this.merchant = merchant;
        this.resident = resident;
    }

    private NpcQuestScreen(BlockPos board) {
        super(Component.translatable("block.mitofus.commission_board"));
        this.npc = null;
        this.board = board.immutable();
        this.merchant = false;
        this.resident = false;
    }

    /** Client only: the commission board's window, called from the block's use on the client side. */
    public static void openBoard(BlockPos board) {
        Minecraft.getInstance().setScreen(new NpcQuestScreen(board));
    }

    /** Whether this window deals with {@code quest} now: the board takes its commissions while it stands. */
    private boolean deals(QuestDefinition quest) {
        BoardState state = CommissionBoards.state(player().level());
        return board != null ? quest.atBoard(state) : quest.isGivenBy(npc.getType(), state);
    }

    /** Client only: called from the NPC's interaction on the client side. */
    public static void open(Entity npc, boolean merchant) {
        NpcGreetings.open(new NpcQuestScreen(npc, merchant, false), npc);
    }

    /** Client only: the village chief's window, with the button to become a resident. */
    public static void openChief(Entity npc) {
        NpcGreetings.open(new NpcQuestScreen(npc, false, true), npc);
    }

    private Player player() {
        return minecraft.player;
    }

    private int listTop() {
        return top + PADDING + HEADER_HEIGHT + 4 + dialogueHeight();
    }

    /** The NPC's line sits between its name and the quests: its lines and a gap, or nothing. */
    private int dialogueHeight() {
        return dialogue.isEmpty() ? 0 : dialogue.size() * 10 + 6;
    }

    /** Today's rumor sits under the quests: a heading and its lines, or nothing when the NPC has none left. */
    private int rumorHeight() {
        return rumor.isEmpty() ? 0 : 4 + UiStyle.LINE + 2 + rumor.size() * 10;
    }

    private int cardHeight() {
        return ROW - 2;
    }

    private int textX() {
        return left + PADDING + MitofusCard.STRIPE + 4;
    }

    /** Room for a quest's text: from after the stripe to before the button. */
    private int textWidth() {
        return WIDTH - 2 * PADDING - MitofusCard.STRIPE - 4 - BUTTON_WIDTH - 4 - 4;
    }

    @Override
    protected void init() {
        rows.clear();
        shownState = QuestService.get(player());
        shownBoard = CommissionBoards.state(player().level());
        Optional<Definitions.Entry<JobDefinition>> offer = offer();
        shownOffer = offer.map(Definitions.Entry::id);
        List<Definitions.Entry<QuestDefinition>> quests = Definitions.all(player().level(), ModDatapackRegistries.QUEST).stream()
                .filter(entry -> deals(entry.value()))
                .filter(entry -> shownState.isActive(entry.id()) || QuestService.canAccept(player(), entry.id(), entry.value()))
                .limit(MAX_ROWS)
                .toList();
        rumor = npc == null ? List.of() : Rumors.today(player(), npc.getType())
                .map(entry -> font.split(entry.value().text().copy().withStyle(ChatFormatting.ITALIC), WIDTH - 2 * PADDING))
                .map(lines -> lines.subList(0, Math.min(lines.size(), MAX_RUMOR_LINES)))
                .orElse(List.of());
        dialogue = npc == null ? List.of() : NpcDialogue.line(player(), npc.getType())
                .map(line -> font.split(line, WIDTH - 2 * PADDING))
                .map(lines -> lines.subList(0, Math.min(lines.size(), MAX_DIALOGUE_LINES)))
                .orElse(List.of());
        panelHeight = PADDING + HEADER_HEIGHT + 4 + dialogueHeight() + Math.max(1, quests.size()) * ROW + rumorHeight() + (merchant || resident ? 24 : 0) + PADDING;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        for (int i = 0; i < quests.size(); i++) {
            Definitions.Entry<QuestDefinition> entry = quests.get(i);
            NpcQuestPayload.Action action = actionFor(entry);
            Button button = Button.builder(label(action), b -> send(entry, action))
                    .bounds(left + WIDTH - PADDING - 4 - BUTTON_WIDTH, listTop() + i * ROW + (cardHeight() - 16) / 2, BUTTON_WIDTH, 16)
                    .build(MitofusButton::new);
            button.active = enabled(entry, action);
            addRenderableWidget(button);
            rows.add(new Row(entry, button, action));
        }
        if (resident) {
            int half = (WIDTH - 2 * PADDING - 4) / 2;
            addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.branch_change"),
                            b -> Minecraft.getInstance().setScreen(new com.orijua.mitofus.feature.progression.client.BranchChangeScreen(this, npc.getId())))
                    .bounds(left + PADDING, top + panelHeight - PADDING - 18, half, 18)
                    .build(MitofusButton::new));
            addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.chief_walk"), b -> {
                        PacketDistributor.sendToServer(new ChiefWalkPayload(npc.getId()));
                        onClose();
                    })
                    .bounds(left + WIDTH - PADDING - half, top + panelHeight - PADDING - 18, half, 18)
                    .build(MitofusButton::new));
        }
        if (merchant && offer.isPresent()) {
            int half = (WIDTH - 2 * PADDING - 4) / 2;
            addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.npc_trade"),
                            b -> PacketDistributor.sendToServer(new NpcTradePayload(npc.getId())))
                    .bounds(left + PADDING, top + panelHeight - PADDING - 18, half, 18)
                    .build(MitofusButton::new));
            Definitions.Entry<JobDefinition> job = offer.get();
            Component learn = Component.translatable("screen.mitofus.job_learn", job.value().name());
            Button button = Button.builder(UiStyle.ellipsize(font, learn, half - 6), b -> confirmLearn(job))
                    .bounds(left + WIDTH - PADDING - half, top + panelHeight - PADDING - 18, half, 18)
                    .build(MitofusButton::new);
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(learn));
            addRenderableWidget(button);
        } else if (merchant) {
            addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.npc_trade"),
                            b -> PacketDistributor.sendToServer(new NpcTradePayload(npc.getId())))
                    .bounds(left + (WIDTH - 90) / 2, top + panelHeight - PADDING - 18, 90, 18)
                    .build(MitofusButton::new));
        }
    }

    /** The job this NPC invites the player to learn now, if any; never at the board. */
    private Optional<Definitions.Entry<JobDefinition>> offer() {
        return npc == null ? Optional.empty() : JobInvitations.offered(player(), npc.getType());
    }

    /**
     * Asks before accepting the invitation: what the job is and, when it replaces one, which and at what price (the ordinary job
     * change rules). Saying no keeps the invitation.
     */
    private void confirmLearn(Definitions.Entry<JobDefinition> job) {
        PlayerClasses classes = player().getData(ModAttachments.PLAYER_CLASSES);
        MutableComponent message = job.value().description().copy();
        classes.job().ifPresent(current -> {
            Component currentName = Definitions.get(player().level(), ModDatapackRegistries.JOB, current)
                    .map(JobDefinition::name).orElse(Component.literal(current.toString()));
            int gold = ClassSlotRules.jobChangeCost(classes, job.value().changeCost());
            Component price = gold == 0 ? Component.translatable("screen.mitofus.job_change_free") : MoneyText.iron(Money.iron(gold));
            message.append("\n\n").append(Component.translatable("screen.mitofus.job_learn_replaces", currentName, price));
        });
        message.append("\n\n").append(Component.translatable("screen.mitofus.job_learn_later"));
        int id = npc.getId();
        minecraft.setScreen(new MitofusConfirmScreen(this, Component.translatable("screen.mitofus.job_learn_title", job.value().name(), title),
                message, () -> PacketDistributor.sendToServer(new LearnJobPayload(id, job.id()))));
    }

    /** Accept a new quest; for an active one, Deliver while items are still missing, otherwise Claim. */
    private NpcQuestPayload.Action actionFor(Definitions.Entry<QuestDefinition> entry) {
        if (!shownState.isActive(entry.id())) {
            return NpcQuestPayload.Action.ACCEPT;
        }
        boolean delivering = entry.value().goalFor(entry.id(), shownState) instanceof DeliverGoal;
        return delivering && !isDone(entry) ? NpcQuestPayload.Action.DELIVER : NpcQuestPayload.Action.CLAIM;
    }

    private boolean enabled(Definitions.Entry<QuestDefinition> entry, NpcQuestPayload.Action action) {
        return switch (action) {
            case ACCEPT -> true;
            case DELIVER -> entry.value().goalFor(entry.id(), shownState) instanceof DeliverGoal goal && carries(goal);
            case CLAIM -> isDone(entry);
        };
    }

    private boolean carries(DeliverGoal goal) {
        Inventory inventory = player().getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (goal.accepts(inventory.getItem(slot))) {
                return true;
            }
        }
        return false;
    }

    private boolean isDone(Definitions.Entry<QuestDefinition> entry) {
        Integer stored = shownState.active().get(entry.id());
        return stored != null && QuestService.progress(player(), entry.id(), entry.value(), stored)
                >= entry.value().goalFor(entry.id(), shownState).target();
    }

    private static Component label(NpcQuestPayload.Action action) {
        return Component.translatable(switch (action) {
            case ACCEPT -> "screen.mitofus.quest_accept";
            case DELIVER -> "screen.mitofus.quest_deliver";
            case CLAIM -> "screen.mitofus.quest_claim";
        });
    }

    private void send(Definitions.Entry<QuestDefinition> entry, NpcQuestPayload.Action action) {
        if (board != null) {
            PacketDistributor.sendToServer(new BoardQuestPayload(board, entry.id(), action));
        } else {
            PacketDistributor.sendToServer(new NpcQuestPayload(npc.getId(), entry.id(), action));
        }
    }

    /**
     * Closes when the NPC or board is gone or left behind; rebuilds when quests, progress, the board or the inventory change
     * the buttons.
     */
    @Override
    public void tick() {
        boolean gone = board != null ? !QuestService.atBoard(player(), board)
                : !npc.isAlive() || npc.distanceToSqr(player()) > QuestService.GIVER_REACH * QuestService.GIVER_REACH;
        if (gone) {
            onClose();
            return;
        }
        if (!QuestService.get(player()).equals(shownState) || CommissionBoards.state(player().level()) != shownBoard
                || !offer().map(Definitions.Entry::id).equals(shownOffer)
                || rows.stream().anyMatch(row -> row.button().active != enabled(row.quest(), row.action()))) {
            rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        UiStyle.panel(graphics, left, top, WIDTH, panelHeight);
        UiStyle.titleBlock(graphics, font, Component.translatable("screen.mitofus.npc_quests.kicker"), title, null, UiStyle.MUTED,
                left + WIDTH / 2, top + PADDING);
        // The cards go behind the buttons and the text, which are drawn later.
        for (int i = 0; i < rows.size(); i++) {
            Definitions.Entry<QuestDefinition> entry = rows.get(i).quest();
            int y = listTop() + i * ROW;
            Integer stored = shownState.active().get(entry.id());
            int accent = QuestUi.accent(stored != null, stored != null && isDone(entry));
            MitofusCard.State state = MitofusCard.state(overCard(mouseX, mouseY, y), false, false);
            MitofusCard.draw(graphics, left + PADDING, y, WIDTH - 2 * PADDING, cardHeight(), accent, state);
        }
    }

    private boolean overCard(int mouseX, int mouseY, int y) {
        return mouseX >= left + PADDING && mouseX < left + WIDTH - PADDING && mouseY >= y && mouseY < y + cardHeight();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderDialogue(graphics);
        renderRumor(graphics);
        if (rows.isEmpty()) {
            boolean waiting = board != null && CommissionBoards.state(player().level()) == BoardState.WAITING;
            UiStyle.text(graphics, font, Component.translatable(waiting ? "screen.mitofus.board_waiting" : "screen.mitofus.npc_no_quests"),
                    left + PADDING, listTop() + 4, UiStyle.MUTED);
            return;
        }
        int textWidth = textWidth();
        for (int i = 0; i < rows.size(); i++) {
            Definitions.Entry<QuestDefinition> entry = rows.get(i).quest();
            QuestDefinition quest = entry.value();
            int y = listTop() + i * ROW;
            UiStyle.text(graphics, font, quest.name(), textX(), y + 3, UiStyle.TEXT);
            Integer stored = shownState.active().get(entry.id());
            Goal goal = quest.goalFor(entry.id(), shownState);
            Component detail = goal.describe();
            int color = UiStyle.MUTED;
            if (stored != null) {
                int progress = QuestService.progress(player(), entry.id(), quest, stored);
                detail = detail.copy().append("  " + progress + "/" + goal.target());
                color = progress >= goal.target() ? UiStyle.GOOD : UiStyle.MUTED;
                int target = Math.max(1, goal.target());
                UiStyle.bar(graphics, textX(), y + 24, textWidth, 1, progress / (float) target, QuestUi.barColor(progress >= goal.target()));
            }
            graphics.drawString(font, UiStyle.ellipsize(font, detail, textWidth), textX(), y + 14, color);
            if (mouseX >= textX() && mouseX < textX() + textWidth && mouseY >= y && mouseY < y + cardHeight()) {
                graphics.renderTooltip(font, tooltip(quest, goal), mouseX, mouseY);
            }
        }
    }

    private void renderDialogue(GuiGraphics graphics) {
        int y = top + PADDING + HEADER_HEIGHT + 4;
        for (FormattedCharSequence line : dialogue) {
            graphics.drawString(font, line, left + PADDING, y, UiStyle.TEXT);
            y += 10;
        }
    }

    private void renderRumor(GuiGraphics graphics) {
        if (rumor.isEmpty()) {
            return;
        }
        int y = listTop() + Math.max(1, rows.size()) * ROW + 4;
        y = UiStyle.sectionHeading(graphics, font, Component.translatable("screen.mitofus.npc_rumor"), left + PADDING, y,
                WIDTH - 2 * PADDING, UiStyle.GOLD);
        for (FormattedCharSequence line : rumor) {
            graphics.drawString(font, line, left + PADDING, y, UiStyle.TEXT);
            y += 10;
        }
    }

    private List<FormattedCharSequence> tooltip(QuestDefinition quest, Goal goal) {
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(quest.description(), 200));
        lines.add(goal.describe().getVisualOrderText());
        lines.add(Component.translatable("screen.mitofus.quest_reward", quest.xpReward(), quest.itemRewards().size()).getVisualOrderText());
        return lines;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
