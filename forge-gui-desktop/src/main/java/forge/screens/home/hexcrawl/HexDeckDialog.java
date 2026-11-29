package forge.screens.home.hexcrawl;

import static forge.screens.home.hexcrawl.HexTownStyle.GOLD_EDGE;
import static forge.screens.home.hexcrawl.HexTownStyle.GOLD_LIGHT;
import static forge.screens.home.hexcrawl.HexTownStyle.HEADING;
import static forge.screens.home.hexcrawl.HexTownStyle.MUTED;
import static forge.screens.home.hexcrawl.HexTownStyle.TEXT_BRIGHT;
import static forge.screens.home.hexcrawl.HexTownStyle.body;
import static forge.screens.home.hexcrawl.HexTownStyle.caps;
import static forge.screens.home.hexcrawl.HexTownStyle.decorative;
import static forge.screens.home.hexcrawl.HexTownStyle.display;
import static forge.screens.home.hexcrawl.HexTownStyle.label;
import static forge.screens.home.hexcrawl.HexTownStyle.tracked;
import static forge.screens.home.hexcrawl.HexTownStyle.wrapped;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.ScrollPaneConstants;

import forge.deckchooser.FDeckViewer;
import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexCardGroups;
import forge.gamemodes.hexcrawl.HexCardGroups.Kind;
import forge.gamemodes.hexcrawl.HexColor;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexDeckStats;
import forge.gamemodes.hexcrawl.HexDeckStats.Advice;
import forge.gamemodes.hexcrawl.HexPlayer;
import forge.gamemodes.hexcrawl.HexRelic;
import forge.gamemodes.hexcrawl.HexSession;
import forge.item.IPaperCard;
import forge.item.PaperCard;
import forge.screens.home.hexcrawl.HexDeckParts.CardRow;
import forge.screens.home.hexcrawl.HexDeckParts.ColourBars;
import forge.screens.home.hexcrawl.HexDeckParts.ColourHeader;
import forge.screens.home.hexcrawl.HexDeckParts.ColourRow;
import forge.screens.home.hexcrawl.HexDeckParts.CurveChart;
import forge.screens.home.hexcrawl.HexDeckParts.DeckBanner;
import forge.screens.home.hexcrawl.HexDeckParts.RelicBox;
import forge.screens.home.hexcrawl.HexDeckParts.RowListener;
import forge.screens.home.hexcrawl.HexDeckParts.Sigil;
import forge.screens.home.hexcrawl.HexDeckParts.StatTile;
import forge.screens.home.hexcrawl.HexDeckParts.Tab;
import forge.screens.home.hexcrawl.HexDeckParts.TintBox;
import forge.screens.home.hexcrawl.HexDeckParts.TipIcon;
import forge.screens.home.hexcrawl.HexTownStyle.Badge;
import forge.screens.home.hexcrawl.HexTownStyle.CardFace;
import forge.screens.home.hexcrawl.HexTownStyle.GildedPanel;
import forge.screens.home.hexcrawl.HexTownStyle.GoldButton;
import forge.screens.home.hexcrawl.HexTownStyle.Glyph;
import forge.screens.home.hexcrawl.HexTownStyle.Palette;
import forge.screens.home.hexcrawl.HexTownStyle.Pill;
import forge.screens.home.hexcrawl.HexTownStyle.PillTray;
import forge.screens.home.hexcrawl.HexTownStyle.ShadowLabel;
import forge.screens.home.hexcrawl.HexTownStyle.WindowPanel;
import forge.toolbox.FScrollPane;
import forge.util.Localizer;
import forge.view.FDialog;
import net.miginfocom.swing.MigLayout;

/**
 * The deck and the sideboard of the heads, in the colours of the deck: cards move between them at any time
 * outside a fight. Beside them the card pointed at, the numbers of the deck, what its colours need and what
 * its lands make, the mana curve and advice; a tab shows the relics the head wears. Everybody can look at
 * every head; changes are made only for the own head (and by the host for heads nobody plays).
 */
final class HexDeckDialog {
    private static final String TAB_SIDE = "side";
    private static final String TAB_RELICS = "relics";
    private static final String[] SLOTS = { "Head", "Left", "Right", "Neck", "Body", "Boots", HexContent.AVATAR_SLOT };
    private static final String[] COLOR_KEYS = { "lblWhite", "lblBlue", "lblBlack", "lblRed", "lblGreen" };
    /** The colours of the gems and bars: white, blue, black, red, green. */
    private static final Color[] GEMS = { new Color(0xe8dcae), new Color(0x4f8fd6), new Color(0x9a6bc0), new Color(0xd9603f), new Color(0x6aa863) };
    private static final Color COLOURLESS_GEM = new Color(0xa7a9b4);

    private final Localizer loc = Localizer.getInstance();
    private final HexContent content = HexContent.get();
    private final HexSession session;
    private final List<String> heads = new ArrayList<>();
    private int headIndex;

    private FDialog dialog;
    private final JPanel host = new JPanel(new BorderLayout());
    private int width;
    private int height;
    /** The deck's main colours the window is painted in; the window is built again when they change. */
    private String themeKey;
    private Palette palette;

    // the parts of the window, made anew with each theme
    private Sigil sigil;
    private JLabel lblSubtitle;
    private final List<Pill> headPills = new ArrayList<>();
    private JLabel lblDeckCount;
    private JPanel pnlDeck;
    private final List<CardRow> rows = new ArrayList<>();
    private final List<String> rowNames = new ArrayList<>();
    private Tab tabSide;
    private Tab tabRelics;
    private final CardLayout sidePages = new CardLayout();
    private JPanel sideCards;
    private JPanel pnlSide;
    /** The scroll panes of the deck and the sideboard: where they stand is kept when the window is built anew. */
    private FScrollPane deckScroll;
    private FScrollPane sideScroll;
    private final List<Pill> filterPills = new ArrayList<>();
    /** The sideboard's search, as in the shops. */
    private HexTownStyle.SearchField search;
    /** The deck played, a click opens the list of the head's decks. */
    private Pill deckPill;
    private JPanel pnlRelics;
    private JPanel relicSummary;
    private CardFace preview;
    private final StatTile[] tiles = new StatTile[4];
    private ColourBars bars;
    private CurveChart chart;
    private JPanel pnlAdvice;
    private int adviceW;
    private int relicTextW;
    private final JLabel lblMessage = label(" ", body(Font.PLAIN, 13f), MUTED);
    private String listsShown = "";
    private String relicsShown = "";
    private String adviceShown = "";

    private String tab = TAB_SIDE;
    /** What the sideboard shows: "all", "fits" or a kind ({@link #KIND} and its name). */
    private String filter = "all";
    private static final String KIND = "kind:";
    private String hovered;
    private String message = "";
    private boolean messageBad;

    HexDeckDialog(final HexSession session0) {
        session = session0;
        for (final HexPlayer p : campaign().players) {
            heads.add(p.name);
        }
        headIndex = Math.max(0, heads.indexOf(session.getMyHead()));
        host.setOpaque(false);
    }

    private String t(final String key, final Object... args) {
        return loc.getMessage(key, args);
    }

    private HexCampaign campaign() {
        return session.getCampaign();
    }

    private HexPlayer head() {
        final HexCampaign c = campaign();
        return c == null || heads.isEmpty() ? null : c.player(heads.get(Math.min(headIndex, heads.size() - 1)));
    }

    private boolean mayEdit(final HexPlayer p) {
        return p != null && !session.isFightRunning() && !campaign().deckLocked() && session.mayActFor(session.getMyHead(), p.name);
    }

    private static JPanel transparent(final MigLayout layout) {
        final JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private static FScrollPane scroller(final JComponent view) {
        final FScrollPane scroll = new FScrollPane(view, false, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    private static JLabel heading(final String text) {
        return label(caps(text), tracked(display(12f), 0.2f), HEADING);
    }

    private String colourName(final int color) {
        return t(COLOR_KEYS[color]);
    }

    /** Shows the window until it is closed. The given hook is told how to refresh the open window. */
    void show(final Consumer<Runnable> refreshHook) {
        if (heads.isEmpty() || campaign() == null) {
            return;
        }
        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        dialog = new FDialog(true, false, "0");
        dialog.getTitleBar().setVisible(false);
        dialog.add(build(Math.min(1440, screen.width - 40), Math.min(920, screen.height - 40)), "w 100%!, h 100%!");
        dialog.setSize(width, height);
        refreshHook.accept(this::fill); // a guest's change arrives a moment later, with the next state from the host
        try {
            dialog.setVisible(true);
        } finally {
            refreshHook.accept(null);
            dialog.dispose();
        }
    }

    /** The whole window, laid out for the given size and filled; it stays the same panel when the theme changes. */
    JPanel build(final int width0, final int height0) {
        width = width0;
        height = height0;
        rebuild(HexDeckStats.of(head().deck, content));
        return host;
    }

    // ------------------------------------------------------------------ theme

    private String themeKey(final HexDeckStats stats) {
        return stats.mainColors().toString();
    }

    private Palette paletteOf(final List<Integer> mains) {
        if (mains.isEmpty()) {
            return HexTownStyle.palette(HexColor.COLORLESS);
        }
        return mains.size() <= 2 ? HexTownStyle.palette(HexColor.COLORS[mains.get(0)]) : HexTownStyle.multicolour();
    }

    /** Builds the window in the colours of the deck shown. */
    private void rebuild(final HexDeckStats stats) {
        // what the head searched for and where the lists stand stay: a card moved can change the deck's colours
        final String query = search == null ? "" : search.getText();
        final int deckAt = deckScroll == null ? 0 : deckScroll.getVerticalScrollBar().getValue();
        final int sideAt = sideScroll == null ? 0 : sideScroll.getVerticalScrollBar().getValue();
        themeKey = themeKey(stats);
        final List<Integer> mains = stats.mainColors();
        palette = paletteOf(mains);
        rows.clear();
        rowNames.clear();
        headPills.clear();
        filterPills.clear();
        listsShown = "";
        relicsShown = "";
        adviceShown = "";

        final int deckW = Math.round(width * 0.3f);
        final int sideW = Math.round(width * 0.285f);
        final int rightW = width - deckW - sideW - 2 * 22 - 2 * 18;
        adviceW = rightW - 36 - 24 - 12 - 24;
        relicTextW = sideW - 32 - 44 - 14 - 28 - 16;

        final WindowPanel root = new WindowPanel(palette, new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[][grow, fill][]"));
        root.add(buildBanner(mains), "h " + (DeckBanner.CLOTH + 10) + "!");
        final JPanel body = transparent(new MigLayout("insets 8 22 0 22, gap 18, fill",
                "[" + deckW + "!, fill][" + sideW + "!, fill][grow, fill]", "[grow, fill]"));
        body.add(buildDeckPanel(), "wmin 0, hmin 0");
        body.add(buildSidePanel(), "wmin 0, hmin 0");
        body.add(buildRightColumn(rightW), "wmin 0, hmin 0");
        root.add(body, "wmin 0, hmin 0");
        final JPanel footer = transparent(new MigLayout("insets 0 26 0 26, gap 0, fill"));
        footer.add(lblMessage, "growx, aligny center");
        root.add(footer, "h 40!");
        host.removeAll();
        host.add(root, BorderLayout.CENTER);
        if (!query.isEmpty()) {
            search.setText(query);
        }
        fill();
        host.revalidate();
        host.repaint();
        if (deckAt > 0 || sideAt > 0) {
            javax.swing.SwingUtilities.invokeLater(() -> {
                deckScroll.getVerticalScrollBar().setValue(deckAt);
                sideScroll.getVerticalScrollBar().setValue(sideAt);
            });
        }
    }

    private JPanel buildBanner(final List<Integer> mains) {
        final DeckBanner banner = new DeckBanner(new MigLayout("insets 0 26 10 22, gap 18, aligny center", "[][]push[][]", "[" + DeckBanner.CLOTH + "!]"));
        final List<Color> darks = new ArrayList<>();
        final List<Color> accents = new ArrayList<>();
        for (final int m : mains) {
            darks.add(HexTownStyle.palette(HexColor.COLORS[m]).dark());
            accents.add(HexTownStyle.palette(HexColor.COLORS[m]).accent());
        }
        if (mains.isEmpty()) {
            darks.add(palette.dark());
            accents.add(palette.accent());
        }
        banner.setColors(palette, darks, accents);
        sigil = new Sigil();
        banner.add(sigil, "h 44!");
        final JPanel names = transparent(new MigLayout("insets 0, gap 2, wrap 1"));
        names.add(new ShadowLabel(t("lblHexDeckWindowTitle"), decorative(27f), TEXT_BRIGHT));
        lblSubtitle = label(" ", tracked(display(13f), 0.15f), palette.light());
        names.add(lblSubtitle);
        banner.add(names);
        final PillTray tray = new PillTray();
        for (int i = 0; i < heads.size(); i++) {
            final int index = i;
            final HexPlayer p = campaign().player(heads.get(i));
            final Pill pill = new Pill(heads.get(i) + (p != null && p.ai ? " · " + t("lblHexCompanion") : ""));
            pill.addActionListener(e -> selectHead(index));
            headPills.add(pill);
            tray.add(pill, "h 36!");
        }
        banner.add(tray);
        final GoldButton close = new GoldButton("", GoldButton.Kind.OUTLINE, 13f).withGlyph(Glyph.CLOSE);
        close.setToolTipText(t("lblHexClose"));
        close.addActionListener(e -> {
            if (dialog != null) {
                dialog.setVisible(false);
            }
        });
        banner.add(close, "w 44!, h 44!");
        // the banner carries the window around
        final MouseAdapter drag = new MouseAdapter() {
            private Point start;
            private Point origin;

            @Override
            public void mousePressed(final MouseEvent e) {
                if (dialog != null) {
                    start = e.getLocationOnScreen();
                    origin = dialog.getLocation();
                }
            }

            @Override
            public void mouseDragged(final MouseEvent e) {
                if (start != null) {
                    final Point now = e.getLocationOnScreen();
                    dialog.setLocation(origin.x + now.x - start.x, origin.y + now.y - start.y);
                }
            }
        };
        banner.addMouseListener(drag);
        banner.addMouseMotionListener(drag);
        return banner;
    }

    private JPanel buildDeckPanel() {
        final GildedPanel panel = new GildedPanel(palette, new MigLayout("insets 16 14 14 18, gap 0 6, wrap 1, fill", "[grow, fill]", "[][grow, fill]"));
        final JPanel top = transparent(new MigLayout("insets 0, gap 10, aligny bottom", "[][]push[]"));
        final PillTray deckTray = new PillTray();
        deckPill = new Pill(t("lblHexDeckList"), true);
        deckPill.setToolTipText(t("lblHexDeckMenuTip"));
        deckPill.addActionListener(e -> openDeckMenu());
        deckTray.add(deckPill, "h 30!");
        top.add(deckTray);
        lblDeckCount = label(" ", body(Font.PLAIN, 13f), MUTED);
        top.add(lblDeckCount, "gapbottom 3");
        final GoldButton pictures = new GoldButton(t("lblHexAsPictures"), GoldButton.Kind.OUTLINE, 11.5f);
        pictures.addActionListener(e -> {
            final HexPlayer p = head();
            if (p != null) {
                FDeckViewer.show(content.toDeck(p.name, p.deck));
            }
        });
        top.add(pictures, "h 32!");
        panel.add(top);
        pnlDeck = transparent(new MigLayout("insets 0 0 0 4, gap 0 2, wrap 1, fillx", "[grow, fill]"));
        deckScroll = scroller(pnlDeck);
        panel.add(deckScroll, "wmin 0, hmin 0");
        return panel;
    }

    private JPanel buildSidePanel() {
        final GildedPanel panel = new GildedPanel(palette, new MigLayout("insets 14 14 14 18, gap 0 10, wrap 1, fill", "[grow, fill]", "[][grow, fill]"));
        final JPanel tabs = transparent(new MigLayout("insets 0, gap 6"));
        tabSide = new Tab(t("lblHexSideboardTab"), palette);
        tabRelics = new Tab(t("lblHexRelicsTab"), palette);
        tabSide.addActionListener(e -> selectTab(TAB_SIDE));
        tabRelics.addActionListener(e -> selectTab(TAB_RELICS));
        tabs.add(tabSide, "h 40!");
        tabs.add(tabRelics, "h 40!");
        panel.add(tabs);

        sideCards = new JPanel(sidePages);
        sideCards.setOpaque(false);
        final JPanel side = transparent(new MigLayout("insets 0, gap 0 10, wrap 1, fill", "[grow, fill]", "[][][][grow, fill]"));
        final JPanel notes = transparent(new MigLayout("insets 0, gap 0 2, wrap 1", "[grow, fill]"));
        notes.add(label(t("lblHexSideNote"), body(Font.PLAIN, 12f), HexTownStyle.FAINT), "wmin 0");
        notes.add(label(t("lblHexSaleHint"), body(Font.PLAIN, 12f), HexTownStyle.FAINT), "wmin 0");
        side.add(notes, "wmin 0");
        // the shops' search: a card by its name, type or rules text
        search = new HexTownStyle.SearchField(t("lblHexDeckSearch"));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(final javax.swing.event.DocumentEvent e) {
                fill();
            }

            @Override
            public void removeUpdate(final javax.swing.event.DocumentEvent e) {
                fill();
            }

            @Override
            public void changedUpdate(final javax.swing.event.DocumentEvent e) {
                fill();
            }
        });
        side.add(search, "h 32!, wmin 0");
        final JPanel filters = transparent(new MigLayout("insets 0, gap 6, wrap 2"));
        final String[][] choices = { { "all", "lblHexFilterAll" }, { "fits", "lblHexFilterFits" }, { KIND, "lblHexFilterKind" } };
        for (final String[] choice : choices) {
            final boolean menu = choice[0].endsWith(":");
            final Pill pill = new Pill(t(choice[1]), menu);
            pill.putClientProperty("filter", choice[0]);
            pill.addActionListener(e -> {
                if (KIND.equals(choice[0])) {
                    openKindMenu(pill);
                } else {
                    filter = choice[0];
                    fill();
                }
            });
            filterPills.add(pill);
            filters.add(pill, "h 30!");
        }
        side.add(filters);
        pnlSide = transparent(new MigLayout("insets 0 0 0 4, gap 0 2, wrap 1, fillx", "[grow, fill]"));
        sideScroll = scroller(pnlSide);
        side.add(sideScroll, "wmin 0, hmin 0");
        sideCards.add(side, TAB_SIDE);

        final JPanel relics = transparent(new MigLayout("insets 0, gap 0 10, wrap 1, fill", "[grow, fill]", "[][grow, fill]"));
        relicSummary = new TintBox(palette, new MigLayout("insets 10 14 10 14, gap 0 4, wrap 1", "[grow, fill]"));
        relics.add(relicSummary);
        pnlRelics = transparent(new MigLayout("insets 0 0 0 4, gap 0 10, wrap 1, fillx", "[grow, fill]"));
        relics.add(scroller(pnlRelics), "wmin 0, hmin 0");
        sideCards.add(relics, TAB_RELICS);
        panel.add(sideCards, "wmin 0, hmin 0");
        return panel;
    }

    private JPanel buildRightColumn(final int rightW) {
        final JPanel column = transparent(new MigLayout("insets 0, gap 0 14, wrap 1, fill", "[grow, fill]", "[][][][grow, fill]"));
        final JPanel top = transparent(new MigLayout("insets 0, gap 14", "[196!][grow, fill]", "[274!]"));
        preview = new CardFace();
        preview.setToolTipText(t("lblHexDeckClickToView"));
        preview.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        preview.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(final MouseEvent e) {
                if (hovered != null && preview.contains(e.getPoint())) {
                    showCardBig(hovered);
                }
            }
        });
        top.add(preview, "w 196!, h 274!");
        final JPanel grid = transparent(new MigLayout("insets 0, gap 10, wrap 2, fill", "[grow, fill, sg t][grow, fill, sg t]", "[grow, fill][grow, fill]"));
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = new StatTile(palette);
            grid.add(tiles[i]);
        }
        top.add(grid, "wmin 0");
        column.add(top);

        // the colours under a fixed heading: three rows at most, the others scroll
        final GildedPanel colours = new GildedPanel(palette, new MigLayout("insets 12 18 14 18, gap 0 6, wrap 1, fill", "[grow, fill]"));
        colours.add(new ColourHeader(t("lblHexColoursTitle"), t("lblHexNeededBy"), t("lblHexMadeBy")), "h 22!");
        bars = new ColourBars();
        colours.add(scroller(bars), "h " + (4 + ColourBars.ROW) + ":pref:" + (4 + 3 * ColourBars.ROW) + ", wmin 0");
        column.add(colours);

        final GildedPanel curve = new GildedPanel(palette, new MigLayout("insets 12 18 14 18, gap 0, fill", "[grow, fill]"));
        chart = new CurveChart(palette);
        curve.add(chart, "hmin " + chart.getPreferredSize().height);
        column.add(curve);

        final GildedPanel advice = new GildedPanel(palette, new MigLayout("insets 12 18 14 18, gap 0 10, wrap 1, fill", "[grow, fill]", "[][grow, fill]"));
        advice.add(heading(t("lblHexAdviceTitle")));
        pnlAdvice = transparent(new MigLayout("insets 0 0 0 4, gap 0 9, wrap 1, fillx", "[grow, fill]"));
        advice.add(scroller(pnlAdvice), "wmin 0, hmin 0");
        column.add(advice, "hmin 110");
        return column;
    }

    private void selectHead(final int index) {
        if (index != headIndex) {
            headIndex = index;
            hovered = null;
            message = "";
            fill();
        }
    }

    private void selectTab(final String tab0) {
        tab = tab0;
        fill();
    }

    // ------------------------------------------------------------------ refresh

    private void fill() {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final HexDeckStats stats = HexDeckStats.of(p.deck, content);
        if (!themeKey(stats).equals(themeKey)) {
            rebuild(stats); // other main colours: the window in its new colours (it fills itself)
            return;
        }
        final boolean editable = mayEdit(p);
        for (int i = 0; i < headPills.size(); i++) {
            headPills.get(i).setActive(i == headIndex);
        }
        fillSigil(stats, p);
        final boolean small = p.deck.size() < HexCampaign.MIN_DECK_SIZE;
        lblDeckCount.setText(small ? t("lblHexDeckBelowMin", String.valueOf(p.deck.size()), String.valueOf(HexCampaign.MIN_DECK_SIZE))
                : t("lblHexCardsCount", String.valueOf(p.deck.size())));
        lblDeckCount.setForeground(small ? HexTownStyle.BAD : MUTED);
        tabSide.set(String.valueOf(p.sideboard.size()), TAB_SIDE.equals(tab));
        tabRelics.set(p.relics.size() + "/" + SLOTS.length, TAB_RELICS.equals(tab));
        sidePages.show(sideCards, tab);
        for (final Pill pill : filterPills) {
            final String f = (String) pill.getClientProperty("filter");
            pill.setActive(f.endsWith(":") ? filter.startsWith(f) : filter.equals(f));
        }
        final String played = deckLabel(p, p.activeDeckIndex());
        deckPill.setText(played.length() > 22 ? played.substring(0, 21).trim() + "..." : played);
        deckPill.setToolTipText(played + " \u00B7 " + t("lblHexDeckMenuTip"));
        fillLists(p, stats, editable);
        fillRelics(p);
        fillNumbers(stats);
        fillAdvice(p, stats, editable);
        showPreview();
        if (!editable && message.isEmpty()) {
            lblMessage.setText(session.isFightRunning() ? t("lblHexNoChangesInFight")
                    : campaign().deckLocked() ? t("lblHexDeckLocked") : t("lblHexViewOnly", p.name));
            lblMessage.setForeground(MUTED);
        } else {
            lblMessage.setText(message.isEmpty() ? t("lblHexDeckHint") : message);
            lblMessage.setForeground(messageBad ? HexDeckParts.BAD : message.isEmpty() ? HexTownStyle.FAINT : palette.light());
        }
        host.revalidate();
        host.repaint();
    }

    private void fillSigil(final HexDeckStats stats, final HexPlayer p) {
        final List<Integer> colors = stats.deckColors();
        final List<Integer> mains = stats.mainColors();
        final List<Color> gems = new ArrayList<>();
        final List<Boolean> small = new ArrayList<>();
        for (final int c : colors) {
            gems.add(GEMS[c]);
            small.add(!mains.contains(c));
        }
        if (gems.isEmpty()) {
            gems.add(COLOURLESS_GEM);
            small.add(false);
        }
        sigil.set(gems, small);
        String words;
        if (mains.size() >= 3) {
            words = t("lblHexColoursMany" + mains.size());
        } else if (mains.isEmpty()) {
            words = t("lblHexColourless");
        } else {
            final List<String> names = new ArrayList<>();
            for (final int c : mains) {
                names.add(colourName(c));
            }
            words = String.join(" & ", names);
            for (final int c : colors) {
                if (!mains.contains(c)) {
                    words += " · " + t("lblHexSplash", colourName(c));
                }
            }
        }
        final String deckName = p.deckCount() > 1 ? " · " + deckLabel(p, p.activeDeckIndex()) : "";
        lblSubtitle.setText(caps(p.name + deckName + " · " + words + " · " + t("lblHexCardsCount", String.valueOf(p.deck.size()))));
    }

    /** One entry per card name with its copies, in the order of the list. */
    private static TreeMap<String, Integer> counts(final List<String> cards) {
        final TreeMap<String, Integer> counts = new TreeMap<>();
        for (final String card : cards) {
            counts.merge(card, 1, Integer::sum);
        }
        return counts;
    }

    private static int manaValue(final PaperCard card) {
        return card == null ? 99 : Math.max(0, card.getRules().getManaCost().getCMC());
    }

    private static Kind kind(final PaperCard card) {
        return card == null ? Kind.OTHER : HexCardGroups.kindOf(card.getRules());
    }

    /** The name of a head's deck (an older save's deck has none: the main deck). */
    private String deckLabel(final HexPlayer p, final int index) {
        final String name = p.deckName(index);
        return name == null ? t("lblHexDeckMain") : name;
    }

    /** Whether no land of the deck makes a colour of the card. */
    private static boolean unsupported(final PaperCard card, final HexDeckStats stats) {
        if (card == null || card.getRules().getType().isLand()) {
            return false;
        }
        final byte[] bits = { forge.card.MagicColor.WHITE, forge.card.MagicColor.BLUE, forge.card.MagicColor.BLACK,
                forge.card.MagicColor.RED, forge.card.MagicColor.GREEN };
        for (int i = 0; i < bits.length; i++) {
            if (card.getRules().getColor().hasAnyColor(bits[i]) && stats.sources[i] == 0) {
                return true;
            }
        }
        return false;
    }

    private void fillLists(final HexPlayer p, final HexDeckStats stats, final boolean editable) {
        final String query = search == null ? "" : search.getText().trim();
        final String shown = p.name + '|' + p.deck + '|' + p.sideboard + '|' + filter + '|' + editable + '|' + palette + '|' + query
                + '|' + p.forSale;
        if (shown.equals(listsShown)) {
            return;
        }
        listsShown = shown;
        rows.clear();
        rowNames.clear();
        final Comparator<Map.Entry<String, Integer>> byCost = Comparator
                .comparingInt((Map.Entry<String, Integer> e) -> manaValue(content.getCard(e.getKey())))
                .thenComparing(Map.Entry::getKey);

        // the deck, by kind
        pnlDeck.removeAll();
        final TreeMap<String, Integer> deck = counts(p.deck);
        for (final Kind group : Kind.values()) {
            final List<Map.Entry<String, Integer>> entries = new ArrayList<>();
            int copies = 0;
            for (final Map.Entry<String, Integer> e : deck.entrySet()) {
                if (group == kind(content.getCard(e.getKey()))) {
                    entries.add(e);
                    copies += e.getValue();
                }
            }
            if (entries.isEmpty()) {
                continue;
            }
            entries.sort(byCost);
            pnlDeck.add(new HexSidebarParts.Heading(t(group.labelKey()) + "   " + copies), "gaptop 8, gapbottom 2");
            for (final Map.Entry<String, Integer> e : entries) {
                final String name = e.getKey();
                final PaperCard card = content.getCard(name);
                addRow(pnlDeck, name, new CardRow(palette, true, card, name, e.getValue(), unsupported(card, stats), null, true, editable,
                        t("lblHexMoveToSide", name), t("lblHexNoSourceTip"), listener(name, true)));
            }
        }

        // the sideboard, the cards that suit the deck first; one kind of card under its heading
        pnlSide.removeAll();
        final Kind kindShown = filter.startsWith(KIND) ? Kind.valueOf(filter.substring(KIND.length())) : null;
        final List<Map.Entry<String, Integer>> side = new ArrayList<>();
        int copies = 0;
        for (final Map.Entry<String, Integer> e : counts(p.sideboard).entrySet()) {
            final PaperCard card = content.getCard(e.getKey());
            final boolean fits = card == null || stats.fits(card.getRules());
            if (("all".equals(filter) || ("fits".equals(filter) ? fits : kind(card) == kindShown))
                    && (query.isEmpty() || forge.gamemodes.hexcrawl.HexCardSearch.matches(card, query))) {
                side.add(e);
                copies += e.getValue();
            }
        }
        side.sort(Comparator.comparing((Map.Entry<String, Integer> e) -> {
            final PaperCard card = content.getCard(e.getKey());
            return card != null && !stats.fits(card.getRules());
        }).thenComparing(byCost));
        if (kindShown != null && !side.isEmpty()) {
            pnlSide.add(new HexSidebarParts.Heading(t(kindShown.labelKey()) + "   " + copies), "gaptop 8, gapbottom 2");
        }
        for (final Map.Entry<String, Integer> e : side) {
            final String name = e.getKey();
            final PaperCard card = content.getCard(name);
            final boolean fits = card == null || stats.fits(card.getRules());
            final CardRow row = new CardRow(palette, false, card, name, e.getValue(), false, t(fits ? "lblHexFits" : "lblHexOffColour"), fits,
                    editable, t("lblHexMoveToDeck", name), null, listener(name, false));
            if (p.forSale.contains(name)) {
                row.setSaleLabel(t("lblHexForSale"));
            }
            addRow(pnlSide, name, row);
        }
        if (side.isEmpty()) {
            pnlSide.add(label(t("lblHexNothingHere"), body(Font.PLAIN, 13f), HexTownStyle.FAINT), "gaptop 12");
        }
        pnlDeck.revalidate();
        pnlSide.revalidate();
        if (hovered == null || (!p.deck.contains(hovered) && !p.sideboard.contains(hovered))) {
            hovered = null;
            for (final String name : rowNames) {
                if (hovered == null && kind(content.getCard(name)) == Kind.CREATURE) {
                    hovered = name;
                }
            }
            if (hovered == null && !rowNames.isEmpty()) {
                hovered = rowNames.get(0);
            }
        }
    }

    private void addRow(final JPanel panel, final String name, final CardRow row) {
        rows.add(row);
        rowNames.add(name);
        panel.add(row, "h 34!");
    }

    private RowListener listener(final String name, final boolean toSideboard) {
        return new RowListener() {
            @Override
            public void hovered() {
                hovered = name;
                showPreview();
            }

            @Override
            public void move() {
                HexDeckDialog.this.move(name, toSideboard);
            }

            @Override
            public void open() {
                showCardBig(name);
            }

            @Override
            public void menu(final JComponent row, final int x, final int y) {
                if (!toSideboard) {
                    openSaleMenu(name, row, x, y); // only sideboard cards are marked for sale
                }
            }
        };
    }

    /** The card big, with its whole text beside it: a click on its row (not on the arrow) or on the preview. */
    private void showCardBig(final String name) {
        showCardBig(content.getCard(name));
    }

    /** The card (or token) large, with its text beside it, in a window of its own (nothing without a card). */
    static void showCardBig(final forge.item.IPaperCard card) {
        if (card == null) {
            return;
        }
        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        final int h = Math.max(320, Math.min(616, screen.height - 240));
        final int w = h * 5 / 7;
        final JPanel panel = transparent(new MigLayout("insets 0, gap 18", "[" + w + "!][380!, fill]", "[" + h + "!, fill]"));
        final forge.gui.CardPicturePanel picture = new forge.gui.CardPicturePanel();
        picture.setOpaque(false);
        picture.setItem(card);
        panel.add(picture, "w " + w + "!, h " + h + "!");
        final forge.gui.CardDetailPanel detail = new forge.gui.CardDetailPanel();
        detail.setCard(forge.game.card.CardView.getCardForUi(card));
        panel.add(detail);
        forge.toolbox.FOptionPane.showOptionDialog(null, card.getName(), null, panel,
                java.util.Arrays.asList(forge.util.Localizer.getInstance().getMessage("lblHexClose")), 0);
    }

    private void showPreview() {
        preview.setCard(hovered == null ? null : content.getCard(hovered));
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setSelected(rowNames.get(i).equals(hovered));
        }
    }

    // ------------------------------------------------------------------ menus

    /** A menu painted like the window, under its pill. */
    private JPopupMenu popup() {
        final JPopupMenu menu = new JPopupMenu();
        menu.setBackground(palette.mid());
        menu.setBorder(BorderFactory.createLineBorder(HexTownStyle.alpha(HexTownStyle.GOLD, .5)));
        return menu;
    }

    private JMenuItem menuItem(final JPopupMenu menu, final String text, final boolean chosen, final boolean enabled, final Runnable action) {
        final JMenuItem item = new JMenuItem(text);
        item.setFont(body(chosen ? Font.BOLD : Font.PLAIN, 13f));
        item.setOpaque(true);
        item.setBackground(palette.mid());
        item.setForeground(chosen ? HexTownStyle.GOLD : HexTownStyle.TEXT);
        item.setEnabled(enabled);
        item.addActionListener(e -> action.run());
        menu.add(item);
        return item;
    }

    /** A sideboard card's menu: marked for sale (every copy in the sideboard, sold together in the next town), or not. */
    private void openSaleMenu(final String name, final JComponent row, final int x, final int y) {
        final HexPlayer p = head();
        if (p == null || !mayEdit(p)) {
            return;
        }
        final boolean marked = p.forSale.contains(name);
        final JPopupMenu menu = popup();
        menuItem(menu, t(marked ? "lblHexUnmarkSale" : "lblHexMarkSale"), false, true, () -> {
            session.markForSale(p.name, name, !marked);
            // shown at once (a guest's mark reaches the host a moment later; the host's is set already)
            if (!marked && !p.forSale.contains(name)) {
                p.forSale.add(name);
            } else if (marked) {
                p.forSale.removeIf(name::equals);
            }
            setMessage(t(marked ? "lblHexUnmarkedSale" : "lblHexMarkedSale", name), false);
            fill();
        });
        menu.show(row, x, y);
    }

    /** The kinds of cards the sideboard can show (those it has are marked with their number). */
    private void openKindMenu(final Pill pill) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final java.util.EnumMap<Kind, Integer> have = new java.util.EnumMap<>(Kind.class);
        for (final String card : p.sideboard) {
            have.merge(kind(content.getCard(card)), 1, Integer::sum);
        }
        final JPopupMenu menu = popup();
        for (final Kind k : Kind.values()) {
            final int n = have.getOrDefault(k, 0);
            if (k == Kind.OTHER && n == 0) {
                continue;
            }
            menuItem(menu, t(k.labelKey()) + (n > 0 ? "   " + n : ""), filter.equals(KIND + k.name()), true, () -> {
                filter = KIND + k.name();
                fill();
            });
        }
        menu.show(pill, 0, pill.getHeight() + 4);
    }

    // ------------------------------------------------------------------ the head's decks

    /** Decks may be picked, made, renamed and thrown away outside a fight, in a dungeon too; only for the own head. */
    private boolean mayChangeDecks(final HexPlayer p) {
        return p != null && !session.isFightRunning() && session.mayActFor(session.getMyHead(), p.name);
    }

    private void openDeckMenu() {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final boolean may = mayChangeDecks(p);
        final JPopupMenu menu = popup();
        final int active = p.activeDeckIndex();
        for (int i = 0; i < p.deckCount(); i++) {
            final int index = i;
            final int size = p.deckSize(i);
            menuItem(menu, deckLabel(p, i) + "   " + t("lblHexCardsCount", String.valueOf(size)), i == active, may, () -> pickDeck(index));
        }
        menu.addSeparator();
        menuItem(menu, t("lblHexDeckNew") + "...", false, may && p.deckCount() < HexCampaign.MAX_DECKS, this::newDeck);
        menuItem(menu, t("lblHexDeckRename") + "...", false, may, this::renameDeck);
        menuItem(menu, t("lblHexDeckDelete") + "...", false, may && p.deckCount() > 1, this::deleteDeck);
        if (!may) {
            setMessage(session.isFightRunning() ? t("lblHexNoChangesInFight") : t("lblHexViewOnly", p.name), true);
            fill();
        }
        menu.show(deckPill, 0, deckPill.getHeight() + 6);
    }

    private void pickDeck(final int index) {
        final HexPlayer p = head();
        if (!mayChangeDecks(p) || index == p.activeDeckIndex()) {
            return;
        }
        final boolean small = p.deckSize(index) < HexCampaign.MIN_DECK_SIZE;
        session.selectDeck(p.name, index);
        setMessage(small ? t("lblHexDeckPlayingSmall", deckLabel(p, index), String.valueOf(HexCampaign.MIN_DECK_SIZE))
                : t("lblHexDeckPlaying", deckLabel(p, index)), small);
        fill();
    }

    private void newDeck() {
        final HexPlayer p = head();
        if (!mayChangeDecks(p)) {
            return;
        }
        final String name = forge.toolbox.FOptionPane.showInputDialog(t("lblHexDeckNewPrompt"), t("lblHexDeckNew"), null,
                t("lblHexDeckNumbered", String.valueOf(p.deckCount() + 1)));
        if (name == null || name.isBlank()) {
            return;
        }
        session.newDeck(p.name, name);
        setMessage(t("lblHexDeckCreated", name.trim()), false);
        fill();
    }

    private void renameDeck() {
        final HexPlayer p = head();
        if (!mayChangeDecks(p)) {
            return;
        }
        final int index = p.activeDeckIndex();
        final String name = forge.toolbox.FOptionPane.showInputDialog(t("lblHexDeckNamePrompt"), t("lblHexDeckRename"), null, deckLabel(p, index));
        if (name == null || name.isBlank()) {
            return;
        }
        session.renameDeck(p.name, index, name);
        fill();
    }

    private void deleteDeck() {
        final HexPlayer p = head();
        if (!mayChangeDecks(p) || p.deckCount() <= 1) {
            return;
        }
        final int index = p.activeDeckIndex();
        final String name = deckLabel(p, index);
        if (!forge.toolbox.FOptionPane.showConfirmDialog(t("lblHexDeckDeleteConfirm", name), t("lblHexDeckDelete"))) {
            return;
        }
        session.deleteDeck(p.name, index);
        setMessage(t("lblHexDeckDeleted", name), false);
        fill();
    }

    // ------------------------------------------------------------------ moving cards

    private void setMessage(final String text, final boolean bad) {
        message = text;
        messageBad = bad;
    }

    private void move(final String card, final boolean toSideboard) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        if (session.isFightRunning()) {
            setMessage(t("lblHexNoChangesInFight"), true);
        } else if (campaign().deckLocked()) {
            setMessage(t("lblHexDeckLocked"), true);
        } else if (!mayEdit(p)) {
            setMessage(t("lblHexViewOnly", p.name), true);
        } else if (toSideboard && !campaign().mayShrinkDeck(p)) {
            setMessage(t("lblHexDeckTooSmall", String.valueOf(HexCampaign.MIN_DECK_SIZE)), true);
        } else {
            session.moveCard(p.name, card, toSideboard);
            setMessage(t(toSideboard ? "lblHexMovedSide" : "lblHexMovedDeck", card), false);
        }
        fill();
    }

    /** The fix of a piece of advice: lands from the sideboard in first (the deck never drops below its minimum), then the others out. */
    private void applyFix(final Advice advice) {
        final HexPlayer p = head();
        if (p == null || !mayEdit(p) || !advice.hasFix()) {
            return;
        }
        for (int i = 0; i < advice.count; i++) {
            session.moveCard(p.name, advice.landIn, false);
        }
        if (advice.landOut != null && advice.kind != Advice.Kind.FEW_LANDS) {
            for (int i = 0; i < advice.count; i++) {
                session.moveCard(p.name, advice.landOut, true);
            }
            setMessage(t("lblHexSwapped", String.valueOf(advice.count), advice.landOut, advice.landIn), false);
        } else {
            setMessage(t("lblHexMovedDeck", advice.landIn), false);
        }
        fill();
    }

    // ------------------------------------------------------------------ relics

    private void fillRelics(final HexPlayer p) {
        final String shown = p.name + '|' + p.relics + '|' + p.trophies + '|' + mayEdit(p);
        if (shown.equals(relicsShown)) {
            return;
        }
        relicsShown = shown;
        int life = 0;
        int hand = 0;
        int inPlay = 0;
        int enemyLife = 0;
        pnlRelics.removeAll();
        for (final String slot : SLOTS) {
            HexRelic relic = null;
            for (final String name : p.relics) {
                final HexRelic r = content.getRelic(name);
                if (r != null && slot.equalsIgnoreCase(r.slot)) {
                    relic = r;
                }
            }
            // the pictures of what the relic puts into play, if it does: pointing at one shows it big
            final List<IPaperCard> pictures = relic == null ? new ArrayList<>() : content.relicPictures(relic, 2);
            final RelicBox box = new RelicBox(palette, relic != null, new MigLayout("insets 12 14 12 14, gap 14", "[44!][grow, fill][]", "[top]"));
            box.add(new Badge(HexTownStyle.slotGlyph(slot), 44, new Color(0x2a2416), relic != null ? GOLD_EDGE : new Color(0x4a4436), 2f,
                    relic != null ? GOLD_LIGHT : new Color(0x6f6a5f)), "w 44!, h 44!");
            final JPanel text = transparent(new MigLayout("insets 0, gap 0 3, wrap 1"));
            text.add(label(caps(t("lblHexSlot" + slot)), tracked(display(10.5f), 0.16f), HEADING));
            if (relic == null) {
                text.add(label(t("lblHexSlotEmpty"), body(Font.ITALIC, 13f), HexTownStyle.FAINT));
            } else {
                text.add(wrapped(relic.name, display(15.5f), TEXT_BRIGHT, relicTextW - 50 * pictures.size()));
                String effects = HexCrawlPanel.relicEffects(relic, campaign().cycle);
                if (relic.description != null && !relic.description.isEmpty()) {
                    effects += relic.description;
                }
                if (!effects.trim().isEmpty()) {
                    text.add(wrapped(effects, body(Font.PLAIN, 12.5f), new Color(0xd6d0c2), relicTextW - 50 * pictures.size()));
                }
                life += relic.life;
                hand += relic.hand;
                inPlay += relic.battlefield.size() + relic.randomPerCycle * campaign().cycle;
                enemyLife += relic.enemyLife;
            }
            box.add(text, "wmin 0");
            if (!pictures.isEmpty()) {
                final JPanel thumbs = transparent(new MigLayout("insets 0, gap 6"));
                for (final IPaperCard card : pictures) {
                    thumbs.add(HexTownStyle.thumbnail(card), "w 44!, h 61!");
                }
                box.add(thumbs);
            }
            pnlRelics.add(box);
        }
        if (!p.trophies.isEmpty()) {
            pnlRelics.add(buildTrophies(p), "gaptop 4");
        }
        pnlRelics.add(wrapped(t("lblHexRelicHint"), body(Font.PLAIN, 12f), HexTownStyle.FAINT, relicTextW + 58), "gaptop 2");
        final List<String> parts = new ArrayList<>();
        if (life != 0) {
            parts.add(t("lblHexSumLife", signed(life)));
        }
        if (hand != 0) {
            parts.add(t("lblHexSumHand", signed(hand)));
        }
        if (inPlay != 0) {
            parts.add(t("lblHexSumPlay", String.valueOf(inPlay)));
        }
        if (enemyLife != 0) {
            parts.add(t("lblHexSumEnemy", signed(enemyLife)));
        }
        relicSummary.removeAll();
        relicSummary.add(label(caps(t("lblHexEveryFight")), tracked(display(11f), 0.16f), HEADING));
        relicSummary.add(wrapped(parts.isEmpty() ? t("lblHexNoRelics") : String.join(" · ", parts), body(Font.PLAIN, 13f),
                new Color(0xece6d6), relicTextW + 58));
        pnlRelics.revalidate();
        relicSummary.revalidate();
    }

    private static String signed(final int n) {
        return n > 0 ? "+" + n : "−" + Math.abs(n);
    }

    /** The trophies of the bosses the head has beaten: the one worn is lit, a click wears another (or takes it off). */
    private JPanel buildTrophies(final HexPlayer p) {
        final JPanel box = new TintBox(palette, new MigLayout("insets 10 14 12 14, gap 6 6, wrap 1", "[grow, fill]"));
        box.add(label(caps(t("lblHexTrophies")), tracked(display(11f), 0.16f), HEADING));
        final boolean editable = mayEdit(p);
        final HexRelic worn = campaign().relicInSlot(p, HexCampaign.TROPHY_SLOT);
        for (final Map.Entry<String, Integer> e : p.trophies.entrySet()) {
            final String key = e.getKey(); // a boss's colour, or Arzakon's
            final HexRelic trophy = content.trophy(key, e.getValue());
            if (trophy == null) {
                continue;
            }
            final boolean on = worn != null && worn.name.equals(trophy.name);
            final GoldButton wear = new GoldButton(on ? t("lblHexTrophyWorn", trophy.name) : trophy.name,
                    on ? GoldButton.Kind.GOLD : GoldButton.Kind.OUTLINE, 12.5f);
            wear.setToolTipText(HexCrawlPanel.relicEffects(trophy, campaign().cycle).trim().replace("\n", " · "));
            wear.setEnabled(editable);
            wear.addActionListener(ev -> wearTrophy(p, on ? null : key, worn, on ? null : trophy));
            box.add(wear, "h 32!");
        }
        return box;
    }

    private void wearTrophy(final HexPlayer p, final String color, final HexRelic worn, final HexRelic trophy) {
        if (!mayEdit(p)) {
            return;
        }
        if (trophy != null && worn != null && worn.trophy == null && !forge.toolbox.FOptionPane.showConfirmDialog(
                t("lblHexTrophySellsRelic", trophy.name, worn.name, String.valueOf(content.relicSellPrice(worn.name))), p.name)) {
            return; // a relic bought for the slot would be sold to make room
        }
        session.wearTrophy(p.name, color);
        setMessage(trophy == null ? t("lblHexTrophyOff") : t("lblHexTrophyOn", trophy.name), false);
        fill();
    }

    // ------------------------------------------------------------------ numbers and advice

    private String decimal(final double value) {
        return String.format(Locale.ROOT, "%.2f", value).replace(".", t("lblHexDecimalPoint"));
    }

    private void fillNumbers(final HexDeckStats stats) {
        final int low = stats.recommendedLow();
        final int high = stats.recommendedHigh();
        final int min = HexCampaign.MIN_DECK_SIZE;
        tiles[0].set(t("lblHexTileCards"), String.valueOf(stats.cards),
                stats.cards > min ? t("lblHexOverMinimum", String.valueOf(stats.cards - min), String.valueOf(min)) : t("lblHexMinimumCards", String.valueOf(min)),
                stats.cards > min + 2 ? HexDeckParts.WARN : HexDeckParts.OK);
        tiles[1].set(t("lblHexTileLands"), String.valueOf(stats.lands), t("lblHexAdvisedLands", String.valueOf(low), String.valueOf(high)),
                stats.lands < low || stats.lands > high + 1 ? HexDeckParts.WARN : HexDeckParts.OK);
        tiles[2].set(t("lblHexTileCreatures"), String.valueOf(stats.creatures), t("lblHexMostDecks"),
                stats.creatures < 12 ? HexDeckParts.WARN : HexDeckParts.OK);
        tiles[3].set(t("lblHexTileAverage"), decimal(stats.averageManaValue()), t("lblHexSpellsOnly"),
                stats.averageManaValue() > 3.6 ? HexDeckParts.WARN : HexDeckParts.OK);

        final List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            if (stats.symbols[i] > 0 || stats.sources[i] > 0) {
                order.add(i);
            }
        }
        order.sort(Comparator.comparingInt((Integer i) -> -stats.symbols[i]).thenComparingInt(i -> -stats.sources[i]));
        final List<ColourRow> colourRows = new ArrayList<>();
        for (final int i : order) {
            final int wanted = stats.wantedSources(i);
            final boolean shortOf = stats.sources[i] < wanted - 1 || (stats.symbols[i] > 0 && stats.sources[i] == 0);
            final Color color = shortOf ? (stats.sources[i] == 0 ? HexDeckParts.BAD : HexDeckParts.WARN) : wanted > 0 ? HexDeckParts.OK : MUTED;
            colourRows.add(new ColourRow(GEMS[i], colourName(i), stats.share(i), stats.lands == 0 ? 0 : (double) stats.sources[i] / stats.lands,
                    t("lblHexSymbolsOn", String.valueOf(stats.symbols[i]), String.valueOf(stats.colors[i])),
                    wanted > 0 ? t("lblHexLandsNeed", String.valueOf(stats.sources[i]), String.valueOf(wanted))
                            : t("lblHexLandsNotNeeded", String.valueOf(stats.sources[i])), color));
        }
        bars.set(t("lblHexNoColours"), colourRows);
        chart.set(t("lblHexCurveTitle"), t("lblHexCurveCreatures"), t("lblHexCurveOther"), stats.curve, stats.curveCreatures);
    }

    private String adviceText(final Advice a, final HexDeckStats stats) {
        final int[] n = a.numbers;
        String text;
        switch (a.kind) {
            case NO_SOURCE:
            case FEW_SOURCES:
                text = a.kind == Advice.Kind.NO_SOURCE
                        ? t("lblHexAdviceNoSource", colourName(a.color), String.valueOf(n[0]))
                        : t("lblHexAdviceFewSources", colourName(a.color), String.valueOf(n[0]), String.valueOf(n[1]), String.valueOf(n[2]));
                if (!a.hasFix()) {
                    text += " " + t("lblHexAdviceBuy", HexColor.COLORS[a.color].getBasicLand(), String.valueOf(HexCampaign.BASIC_LAND_PRICE));
                }
                return text;
            case FEW_LANDS:
                return t("lblHexAdviceFewLands", String.valueOf(n[0]), decimal(stats.averageManaValue()), String.valueOf(n[1]), String.valueOf(n[2]));
            case MANY_LANDS:
                return t("lblHexAdviceManyLands", String.valueOf(n[0]), String.valueOf(n[1]), String.valueOf(n[2]));
            case FEW_CREATURES:
                text = t("lblHexAdviceFewCreatures", String.valueOf(n[0]));
                return n[1] > 0 ? text + " " + t("lblHexAdviceSpareCreatures", String.valueOf(n[1])) : text;
            case FEW_CHEAP:
                return t("lblHexAdviceFewCheap", String.valueOf(n[0]));
            case OVER_MINIMUM:
                return t("lblHexAdviceOverMinimum", String.valueOf(n[0]));
            default:
                return t("lblHexAdviceSolid");
        }
    }

    private void fillAdvice(final HexPlayer p, final HexDeckStats stats, final boolean editable) {
        final List<Advice> advice = stats.advice(p.deck, p.sideboard, content);
        final List<Advice> shownAdvice = advice.subList(0, Math.min(4, advice.size()));
        final StringBuilder key = new StringBuilder(p.name).append(editable);
        for (final Advice a : shownAdvice) {
            key.append('|').append(adviceText(a, stats)).append(a.landIn).append(a.count);
        }
        if (key.toString().equals(adviceShown)) {
            return;
        }
        adviceShown = key.toString();
        pnlAdvice.removeAll();
        for (final Advice a : shownAdvice) {
            final boolean fix = editable && a.hasFix();
            final JPanel row = transparent(new MigLayout("insets 0, gap 12 6, wrap 2", "[24!][grow, fill]"));
            row.add(new TipIcon(a.level), "w 24!, h 24!, aligny top, gaptop 2");
            row.add(wrapped(adviceText(a, stats), body(Font.PLAIN, 13f), new Color(0xe2dccd), adviceW), "wmin 0");
            if (fix) { // the fix under the text, where a long land name has room
                final String label = a.kind == Advice.Kind.FEW_LANDS ? t("lblHexAdviceAddLand", a.landIn)
                        : t("lblHexAdviceSwap", String.valueOf(a.count), a.landOut, a.landIn);
                final GoldButton button = new GoldButton(label, GoldButton.Kind.GOLD, 11.5f);
                button.addActionListener(e -> applyFix(a));
                row.add(button, "skip 1, h 34!, growx 0, alignx left");
            }
            pnlAdvice.add(row);
        }
        pnlAdvice.revalidate();
    }
}
