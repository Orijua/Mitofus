package com.orijua.mitofus.core.client;

/**
 * The character journal (key K): which views each of its four groups holds and where its parts sit. Kept apart from
 * the screen, with no game classes, so it can be tested.
 * <p>
 * The views are numbered in the order of {@link MitofusTabs}: Character (Status, Profile, Bestiary, Catch log), Power (Skills, Talents,
 * Forms), Quests (Quests) and Economy (Trade, Shop, Workshop). Ctrl+Tab walks them in that order.
 */
public final class JournalLayout {
    /** Translation key suffixes of the groups: {@code journal.mitofus.<name>}. */
    public static final String[] GROUP_NAMES = {"character", "power", "quests", "economy"};
    /** How many views each group holds, in the order of {@link MitofusTabs}. */
    private static final int[] GROUP_SIZES = {4, 3, 1, 3};
    public static final int VIEW_COUNT = 11;

    public static final int WANTED_WIDTH = 448;
    public static final int WANTED_HEIGHT = 248;
    /** Left column with the four group icons; the content starts to its right. */
    public static final int RAIL_WIDTH = 32;
    public static final int RAIL_TOP = 24;
    public static final int ICON_SIZE = 23;
    public static final int ICON_STEP = 24;
    public static final int TITLE_Y = 6;
    /** The row with the group name and its view tabs. */
    public static final int TABS_Y = 23;
    public static final int TAB_HEIGHT = 17;
    public static final int TAB_GAP = 2;
    /** Room left and right of a view tab's label. */
    public static final int TAB_PADDING = 10;
    public static final int BODY_TOP = 44;
    /** The bottom bar: wallet and close button. */
    public static final int BAR_HEIGHT = 20;
    public static final int CLOSE_SIZE = 18;

    private JournalLayout() {
    }

    /** The group that holds {@code view}. */
    public static int groupOf(int view) {
        int first = 0;
        for (int group = 0; group < GROUP_SIZES.length; group++) {
            first += GROUP_SIZES[group];
            if (view < first) {
                return group;
            }
        }
        throw new IllegalArgumentException("Unknown journal view " + view);
    }

    /** The first view of {@code group}, where its icon leads. */
    public static int firstView(int group) {
        int first = 0;
        for (int i = 0; i < group; i++) {
            first += GROUP_SIZES[i];
        }
        return first;
    }

    public static int viewsIn(int group) {
        return GROUP_SIZES[group];
    }

    /** The view {@code delta} places after {@code view}, wrapping around (Ctrl+Tab is +1, Ctrl+Shift+Tab is -1). */
    public static int step(int view, int delta) {
        return Math.floorMod(view + delta, VIEW_COUNT);
    }

    /** Where the journal window sits on a screen of the given size, for a view that wants {@code wantedWidth}. */
    public static Geometry fit(int wantedWidth, int screenWidth, int screenHeight) {
        PanelFit.Size size = PanelFit.fit(Math.max(WANTED_WIDTH, wantedWidth), WANTED_HEIGHT, screenWidth, screenHeight);
        return new Geometry((screenWidth - size.width()) / 2, (screenHeight - size.height()) / 2, size.width(), size.height());
    }

    /**
     * The widths of the view tabs: each label's own width when they all fit in {@code available}, else an equal share
     * for each (their labels are then shortened with "…" and shown whole in the tooltip).
     */
    public static int[] tabWidths(int[] natural, int available) {
        int total = -TAB_GAP;
        for (int width : natural) {
            total += width + TAB_GAP;
        }
        if (total <= available) {
            return natural.clone();
        }
        int[] shared = new int[natural.length];
        java.util.Arrays.fill(shared, Math.max(1, (available + TAB_GAP) / natural.length - TAB_GAP));
        return shared;
    }

    /**
     * The scroll that brings the rows {@code [top, bottom)} (measured at scroll 0) into the visible
     * {@code [viewTop, viewBottom)}, changing {@code scroll} as little as possible and staying within {@code [0, max]}.
     */
    public static int scrollToShow(int scroll, int top, int bottom, int viewTop, int viewBottom, int max) {
        int next = scroll;
        if (bottom - next > viewBottom) {
            next = bottom - viewBottom;
        }
        if (top - next < viewTop) {
            next = top - viewTop;
        }
        return Math.clamp(next, 0, Math.max(0, max));
    }

    /** The journal window in screen pixels, and its parts. */
    public record Geometry(int left, int top, int width, int height) {
        public int right() {
            return left + width;
        }

        public int bottom() {
            return top + height;
        }

        public int contentLeft() {
            return left + RAIL_WIDTH + 1;
        }

        public int contentWidth() {
            return width - RAIL_WIDTH - 8;
        }

        public int bodyTop() {
            return top + BODY_TOP;
        }

        public int bodyBottom() {
            return barTop() - 2;
        }

        public int barTop() {
            return bottom() - BAR_HEIGHT - 2;
        }

        public int iconY(int group) {
            return top + RAIL_TOP + group * ICON_STEP;
        }

        public boolean inBody(double x, double y) {
            return x >= contentLeft() - 1 && x < right() - 3 && y >= bodyTop() && y < bodyBottom();
        }
    }
}
