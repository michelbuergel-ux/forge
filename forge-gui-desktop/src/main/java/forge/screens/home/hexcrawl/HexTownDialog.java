package forge.screens.home.hexcrawl;

import static forge.screens.home.hexcrawl.HexTownStyle.BAD;
import static forge.screens.home.hexcrawl.HexTownStyle.GOLD;
import static forge.screens.home.hexcrawl.HexTownStyle.GOLD_EDGE;
import static forge.screens.home.hexcrawl.HexTownStyle.GOLD_LIGHT;
import static forge.screens.home.hexcrawl.HexTownStyle.HEADING;
import static forge.screens.home.hexcrawl.HexTownStyle.MUTED;
import static forge.screens.home.hexcrawl.HexTownStyle.PARCHMENT_INK;
import static forge.screens.home.hexcrawl.HexTownStyle.PARCHMENT_SOFT;
import static forge.screens.home.hexcrawl.HexTownStyle.REWARD;
import static forge.screens.home.hexcrawl.HexTownStyle.TEXT_BRIGHT;
import static forge.screens.home.hexcrawl.HexTownStyle.WANTED;
import static forge.screens.home.hexcrawl.HexTownStyle.body;
import static forge.screens.home.hexcrawl.HexTownStyle.caps;
import static forge.screens.home.hexcrawl.HexTownStyle.decorative;
import static forge.screens.home.hexcrawl.HexTownStyle.display;
import static forge.screens.home.hexcrawl.HexTownStyle.label;
import static forge.screens.home.hexcrawl.HexTownStyle.tracked;
import static forge.screens.home.hexcrawl.HexTownStyle.wrapped;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;

import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexColor;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexEncounter;
import forge.gamemodes.hexcrawl.HexMap;
import forge.gamemodes.hexcrawl.HexPlayer;
import forge.gamemodes.hexcrawl.HexPoi;
import forge.gamemodes.hexcrawl.HexQuest;
import forge.gamemodes.hexcrawl.HexRelic;
import forge.gamemodes.hexcrawl.HexSession;
import forge.gamemodes.hexcrawl.HexShopOffer;
import forge.gamemodes.hexcrawl.HexShopType;
import forge.gamemodes.hexcrawl.HexTheme;
import forge.gamemodes.hexcrawl.HexTile;
import forge.item.IPaperCard;
import forge.item.PaperCard;
import forge.screens.home.hexcrawl.HexTownStyle.Badge;
import forge.screens.home.hexcrawl.HexTownStyle.Banner;
import forge.screens.home.hexcrawl.HexTownStyle.CardFace;
import forge.screens.home.hexcrawl.HexTownStyle.CounterTile;
import forge.screens.home.hexcrawl.HexTownStyle.GildedPanel;
import forge.screens.home.hexcrawl.HexTownStyle.Glyph;
import forge.screens.home.hexcrawl.HexTownStyle.GoldButton;
import forge.screens.home.hexcrawl.HexTownStyle.GoldChip;
import forge.screens.home.hexcrawl.HexTownStyle.NavItem;
import forge.screens.home.hexcrawl.HexTownStyle.Notice;
import forge.screens.home.hexcrawl.HexTownStyle.Palette;
import forge.screens.home.hexcrawl.HexTownStyle.Pill;
import forge.screens.home.hexcrawl.HexTownStyle.PillTray;
import forge.screens.home.hexcrawl.HexTownStyle.ShadowLabel;
import forge.screens.home.hexcrawl.HexTownStyle.Shield;
import forge.screens.home.hexcrawl.HexTownStyle.ShopTile;
import forge.screens.home.hexcrawl.HexTownStyle.Sidebar;
import forge.screens.home.hexcrawl.HexTownStyle.ThemePill;
import forge.screens.home.hexcrawl.HexTownStyle.TileListener;
import forge.screens.home.hexcrawl.HexTownStyle.WindowPanel;
import forge.toolbox.FOptionPane;
import forge.toolbox.FScrollPane;
import forge.toolbox.FSpinner;
import forge.util.Localizer;
import forge.view.FDialog;
import net.miginfocom.swing.MigLayout;

/**
 * A town, in its own colours: a banner with the town's arms, the merchants and the rest of the town in a sidebar,
 * one shop per kind of card (the cards shown as pictures, with a big preview), a dealer in relics, the notice board
 * with tasks, and a counter where cards of the own deck and sideboard are sold or given to team mates.
 * Everybody trades for their own head; the host also looks after heads nobody plays.
 */
final class HexTownDialog {
    private static final String TAB_QUESTS = "QUESTS";
    private static final String TAB_SELL = "SELL";
    private static final String TAB_TRADE = "TRADE";
    private static final String TAB_PRACTICE = "PRACTICE";
    private static final String TAB_UPGRADES = "UPGRADES";
    private static final String PAGE_CARDS = "cards";
    private static final int SIDEBAR_W = 228;
    private static final int PREVIEW_W = 290;
    private static final int COLUMNS = 4;
    private static final int COUNTER_COLUMNS = 6;
    private static final int GAP = 18;

    private final Localizer loc = Localizer.getInstance();
    private final HexContent content = HexContent.get();
    private final HexSession session;
    private final List<String> heads = new ArrayList<>();
    private int headIndex;

    private Palette palette;
    private FDialog dialog;
    /** Width of the pages next to the sidebar, and of what sits in their columns. */
    private int pageW;
    private int tileW;
    private int counterW;
    private int relicW;
    private int questW;

    private final List<Pill> headPills = new ArrayList<>();
    /** The others: who is in the shops too, and who wants to move on. */
    private final JLabel lblParty = new JLabel(" ");
    /** Names what a vote is for (see HexCrawlPanel.describeVote). */
    private Function<String, String> voteNames = key -> "?";
    private GoldChip goldChip;
    private final JLabel lblMessage = new JLabel(" ");
    private final Map<String, NavItem> navItems = new LinkedHashMap<>();
    private final CardLayout pages = new CardLayout();
    private final JPanel body = new JPanel(pages);
    private String tab = HexShopType.CREATURE.name();

    // the sections of a shop: the town's theme, the random one and the two the head picked (HexCampaign.TAB_TOWN,
    // TAB_RANDOM, TAB_PICKED + slot); one chip each over the page jumps to it, lit while it is in view
    private static final int SECTIONS = HexCampaign.TAB_PICKED + HexCampaign.PICKED_THEMES;
    private final ThemePill[] themePills = new ThemePill[SECTIONS];
    private GoldButton btnRestock;
    /** The same on the relic dealer's page (restocking brings new relics too). */
    private GoldButton btnRelicRestock;
    /** The section the page shows at its top (its chip is lit). */
    private int sectionInView = HexCampaign.TAB_TOWN;
    /** A section to scroll to once the page is built again (after a theme was picked), or -1. */
    private int scrollToSection = -1;
    private final Map<Integer, JComponent> sectionHeads = new LinkedHashMap<>();
    private FScrollPane tilesScroll;
    /** A picked tab whose new theme a guest has asked for, until the host's answer arrives. */
    private int pendingPickTab = -1;

    // card shops
    private final JPanel pnlTiles = transparent(new MigLayout("insets 0 2 6 2, gap " + GAP + " 10, wrap " + COLUMNS, "", "[top]"));
    private final JPanel pnlBasics = transparent(new MigLayout("insets 0, gap 8, aligny center"));
    private String tilesShown = "";
    private final CardFace previewFace = new CardFace();
    private final JLabel lblPreviewInfo = label(" ", body(Font.PLAIN, 12f), MUTED);
    private GoldButton btnPreviewBuy;
    private HexShopType previewType;
    private int previewTab;

    /** Where bought cards go: the deck played or the sideboard (remembered while the program runs). */
    private static boolean buyToSideboard;
    private final List<Pill> buyIntoPills = new ArrayList<>();
    /** The deck the head plays (new cards go into it): a menu of its decks, shown when it has several. */
    private Pill deckPill;
    private JPanel deckRow;
    /** The last purchase, while it can still be undone (sold back at what it cost); null if none. */
    private record LastBuy(String head, String card, int price, boolean toSideboard) { }
    private LastBuy lastBuy;
    private GoldButton btnUndo;

    /** The search over all merchants and sections of the town; while it holds text the page shows what it finds. */
    private final HexTownStyle.SearchField search = new HexTownStyle.SearchField(Localizer.getInstance().getMessage("lblHexTownSearch"));
    private HexShopOffer previewOffer;

    // relic dealer
    private JPanel pnlRelics;
    private String relicsShown = "";

    // notice board
    private JPanel pnlQuests;
    private final JLabel lblQuestActive = label(" ", body(Font.PLAIN, 13f), MUTED);
    private final JLabel lblPracticeDeck = label(" ", body(Font.PLAIN, 14f), TEXT_BRIGHT);
    private final java.util.List<GoldButton> practiceButtons = new ArrayList<>();
    /** The practice game asked for when the window closed (whom against, for which head); null for none. */
    private forge.gamemodes.hexcrawl.HexPractice.Opponent practiceOpponent;
    private String practiceHead;
    private String questsShown = "";

    // selling cards
    private JPanel pnlSale;
    private String saleShown = "";

    /** Which cards the sell and trade pages show: all, the deck's or the sideboard's. */
    private static final String SOURCE_ALL = "all";
    private static final String SOURCE_DECK = "deck";
    private static final String SOURCE_SIDEBOARD = "sideboard";
    private String source = SOURCE_ALL;
    private final List<Pill> salePills = new ArrayList<>();
    /** The sell page's search and filters: name and rules text, colour, kind, rarity, mana value, and the decks that hold a card. */
    private final forge.gamemodes.hexcrawl.HexCardFilter saleFilter = new forge.gamemodes.hexcrawl.HexCardFilter();
    private static final String USE_ALL = "all";
    private static final String USE_NONE = "none";
    private static final String USE_SOME = "some";
    private String saleUse = USE_ALL;
    /** A page's row of filters: its search, how many cards it shows, the button that clears the filters. */
    private record FilterBar(HexTownStyle.SearchField search, JLabel count, Pill clear) { }
    /** The filters of the sell page and of the trade page: two bars, one choice (as the pills of all, deck, sideboard). */
    private FilterBar saleBar;
    private FilterBar tradeBar;
    private boolean syncingSearch;
    /** The filter pills of the sell page, each with whether it is on. */
    private final List<Map.Entry<Pill, java.util.function.BooleanSupplier>> saleToggles = new ArrayList<>();
    private final List<Pill> tradePills = new ArrayList<>();

    // trading with team mates
    private final PillTray mateTray = new PillTray();
    private final List<Pill> matePills = new ArrayList<>();
    private final List<String> mates = new ArrayList<>();
    private String mate;
    private final FSpinner spnGold = new FSpinner.Builder().minValue(1).maxValue(100000).initialValue(10).build();
    private JPanel pnlTrade;
    private String tradeShown = "";

    HexTownDialog(final HexSession session0) {
        session = session0;
        final String me = session.getMyHead();
        for (final HexPlayer p : campaign().players) {
            if (session.mayActFor(me, p.name)) {
                heads.add(p.name);
            }
        }
    }

    private String t(final String key, final Object... args) {
        return loc.getMessage(key, args);
    }

    /** How votes are named in the window. */
    HexTownDialog describingVotes(final Function<String, String> names) {
        voteNames = names;
        return this;
    }

    private HexCampaign campaign() {
        return session.getCampaign();
    }

    private HexPlayer head() {
        final HexCampaign c = campaign();
        return c == null || heads.isEmpty() ? null : c.player(heads.get(Math.min(headIndex, heads.size() - 1)));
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

    /** How wide the shop's scroll bar is (the skin's). */
    private static int scrollBarWidth() {
        return Math.max(12, scroller(new JPanel()).getVerticalScrollBar().getPreferredSize().width);
    }

    private static JLabel title(final String text) {
        return label(text, display(24f), TEXT_BRIGHT);
    }

    private static JLabel heading(final String text) {
        return label(caps(text), tracked(display(12f), 0.2f), HEADING);
    }

    /** The others: who is in the shops too, and who wants to move on (with the vote's clock). */
    private void fillParty() {
        final String me = session.getMyHead();
        final List<String> parts = new ArrayList<>();
        final List<String> shoppers = new ArrayList<>();
        for (final String name : session.getShopping()) {
            if (!name.equals(me)) {
                shoppers.add(name);
            }
        }
        if (!shoppers.isEmpty()) {
            parts.add(t("lblHexAlsoInShops", String.join(", ", shoppers)));
        }
        final Map<String, String> votes = session.getVotes();
        for (final Map.Entry<String, String> vote : votes.entrySet()) {
            if (!vote.getKey().equals(me)) { // one's own vote one knows
                parts.add(t("lblHexWantsToMove", vote.getKey(), voteNames.apply(vote.getValue())));
            }
        }
        String text = String.join("   \u00b7   ", parts);
        final int seconds = session.voteSecondsLeft(System.currentTimeMillis());
        if (!votes.isEmpty() && seconds >= 0) {
            text += "   " + t("lblHexTownVoteClock", String.valueOf(seconds));
        }
        lblParty.setText(text.isEmpty() ? " " : text);
        lblParty.setForeground(votes.isEmpty() ? GOLD_LIGHT : new Color(0xF0A040));
    }

    private void setMessage(final String text, final boolean bad) {
        lastBuy = null; // any other news: the last purchase is no longer undone from here
        if (btnUndo != null) {
            btnUndo.setVisible(false);
        }
        lblMessage.setText(text == null || text.isEmpty() ? " " : text);
        lblMessage.setForeground(bad ? BAD : palette.light());
    }

    /** Shows the town until it is closed. The given hook is told how to refresh the open window. */
    void show(final Consumer<Runnable> refreshHook) {
        if (heads.isEmpty() || campaign() == null || !campaign().inTown()) {
            return;
        }
        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        final int width = Math.min(1440, screen.width - 40); // as big as the deck window
        final int height = Math.min(920, screen.height - 40);
        dialog = new FDialog(true, false, "0");
        dialog.getTitleBar().setVisible(false);
        dialog.add(build(width, height), "w 100%!, h 100%!");
        dialog.setSize(width, height);

        refreshHook.accept(this::fill); // what others do arrives a moment later, with the next state from the host
        final javax.swing.Timer clock = new javax.swing.Timer(1000, e -> fillParty()); // the vote's clock runs down
        clock.start();
        final java.awt.KeyEventDispatcher keys = e -> e.getID() == java.awt.event.KeyEvent.KEY_PRESSED && dialog.isFocused() && onKey(e);
        java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keys);
        try {
            dialog.setVisible(true);
        } finally {
            java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keys);
            clock.stop();
            refreshHook.accept(null);
            dialog.dispose();
        }
    }

    /** The whole window, laid out for the given size and filled. */
    JPanel build(final int width, final int height) {
        if (!session.isGuest()) {
            campaign().shop(); // makes sure the shelves are filled; guests get them from the host
        }
        final HexTile town = campaign().tile();
        palette = HexTownStyle.palette(town.rainbow ? HexColor.COLORLESS : town.color);
        pageW = width - SIDEBAR_W - 2 * 24 - 16; // the page's padding and room for a scroll bar
        // the tiles' room: the page without its padding, the preview and its gap, the tiles' insets, the scroll bar
        final int tilesRoom = width - SIDEBAR_W - 4 - 2 * 24 - 20 - PREVIEW_W - 4 - scrollBarWidth() - 6;
        tileW = Math.max(100, Math.min(200, (tilesRoom - (COLUMNS - 1) * GAP) / COLUMNS));
        counterW = (pageW - scrollBarWidth() - (COUNTER_COLUMNS - 1) * 14) / COUNTER_COLUMNS; // the scroll bar beside the last column
        relicW = (pageW - 2 * GAP) / 3;
        questW = (pageW - GAP) / 2;

        final WindowPanel root = new WindowPanel(palette, new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[][grow, fill]"));
        root.add(buildBanner(town), "h " + (Banner.CLOTH + 10) + "!");
        final JPanel center = transparent(new MigLayout("insets 0 2 2 2, gap 0, fill", "[" + SIDEBAR_W + "!, fill][grow, fill]", "[grow, fill]"));
        center.add(buildSidebar());
        final JPanel main = transparent(new MigLayout("insets 6 24 10 24, gap 0, wrap 1, fill", "[grow, fill]", "[][grow, fill][]"));
        lblParty.setFont(body(Font.BOLD, 13f));
        lblParty.setForeground(GOLD_LIGHT);
        main.add(lblParty, "h 22!, gapbottom 4");
        body.setOpaque(false);
        body.add(buildCardsPage(height), PAGE_CARDS);
        body.add(buildRelicPage(), HexShopType.RELIC.name());
        body.add(buildQuestPage(), TAB_QUESTS);
        body.add(buildSellPage(), TAB_SELL);
        body.add(buildTradePage(), TAB_TRADE);
        body.add(buildPracticePage(), TAB_PRACTICE);
        body.add(buildUpgradesPage(), TAB_UPGRADES);
        main.add(body, "wmin 0, hmin 0");
        lblMessage.setFont(body(Font.PLAIN, 13f));
        final JPanel messageRow = transparent(new MigLayout("insets 0, gap 12, fillx, hidemode 3", "[grow, fill][]", "[26!]"));
        messageRow.add(lblMessage, "aligny center");
        btnUndo = new GoldButton(t("lblHexUndo"), GoldButton.Kind.OUTLINE, 11.5f);
        btnUndo.setToolTipText("[Ctrl+Z]");
        btnUndo.addActionListener(e -> undoLastBuy());
        btnUndo.setVisible(false);
        messageRow.add(btnUndo, "h 26!");
        main.add(messageRow, "gaptop 6");
        center.add(main, "wmin 0, hmin 0");
        root.add(center, "wmin 0, hmin 0");
        setMessage("", false);
        fill();
        return root;
    }

    // ------------------------------------------------------------------ banner and sidebar

    private JPanel buildBanner(final HexTile town) {
        final Banner banner = new Banner(palette, new MigLayout("insets 0 28 10 22, gap 18, aligny center", "[][]push[][][]", "[" + Banner.CLOTH + "!]"));
        banner.add(new Shield(palette, town.rainbow ? HexColor.COLORLESS : town.color), "w 46!, h 54!");
        final JPanel names = transparent(new MigLayout("insets 0, gap 2, wrap 1"));
        names.add(new ShadowLabel(town.name == null ? t("lblHexTown") : town.name, decorative(28f), TEXT_BRIGHT));
        final HexTheme theme = HexTheme.get(town.theme);
        String subtitle = t(town.rainbow ? "lblHexTownKindRainbow" : "lblHexTownKind" + town.color.getSymbol());
        if (theme != null) {
            subtitle = t("lblHexTownRenowned", subtitle, theme.getName());
        }
        names.add(label(caps(subtitle), tracked(display(13f), 0.15f), palette.light()));
        if (town.freed) {
            // the people the party freed sell cheaper for the rest of the cycle
            names.add(label(t("lblHexTownFreed", String.valueOf(HexCampaign.SIEGE_DISCOUNT_PERCENT)), body(Font.BOLD, 12f), GOLD_LIGHT));
        }
        banner.add(names);

        final PillTray tray = new PillTray();
        for (int i = 0; i < heads.size(); i++) {
            final int index = i;
            final Pill pill = new Pill(heads.get(i));
            pill.addActionListener(e -> selectHead(index));
            headPills.add(pill);
            tray.add(pill, "h 36!");
        }
        banner.add(tray);
        goldChip = new GoldChip(t("lblHexGoldWord"));
        banner.add(goldChip, "h 44!");
        final GoldButton close = new GoldButton("", GoldButton.Kind.OUTLINE, 13f).withGlyph(Glyph.CLOSE);
        close.setToolTipText(t("lblHexLeaveTown"));
        close.addActionListener(e -> dialog.setVisible(false));
        banner.add(close, "w 44!, h 44!");

        // the banner carries the window around
        final MouseAdapter drag = new MouseAdapter() {
            private Point start;
            private Point origin;

            @Override
            public void mousePressed(final MouseEvent e) {
                start = e.getLocationOnScreen();
                origin = dialog.getLocation();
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

    private void selectHead(final int index) {
        if (index != headIndex) {
            headIndex = index;
            previewOffer = null;
            setMessage("", false);
            fill();
        }
    }

    private JPanel buildSidebar() {
        final Sidebar side = new Sidebar(palette, new MigLayout("insets 14 12 14 12, gap 0, wrap 1, fillx", "[grow, fill]"));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(final javax.swing.event.DocumentEvent e) { onSearch(); }
            @Override public void removeUpdate(final javax.swing.event.DocumentEvent e) { onSearch(); }
            @Override public void changedUpdate(final javax.swing.event.DocumentEvent e) { onSearch(); }
        });
        search.setToolTipText(t("lblHexTownSearchHint") + "  [Ctrl+F]");
        side.add(search, "h 32!, gapbottom 14");
        side.add(heading(t("lblHexMerchants")), "gapleft 12, gapbottom 6");
        for (final HexShopType type : HexShopType.values()) {
            if (type != HexShopType.RELIC) {
                addNav(side, type.name(), t(type.getLabelKey()), palette.accent());
            }
        }
        side.add(heading(t("lblHexTheTown")), "gapleft 12, gaptop 12, gapbottom 6");
        addNav(side, HexShopType.RELIC.name(), t("lblHexRelicDealerNav"), GOLD);
        addNav(side, TAB_QUESTS, t("lblHexQuestOffers"), GOLD);
        addNav(side, TAB_SELL, t("lblHexTabSell"), GOLD);
        if (campaign().players.size() > 1) {
            addNav(side, TAB_TRADE, t("lblHexTabTrade"), GOLD);
        }
        addNav(side, TAB_PRACTICE, t("lblHexPractice"), GOLD);
        addNav(side, TAB_UPGRADES, t("lblHexUpgrades"), GOLD);
        // the keys: one line like a link; a click (or F1) shows the whole list
        final JLabel keys = label(t("lblHexTownKeysTitle") + "  [F1]", body(Font.PLAIN, 12f), HexTownStyle.FAINT);
        keys.setToolTipText(t("lblHexTownKeysClick"));
        keys.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        keys.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(final java.awt.event.MouseEvent e) {
                keys.setForeground(GOLD_LIGHT);
            }

            @Override
            public void mouseExited(final java.awt.event.MouseEvent e) {
                keys.setForeground(HexTownStyle.FAINT);
            }

            @Override
            public void mousePressed(final java.awt.event.MouseEvent e) {
                showKeys(keys);
            }
        });
        keysAnchor = keys;
        side.add(keys, "gaptop 14, gapleft 12");
        return side;
    }

    private void addNav(final JPanel side, final String key, final String text, final Color gem) {
        final NavItem item = new NavItem(text, palette, gem);
        final int shop = isShopKey(key) ? java.util.Arrays.asList(HexShopType.CARD_SHOPS).indexOf(HexShopType.valueOf(key)) : -1;
        final String keyName = shop >= 0 ? String.valueOf(shop + 1) : HexShopType.RELIC.name().equals(key) ? "8"
                : TAB_SELL.equals(key) ? "V" : TAB_QUESTS.equals(key) ? "Q" : null;
        if (keyName != null) {
            item.setToolTipText(text + "  [" + keyName + "]");
        }
        item.addActionListener(e -> {
            tab = key;
            setMessage("", false);
            clearSearch();
            fill();
        });
        navItems.put(key, item);
        side.add(item, "h 44!, gapbottom 4");
    }

    private static boolean isShopKey(final String key) {
        for (final HexShopType type : HexShopType.values()) {
            if (type.name().equals(key)) {
                return true;
            }
        }
        return false;
    }

    private String query() {
        return search.getText().trim();
    }

    private boolean searching() {
        return !query().isEmpty();
    }

    /** Empties the search field (and so the page shows the merchant chosen again). */
    private void clearSearch() {
        if (!search.getText().isEmpty()) {
            search.setText("");
        }
    }

    private void onSearch() {
        if (searching() && !isCardShop()) {
            tab = HexShopType.CREATURE.name(); // the search shows cards: away from the notice board or the counter
        }
        fill();
    }

    private boolean isCardShop() {
        return !TAB_QUESTS.equals(tab) && !TAB_SELL.equals(tab) && !TAB_TRADE.equals(tab) && !TAB_PRACTICE.equals(tab)
                && !TAB_UPGRADES.equals(tab) && !HexShopType.RELIC.name().equals(tab);
    }

    /** The offers of one shop of this town in one section (theme tab). Read only, so it is safe on a guest's copy too. */
    private List<HexShopOffer> offers(final HexShopType type, final int themeTab) {
        final List<HexShopOffer> result = new ArrayList<>();
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || p == null || c.tile().poi != HexPoi.TOWN) {
            return result;
        }
        final String tabKey = HexCampaign.tabKey(p.name, themeTab);
        final List<HexShopOffer> stock = c.shops.get(c.tile().key());
        if (stock != null) {
            for (final HexShopOffer o : stock) {
                if (o.shop == type && (type == HexShopType.RELIC ? HexCampaign.relicTabKey(p.name).equals(o.tab) : tabKey.equals(o.tab))) {
                    result.add(o);
                }
            }
        }
        return result;
    }

    private String navCount(final HexCampaign c, final String key) {
        if (TAB_SELL.equals(key) || TAB_TRADE.equals(key) || TAB_PRACTICE.equals(key) || TAB_UPGRADES.equals(key)) {
            return "";
        }
        if (TAB_QUESTS.equals(key)) {
            final List<HexQuest> offers = c.questOffers.get(c.tile().key());
            return String.valueOf(offers == null ? 0 : offers.size());
        }
        if (HexShopType.RELIC.name().equals(key)) {
            return String.valueOf(offers(HexShopType.RELIC, 0).size());
        }
        return ""; // a card shop: always a full page
    }

    // ------------------------------------------------------------------ theme tabs

    private JPanel buildThemeTabs() {
        final JPanel row = transparent(new MigLayout("insets 0, gap 8, aligny center", "", "[46!]"));
        for (int i = 0; i < themePills.length; i++) {
            final int tabIndex = i;
            final String kind = i == HexCampaign.TAB_TOWN ? t("lblHexThemeKindTown")
                    : i == HexCampaign.TAB_RANDOM ? t("lblHexThemeKindRandom") : t("lblHexThemeKindYours");
            final ThemePill pill = new ThemePill(kind, palette);
            pill.addActionListener(e -> onThemePill(tabIndex, pill));
            themePills[i] = pill;
            row.add(pill, "h 46!");
        }
        final PillTray importTray = new PillTray();
        importPill = new Pill(" ", true);
        importPill.setToolTipText(t("lblHexImportTip") + "  [I]");
        importPill.addActionListener(e -> openImportMenu());
        importTray.add(importPill, "h 34!");
        row.add(importTray, "pushx, alignx right");
        btnRestock = restockButton();
        row.add(btnRestock, "h 42!");
        return row;
    }

    /** Where the head's own tabs import from: a pill with a menu of the sources. */
    private Pill importPill;

    private String importLabel(final String source) {
        if (source == null) {
            return t("lblHexImportLocal");
        }
        if (HexCampaign.IMPORT_RAINBOW.equals(source)) {
            final HexTile town = campaign().rainbowTown();
            return town == null || town.name == null ? t("lblHexRainbowTown") : town.name;
        }
        return t(COLOR_KEYS[java.util.Arrays.asList(HexColor.COLORS).indexOf(HexColor.valueOf(source))]);
    }

    private static final String[] COLOR_KEYS = { "lblWhite", "lblBlue", "lblBlack", "lblRed", "lblGreen" };

    private void fillImport(final HexPlayer p) {
        if (importPill != null) {
            importPill.setText(t("lblHexImportFrom", importLabel(campaign().importSource(p))));
        }
    }

    private void openImportMenu() {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final boolean may = !session.isFightRunning() && campaign().mayChooseImport(p.name);
        final javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        menu.setBackground(palette.mid());
        menu.setBorder(BorderFactory.createLineBorder(HexTownStyle.alpha(GOLD, .5)));
        final String current = campaign().importSource(p);
        final List<String> sources = new ArrayList<>();
        sources.add(null);
        for (final HexColor c : HexColor.COLORS) {
            if (c != campaign().tile().color || campaign().tile().rainbow) {
                sources.add(c.name());
            }
        }
        if (campaign().importsOpen()) {
            sources.add(HexCampaign.IMPORT_RAINBOW); // only once it is free: no hint before
        }
        for (final String source : sources) {
            final boolean chosen = java.util.Objects.equals(source, current);
            final boolean owned = source == null || campaign().hasImportRoute(source);
            // a route not bought yet: shown, with where to buy it
            final javax.swing.JMenuItem item = new javax.swing.JMenuItem(owned ? importLabel(source)
                    : t("lblHexImportRouteLocked", importLabel(source)));
            item.setFont(body(chosen ? Font.BOLD : Font.PLAIN, 13f));
            item.setOpaque(true);
            item.setBackground(palette.mid());
            item.setForeground(chosen ? GOLD : HexTownStyle.TEXT);
            item.setEnabled(may && !chosen && owned);
            item.addActionListener(e -> {
                session.chooseImport(p.name, source);
                setMessage(t("lblHexImportChosen", importLabel(source)), false);
                fill();
            });
            menu.add(item);
        }
        // the route this town sells: bought once for the whole party
        final String forSale = campaign().importRouteForSale();
        if (forSale != null) {
            menu.addSeparator();
            final int price = campaign().importRoutePrice(forSale);
            final javax.swing.JMenuItem buy = new javax.swing.JMenuItem(t("lblHexImportRouteBuy", importLabel(forSale), String.format("%,d", price)));
            buy.setFont(body(Font.BOLD, 13f));
            buy.setOpaque(true);
            buy.setBackground(palette.mid());
            buy.setForeground(GOLD_LIGHT);
            buy.setEnabled(!session.isFightRunning() && p.gold >= price);
            if (p.gold < price) {
                buy.setToolTipText(t("lblHexNotEnoughGold"));
            }
            buy.addActionListener(e -> buyImportRoute(forSale));
            menu.add(buy);
        }
        menu.show(importPill, 0, importPill.getHeight() + 6);
    }

    /** "New goods": new shelves of the head's own in every shop and at the relic dealer, for gold. */
    private GoldButton restockButton() {
        final GoldButton button = new GoldButton(t("lblHexRestockShort"), GoldButton.Kind.OUTLINE, 13f).withGlyph(Glyph.RESTOCK);
        button.setSuffix(String.valueOf(campaign().townPrice(HexCampaign.RESTOCK_PRICE)));
        button.setToolTipText(t("lblHexRestockHint") + "  [N]");
        button.addActionListener(e -> onRestock());
        return button;
    }

    private void onThemePill(final int tabIndex, final ThemePill pill) {
        if (tabIndex >= HexCampaign.TAB_PICKED && (themeId(tabIndex) == null || pill.pressedArrow())) {
            openThemeMenu(tabIndex - HexCampaign.TAB_PICKED, pill);
        } else if (searching()) {
            scrollToSection = tabIndex; // back to the merchant's page, at this section
            clearSearch();
        } else {
            scrollTo(tabIndex);
        }
    }

    /** The themes a head may pick for one of its sections: grouped, with a search field, under what was clicked. */
    private void openThemeMenu(final int slot, final JComponent anchor) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        if (session.isFightRunning() || !campaign().mayPickTheme(p.name, slot)) {
            setMessage(t("lblHexThemeLocked"), true);
            return;
        }
        if (t("lblHexThemeLocked").equals(lblMessage.getText())) {
            setMessage("", false); // said of another section
        }
        final HexColor color = campaign().tile().color;
        new HexThemePicker(() -> palette, t("lblHexThemePickTitle", String.valueOf(slot + 1)), campaign().themeChoices(p.name), p.themes[slot],
                theme -> content.themeCardCount(color, theme), theme -> onThemePicked(slot, theme)).show(anchor);
    }

    /** A head pays for new shelves in every tab of the town (and new relics). */
    private void onRestock() {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        if (p.gold < campaign().townPrice(HexCampaign.RESTOCK_PRICE)) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else if (FOptionPane.showConfirmDialog(t("lblHexRestockConfirm", p.name, String.valueOf(campaign().townPrice(HexCampaign.RESTOCK_PRICE))), t("lblHexTown"))) {
            setMessage("", false);
            previewOffer = null;
            session.restock(p.name);
        }
        fill();
    }

    /** A theme tab's tooltip: what the theme collects (bold) above the tab's own hint. */
    static String themeTip(final HexTheme theme, final String hint) {
        final String about = theme == null ? null : theme.getDescription();
        if (about == null) {
            return hint;
        }
        final String head = "<b>" + escape(theme.getLabel()) + "</b><br>" + escape(about);
        return "<html><div style='width:320px'>" + head + (hint == null || hint.equals(theme.getLabel()) ? "" : "<br><i>" + escape(hint) + "</i>")
                + "</div></html>";
    }

    private static String escape(final String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** The theme of a tab: 0 the town's, 1 the random one, 2 and 3 the ones the head picked; null if none. */
    private String themeId(final int tabIndex) {
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || c.tile().poi != HexPoi.TOWN) {
            return null;
        }
        switch (tabIndex) {
            case 0: return c.tile().theme;
            case 1: return HexCampaign.ANY_CARDS;
            default: return p == null ? null : p.themes[tabIndex - 2];
        }
    }

    /** Scrolls the page so that the section starts at its top. */
    private void scrollTo(final int section) {
        final JComponent head = sectionHeads.get(section);
        if (head == null || tilesScroll == null) {
            return;
        }
        final int y = section == HexCampaign.TAB_TOWN ? 0 : head.getY();
        tilesScroll.getViewport().setViewPosition(new Point(0, Math.max(0, Math.min(y,
                pnlTiles.getHeight() - tilesScroll.getViewport().getHeight()))));
        sectionInView = section;
        fillThemes(head());
    }

    /** Where a section starts on the page (the first one at the very top). */
    private int sectionTop(final int section) {
        final JComponent head = sectionHeads.get(section);
        return head == null || section == HexCampaign.TAB_TOWN ? 0 : head.getY();
    }

    /** Scrolls the page to a section and so far down in it, but not past its end. */
    private void scrollInto(final int section, final int down) {
        if (tilesScroll == null || !sectionHeads.containsKey(section)) {
            return;
        }
        final int top = sectionTop(section);
        int end = pnlTiles.getHeight();
        for (final Map.Entry<Integer, JComponent> e : sectionHeads.entrySet()) {
            if (e.getKey() > section) {
                end = e.getValue().getY();
                break;
            }
        }
        final int y = top + Math.min(down, Math.max(0, end - top - 160)); // some of the section stays in sight
        tilesScroll.getViewport().setViewPosition(new Point(0, Math.max(0, Math.min(y,
                pnlTiles.getHeight() - tilesScroll.getViewport().getHeight()))));
        sectionInView = section;
        spySection();
        fillThemes(head());
    }

    /** Which section is at the top of the page: the last one whose heading has scrolled past the top. */
    private void spySection() {
        if (tilesScroll == null || sectionHeads.isEmpty()) {
            return;
        }
        final int top = tilesScroll.getViewport().getViewPosition().y + 40;
        final boolean atEnd = top - 40 + tilesScroll.getViewport().getHeight() >= pnlTiles.getHeight() - 2;
        int in = HexCampaign.TAB_TOWN;
        for (final Map.Entry<Integer, JComponent> e : sectionHeads.entrySet()) {
            if (e.getValue().getY() <= top) {
                in = e.getKey();
            }
        }
        if (atEnd && top > 40) { // scrolled to the end: the last section, even when it is too short to reach the top
            for (final Integer key : sectionHeads.keySet()) {
                in = key;
            }
        }
        if (in != sectionInView) {
            sectionInView = in;
            fillThemes(head());
        }
    }

    private void onThemePicked(final int slot, final HexTheme theme) {
        final HexPlayer p = head();
        if (p == null || theme == null) {
            return;
        }
        if (theme.id.equals(p.themes[slot])) {
            scrollTo(HexCampaign.TAB_PICKED + slot);
            return;
        }
        if (session.isFightRunning() || !campaign().mayPickTheme(p.name, slot)) {
            setMessage(t("lblHexThemeLocked"), true);
        } else {
            setMessage("", false);
            pendingPickTab = HexCampaign.TAB_PICKED + slot;
            scrollToSection = pendingPickTab;
            previewOffer = null;
            session.pickTheme(p.name, slot, theme.id);
        }
        fill();
    }

    private void fillThemes(final HexPlayer p) {
        if (p == null) {
            return;
        }
        final String[] ids = { themeId(0), themeId(1), themeId(2), themeId(3) };
        if (pendingPickTab >= 0 && pendingPickTab < ids.length && ids[pendingPickTab] != null) {
            pendingPickTab = -1;
        }
        for (int i = 0; i < themePills.length; i++) {
            if (i == HexCampaign.TAB_RANDOM) { // no theme: any cards of the town
                themePills[i].set(t("lblHexThemeAnyCards"), i == sectionInView && !searching(), false);
                themePills[i].setEnabled(true);
                themePills[i].setToolTipText(t("lblHexThemeAnyCardsHint"));
                continue;
            }
            final HexTheme theme = HexTheme.get(ids[i]);
            final boolean picked = i >= HexCampaign.TAB_PICKED;
            String text = theme == null ? (picked ? t("lblHexThemeChooseShort") : "–") : theme.getName();
            if (theme == null && i == pendingPickTab) {
                text = "…";
            }
            themePills[i].set(text, i == sectionInView && !searching(), picked);
            themePills[i].setEnabled(theme != null || picked);
            String tip;
            if (picked) {
                final boolean mayPick = !session.isFightRunning() && campaign().mayPickTheme(p.name, i - HexCampaign.TAB_PICKED);
                tip = mayPick ? t("lblHexThemePickHint") : t("lblHexThemeLocked");
            } else {
                tip = theme == null ? null : theme.getLabel();
            }
            themePills[i].setToolTipText(themeTip(theme, tip));
        }
        btnRestock.setEnabled(!session.isFightRunning());
        fillImport(p);
        if (btnRelicRestock != null) {
            btnRelicRestock.setEnabled(!session.isFightRunning());
        }
    }

    // ------------------------------------------------------------------ refresh

    private void fill() {
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || p == null) {
            return;
        }
        if (!c.inTown() && dialog != null && dialog.isVisible()) {
            dialog.setVisible(false); // the party moved on: the shops are behind it
            return;
        }
        fillParty();
        for (int i = 0; i < headPills.size(); i++) {
            headPills.get(i).setActive(i == headIndex);
        }
        goldChip.setAmount(p.gold);
        fillBuyInto();
        String purse = t("lblHexGoldAndCards", String.valueOf(p.gold), String.valueOf(p.deck.size()));
        if (!p.relics.isEmpty()) {
            purse += "  –  " + t("lblHexRelicsCarried", String.join(", ", p.relics));
        }
        goldChip.setToolTipText(purse);
        fillThemes(p);
        for (final Map.Entry<String, NavItem> e : navItems.entrySet()) {
            e.getValue().setActive(e.getKey().equals(tab));
            e.getValue().setCount(navCount(c, e.getKey()));
        }
        if (searching()) {
            for (final NavItem item : navItems.values()) {
                item.setActive(false);
            }
            fillSearch(query());
            pages.show(body, PAGE_CARDS);
        } else if (isCardShop()) {
            fillTiles(HexShopType.valueOf(tab));
            pages.show(body, PAGE_CARDS);
        } else {
            if (HexShopType.RELIC.name().equals(tab)) {
                fillRelics(p);
            } else if (TAB_QUESTS.equals(tab)) {
                fillQuests(c);
            } else if (TAB_TRADE.equals(tab)) {
                fillTrade(p);
            } else if (TAB_PRACTICE.equals(tab)) {
                fillPractice(p);
            } else if (TAB_UPGRADES.equals(tab)) {
                fillUpgrades(c, p);
            } else {
                fillDeck(p);
            }
            pages.show(body, tab);
        }
        body.revalidate();
        body.repaint();
    }

    // ------------------------------------------------------------------ card shops

    private JPanel buildCardsPage(final int height) {
        final JPanel page = transparent(new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[]14[grow, fill]"));
        page.add(buildThemeTabs(), "h 48!");
        final JPanel lower = transparent(new MigLayout("insets 0, gap 20, fill", "[grow, fill][" + PREVIEW_W + "!, fill]", "[grow]"));
        final JPanel left = transparent(new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[grow, fill][]"));
        tilesScroll = scroller(pnlTiles);
        tilesScroll.getViewport().addChangeListener(e -> spySection());
        left.add(tilesScroll, "wmin 0, hmin 0");
        pnlBasics.add(label(t("lblHexBasicLands"), body(Font.PLAIN, 13f), MUTED));
        for (final HexColor color : HexColor.COLORS) {
            final GoldButton b = new GoldButton(color.getBasicLand(), GoldButton.Kind.OUTLINE, 12f);
            b.setSuffix(String.valueOf(campaign().townPrice(HexCampaign.BASIC_LAND_PRICE)));
            b.addActionListener(e -> {
                final HexPlayer p = head();
                if (p != null && p.gold < campaign().townPrice(HexCampaign.BASIC_LAND_PRICE)) {
                    setMessage(t("lblHexNotEnoughGold"), true);
                } else if (p != null) {
                    setMessage(t("lblHexBoughtCard", p.name, color.getBasicLand(), String.valueOf(campaign().townPrice(HexCampaign.BASIC_LAND_PRICE))), false);
                    session.buyLand(p.name, color);
                }
                fill();
            });
            pnlBasics.add(b, "h 34!");
        }
        left.add(pnlBasics, "hidemode 3, gaptop 8");
        lower.add(left, "grow, wmin 0, hmin 0");
        final JPanel side = new JPanel(new java.awt.BorderLayout()); // the preview as high as it needs, at the top
        side.setOpaque(false);
        side.add(buildPreview(height), java.awt.BorderLayout.NORTH);
        lower.add(side, "growy");
        page.add(lower, "wmin 0, hmin 0");
        return page;
    }

    /** The big picture of the card pointed at, what it is, and the button to buy it. */
    private JPanel buildPreview(final int height) {
        final GildedPanel panel = new GildedPanel(palette, new MigLayout("insets 18 18 24 18, gap 0, wrap 1", "[grow, fill]"));
        // the card as big as the panel's width allows, unless the window is too low for it
        final int faceH = Math.min((int) Math.round((PREVIEW_W - 36) * 88 / 63.0), height - 94 - 16 - 30 - 62 - 140);
        final int faceW = (int) Math.round(faceH * 63 / 88.0);
        panel.add(previewFace, "w " + faceW + "!, h " + faceH + "!, alignx center");
        panel.add(lblPreviewInfo, "gaptop 12");
        btnPreviewBuy = new GoldButton(t("lblHexBuy"), GoldButton.Kind.GOLD, 15f);
        btnPreviewBuy.setToolTipText(t("lblHexKeyBuyTip"));
        btnPreviewBuy.addActionListener(e -> {
            if (previewOffer != null) {
                buy(previewType, previewTab, previewOffer);
            }
        });
        panel.add(btnPreviewBuy, "h 48!, gaptop 12");
        final JPanel into = transparent(new MigLayout("insets 0, gap 10, aligny center", "[][]", "[36!]"));
        into.add(label(t("lblHexBuyInto"), body(Font.PLAIN, 13f), MUTED));
        final PillTray tray = new PillTray();
        for (final boolean side : new boolean[] { false, true }) {
            final Pill pill = new Pill(t(side ? "lblHexBuyIntoSide" : "lblHexBuyIntoDeck"));
            pill.addActionListener(e -> {
                buyToSideboard = side;
                fillBuyInto();
            });
            buyIntoPills.add(pill);
            tray.add(pill, "h 28!");
        }
        into.add(tray);
        panel.add(into, "gaptop 10, alignx center");
        deckRow = transparent(new MigLayout("insets 0, gap 10, aligny center, hidemode 3", "[][]", "[36!]"));
        deckRow.add(label(t("lblHexShopDeck"), body(Font.PLAIN, 13f), MUTED));
        final PillTray deckTray = new PillTray();
        deckPill = new Pill(" ", true);
        deckPill.setToolTipText(t("lblHexShopDeckTip"));
        deckPill.addActionListener(e -> openDeckMenu());
        deckTray.add(deckPill, "h 28!");
        deckRow.add(deckTray);
        panel.add(deckRow, "gaptop 4, alignx center, hidemode 3");
        fillBuyInto();
        return panel;
    }

    private void fillBuyInto() {
        for (int i = 0; i < buyIntoPills.size(); i++) {
            buyIntoPills.get(i).setActive((i == 1) == buyToSideboard);
        }
        final HexPlayer p = head();
        if (deckRow != null) {
            deckRow.setVisible(p != null && p.deckCount() > 1);
            if (p != null) {
                final String name = deckLabel(p, p.activeDeckIndex());
                deckPill.setText(name.length() > 22 ? name.substring(0, 21).trim() + "..." : name);
            }
        }
    }

    private String deckLabel(final HexPlayer p, final int index) {
        final String name = p.deckName(index);
        return name == null ? t("lblHexDeckMain") : name;
    }

    /** The head's decks: the one picked is played from now on (the cards change hands between deck and sideboard). */
    private void openDeckMenu() {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final boolean may = !session.isFightRunning() && session.mayActFor(session.getMyHead(), p.name);
        final javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        menu.setBackground(palette.mid());
        menu.setBorder(BorderFactory.createLineBorder(HexTownStyle.alpha(GOLD, .5)));
        final int active = p.activeDeckIndex();
        for (int i = 0; i < p.deckCount(); i++) {
            final int index = i;
            final javax.swing.JMenuItem item = new javax.swing.JMenuItem(deckLabel(p, i) + "   "
                    + t("lblHexCardsCount", String.valueOf(p.deckSize(i))));
            item.setFont(body(i == active ? Font.BOLD : Font.PLAIN, 13f));
            item.setOpaque(true);
            item.setBackground(palette.mid());
            item.setForeground(i == active ? GOLD : HexTownStyle.TEXT);
            item.setEnabled(may);
            item.addActionListener(e -> pickDeck(index));
            menu.add(item);
        }
        menu.show(deckPill, 0, deckPill.getHeight() + 6);
    }

    private void pickDeck(final int index) {
        final HexPlayer p = head();
        if (p == null || index == p.activeDeckIndex()) {
            return;
        }
        final boolean small = p.deckSize(index) < HexCampaign.MIN_DECK_SIZE;
        session.selectDeck(p.name, index);
        setMessage(small ? t("lblHexDeckPlayingSmall", deckLabel(p, index), String.valueOf(HexCampaign.MIN_DECK_SIZE))
                : t("lblHexDeckPlaying", deckLabel(p, index)), small);
        fill();
    }

    /** The name of a section: its kind (the town's, any cards, yours) and its theme. */
    private String sectionTitle(final int section) {
        if (section == HexCampaign.TAB_RANDOM) {
            return t("lblHexThemeKindRandom") + " · " + t("lblHexThemeAnyCards");
        }
        final HexTheme theme = HexTheme.get(themeId(section));
        final String kind = t(section == HexCampaign.TAB_TOWN ? "lblHexThemeKindTown" : "lblHexThemeKindYours");
        if (theme == null) {
            return kind + " · " + (section == pendingPickTab ? "…" : t("lblHexThemeChooseShort"));
        }
        return kind + " · " + theme.getName();
    }

    /** The heading of a section; a section of the head's own has a button to pick (another) theme. */
    private JComponent sectionHead(final int section) {
        final JPanel row = transparent(new MigLayout("insets 0, gap 12, fillx", "[grow, fill][]", "[30!]"));
        row.add(new HexSidebarParts.Heading(sectionTitle(section)), "aligny center");
        if (section >= HexCampaign.TAB_PICKED) {
            final int slot = section - HexCampaign.TAB_PICKED;
            final boolean has = themeId(section) != null;
            final HexPlayer p = head();
            final boolean mayPick = p != null && !session.isFightRunning() && campaign().mayPickTheme(p.name, slot);
            final GoldButton change = new GoldButton(t(!mayPick ? "lblHexThemeLockedShort" : has ? "lblHexThemeChange" : "lblHexThemeChooseShort"),
                    GoldButton.Kind.OUTLINE, 11.5f);
            if (!mayPick) { // locked until the next fight: a padlock, and no click
                change.withGlyph(HexTownStyle.Glyph.LOCK);
                change.setEnabled(false);
            }
            change.setToolTipText(mayPick ? t("lblHexThemePickHint") : t("lblHexThemeLocked"));
            change.addActionListener(e -> openThemeMenu(slot, change));
            row.add(change, "h 28!");
        }
        return row;
    }

    /**
     * The page of one shop: every section under its heading, one after the other (the town's theme, any cards, the
     * head's two themes). Pointing at a card shows it big, a click buys it; a tile shows the price and the copies owned.
     */
    private void fillTiles(final HexShopType type) {
        pnlBasics.setVisible(type == HexShopType.LAND);
        final HexPlayer buyer = head();
        final List<List<HexShopOffer>> sections = new ArrayList<>();
        final StringBuilder shown = new StringBuilder(type.name()).append('/').append(buyer.name).append('/').append(buyer.gold)
                .append('/').append(buyer.deck.size()).append('/').append(buyer.sideboard.size()).append('/').append(pendingPickTab)
                .append('/').append(session.isFightRunning());
        for (int section = 0; section < SECTIONS; section++) {
            final List<HexShopOffer> list = offers(type, section);
            sections.add(list);
            shown.append('#').append(themeId(section));
            if (section >= HexCampaign.TAB_PICKED) {
                shown.append('/').append(campaign().mayPickTheme(buyer.name, section - HexCampaign.TAB_PICKED));
            }
            for (final HexShopOffer o : list) {
                shown.append('|').append(o.card).append('=').append(price(buyer, o));
            }
        }
        // the card shown big: the one pointed at last, while it is still on offer; else the first one of the page
        HexShopOffer preview = null;
        int previewSection = 0;
        for (int section = 0; section < SECTIONS && preview == null; section++) {
            for (final HexShopOffer o : sections.get(section)) {
                if (previewOffer != null && type == previewType && section == previewTab && o.card.equals(previewOffer.card)) {
                    preview = o;
                    previewSection = section;
                }
            }
        }
        for (int section = 0; section < SECTIONS && preview == null; section++) {
            if (!sections.get(section).isEmpty()) {
                preview = sections.get(section).get(0);
                previewSection = section;
            }
        }
        showPreview(type, previewSection, preview);
        if (!shown.toString().equals(tilesShown)) {
            final boolean newShop = !tilesShown.startsWith(type.name() + "/");
            // another merchant: the same section, as far down in it as before (where the new one's section reaches)
            int keep = -1;
            int keepOffset = 0;
            if (newShop && !tilesShown.isEmpty() && !tilesShown.startsWith("?") && tilesScroll != null
                    && sectionHeads.containsKey(sectionInView)) {
                keep = sectionInView;
                keepOffset = Math.max(0, tilesScroll.getViewport().getViewPosition().y - sectionTop(sectionInView));
            }
            final int keepSection = keep;
            final int keepDown = keepOffset;
            tilesShown = shown.toString();
            pnlTiles.removeAll();
            tileOrder.clear();
            tileViews.clear();
            sectionHeads.clear();
            for (int section = 0; section < SECTIONS; section++) {
                final int tab = section;
                final JComponent head = sectionHead(section);
                sectionHeads.put(section, head);
                pnlTiles.add(head, (section == 0 ? "" : "newline, gaptop 18, ") + "span, growx, gapbottom 2");
                final List<HexShopOffer> list = sections.get(section);
                if (themeId(section) == null) {
                    // a section of the head's own without a theme yet: what it is for
                    pnlTiles.add(wrapped(t(section == pendingPickTab ? "lblHexThemeComing" : "lblHexThemeInvite"), body(Font.PLAIN, 14f), MUTED,
                            pageW - PREVIEW_W - 60), "span, gapleft 4");
                    continue;
                }
                if (list.isEmpty()) {
                    // a theme that sells only fitting cards may simply have none of this kind here
                    final HexTheme theme = HexTheme.get(themeId(section));
                    pnlTiles.add(label(t(theme != null && theme.isStrict() ? "lblHexNothingInTheme" : "lblHexNothingOnOffer"),
                            body(Font.PLAIN, 14f), MUTED), "span, gapleft 4");
                }
                for (final HexShopOffer o : list) {
                    addTile(buyer, type, tab, o);
                }
            }
            pnlTiles.revalidate();
            pnlTiles.repaint();
            final int target = scrollToSection;
            scrollToSection = -1;
            if (newShop || target >= 0) { // another shop starts at its top; a theme just picked is shown
                SwingUtilities.invokeLater(() -> {
                    if (tilesScroll != null) {
                        tilesScroll.validate(); // the page at its new height first
                    }
                    pnlTiles.validate();
                    if (target >= 0) {
                        scrollTo(target);
                    } else if (keepSection >= 0) {
                        scrollInto(keepSection, keepDown);
                    } else if (tilesScroll != null) {
                        tilesScroll.getViewport().setViewPosition(new Point(0, 0));
                    }
                });
            }
        }
    }

    /** One card on offer: its picture (pointing at it shows it big, a click buys it), its price and the copies in the deck. */
    /** The tiles of the page in the order they are shown (and their offers), for the arrow keys. */
    private final List<Found> tileOrder = new ArrayList<>();
    private final List<JComponent> tileViews = new ArrayList<>();

    /** The copies of the card the buyer has, in the deck and in the sideboard ("Deck ×2 · SB ×1"); null if none. */
    private String ownedCopies(final HexPlayer buyer, final String card) {
        final int inDeck = Collections.frequency(buyer.deck, card);
        final int inSideboard = Collections.frequency(buyer.sideboard, card);
        if (inDeck == 0 && inSideboard == 0) {
            return null;
        }
        final StringBuilder owned = new StringBuilder();
        if (inDeck > 0) {
            owned.append(t("lblHexOwnedInDeck", String.valueOf(inDeck)));
        }
        if (inSideboard > 0) {
            owned.append(owned.length() > 0 ? " · " : "").append(t("lblHexOwnedInSideboard", String.valueOf(inSideboard)));
        }
        return owned.toString();
    }

    private void addTile(final HexPlayer buyer, final HexShopType type, final int section, final HexShopOffer o) {
        final int price = price(buyer, o);
        final ShopTile tile = new ShopTile(content.getCard(o.card, o.theme), tileW, String.valueOf(price),
                ownedCopies(buyer, o.card), buyer.gold < price, new TileListener() {
                    @Override
                    public void hovered() {
                        showPreview(type, section, o);
                    }

                    @Override
                    public void clicked() {
                        buy(type, section, o);
                    }
                });
        pnlTiles.add(tile);
        tileOrder.add(new Found(type, section, o));
        tileViews.add(tile);
    }

    // ------------------------------------------------------------------ keys

    /** The keys of the town window; none while a text field has the focus or a menu is open (only Esc, Ctrl+F there). */
    /** The list of the town's keys, opened from the line at the foot of the side bar (or F1). */
    private HexKeysPopup keysPopup;
    private JComponent keysAnchor;

    private void showKeys(final JComponent anchor) {
        if (keysPopup != null && keysPopup.isOpen()) {
            keysPopup.close();
            return;
        }
        keysPopup = new HexKeysPopup(() -> palette, t("lblHexTownKeysTitle"), t("lblHexTownKeyTable"));
        keysPopup.show(anchor);
    }

    private boolean onKey(final java.awt.event.KeyEvent e) {
        final int code = e.getKeyCode();
        final boolean ctrl = e.isControlDown() || e.isMetaDown();
        if (javax.swing.MenuSelectionManager.defaultManager().getSelectedPath().length > 0) {
            return false; // a menu is open: its own keys
        }
        if (keysPopup != null && keysPopup.isOpen()) { // any key closes the list of keys
            keysPopup.close();
            return code == java.awt.event.KeyEvent.VK_ESCAPE || code == java.awt.event.KeyEvent.VK_F1;
        }
        if (code == java.awt.event.KeyEvent.VK_F1 && keysAnchor != null) {
            showKeys(keysAnchor);
            return true;
        }
        if (ctrl && code == java.awt.event.KeyEvent.VK_F) {
            final FilterBar bar = TAB_SELL.equals(tab) ? saleBar : TAB_TRADE.equals(tab) ? tradeBar : null;
            (bar != null ? bar.search() : search).requestFocusInWindow();
            return true;
        }
        for (final FilterBar bar : new FilterBar[] { saleBar, tradeBar }) {
            if (code == java.awt.event.KeyEvent.VK_ESCAPE && bar != null && bar.search().isFocusOwner() && !bar.search().getText().isEmpty()) {
                bar.search().setText(""); // Escape empties the page's search first
                return true;
            }
        }
        if (code == java.awt.event.KeyEvent.VK_ESCAPE) {
            if (searching()) {
                clearSearch();
            } else {
                dialog.setVisible(false);
            }
            return true;
        }
        if (java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent) {
            return false; // typing
        }
        if (e.isAltDown() || ctrl && code != java.awt.event.KeyEvent.VK_Z) {
            return false;
        }
        final HexShopType[] shops = HexShopType.CARD_SHOPS;
        if (code >= java.awt.event.KeyEvent.VK_1 && code < java.awt.event.KeyEvent.VK_1 + shops.length) {
            goTo(shops[code - java.awt.event.KeyEvent.VK_1].name());
            return true;
        }
        switch (code) {
            case java.awt.event.KeyEvent.VK_8:
                goTo(HexShopType.RELIC.name());
                return true;
            case java.awt.event.KeyEvent.VK_V:
                goTo(TAB_SELL);
                return true;
            case java.awt.event.KeyEvent.VK_Q:
                goTo(TAB_QUESTS);
                return true;
            case java.awt.event.KeyEvent.VK_N:
                if (btnRestock != null && btnRestock.isEnabled()) {
                    onRestock();
                }
                return true;
            case java.awt.event.KeyEvent.VK_ENTER:
                if (previewOffer != null && previewType != null && (isCardShop() || searching())) {
                    buy(previewType, previewTab, previewOffer);
                }
                return true;
            case java.awt.event.KeyEvent.VK_LEFT:
            case java.awt.event.KeyEvent.VK_RIGHT:
                stepPreview(code == java.awt.event.KeyEvent.VK_RIGHT ? 1 : -1);
                return true;
            case java.awt.event.KeyEvent.VK_Z:
                if (ctrl && btnUndo.isVisible()) {
                    undoLastBuy();
                }
                return ctrl;
            case java.awt.event.KeyEvent.VK_D:
            case java.awt.event.KeyEvent.VK_S:
                buyToSideboard = code == java.awt.event.KeyEvent.VK_S;
                fillBuyInto();
                setMessage(t(buyToSideboard ? "lblHexKeySideboard" : "lblHexKeyDeck"), false);
                return true;
            case java.awt.event.KeyEvent.VK_I:
                if (importPill != null && isCardShop()) {
                    openImportMenu();
                }
                return true;
            case java.awt.event.KeyEvent.VK_SLASH:
                search.requestFocusInWindow();
                return true;
            case java.awt.event.KeyEvent.VK_TAB:
                if (heads.size() > 1) {
                    selectHead(Math.floorMod(headIndex + (e.isShiftDown() ? -1 : 1), heads.size()));
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    /** To a merchant or a page of the town, as a click on its entry in the side bar. */
    private void goTo(final String key) {
        if (!navItems.containsKey(key)) {
            return;
        }
        tab = key;
        setMessage("", false);
        clearSearch();
        fill();
    }

    /** The preview to the next (or previous) card of the page, shown in view. */
    private void stepPreview(final int by) {
        if (tileOrder.isEmpty()) {
            return;
        }
        int at = -1;
        for (int i = 0; i < tileOrder.size(); i++) {
            if (tileOrder.get(i).offer() == previewOffer) {
                at = i;
            }
        }
        final int next = at < 0 ? 0 : Math.floorMod(at + by, tileOrder.size());
        final Found f = tileOrder.get(next);
        showPreview(f.type(), f.section(), f.offer());
        final JComponent view = tileViews.get(next);
        view.scrollRectToVisible(new Rectangle(0, 0, view.getWidth(), view.getHeight()));
    }

    /** One offer found by the search: where it is sold (merchant and section) and the offer. */
    private record Found(HexShopType type, int section, HexShopOffer offer) { }

    /**
     * What the search finds: every card of every merchant and section of this head's shelves that matches, under one
     * heading per merchant; a card sold in two sections once.
     */
    private void fillSearch(final String query) {
        pnlBasics.setVisible(false);
        final HexPlayer buyer = head();
        final Map<HexShopType, List<Found>> byShop = new LinkedHashMap<>();
        final java.util.Set<String> seen = new java.util.HashSet<>();
        final StringBuilder shown = new StringBuilder("?").append(query).append('/').append(buyer.name).append('/').append(buyer.gold)
                .append('/').append(buyer.deck.size()).append('/').append(buyer.sideboard.size());
        for (final HexShopType type : HexShopType.CARD_SHOPS) {
            for (int section = 0; section < SECTIONS; section++) {
                for (final HexShopOffer o : offers(type, section)) {
                    if (forge.gamemodes.hexcrawl.HexCardSearch.matches(content.getCard(o.card), query) && seen.add(type + "|" + o.card)) {
                        byShop.computeIfAbsent(type, k -> new ArrayList<>()).add(new Found(type, section, o));
                        shown.append('|').append(o.card).append('=').append(price(buyer, o));
                    }
                }
            }
        }
        // the card shown big: the one pointed at last, while the search still finds it; else the first one found
        Found preview = null;
        Found firstFound = null;
        for (final List<Found> list : byShop.values()) {
            for (final Found f : list) {
                firstFound = firstFound == null ? f : firstFound;
                if (previewOffer != null && f.type() == previewType && f.section() == previewTab && f.offer().card.equals(previewOffer.card)) {
                    preview = f;
                }
            }
        }
        preview = preview == null ? firstFound : preview;
        if (preview == null) {
            showPreview(null, 0, null);
        } else {
            showPreview(preview.type(), preview.section(), preview.offer());
        }
        if (shown.toString().equals(tilesShown)) {
            return;
        }
        final boolean newSearch = !tilesShown.startsWith("?");
        tilesShown = shown.toString();
        pnlTiles.removeAll();
        tileOrder.clear();
        tileViews.clear();
        sectionHeads.clear();
        boolean first = true;
        for (final Map.Entry<HexShopType, List<Found>> e : byShop.entrySet()) {
            pnlTiles.add(new HexSidebarParts.Heading(t(e.getKey().getLabelKey())), (first ? "" : "newline, gaptop 18, ") + "span, growx, h 30!, gapbottom 2");
            first = false;
            for (final Found f : e.getValue()) {
                addTile(buyer, f.type(), f.section(), f.offer());
            }
        }
        if (byShop.isEmpty()) {
            pnlTiles.add(label(t("lblHexTownSearchNone"), body(Font.PLAIN, 14f), MUTED), "span, gapleft 4");
        }
        pnlTiles.revalidate();
        pnlTiles.repaint();
        if (newSearch && tilesScroll != null) {
            SwingUtilities.invokeLater(() -> tilesScroll.getViewport().setViewPosition(new Point(0, 0)));
        }
    }

    private void showPreview(final HexShopType type, final int section, final HexShopOffer o) {
        previewType = type;
        previewTab = section;
        previewOffer = o;
        final HexPlayer p = head();
        if (o == null || p == null) {
            previewFace.setCard(null);
            lblPreviewInfo.setText(" ");
            btnPreviewBuy.setText(t("lblHexBuy"));
            btnPreviewBuy.setEnabled(false);
            return;
        }
        final PaperCard card = content.getCard(o.card, o.theme);
        previewFace.setCard(card);
        final int sideboard = Collections.frequency(p.sideboard, o.card);
        String info = t("lblHexPreviewInfo", rarityName(card), String.valueOf(Collections.frequency(p.deck, o.card)));
        if (sideboard > 0) {
            info += " · " + t("lblHexPreviewSideboard", String.valueOf(sideboard));
        }
        final int surcharge = o.shop == HexShopType.RELIC ? 0 : campaign().importSurcharge(o.card);
        if (surcharge > 0) {
            info += "  ·  " + t("lblHexImportPrice", String.valueOf(surcharge), String.valueOf(HexCampaign.IMPORT_PERCENT_PER_TOWN), String.valueOf(HexCampaign.IMPORT_PERCENT_PER_SIEGE));
        }
        lblPreviewInfo.setText(info);
        final int price = price(p, o);
        btnPreviewBuy.setText(t("lblHexBuyForGold", String.valueOf(price)));
        btnPreviewBuy.setEnabled(true);
        btnPreviewBuy.setDear(p.gold < price);
    }

    private String rarityName(final PaperCard card) {
        if (card == null || card.getRarity() == null) {
            return "";
        }
        switch (card.getRarity()) {
            case Common: case Uncommon: case Rare: case MythicRare: case Special: case BasicLand:
                return t("lblHexRarity" + card.getRarity().name());
            default:
                return card.getRarity().getLongName();
        }
    }

    private void buy(final HexShopType type, final int section, final HexShopOffer o) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final int price = price(p, o);
        if (p.gold < price) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else {
            setMessage(t(buyToSideboard ? "lblHexBoughtCardSide" : "lblHexBoughtCard", p.name, o.card, String.valueOf(price)), false);
            session.buy(p.name, type, section, o.card, buyToSideboard);
            lastBuy = new LastBuy(p.name, o.card, price, buyToSideboard);
            btnUndo.setVisible(true);
        }
        fill();
    }

    /** The last purchase sold back at what it cost (the campaign does that for cards bought during this visit). */
    private void undoLastBuy() {
        final LastBuy last = lastBuy;
        final HexPlayer p = last == null ? null : campaign().player(last.head());
        if (p == null) {
            return;
        }
        final boolean possible = last.toSideboard() ? p.sideboard.contains(last.card())
                : p.deck.contains(last.card()) && p.deck.size() > HexCampaign.MIN_DECK_SIZE;
        if (!possible) {
            setMessage(t("lblHexUndoFailed", last.card()), true);
        } else {
            session.sell(p.name, last.card(), last.toSideboard());
            setMessage(t("lblHexUndone", last.card(), String.valueOf(last.price())), false);
        }
        fill();
    }

    /** What the head pays for an offer (its discount perks included). */
    private int price(final HexPlayer p, final HexShopOffer o) {
        return p == null ? o.price : campaign().priceFor(p, o);
    }

    // ------------------------------------------------------------------ relics

    private JPanel buildRelicPage() {
        final JPanel page = transparent(new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[]14[grow, fill]"));
        final JPanel head = transparent(new MigLayout("insets 0, gap 8, aligny center", "[grow, fill][]"));
        head.add(title(t("lblHexRelicDealer")));
        btnRelicRestock = restockButton();
        head.add(btnRelicRestock, "h 42!");
        page.add(head);
        final String col = "[" + relicW + "!, fill]";
        pnlRelics = transparent(new MigLayout("insets 0 0 8 0, gap " + GAP, col + col + col, "[top]"));
        page.add(scroller(pnlRelics), "wmin 0, hmin 0");
        return page;
    }

    private String slotName(final String slot) {
        return t("lblHexSlot" + slot);
    }

    private void fillRelics(final HexPlayer p) {
        final List<HexShopOffer> offers = offers(HexShopType.RELIC, 0);
        final StringBuilder shown = new StringBuilder(p.name).append('/').append(p.gold).append('/').append(p.relics);
        for (final HexShopOffer o : offers) {
            shown.append('|').append(o.card).append('=').append(price(p, o));
        }
        if (shown.toString().equals(relicsShown)) {
            return;
        }
        relicsShown = shown.toString();
        pnlRelics.removeAll();
        int count = 0;
        for (final HexShopOffer o : offers) {
            final HexRelic relic = content.getRelic(o.card);
            if (relic != null) {
                pnlRelics.add(relicPanel(p, relic, o), "growy" + (++count % 3 == 0 ? ", wrap" : ""));
            }
        }
        if (count == 0) {
            pnlRelics.add(label(t("lblHexNothingOnOffer"), body(Font.PLAIN, 14f), MUTED), "span 3, wrap");
        } else if (count % 3 != 0) {
            pnlRelics.add(new JLabel(), "span, wrap, h 0!");
        }
        if (!p.relics.isEmpty()) {
            pnlRelics.add(heading(t("lblHexYourRelics")), "span 3, wrap, gaptop 10");
            count = 0;
            for (final String name : p.relics) {
                final HexRelic relic = content.getRelic(name);
                if (relic != null) {
                    pnlRelics.add(relicPanel(p, relic, null), "growy" + (++count % 3 == 0 ? ", wrap" : ""));
                }
            }
        }
        pnlRelics.revalidate();
        pnlRelics.repaint();
    }

    /** A relic in a gilded panel: its emblem, name and slot, what it does, and the button to buy or sell it. */
    private JPanel relicPanel(final HexPlayer p, final HexRelic relic, final HexShopOffer offer) {
        final HexRelic old = offer != null ? campaign().relicInSlot(p, relic.slot) : null;
        final GildedPanel panel = new GildedPanel(palette, new MigLayout("insets 20 20 24 20, gap 0, wrap 1, fill", "[grow, fill]",
                old != null ? "[][][grow, top][]" : "[][grow, top][]"));
        // the pictures of what the relic puts into play, if it does: pointing at one shows it big
        final List<IPaperCard> pictures = content.relicPictures(relic, 2);
        final JPanel top = transparent(new MigLayout("insets 0, gap 12, aligny center", "[52!][grow, fill][]"));
        top.add(new Badge(HexTownStyle.slotGlyph(relic.slot), 52, new Color(0x2a2416), GOLD_EDGE, 2f, GOLD_LIGHT), "w 52!, h 52!");
        final JPanel names = transparent(new MigLayout("insets 0, gap 2, wrap 1"));
        names.add(wrapped(relic.name, display(16f), TEXT_BRIGHT, relicW - 40 - 52 - 12 - 12 - 50 * pictures.size()));
        names.add(label(t("lblHexRelicSlot", slotName(relic.slot)), body(Font.PLAIN, 12f), MUTED));
        top.add(names, "wmin 0");
        if (!pictures.isEmpty()) {
            final JPanel thumbs = transparent(new MigLayout("insets 0, gap 6"));
            for (final IPaperCard card : pictures) {
                thumbs.add(HexTownStyle.thumbnail(card), "w 44!, h 61!");
            }
            top.add(thumbs);
        }
        panel.add(top);
        if (old != null) { // the head wears a relic in this slot already: buying swaps them (a trophy is only put away)
            panel.add(new HexTownStyle.NoteBox(old.trophy != null ? t("lblHexRelicPutsAwayTrophy", old.name)
                    : t("lblHexRelicReplaces", old.name, String.valueOf(content.relicSellPrice(old.name))),
                    HexDeckParts.WARN, relicW - 40), "gaptop 12, wmin 0");
        }

        final StringBuilder sb = new StringBuilder(HexCrawlPanel.relicEffects(relic, campaign().cycle));
        if (relic.description != null && !relic.description.isEmpty()) {
            sb.append(relic.description).append('\n');
        }
        panel.add(wrapped(sb.toString(), body(Font.PLAIN, 13f), new Color(0xd6d0c2), relicW - 40 - 8), "gaptop 12, wmin 0");

        final GoldButton button;
        if (offer != null) {
            final int price = price(p, offer);
            final int refund = old == null || old.trophy != null ? 0 : content.relicSellPrice(old.name);
            button = new GoldButton(t("lblHexBuyForGold", String.valueOf(price)), GoldButton.Kind.GOLD, 13f);
            button.setDear(p.gold + refund < price);
            button.addActionListener(e -> buyRelic(relic));
        } else if (relic.trophy != null) {
            // a boss's trophy is not for sale: it is put on and taken off in the deck window
            button = new GoldButton(t("lblHexTrophyNotForSale"), GoldButton.Kind.OUTLINE, 13f);
            button.setEnabled(false);
        } else {
            button = new GoldButton(t("lblHexSellFor", String.valueOf(content.relicSellPrice(relic.name))), GoldButton.Kind.OUTLINE, 13f);
            button.addActionListener(e -> {
                final HexPlayer seller = head();
                if (seller != null) {
                    setMessage(t("lblHexSoldCard", seller.name, relic.name, String.valueOf(content.relicSellPrice(relic.name))), false);
                    session.sellRelic(seller.name, relic.name);
                }
                fill();
            });
        }
        panel.add(button, "h 44!, gaptop 14");
        return panel;
    }

    private void buyRelic(final HexRelic relic) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final HexRelic old = campaign().relicInSlot(p, relic.slot);
        final int refund = old == null || old.trophy != null ? 0 : content.relicSellPrice(old.name);
        final int price = campaign().priceFor(p, relic.price);
        if (p.gold + refund < price) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else {
            setMessage(t("lblHexBoughtCard", p.name, relic.name, String.valueOf(price)), false);
            session.buy(p.name, HexShopType.RELIC, -1, relic.name);
        }
        fill();
    }

    // ------------------------------------------------------------------ tasks

    // ------------------------------------------------------------------ practice ground

    /** The practice game asked for when the window was closed for it, or null. */
    forge.gamemodes.hexcrawl.HexPractice.Opponent practiceOpponent() {
        return practiceOpponent;
    }

    /** The head that practises (with practiceOpponent()). */
    String practiceHead() {
        return practiceHead;
    }

    /** The practice ground: a game for fun against a training dummy or a sparring partner, while the others shop. */
    private JPanel buildPracticePage() {
        final JPanel page = transparent(new MigLayout("insets 0, gap 0, wrap 1, fillx", "[grow, fill]", "[]10[]6[]18[]18[]"));
        page.add(title(t("lblHexPractice")));
        page.add(wrapped(t("lblHexPracticeIntro"), body(Font.PLAIN, 15f), TEXT_BRIGHT, pageW - 20));
        page.add(lblPracticeDeck);
        final JPanel options = transparent(new MigLayout("insets 0, gap " + GAP, "[" + questW + "!, fill][" + questW + "!, fill]", "[top]"));
        options.add(practiceOption(forge.gamemodes.hexcrawl.HexPractice.Opponent.DUMMY, "lblHexPracticeDummy", "lblHexPracticeDummyText",
                String.valueOf(forge.gamemodes.hexcrawl.HexPractice.DUMMY_LIFE)), "growy");
        options.add(practiceOption(forge.gamemodes.hexcrawl.HexPractice.Opponent.SPARRING, "lblHexPracticeSparring", "lblHexPracticeSparringText",
                String.valueOf(forge.gamemodes.hexcrawl.HexPractice.LIFE)), "growy");
        page.add(options);
        page.add(wrapped(t("lblHexPracticeNote"), body(Font.PLAIN, 13f), MUTED, pageW - 20));
        return page;
    }

    private JComponent practiceOption(final forge.gamemodes.hexcrawl.HexPractice.Opponent opponent, final String nameKey, final String textKey,
            final String life) {
        final GildedPanel panel = new GildedPanel(palette, new MigLayout("insets 20 20 26 20, gap 0, wrap 1, fill", "[grow, fill]", "[]10[grow, top]14[]"));
        panel.add(label(t(nameKey), display(19f), TEXT_BRIGHT));
        panel.add(wrapped(t(textKey, life), body(Font.PLAIN, 14f), MUTED, questW - 44));
        final GoldButton start = new GoldButton(t("lblHexPracticeStart"), GoldButton.Kind.GOLD, 13f);
        start.addActionListener(e -> {
            final HexPlayer p = head();
            if (p == null || session.isFightRunning()) {
                return;
            }
            practiceOpponent = opponent;
            practiceHead = p.name;
            dialog.setVisible(false); // the game starts once the window is closed
        });
        practiceButtons.add(start);
        panel.add(start, "h 44!");
        return panel;
    }

    private void fillPractice(final HexPlayer p) {
        final String name = p.deckName(p.activeDeckIndex());
        lblPracticeDeck.setText(t("lblHexPracticeDeck", name == null ? t("lblHexDeckMain") : name, String.valueOf(p.deck.size())));
        final boolean may = !session.isFightRunning() && dialog != null;
        for (final GoldButton b : practiceButtons) {
            b.setEnabled(may);
        }
    }

    // ------------------------------------------------------------------ upgrades: bigger shelves, the import route, the tower

    private static final String[] ROMAN = { "", "I", "II", "III", "IV", "V" };
    private final JLabel lblUpgradeGold = label(" ", body(Font.PLAIN, 14f), TEXT_BRIGHT);
    private final JLabel lblShelvesNow = label(" ", display(17f), GOLD_LIGHT);
    private final JPanel shelvesStatus = transparent(new MigLayout("insets 0, gap 0, wrap 1", "[grow, fill]"));
    private GoldButton btnShelves;
    private final JLabel lblRouteNow = label(" ", display(17f), GOLD_LIGHT);
    private final JPanel routeStatus = transparent(new MigLayout("insets 0, gap 0, wrap 1", "[grow, fill]"));
    private GoldButton btnRoute;
    private final JLabel lblTowerPrice = label(" ", display(17f), GOLD_LIGHT);
    private final JPanel towerStatus = transparent(new MigLayout("insets 0, gap 0, wrap 1", "[grow, fill]"));
    private GoldButton btnTowerUnlock;
    private final JLabel lblWorkshopNow = label(" ", display(17f), GOLD_LIGHT);
    private final JPanel workshopStatus = transparent(new MigLayout("insets 0, gap 0, wrap 1", "[grow, fill]"));
    private GoldButton btnWorkshop;
    private final JLabel lblLanternNow = label(" ", display(17f), GOLD_LIGHT);
    private final JPanel lanternStatus = transparent(new MigLayout("insets 0, gap 0, wrap 1", "[grow, fill]"));
    private GoldButton btnLantern;

    /** A gilded box of the upgrades page: its name, a line in gold, what it says, and its button. */
    private GildedPanel upgradeBox(final String name, final JLabel now, final JPanel status, final GoldButton button) {
        final GildedPanel panel = new GildedPanel(palette, new MigLayout("insets 18 20 20 20, gap 0, wrap 1, fillx, hidemode 3",
                "[grow, fill]", "[]10[]8[]push[]"));
        panel.add(heading(name));
        panel.add(now);
        panel.add(status);
        panel.add(button, "h 44!, gaptop 16, growx 0, w 300!");
        return panel;
    }

    /** The upgrades: what the party buys once, for good: bigger shelves, the town's import route, the Tower of the Archivist. */
    private JPanel buildUpgradesPage() {
        final String col = "[" + questW + "!, fill]";
        final JPanel page = transparent(new MigLayout("insets 0 0 8 0, gap 0, wrap 2", col + GAP + col, "[]8[]6[]16[fill]" + GAP + "[]" + GAP + "[]" + GAP + "[]"));
        page.add(title(t("lblHexUpgrades")), "span 2");
        page.add(wrapped(t("lblHexUpgradesIntro"), body(Font.PLAIN, 15f), TEXT_BRIGHT, questW * 2 + GAP - 10), "span 2");
        page.add(lblUpgradeGold, "span 2");
        btnShelves = new GoldButton(" ", GoldButton.Kind.GOLD, 13f);
        btnShelves.addActionListener(e -> upgradeShelves());
        page.add(upgradeBox(t("lblHexShelves"), lblShelvesNow, shelvesStatus, btnShelves), "grow");
        btnRoute = new GoldButton(t("lblHexUpgradeRouteBuy"), GoldButton.Kind.GOLD, 13f);
        btnRoute.addActionListener(e -> {
            final String forSale = campaign() == null ? null : campaign().importRouteForSale();
            if (forSale != null) {
                buyImportRoute(forSale);
            }
        });
        page.add(upgradeBox(t("lblHexUpgradeRoute"), lblRouteNow, routeStatus, btnRoute), "grow");
        btnTowerUnlock = new GoldButton(t("lblHexTowerUnlock"), GoldButton.Kind.GOLD, 13f);
        btnTowerUnlock.addActionListener(e -> unlockTower());
        page.add(upgradeBox(t("lblHexTower"), lblTowerPrice, towerStatus, btnTowerUnlock), "span 2, growx");
        btnWorkshop = new GoldButton(" ", GoldButton.Kind.GOLD, 13f);
        btnWorkshop.addActionListener(e -> onWorkshop());
        page.add(upgradeBox(t("lblHexCustomThemes"), lblWorkshopNow, workshopStatus, btnWorkshop), "span 2, growx");
        btnLantern = new GoldButton(" ", GoldButton.Kind.GOLD, 13f);
        btnLantern.addActionListener(e -> buyLantern());
        page.add(upgradeBox(t("lblHexLanterns"), lblLanternNow, lanternStatus, btnLantern), "span 2, growx");
        final JPanel wrap = transparent(new MigLayout("insets 0, gap 0, fill", "[grow, fill]", "[grow, fill]"));
        wrap.add(scroller(page));
        return wrap;
    }

    private void fillUpgrades(final HexCampaign c, final HexPlayer p) {
        lblUpgradeGold.setText(t("lblHexTowerYourGold", p.name, String.format("%,d", p.gold)));
        final boolean may = !session.isFightRunning();
        final int width = questW - 44;
        final int wide = questW * 2 + GAP - 44;

        // bigger shelves, tier by tier
        shelvesStatus.removeAll();
        lblShelvesNow.setText(t("lblHexShelvesNow", String.valueOf(c.shelfSize())));
        for (int tier = 1; tier <= HexCampaign.SHELF_TIER_PRICES.length; tier++) {
            final boolean bought = tier <= c.shelfTier;
            final String line = t("lblHexShelvesTier", ROMAN[tier], String.valueOf(HexCampaign.SHELF_TIER_CARDS * tier),
                    String.valueOf(HexContent.CARDS_PER_SHOP + HexCampaign.SHELF_TIER_CARDS * tier),
                    String.format("%,d", HexCampaign.SHELF_TIER_PRICES[tier - 1])) + (bought ? " · " + t("lblHexShelvesTierBought") : "");
            shelvesStatus.add(wrapped(line, body(bought ? Font.BOLD : Font.PLAIN, 14f),
                    bought ? GOLD : tier == c.shelfTier + 1 ? TEXT_BRIGHT : MUTED, width), "gaptop 2");
        }
        if (c.shelvesFull()) {
            shelvesStatus.add(wrapped(t("lblHexShelvesFull"), body(Font.PLAIN, 14f), MUTED, width), "gaptop 8");
            btnShelves.setVisible(false);
        } else {
            btnShelves.setText(t("lblHexShelvesBuy", ROMAN[c.shelfTier + 1], String.format("%,d", c.shelfTierPrice())));
            btnShelves.setVisible(true);
            btnShelves.setEnabled(may && c.mayUpgradeShelves(p.name));
        }
        shelvesStatus.revalidate();

        // the import route this town sells, and those the party owns
        routeStatus.removeAll();
        final String forSale = c.importRouteForSale();
        if (forSale != null) {
            lblRouteNow.setText(t("lblHexUpgradeRouteForSale", importLabel(forSale), String.format("%,d", c.importRoutePrice(forSale))));
            routeStatus.add(wrapped(t("lblHexUpgradeRouteText"), body(Font.PLAIN, 14f), MUTED, width));
        } else {
            lblRouteNow.setText(t("lblHexUpgradeRouteNone"));
            routeStatus.add(wrapped(t("lblHexUpgradeRouteWhere"), body(Font.PLAIN, 14f), MUTED, width));
        }
        final List<String> owned = new ArrayList<>();
        for (final String route : c.importRoutes()) {
            owned.add(importLabel(route));
        }
        routeStatus.add(wrapped(owned.isEmpty() ? t("lblHexUpgradeRoutesOwnedNone") : t("lblHexUpgradeRoutesOwned", String.join(", ", owned)),
                body(Font.PLAIN, 14f), TEXT_BRIGHT, width), "gaptop 8");
        btnRoute.setVisible(forSale != null);
        btnRoute.setEnabled(may && forSale != null && p.gold >= c.importRoutePrice(forSale));
        routeStatus.revalidate();

        // the Tower of the Archivist
        towerStatus.removeAll();
        if (c.towerUnlocked) {
            lblTowerPrice.setText(t("lblHexTowerOpen"));
            towerStatus.add(wrapped(t("lblHexTowerOpenText"), body(Font.PLAIN, 14f), MUTED, wide));
            btnTowerUnlock.setVisible(false);
        } else {
            final int price = c.towerPrice();
            lblTowerPrice.setText(t("lblHexTowerPrice", String.format("%,d", price)));
            towerStatus.add(wrapped(t("lblHexTowerIntro", String.valueOf(HexCampaign.TOWER_CARD_FACTOR)), body(Font.PLAIN, 14f), TEXT_BRIGHT, wide));
            towerStatus.add(wrapped(t("lblHexTowerSeals", String.valueOf(c.towerSeals()), String.valueOf(HexCampaign.TOWER_MAX_SEALS),
                    String.valueOf(HexCampaign.TOWER_SEAL_PERCENT), String.valueOf(HexCampaign.TOWER_SEAL_PERCENT * c.towerSeals())),
                    body(Font.PLAIN, 14f), MUTED, wide), "gaptop 8");
            btnTowerUnlock.setVisible(true);
            btnTowerUnlock.setEnabled(may && c.mayUnlockTower(p.name));
        }
        towerStatus.revalidate();

        // the theme workshop: bought once, then every head makes a theme of its own
        workshopStatus.removeAll();
        if (c.customThemesUnlocked) {
            final HexTheme own = c.customTheme(p.name);
            lblWorkshopNow.setText(own == null ? t("lblHexCustomThemesNone", p.name) : t("lblHexCustomThemesYours", p.name, own.getLabel()));
            workshopStatus.add(wrapped(own == null ? t("lblHexCustomThemesHowTo") : t("lblHexCustomThemesSearch", own.getQuery()),
                    body(Font.PLAIN, 14f), own == null ? MUTED : TEXT_BRIGHT, wide));
            final HexColor color = c.inTown() ? c.tile().color : null;
            if (own != null && color != null) {
                final boolean here = c.themeChoices(p.name).contains(own);
                workshopStatus.add(wrapped(here ? t("lblHexCustomThemesHere") : t("lblHexCustomThemesNotHere", t("lblHexQueryColour_" + color.getSymbol())),
                        body(Font.PLAIN, 14f), MUTED, wide), "gaptop 8");
            }
            btnWorkshop.setText(t(own == null ? "lblHexCustomThemesMake" : "lblHexCustomThemesEdit"));
            btnWorkshop.setEnabled(may);
        } else {
            lblWorkshopNow.setText(t("lblHexCustomThemesPrice", String.format("%,d", HexCampaign.CUSTOM_THEMES_PRICE)));
            workshopStatus.add(wrapped(t("lblHexCustomThemesIntro"), body(Font.PLAIN, 14f), TEXT_BRIGHT, wide));
            btnWorkshop.setText(t("lblHexCustomThemesBuy"));
            btnWorkshop.setEnabled(may && c.mayUnlockCustomThemes(p.name));
        }
        workshopStatus.revalidate();

        // magic lanterns: the party sees a field further with each
        lanternStatus.removeAll();
        lblLanternNow.setText(t("lblHexLanternsNow", String.valueOf(c.sightRange())));
        lanternStatus.add(wrapped(t("lblHexLanternsIntro"), body(Font.PLAIN, 14f), TEXT_BRIGHT, wide), "gapbottom 6");
        for (int n = 1; n <= HexCampaign.LANTERN_PRICES.length; n++) {
            final boolean bought = n <= c.lanterns;
            final String line = t("lblHexLanternsTier", ROMAN[n], String.valueOf(HexCampaign.BASE_SIGHT + n),
                    String.format("%,d", HexCampaign.LANTERN_PRICES[n - 1])) + (bought ? " · " + t("lblHexShelvesTierBought") : "");
            lanternStatus.add(wrapped(line, body(bought ? Font.BOLD : Font.PLAIN, 14f),
                    bought ? GOLD : n == c.lanterns + 1 ? TEXT_BRIGHT : MUTED, wide), "gaptop 2");
        }
        if (c.lanternsFull()) {
            lanternStatus.add(wrapped(t("lblHexLanternsFull"), body(Font.PLAIN, 14f), MUTED, wide), "gaptop 8");
            btnLantern.setVisible(false);
        } else {
            btnLantern.setText(t("lblHexLanternsBuy", ROMAN[c.lanterns + 1], String.format("%,d", c.lanternPrice())));
            btnLantern.setVisible(true);
            btnLantern.setEnabled(may && c.mayBuyLantern(p.name));
        }
        lanternStatus.revalidate();
    }

    /** A head buys the next magic lantern for the party, after asking. */
    private void buyLantern() {
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || p == null || c.lanternsFull() || session.isFightRunning()) {
            return;
        }
        final String number = ROMAN[c.lanterns + 1];
        final int sight = c.sightRange() + 1;
        if (!c.mayBuyLantern(p.name)) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else if (FOptionPane.showConfirmDialog(t("lblHexLanternsConfirm", p.name, String.format("%,d", c.lanternPrice()), number,
                String.valueOf(sight)), t("lblHexLanterns"))) {
            session.buyLantern(p.name);
            setMessage(t("lblHexLanternsBought", String.valueOf(sight)), false);
        }
        fill();
    }

    /** The workshop's button: buys it for the party (after asking), or lets the head make or change its own theme. */
    private void onWorkshop() {
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || p == null || session.isFightRunning()) {
            return;
        }
        if (!c.customThemesUnlocked) {
            if (!c.mayUnlockCustomThemes(p.name)) {
                setMessage(t("lblHexNotEnoughGold"), true);
            } else if (FOptionPane.showConfirmDialog(t("lblHexCustomThemesConfirm", p.name, String.format("%,d", HexCampaign.CUSTOM_THEMES_PRICE)),
                    t("lblHexCustomThemes"))) {
                session.unlockCustomThemes(p.name);
                setMessage(t("lblHexCustomThemesBought"), false);
            }
        } else {
            final String id = new HexCustomThemeDialog(c.customTheme(p.name)).show();
            if (id != null) {
                session.setCustomTheme(p.name, id);
                setMessage(t("lblHexCustomThemesKept", HexTheme.get(id).getLabel()), false);
            }
        }
        fill();
    }

    private void upgradeShelves() {
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || p == null || c.shelvesFull()) {
            return;
        }
        final String tier = ROMAN[c.shelfTier + 1];
        final int cards = c.shelfSize() + HexCampaign.SHELF_TIER_CARDS;
        if (!c.mayUpgradeShelves(p.name)) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else if (FOptionPane.showConfirmDialog(t("lblHexShelvesConfirm", p.name, String.format("%,d", c.shelfTierPrice()), tier,
                String.valueOf(cards)), t("lblHexShelves"))) {
            session.upgradeShelves(p.name);
            setMessage(t("lblHexShelvesBought", tier, String.valueOf(cards)), false);
        }
        fill();
    }

    /** A head buys the town's import route for the party, after asking. */
    private void buyImportRoute(final String forSale) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final int price = campaign().importRoutePrice(forSale);
        if (p.gold < price) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else if (FOptionPane.showConfirmDialog(t("lblHexImportRouteConfirm", p.name, String.format("%,d", price), importLabel(forSale)),
                t("lblHexTown"))) {
            session.buyImportRoute(p.name);
            setMessage(t("lblHexImportRouteBought", importLabel(forSale)), false);
        }
        fill();
    }

    private void unlockTower() {
        final HexCampaign c = campaign();
        final HexPlayer p = head();
        if (c == null || p == null || c.towerUnlocked) {
            return;
        }
        if (!c.mayUnlockTower(p.name)) {
            setMessage(t("lblHexNotEnoughGold"), true);
        } else if (FOptionPane.showConfirmDialog(t("lblHexTowerConfirm", p.name, String.format("%,d", c.towerPrice())), t("lblHexTower"))) {
            setMessage(t("lblHexTowerUnlockedMessage"), false);
            session.unlockTower(p.name);
        }
        fill();
    }

    private JPanel buildQuestPage() {
        final JPanel page = transparent(new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[]14[grow, fill]"));
        final JPanel top = transparent(new MigLayout("insets 0, gap 16, aligny bottom"));
        top.add(title(t("lblHexNoticeBoard")));
        top.add(lblQuestActive, "gapbottom 4");
        page.add(top);
        final String col = "[" + questW + "!, fill]";
        pnlQuests = transparent(new MigLayout("insets 4 0 8 4, gap " + GAP, col + col, "[top]"));
        page.add(scroller(pnlQuests), "wmin 0, hmin 0");
        return page;
    }

    private String describe(final HexQuest quest) {
        final HexCampaign c = campaign();
        final int far = HexMap.distance(quest.q, quest.r, c.partyQ, c.partyR);
        final HexEncounter enc = content.questEncounter(quest);
        return t("lblHexQuestDetail", quest.enemyName, String.valueOf(c.enemyLife(enc)), t(quest.color.getLabelKey()),
                String.valueOf(far), String.valueOf(c.gold(quest.gold))) + "\n\n" + HexCrawlPanel.enemyExtras(c, enc, false).trim();
    }

    private void fillQuests(final HexCampaign c) {
        lblQuestActive.setText(t("lblHexQuestActive", String.valueOf(c.quests.size()), String.valueOf(HexCampaign.MAX_ACTIVE_QUESTS)));
        final List<HexQuest> offers = c.questOffers.get(c.tile().key());
        final StringBuilder shown = new StringBuilder().append(c.partyQ).append(',').append(c.partyR);
        if (offers != null) {
            for (final HexQuest quest : offers) {
                shown.append("|o").append(quest.id);
            }
        }
        for (final HexQuest quest : c.quests) {
            shown.append("|a").append(quest.id);
        }
        if (shown.toString().equals(questsShown)) {
            return;
        }
        questsShown = shown.toString();
        pnlQuests.removeAll();
        int count = 0;
        if (offers != null) {
            for (final HexQuest quest : offers) {
                pnlQuests.add(notice(c, quest, true), "growy" + (++count % 2 == 0 ? ", wrap" : ""));
            }
        }
        if (count == 0) {
            pnlQuests.add(label(t("lblHexNoQuests"), body(Font.PLAIN, 14f), MUTED), "span 2, wrap");
        } else if (count % 2 != 0) {
            pnlQuests.add(new JLabel(), "wrap, h 0!");
        }
        if (!c.quests.isEmpty()) {
            pnlQuests.add(heading(t("lblHexQuestActive", String.valueOf(c.quests.size()), String.valueOf(HexCampaign.MAX_ACTIVE_QUESTS))),
                    "span 2, wrap, gaptop 10");
            count = 0;
            for (final HexQuest quest : c.quests) {
                pnlQuests.add(notice(c, quest, false), "growy" + (++count % 2 == 0 ? ", wrap" : ""));
            }
        }
        pnlQuests.revalidate();
        pnlQuests.repaint();
    }

    /** A task on the notice board: who is wanted, where, and the bounty. */
    private JPanel notice(final HexCampaign c, final HexQuest quest, final boolean offer) {
        // the bounty and the button on the right, as wide as they need (the German label is long)
        final JLabel reward = label(t("lblHexGoldAmount", String.valueOf(c.gold(quest.gold))), display(19f), REWARD);
        final GoldButton take = new GoldButton(offer ? t("lblHexQuestAccept") : t("lblHexQuestTaken"), GoldButton.Kind.NOTICE, 12f);
        final int rightW = Math.max(reward.getPreferredSize().width, take.getPreferredSize().width);
        final Notice notice = new Notice(new MigLayout("insets 22 24 28 24, gap 14, aligny center", "[56!][grow, fill][" + rightW + "!, right]"));
        notice.add(new Badge(Glyph.BELL, 56, new Color(0x3a2a22), new Color(0x7a4a2a), 3f, new Color(0xe7b48f)), "w 56!, h 56!");
        final HexEncounter enc = content.questEncounter(quest);
        final int textW = questW - 48 - 56 - 28 - rightW - 8; // what is left for the text
        final JPanel text = transparent(new MigLayout("insets 0, gap 3, wrap 1"));
        text.add(label(caps(t(quest.archenemy ? "lblHexWantedArchenemy" : "lblHexWanted")), tracked(display(12f), 0.25f), WANTED));
        text.add(wrapped(quest.enemyName, display(19f), PARCHMENT_INK, textW));
        final int far = HexMap.distance(quest.q, quest.r, c.partyQ, c.partyR);
        text.add(wrapped(t("lblHexQuestWhere", t(quest.color.getLabelKey()), String.valueOf(far), String.valueOf(c.enemyLife(enc))),
                body(Font.PLAIN, 13f), PARCHMENT_SOFT, textW));
        // what the enemy starts with and the like; not its followers, every enemy has as many
        final String extras = HexCrawlPanel.enemyExtras(c, enc, false).trim();
        if (!extras.isEmpty()) {
            text.add(wrapped(extras, body(Font.PLAIN, 12f), PARCHMENT_SOFT, textW));
        }
        notice.add(text, "wmin 0");
        final JPanel right = transparent(new MigLayout("insets 0, gap 8, wrap 1", "[right]"));
        right.add(reward);
        if (offer) {
            take.addActionListener(e -> {
                if (campaign().quests.size() >= HexCampaign.MAX_ACTIVE_QUESTS) {
                    setMessage(t("lblHexQuestsFull", String.valueOf(HexCampaign.MAX_ACTIVE_QUESTS)), true);
                } else {
                    setMessage("", false);
                    session.acceptQuest(quest.id);
                }
                fill();
            });
        } else {
            take.setSpent(true);
            take.setCursor(Cursor.getDefaultCursor());
        }
        right.add(take, "h 40!, w " + take.getPreferredSize().width + "!");
        notice.add(right);
        notice.setToolTipText(html(describe(quest)));
        return notice;
    }

    private static String html(final String text) {
        return "<html>" + text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>") + "</html>";
    }

    // ------------------------------------------------------------------ selling cards

    /** Sells every card the head marked for sale in its deck window, at once. */
    private GoldButton btnSellMarked;

    private JPanel buildSellPage() {
        final JPanel page = transparent(new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]", "[]2[]12[]8[]8[]10[grow, fill]"));
        final JPanel top = transparent(new MigLayout("insets 0, gap 14, aligny center, fillx, hidemode 3", "[]push[][]"));
        top.add(title(t("lblHexTabSell")));
        btnSellMarked = new GoldButton(" ", GoldButton.Kind.GOLD, 13f);
        btnSellMarked.setToolTipText(t("lblHexSellMarkedTip"));
        btnSellMarked.addActionListener(e -> sellMarked());
        top.add(btnSellMarked, "h 38!, wmin pref");
        top.add(sourcePills(salePills), "wmin pref");
        page.add(top, "wmin 0");
        page.add(label(t("lblHexSellHint", String.valueOf(HexCampaign.MIN_DECK_SIZE)), body(Font.PLAIN, 13f), MUTED), "wmin 0");
        saleBar = filterBar(page);
        pnlSale = transparent(new MigLayout("insets 0 0 8 0, gap 14, wrap " + COUNTER_COLUMNS, "", "[top]"));
        page.add(scroller(pnlSale), "wmin 0, hmin 0");
        return page;
    }

    /** A pill of the sell page's filters: a click turns it on or off. */
    private Pill saleToggle(final String text, final java.util.function.BooleanSupplier on, final Runnable flip) {
        final Pill pill = new Pill(text);
        pill.addActionListener(e -> {
            flip.run();
            fill();
        });
        saleToggles.add(Map.entry(pill, on));
        return pill;
    }

    private static <T> void flip(final java.util.Set<T> set, final T value) {
        if (!set.remove(value)) {
            set.add(value);
        }
    }

    /**
     * The rows of filters over the counter: the search, the decks and the mana values; the colours and rarities; the kinds,
     * with how many cards are shown and the button that clears it all.
     */
    private FilterBar filterBar(final JPanel page) {
        final forge.gamemodes.hexcrawl.HexCardFilter f = saleFilter;
        final JPanel first = transparent(new MigLayout("insets 0, gap 12, aligny center"));
        final HexTownStyle.SearchField field = new HexTownStyle.SearchField(t("lblHexSaleSearch"));
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(final javax.swing.event.DocumentEvent e) {
                onFilterSearch(field);
            }

            @Override
            public void removeUpdate(final javax.swing.event.DocumentEvent e) {
                onFilterSearch(field);
            }

            @Override
            public void changedUpdate(final javax.swing.event.DocumentEvent e) {
                onFilterSearch(field);
            }
        });
        first.add(field, "w 260!, h 30!");
        final PillTray use = new PillTray();
        use.add(saleToggle(t("lblHexSaleUnused"), () -> USE_NONE.equals(saleUse), () -> saleUse = USE_NONE.equals(saleUse) ? USE_ALL : USE_NONE), "h 28!");
        use.add(saleToggle(t("lblHexSaleUsed"), () -> USE_SOME.equals(saleUse), () -> saleUse = USE_SOME.equals(saleUse) ? USE_ALL : USE_SOME), "h 28!");
        first.add(use);
        final JLabel manaLabel = label(t("lblHexArchivistManaValue"), body(Font.PLAIN, 13f), MUTED);
        manaLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 0, 4, 2)); // room for the descenders
        first.add(manaLabel, "w pref!, gapleft 6");
        final PillTray mana = new PillTray();
        for (int i = 0; i < forge.gamemodes.hexcrawl.HexCardFilter.MANA_VALUES.length; i++) {
            final int m = i;
            mana.add(saleToggle(forge.gamemodes.hexcrawl.HexCardFilter.MANA_VALUES[i], () -> f.manaValues.contains(m),
                    () -> flip(f.manaValues, m)), "h 28!");
        }
        first.add(mana);
        page.add(first, "wmin 0");

        final JPanel second = transparent(new MigLayout("insets 0, gap 12, aligny center"));
        final PillTray colours = new PillTray();
        for (int i = 0; i < 7; i++) {
            final int c = i;
            final String text = i < 5 ? t(COLOR_KEYS[i]) : t(i == 5 ? "lblHexArchivistColorless" : "lblHexArchivistMulti");
            colours.add(saleToggle(text, () -> f.colors.contains(c), () -> flip(f.colors, c)), "h 28!");
        }
        second.add(colours);
        final PillTray rarities = new PillTray();
        final forge.card.CardRarity[] rarityList = { forge.card.CardRarity.Common, forge.card.CardRarity.Uncommon,
            forge.card.CardRarity.Rare, forge.card.CardRarity.MythicRare };
        final String[] rarityKeys = { "C", "U", "R", "M" };
        for (int i = 0; i < rarityList.length; i++) {
            final forge.card.CardRarity r = rarityList[i];
            rarities.add(saleToggle(t("lblHexArchivistRarity_" + rarityKeys[i]), () -> f.rarities.contains(r), () -> flip(f.rarities, r)), "h 28!");
        }
        second.add(rarities);
        page.add(second, "wmin 0");

        final JPanel third = transparent(new MigLayout("insets 0, gap 12, aligny center, hidemode 3"));
        final PillTray kinds = new PillTray();
        for (final forge.gamemodes.hexcrawl.HexCardGroups.Kind k : new forge.gamemodes.hexcrawl.HexCardGroups.Kind[] {
                forge.gamemodes.hexcrawl.HexCardGroups.Kind.CREATURE, forge.gamemodes.hexcrawl.HexCardGroups.Kind.PLANESWALKER,
                forge.gamemodes.hexcrawl.HexCardGroups.Kind.INSTANT, forge.gamemodes.hexcrawl.HexCardGroups.Kind.SORCERY,
                forge.gamemodes.hexcrawl.HexCardGroups.Kind.ARTIFACT, forge.gamemodes.hexcrawl.HexCardGroups.Kind.ENCHANTMENT,
                forge.gamemodes.hexcrawl.HexCardGroups.Kind.LAND }) {
            kinds.add(saleToggle(t(k.labelKey()), () -> f.kinds.contains(k), () -> flip(f.kinds, k)), "h 28!");
        }
        third.add(kinds);
        final JLabel count = label(" ", body(Font.PLAIN, 13f), MUTED);
        third.add(count, "gapleft 6");
        final Pill clear = new Pill(t("lblHexSaleClear"));
        clear.addActionListener(e -> {
            f.clear();
            saleUse = USE_ALL;
            setFilterSearch("");
            fill();
        });
        third.add(clear, "h 28!");
        page.add(third, "wmin 0");
        return new FilterBar(field, count, clear);
    }

    /** Typed into one page's search: the filter searches for it, and the other page's field shows it too. */
    private void onFilterSearch(final HexTownStyle.SearchField field) {
        if (syncingSearch) {
            return;
        }
        saleFilter.query = field.getText();
        setFilterSearch(field.getText());
        fill();
    }

    private void setFilterSearch(final String text) {
        syncingSearch = true;
        try {
            for (final FilterBar bar : new FilterBar[] { saleBar, tradeBar }) {
                if (bar != null && !bar.search().getText().equals(text)) {
                    bar.search().setText(text);
                }
            }
        } finally {
            syncingSearch = false;
        }
        saleFilter.query = text;
    }

    /** A page's filter pills, count and clear button as the filter stands: all, or so many of all. */
    private void showFilterBar(final FilterBar bar, final int shown, final int all) {
        for (final Map.Entry<Pill, java.util.function.BooleanSupplier> e : saleToggles) {
            e.getKey().setActive(e.getValue().getAsBoolean());
        }
        final boolean filtered = !saleFilter.isEmpty() || !USE_ALL.equals(saleUse);
        bar.clear().setVisible(filtered);
        bar.count().setText(filtered ? t("lblHexSaleShown", String.valueOf(shown), String.valueOf(all))
                : t("lblHexSaleShownAll", String.valueOf(all)));
    }

    /** The line of a counter tile that says which decks hold the card, and its tooltip. */
    private void showDecks(final CounterTile tile, final HexPlayer p, final String card) {
        final List<String> holding = decksHolding(p, card);
        final String line = holding.isEmpty() ? t("lblHexSaleInNoDeck") : t("lblHexSaleInDecks", String.join(", ", holding));
        tile.withDecks(line, !holding.isEmpty());
        tile.setToolTipText(card + " – " + line);
    }

    /** The decks of the head that hold the card: their names, the one played first ("Main" for an older save's only deck). */
    private List<String> decksHolding(final HexPlayer p, final String card) {
        final List<String> names = new ArrayList<>();
        for (final int i : p.decksUsing(card)) {
            final String name = p.deckName(i);
            names.add(name == null ? t("lblHexDeckMain") : name);
        }
        return names;
    }

    /** One row of the counter: a card name and whether the copies are in the sideboard. */
    private record SaleRow(String card, boolean sideboard, int copies) { }

    private List<SaleRow> saleRows(final HexPlayer p) {
        final List<SaleRow> rows = new ArrayList<>();
        for (final boolean sideboard : new boolean[] { false, true }) {
            final TreeMap<String, Integer> counts = new TreeMap<>();
            for (final String card : sideboard ? p.sideboard : p.deck) {
                counts.merge(card, 1, Integer::sum);
            }
            for (final Map.Entry<String, Integer> e : counts.entrySet()) {
                rows.add(new SaleRow(e.getKey(), sideboard, e.getValue()));
            }
        }
        return rows;
    }

    /** The tray of pills that shows all cards, the deck's or the sideboard's (one per page, the choice is shared). */
    private PillTray sourcePills(final List<Pill> pills) {
        final PillTray tray = new PillTray();
        final String[][] choices = { { SOURCE_ALL, "lblHexFilterAll" }, { SOURCE_DECK, "lblHexDeckList" }, { SOURCE_SIDEBOARD, "lblHexSideboardTab" } };
        for (final String[] choice : choices) {
            final Pill pill = new Pill(t(choice[1]));
            pill.putClientProperty("source", choice[0]);
            pill.addActionListener(e -> {
                source = choice[0];
                fill();
            });
            pills.add(pill);
            tray.add(pill, "h 30!");
        }
        return tray;
    }

    /** The cards of the counter the filter lets through. */
    private List<SaleRow> shownRows(final HexPlayer p, final List<Pill> pills) {
        for (final Pill pill : pills) {
            pill.setActive(source.equals(pill.getClientProperty("source")));
        }
        final List<SaleRow> rows = new ArrayList<>();
        for (final SaleRow row : saleRows(p)) {
            if (SOURCE_ALL.equals(source) || row.sideboard() == SOURCE_SIDEBOARD.equals(source)) {
                rows.add(row);
            }
        }
        return rows;
    }

    /** The sell page's rows that pass its search and filters. */
    private List<SaleRow> filteredSaleRows(final HexPlayer p, final List<SaleRow> rows) {
        final List<SaleRow> result = new ArrayList<>();
        for (final SaleRow row : rows) {
            final boolean used = !p.decksUsing(row.card()).isEmpty();
            if (saleFilter.matches(content.getCard(row.card())) && (USE_ALL.equals(saleUse) || used == USE_SOME.equals(saleUse))) {
                result.add(row);
            }
        }
        return result;
    }

    private String copies(final SaleRow row) {
        return t(row.sideboard() ? "lblHexCountSideboard" : "lblHexCountDeck", String.valueOf(row.copies()));
    }

    private void fillDeck(final HexPlayer p) {
        final List<SaleRow> all = shownRows(p, salePills);
        final List<SaleRow> rows = filteredSaleRows(p, all);
        showFilterBar(saleBar, rows.size(), all.size());
        final List<String> marked = campaign().markedForSale(p);
        int markedCopies = 0;
        for (final String card : marked) {
            markedCopies += Collections.frequency(p.sideboard, card);
        }
        btnSellMarked.setVisible(markedCopies > 0);
        btnSellMarked.setText(t("lblHexSellMarked", String.valueOf(markedCopies), String.valueOf(campaign().markedSaleValue(p))));
        btnSellMarked.setEnabled(!session.isFightRunning());
        final String shown = p.name + '/' + rows + '/' + marked + '/' + p.decks.size() + '/' + p.activeDeck + '/' + decksSignature(p);
        if (shown.equals(saleShown)) {
            return;
        }
        saleShown = shown;
        pnlSale.removeAll();
        for (final SaleRow row : rows) {
            // a card bought during this visit goes back for what it cost
            final int price = campaign().sellBackPrice(p, row.card());
            final boolean back = !row.sideboard() && campaign().isBoughtHere(p, row.card());
            String note = back ? copies(row) + " \u00b7 " + t("lblHexSellBackMark") : copies(row);
            if (row.sideboard() && marked.contains(row.card())) {
                note += " \u00b7 " + t("lblHexForSale");
            }
            final CounterTile tile = new CounterTile(content.getCard(row.card()), row.card(), counterW, palette, note, "+" + price,
                    new TileListener() {
                        @Override
                        public void hovered() { }

                        @Override
                        public void clicked() {
                            sell(row);
                        }
                    });
            showDecks(tile, p, row.card());
            pnlSale.add(tile);
        }
        pnlSale.revalidate();
        pnlSale.repaint();
    }

    /** What the head's other decks hold, for knowing when the counter has to be drawn anew. */
    private static String decksSignature(final HexPlayer p) {
        final StringBuilder sb = new StringBuilder();
        for (final forge.gamemodes.hexcrawl.HexDeck d : p.decks) {
            sb.append(d.name).append(':').append(d.cards.size()).append(';');
        }
        return sb.toString();
    }

    private void sell(final SaleRow row) {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        if (!row.sideboard() && p.deck.size() <= HexCampaign.MIN_DECK_SIZE) {
            setMessage(t("lblHexDeckTooSmall", String.valueOf(HexCampaign.MIN_DECK_SIZE)), true);
        } else {
            final boolean back = !row.sideboard() && campaign().isBoughtHere(p, row.card());
            setMessage(t(back ? "lblHexSoldBack" : "lblHexSoldCard", p.name, row.card(),
                    String.valueOf(back ? campaign().sellBackPrice(p, row.card()) : campaign().sellPriceFor(p, row.card()))), false);
            session.sell(p.name, row.card(), row.sideboard());
        }
        fill();
    }

    private void sellMarked() {
        final HexPlayer p = head();
        if (p == null) {
            return;
        }
        final int gold = campaign().markedSaleValue(p);
        int copies = 0;
        for (final String card : campaign().markedForSale(p)) {
            copies += Collections.frequency(p.sideboard, card);
        }
        if (copies == 0) {
            return;
        }
        session.sellMarked(p.name);
        setMessage(t("lblHexSoldMarked", p.name, String.valueOf(copies), String.valueOf(gold)), false);
        fill();
    }

    // ------------------------------------------------------------------ trading

    /** The relics on the trade page, and what they showed last. */
    private JPanel pnlTradeRelics;
    private String tradeRelicsShown;

    private JPanel buildTradePage() {
        final JPanel page = transparent(new MigLayout("insets 0, gap 0, wrap 1, fill", "[grow, fill]",
                "[]14[]8[]8[]12[]8[]8[]10[grow, fill]"));
        final JPanel head = transparent(new MigLayout("insets 0, gap 14, aligny center, fillx", "[]push[]"));
        head.add(title(t("lblHexTabTrade")));
        head.add(sourcePills(tradePills), "wmin pref");
        page.add(head, "wmin 0");
        final JPanel row = transparent(new MigLayout("insets 0, gap 10, aligny center"));
        row.add(label(t("lblHexTradeTo"), body(Font.PLAIN, 14f), MUTED));
        row.add(mateTray);
        if (spnGold.getEditor() instanceof javax.swing.JSpinner.DefaultEditor editor) { // the amount in gold on dark, like the purse
            final javax.swing.JFormattedTextField field = editor.getTextField();
            field.setBackground(palette.mid());
            field.setForeground(GOLD_LIGHT);
            field.setCaretColor(GOLD_LIGHT);
            field.setFont(display(15f));
            field.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        }
        spnGold.setBorder(BorderFactory.createLineBorder(GOLD_EDGE));
        row.add(spnGold, "gapleft 24, w 100!, h 36!");
        final GoldButton btnGiveGold = new GoldButton(t("lblHexGiveGold"), GoldButton.Kind.GOLD, 13f);
        btnGiveGold.addActionListener(e -> {
            final HexPlayer p = head();
            final int amount = ((Number) spnGold.getValue()).intValue();
            if (p == null || mate == null) {
                return;
            }
            if (p.gold < amount) {
                setMessage(t("lblHexNotEnoughGold"), true);
            } else {
                setMessage(t("lblHexGaveGold", String.valueOf(amount), mate), false);
                session.giveGold(p.name, mate, amount);
            }
            fill();
        });
        row.add(btnGiveGold, "h 40!");
        page.add(row);
        // the relics the head wears: one may go to the mate if the mate's slot for it is free
        pnlTradeRelics = transparent(new MigLayout("insets 0, gap 10, aligny center, wrap 4"));
        page.add(pnlTradeRelics, "gaptop 4");
        page.add(label(t("lblHexTradeHint"), body(Font.PLAIN, 13f), MUTED), "wmin 0");
        tradeBar = filterBar(page);
        pnlTrade = transparent(new MigLayout("insets 0 0 8 0, gap 14, wrap " + COUNTER_COLUMNS, "", "[top]"));
        page.add(scroller(pnlTrade), "wmin 0, hmin 0");
        return page;
    }

    /** A button per relic the head wears: given to the chosen mate if the mate's slot for it is free. */
    private void fillTradeRelics(final HexPlayer p) {
        final HexPlayer taker = mate == null ? null : campaign().player(mate);
        final String shown = p.name + '/' + mate + '/' + p.relics + '/' + (taker == null ? "" : taker.relics);
        if (shown.equals(tradeRelicsShown)) {
            return;
        }
        tradeRelicsShown = shown;
        pnlTradeRelics.removeAll();
        if (!p.relics.isEmpty() && taker != null) {
            pnlTradeRelics.add(label(t("lblHexGiveRelicTo", taker.name), body(Font.PLAIN, 14f), MUTED), "span, wrap");
        }
        for (final String name : p.relics) {
            final HexRelic relic = content.getRelic(name);
            if (relic == null || relic.trophy != null) {
                continue; // a boss's trophy stays with whoever beat the boss
            }
            final boolean can = taker != null && campaign().canGiveRelic(p.name, taker.name, name);
            final GoldButton button = new GoldButton(name, can ? GoldButton.Kind.GOLD : GoldButton.Kind.OUTLINE, 13f);
            button.setEnabled(can);
            final HexRelic worn = taker == null ? null : campaign().relicInSlot(taker, relic.slot);
            button.setToolTipText(can ? t("lblHexGiveRelicHint", name, taker.name, slotName(relic.slot))
                    : worn != null ? t("lblHexGiveRelicTaken", taker == null ? "" : taker.name, slotName(relic.slot), worn.name)
                    : t("lblHexGiveRelicNo"));
            button.addActionListener(e -> {
                if (mate != null && campaign().canGiveRelic(p.name, mate, name)) {
                    setMessage(t("lblHexGaveRelic", name, mate), false);
                    session.giveRelic(p.name, mate, name);
                    fill();
                }
            });
            pnlTradeRelics.add(button, "h 36!");
        }
        pnlTradeRelics.revalidate();
        pnlTradeRelics.repaint();
    }

    private void fillTrade(final HexPlayer p) {
        final List<String> others = new ArrayList<>();
        for (final HexPlayer other : campaign().players) {
            if (other != p) {
                others.add(other.name);
            }
        }
        if (!others.equals(mates)) {
            mates.clear();
            mates.addAll(others);
            mateTray.removeAll();
            matePills.clear();
            for (final String name : mates) {
                final Pill pill = new Pill(name);
                pill.addActionListener(e -> {
                    mate = name;
                    fill();
                });
                matePills.add(pill);
                mateTray.add(pill, "h 36!");
            }
            mateTray.revalidate();
        }
        if (mate == null || !mates.contains(mate)) {
            mate = mates.isEmpty() ? null : mates.get(0);
        }
        for (int i = 0; i < matePills.size(); i++) {
            matePills.get(i).setActive(mates.get(i).equals(mate));
        }
        fillTradeRelics(p);
        final List<SaleRow> all = shownRows(p, tradePills);
        final List<SaleRow> rows = filteredSaleRows(p, all);
        showFilterBar(tradeBar, rows.size(), all.size());
        final String shown = p.name + '/' + rows + '/' + p.decks.size() + '/' + p.activeDeck + '/' + decksSignature(p);
        if (shown.equals(tradeShown)) {
            return;
        }
        tradeShown = shown;
        pnlTrade.removeAll();
        for (final SaleRow row : rows) {
            final CounterTile tile = new CounterTile(content.getCard(row.card()), row.card(), counterW, palette, copies(row), null,
                    new TileListener() {
                        @Override
                        public void hovered() { }

                        @Override
                        public void clicked() {
                            give(row);
                        }
                    });
            showDecks(tile, p, row.card());
            pnlTrade.add(tile);
        }
        pnlTrade.revalidate();
        pnlTrade.repaint();
    }

    private void give(final SaleRow row) {
        final HexPlayer p = head();
        if (p == null || mate == null) {
            return;
        }
        if (!row.sideboard() && p.deck.size() <= HexCampaign.MIN_DECK_SIZE) {
            setMessage(t("lblHexDeckTooSmall", String.valueOf(HexCampaign.MIN_DECK_SIZE)), true);
        } else {
            setMessage(t("lblHexGaveCard", row.card(), mate), false);
            session.giveCard(p.name, mate, row.card(), row.sideboard());
        }
        fill();
    }
}
