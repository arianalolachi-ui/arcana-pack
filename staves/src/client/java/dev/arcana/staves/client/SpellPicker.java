package dev.arcana.staves.client;

import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.SpellKind;
import dev.arcana.staves.engine.Spells;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The list of spells at the bottom of the staff screen: a tab for each kind, a search box, and as many lines as fit,
 * scrolled with the mouse wheel or by dragging the bar.
 */
final class SpellPicker {

    /** Height of a line with tabs or the search box. */
    static final int LINE = 14;
    private static final int PITCH = StaffScreen.PITCH;
    private static final int S = StaffScreen.S;
    private static final int SEARCH_W = 90;
    private static final int BAR_W = 4;

    private record Tab(SpellKind kind, String label, int x, int width) {
    }

    private final Font font;
    private final List<Tab> tabs = new ArrayList<>();
    private SpellKind group; // null for all
    private List<SpellDef> spells = Spells.matching(null, "");
    private EditBox search;

    private int x;
    private int top;    // of the tabs
    private int y;      // of the first line of spells
    private int width;
    private int cols = 1;
    private int shown = 1;
    private int scroll;
    private boolean draggingBar;

    SpellPicker(Font font) {
        this.font = font;
    }

    /** Lines above the spells: the search box gets one of its own where the tabs leave no room for it. */
    int headerLines(int width) {
        return tabsWidth() + 8 + SEARCH_W <= width ? 1 : 2;
    }

    /** Lines it takes to show every spell. */
    static int allLines(int width) {
        return lines(Spells.all().size(), columns(width));
    }

    private static int columns(int width) {
        return Math.max(1, (width - BAR_W - 2 + PITCH - S) / PITCH);
    }

    private static int lines(int spells, int cols) {
        return (spells + cols - 1) / cols;
    }

    /** Puts the list in its place and returns its search box, for the screen to pass keys and clicks on to. */
    EditBox place(int x, int top, int width, int shown) {
        this.x = x;
        this.top = top;
        this.width = width;
        this.shown = shown;
        cols = columns(width);
        int header = headerLines(width);
        y = top + header * LINE + 2;
        tabs.clear();
        int tx = x;
        for (SpellKind kind : kinds()) {
            String label = label(kind);
            int w = font.width(label) + 8;
            tabs.add(new Tab(kind, label, tx, w));
            tx += w + 2;
        }
        String text = search == null ? "" : search.getValue();
        search = new EditBox(font, x + width - SEARCH_W, top + (header - 1) * LINE, SEARCH_W, 12, Component.literal("Search spells"));
        search.setHint(Component.literal("Search").withStyle(EditBox.SEARCH_HINT_STYLE));
        search.setMaxLength(40);
        search.setValue(text);
        search.setResponder(t -> filter());
        moveTo(scroll);
        return search;
    }

    /** null (all), then every kind there are spells of. */
    private static List<SpellKind> kinds() {
        List<SpellKind> out = new ArrayList<>();
        out.add(null);
        for (SpellKind kind : SpellKind.values()) {
            if (!Spells.matching(kind, "").isEmpty()) {
                out.add(kind);
            }
        }
        return out;
    }

    private int tabsWidth() {
        return kinds().stream().mapToInt(k -> font.width(label(k)) + 10).sum() - 2;
    }

    private static String label(SpellKind kind) {
        return kind == null ? "All" : switch (kind) {
            case PROJECTILE -> "Projectiles";
            case MODIFIER -> "Modifiers";
            case MULTICAST -> "Multicasts";
            case UTILITY -> "Utility";
            case MATERIAL -> "Materials";
            case PASSIVE -> "Passives";
            default -> kind.name().charAt(0) + kind.name().substring(1).toLowerCase(Locale.ROOT);
        };
    }

    private void filter() {
        spells = Spells.matching(group, search.getValue());
        moveTo(0);
    }

    // ---- scrolling ----

    private int mostScroll() {
        return Math.max(0, lines(spells.size(), cols) - shown);
    }

    private void moveTo(int line) {
        scroll = Math.clamp(line, 0, mostScroll());
    }

    void scrollBy(double notches) {
        moveTo(scroll - (int) Math.signum(notches));
    }

    private int barHeight() {
        return shown * PITCH - (PITCH - S);
    }

    private int thumbHeight() {
        return Math.max(8, barHeight() * shown / Math.max(shown, lines(spells.size(), cols)));
    }

    /** The bar's handle goes where the mouse is, if it is being dragged. */
    boolean drag(double my) {
        if (draggingBar) {
            double room = Math.max(1, barHeight() - thumbHeight());
            moveTo((int) Math.round((my - y - thumbHeight() / 2.0) / room * mostScroll()));
        }
        return draggingBar;
    }

    void release() {
        draggingBar = false;
    }

    // ---- mouse ----

    /** A click on a tab or the scroll bar; true if it was one. */
    boolean click(double mx, double my) {
        for (Tab tab : tabs) {
            if (overTab(tab, mx, my)) {
                group = tab.kind();
                filter();
                return true;
            }
        }
        int barX = x + width - BAR_W;
        if (mostScroll() > 0 && mx >= barX - 2 && mx < barX + BAR_W + 2 && my >= y && my < y + barHeight()) {
            draggingBar = true;
            return drag(my);
        }
        return false;
    }

    private boolean overTab(Tab tab, double mx, double my) {
        return mx >= tab.x() && mx < tab.x() + tab.width() && my >= top && my < top + LINE - 2;
    }

    /** The spell under the mouse, or null. */
    SpellDef at(double mx, double my) {
        int col = (int) Math.floor((mx - x) / PITCH);
        int line = (int) Math.floor((my - y) / PITCH);
        int i = (scroll + line) * cols + col;
        boolean onTile = col >= 0 && col < cols && line >= 0 && line < shown
                && mx < x + col * PITCH + S && my < y + line * PITCH + S;
        return onTile && i < spells.size() ? spells.get(i) : null;
    }

    // ---- drawing ----

    interface TilePainter {
        void paint(SpellDef def, int x, int y);
    }

    void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, TilePainter tiles) {
        for (Tab tab : tabs) {
            boolean on = tab.kind() == group;
            boolean over = overTab(tab, mouseX, mouseY);
            int right = tab.x() + tab.width();
            g.fill(tab.x(), top, right, top + LINE - 2, on ? 0x50FFFFFF : over ? 0x38FFFFFF : 0x18FFFFFF);
            if (tab.kind() != null) {
                g.fill(tab.x(), top + LINE - 3, right, top + LINE - 2, StaffScreen.colour(tab.kind()));
            }
            g.text(font, tab.label(), tab.x() + 4, top + 2, on || over ? StaffScreen.WHITE : StaffScreen.GREY);
        }
        search.extractRenderState(g);
        if (spells.isEmpty()) {
            g.text(font, "No spell matches.", x, y + 6, StaffScreen.GREY);
        }
        for (int i = scroll * cols; i < Math.min(spells.size(), (scroll + shown) * cols); i++) {
            tiles.paint(spells.get(i), x + (i % cols) * PITCH, y + (i / cols - scroll) * PITCH);
        }
        if (mostScroll() > 0) {
            int barX = x + width - BAR_W;
            int thumbY = y + (barHeight() - thumbHeight()) * scroll / mostScroll();
            g.fill(barX, y, barX + BAR_W, y + barHeight(), StaffScreen.SLOT_BG);
            g.fill(barX, thumbY, barX + BAR_W, thumbY + thumbHeight(), draggingBar ? StaffScreen.GREY : StaffScreen.SLOT_EDGE);
        }
    }
}
