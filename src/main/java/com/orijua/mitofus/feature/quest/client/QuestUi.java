package com.orijua.mitofus.feature.quest.client;

import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.quest.QuestTurnIn;

import java.util.Locale;

/** Colors and status texts of a quest shared by the NPC quest window, the Quests tab and the HUD panel, kept apart from the screens so the rules can be tested. */
final class QuestUi {
    private QuestUi() {
    }

    /** The stripe of a quest card: grey when not taken, gold while active, green once it can be claimed. */
    static int accent(boolean active, boolean done) {
        if (!active) {
            return UiStyle.MUTED;
        }
        return done ? UiStyle.GOOD : UiStyle.GOLD;
    }

    /** The progress bar of an active quest: amber while it advances, XP green once it is done. */
    static int barColor(boolean done) {
        return done ? UiStyle.XP : UiStyle.COOLDOWN;
    }

    /** The line of the Quests tab's detail that says what the quest needs next. */
    static String statusKey(QuestTurnIn.Status status) {
        return "screen.mitofus.quest_status_" + status.name().toLowerCase(Locale.ROOT);
    }

    static int statusColor(QuestTurnIn.Status status) {
        return switch (status) {
            case IN_PROGRESS -> UiStyle.MUTED;
            case CARRYING, CHECK -> UiStyle.GOLD;
            case REQUIREMENTS -> UiStyle.BAD;
            case CLAIM, RETURN -> UiStyle.GOOD;
        };
    }

    /** The HUD panel's short word after a finished goal. */
    static String cueKey(QuestTurnIn.Status status) {
        return "hud.mitofus.quest_cue_" + status.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Whether a HUD line has room for its cue: it makes the panel no wider than its longest line already does, or than
     * half the screen. Widths are of the text, {@code padding} is the panel's on both sides.
     */
    static boolean cueFits(int withCue, int widestPlain, int padding, int screenWidth) {
        return withCue <= Math.max(widestPlain, screenWidth / 2 - padding);
    }

    /** How many lines of story the detail shows: all of {@code wanted} if the rest still fits above the buttons, at least one. */
    static int storyLines(int wanted, int room, int below, int lineHeight) {
        return Math.clamp((room - below) / lineHeight, 1, wanted);
    }
}
