package forge.screens.home.hexcrawl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexColor;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexTheme;
import forge.gamemodes.hexcrawl.HexThemeQuery;
import forge.gui.FThreads;
import forge.toolbox.FButton;
import forge.toolbox.FCheckBox;
import forge.toolbox.FComboBox;
import forge.toolbox.FLabel;
import forge.toolbox.FOptionPane;
import forge.toolbox.FRadioButton;
import forge.toolbox.FScrollPane;
import forge.toolbox.FSkin;
import forge.toolbox.FTextArea;
import forge.toolbox.FTextField;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

/**
 * The theme workshop: a head names its own shop theme and says which cards fit it. It adds conditions ("the type line
 * has Goblin", "the mana value is at most 3", a keyword from a list, ...) and chooses whether a card must match all of
 * them or any; the workshop writes the search for it (see {@link HexThemeQuery}). Who wants more can edit the search as
 * text, as in the deck editor's search box. While it works, the dialog counts the cards the shops of every colour would
 * sell in the theme and shows some of them; it keeps the theme only if the shops of at least one colour have enough.
 */
final class HexCustomThemeDialog {
    /** Cards shown as examples of what the theme holds. */
    private static final int SAMPLE = 12;
    /** How long after the last change the cards are counted (counting takes a moment). */
    private static final int DELAY_MS = 450;
    /** The most conditions the workshop lets a head add. */
    private static final int MAX_CONDITIONS = 8;
    private static final int WIDTH = 860;
    private static final int LABEL_WIDTH = 150;

    private final Localizer loc = Localizer.getInstance();
    private final FTextField txtName;
    /** The search: written by the conditions (read only), or by the head in text mode. */
    private final FTextField txtQuery;
    private final FTextArea txtResult = new FTextArea();
    /** What the mode is for: how conditions combine, or how a search is written (and why the conditions cannot say it). */
    private final FTextArea txtHint = new FTextArea();
    private FScrollPane scrollConditions;
    private final FRadioButton rbAll;
    private final FRadioButton rbAny;
    private final JPanel pnlConditions = new JPanel(new MigLayout("insets 0, gap 4, wrap 1, hidemode 3", "[grow, fill]"));
    private final JPanel pnlBuilder = new JPanel(new MigLayout("insets 0, gap 4, wrap 1, hidemode 3", "[grow, fill]"));
    private final FButton btnAdd;
    private final FButton btnMode;
    private final List<Row> rows = new ArrayList<>();
    private final Timer debounce;
    private FOptionPane pane;
    /** Editing the search as text instead of with conditions. */
    private boolean textMode;
    /** The conditions are being filled in: their changes write no search yet. */
    private boolean filling;
    /** The theme the result shows, if it can be kept; null otherwise. */
    private volatile HexTheme usable;
    /** Counts every check: a check's result is shown only if no newer one was started. */
    private int checks;

    HexCustomThemeDialog(final HexTheme current) {
        txtName = new FTextField.Builder().maxLength(HexTheme.CUSTOM_NAME_MAX).ghostText(t("lblHexCustomThemeNameGhost"))
                .text(current == null ? "" : current.getLabel()).build();
        txtQuery = new FTextField.Builder().maxLength(HexTheme.CUSTOM_QUERY_MAX).ghostText(t("lblHexCustomThemeQueryGhost"))
                .text(current == null ? "" : current.getQuery()).build();
        rbAll = new FRadioButton(t("lblHexQueryAll"), true);
        rbAny = new FRadioButton(t("lblHexQueryAny"), false);
        final ButtonGroup group = new ButtonGroup();
        group.add(rbAll);
        group.add(rbAny);
        btnAdd = new FButton(t("lblHexQueryAdd"));
        btnMode = new FButton(t("lblHexQueryAsText"));
        debounce = new Timer(DELAY_MS, e -> check());
        debounce.setRepeats(false);
        // the theme's conditions, if the workshop could have written its search; else its search as text
        final HexThemeQuery parsed = current == null ? new HexThemeQuery() : HexThemeQuery.parse(current.getQuery());
        if (parsed == null) {
            textMode = true;
        } else {
            fillConditions(parsed);
        }
    }

    private String t(final String key, final Object... args) {
        return loc.getMessage(key, args);
    }

    private static FTextArea text(final FTextArea area, final int size) {
        area.setFont(FSkin.getFont(size).getBaseFont());
        return area;
    }

    /** Shows the dialog; the key of the theme the head keeps, or null if it keeps none. */
    String show() {
        final JPanel panel = buildPanel();
        pane = new FOptionPane(null, t("lblHexCustomThemeTitle"), null, panel,
                Arrays.asList(t("lblHexCustomThemeKeep"), t("lblHexCustomThemeCancel")), 0);
        pane.setButtonEnabled(0, false);
        check();
        try {
            pane.setVisible(true);
        } finally {
            debounce.stop();
            pane.dispose();
        }
        final HexTheme kept = usable;
        return pane.getResult() == 0 && kept != null ? kept.id : null;
    }

    /** The dialog's content: the name, the conditions (or the search as text), and what the theme holds. */
    JPanel buildPanel() {
        final JPanel panel = new JPanel(new MigLayout("insets 0, gap 6, wrap 2, hidemode 3",
                "[" + LABEL_WIDTH + "!][" + (WIDTH - LABEL_WIDTH - 6) + "!, fill]"));
        panel.setOpaque(false);
        panel.add(text(new FTextArea(t("lblHexCustomThemeIntro", String.valueOf(HexContent.THEME_MIN_CARDS))), 12), "span 2, w " + WIDTH + "!, h 52!"); // a fixed height: else it wraps before it knows its width
        panel.add(new FLabel.Builder().text(t("lblHexCustomThemeName")).fontSize(13).build());
        panel.add(txtName, "h 28!");

        // the conditions
        pnlBuilder.setOpaque(false);
        pnlConditions.setOpaque(false);
        final JPanel match = new JPanel(new MigLayout("insets 0, gap 12"));
        match.setOpaque(false);
        match.add(rbAll);
        match.add(rbAny);
        pnlBuilder.add(match);
        scrollConditions = new FScrollPane(pnlConditions, false, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollConditions.setOpaque(false);
        scrollConditions.getViewport().setOpaque(false);
        pnlBuilder.add(scrollConditions, "h 166!");
        pnlBuilder.add(btnAdd, "growx 0, w 220!, h 28!");
        panel.add(new FLabel.Builder().text(t("lblHexQueryFit")).fontSize(13).fontAlign(javax.swing.SwingConstants.LEFT).build(), "aligny top, gaptop 4, w " + LABEL_WIDTH + "!");
        panel.add(pnlBuilder);
        rbAll.addActionListener(e -> conditionsChanged());
        rbAny.addActionListener(e -> conditionsChanged());
        btnAdd.addActionListener(e -> {
            addRow(new HexThemeQuery.Condition(HexThemeQuery.Kind.TYPE, null, "", false));
            conditionsChanged();
            relayout();
            SwingUtilities.invokeLater(() -> {
                final javax.swing.JScrollBar bar = scrollConditions.getVerticalScrollBar();
                bar.setValue(bar.getMaximum()); // the new condition in view
            });
        });

        // the search they make, or that the head writes
        panel.add(new FLabel.Builder().text(t("lblHexCustomThemeQuery")).fontSize(13).build());
        final JPanel search = new JPanel(new MigLayout("insets 0, gap 6", "[grow, fill][220!, fill]"));
        search.setOpaque(false);
        search.add(txtQuery, "h 28!");
        search.add(btnMode, "h 28!");
        panel.add(search);
        panel.add(text(txtHint, 12), "skip 1, growx, h 92!");
        btnMode.addActionListener(e -> toggleMode());

        panel.add(new FScrollPane(text(txtResult, 12), true), "span 2, w " + WIDTH + "!, h 150!, gaptop 6");
        final FTextField.ChangeListener changed = new FTextField.ChangeListener() {
            @Override
            public void textChanged() {
                usable = null;
                if (pane != null) {
                    pane.setButtonEnabled(0, false);
                }
                txtResult.setText(t("lblHexCustomThemeCounting"));
                debounce.restart();
            }
        };
        txtName.addChangeListener(changed);
        txtQuery.addChangeListener(changed);
        showMode();
        return panel;
    }

    // ------------------------------------------------------------------ the conditions

    /** One condition: what it looks at, how a number compares, the value (a keyword from a list), and "not". */
    private final class Row {
        final JPanel panel = new JPanel(new MigLayout("insets 0, gap 6, hidemode 3", "[180!, fill][64!, fill][224!, fill][84!][110!, fill]"));
        final FComboBox<KindItem> kind = new FComboBox<>();
        final FComboBox<HexThemeQuery.Op> op = new FComboBox<>(HexThemeQuery.Op.values());
        final FTextField value = new FTextField.Builder().maxLength(60).build();
        final FComboBox<String> keyword = new FComboBox<>(new ArrayList<>(HexThemeQuery.KEYWORDS));
        final FCheckBox exclude = new FCheckBox(t("lblHexQueryExclude"));
        final FButton remove = new FButton(t("lblHexQueryRemove"));

        Row(final HexThemeQuery.Condition c) {
            panel.setOpaque(false);
            for (final HexThemeQuery.Kind k : HexThemeQuery.Kind.values()) {
                final KindItem item = new KindItem(k);
                kind.addItem(item);
                if (k == c.kind) {
                    kind.setSelectedItem(item);
                }
            }
            op.setSelectedItem(c.op);
            exclude.setSelected(c.exclude);
            if (c.kind == HexThemeQuery.Kind.KEYWORD) {
                selectKeyword(c.value);
            } else {
                value.setText(c.value == null ? "" : c.value);
            }
            panel.add(kind, "cell 0 0, h 28!");
            panel.add(op, "cell 1 0, h 28!, hidemode 0"); // keeps its room when hidden: the values of all rows line up
            panel.add(value, "cell 2 0, h 28!");
            panel.add(keyword, "cell 2 0, h 28!"); // in the value's place, for a keyword
            panel.add(exclude, "cell 3 0");
            panel.add(remove, "cell 4 0, h 28!");
            showKind();
            kind.addActionListener(e -> {
                showKind();
                conditionsChanged();
            });
            op.addActionListener(e -> conditionsChanged());
            keyword.addActionListener(e -> conditionsChanged());
            exclude.addActionListener(e -> conditionsChanged());
            value.addChangeListener(new FTextField.ChangeListener() {
                @Override
                public void textChanged() {
                    conditionsChanged();
                }
            });
            remove.addActionListener(e -> {
                rows.remove(this);
                pnlConditions.remove(panel);
                conditionsChanged();
                relayout();
            });
        }

        HexThemeQuery.Kind kind() {
            final KindItem item = kind.getSelectedItem();
            return item == null ? HexThemeQuery.Kind.TYPE : item.kind;
        }

        /** The keyword of the list that the value names (in any letter case); a keyword it does not know is added. */
        void selectKeyword(final String name) {
            if (name == null || name.trim().isEmpty()) {
                return;
            }
            for (int i = 0; i < keyword.getItemCount(); i++) {
                if (keyword.getItemAt(i).equalsIgnoreCase(name.trim())) {
                    keyword.setSelectedIndex(i);
                    return;
                }
            }
            keyword.addItem(name.trim());
            keyword.setSelectedItem(name.trim());
        }

        /** The fields the kind needs: a comparison for a number, the list for a keyword, else a text. */
        void showKind() {
            final HexThemeQuery.Kind k = kind();
            op.setVisible(k.numeric);
            keyword.setVisible(k == HexThemeQuery.Kind.KEYWORD);
            value.setVisible(k != HexThemeQuery.Kind.KEYWORD);
            value.setGhostText(t("lblHexQueryGhost_" + (k.numeric ? "NUMBER" : k.name())));
            panel.revalidate();
            panel.repaint();
        }

        HexThemeQuery.Condition condition() {
            final HexThemeQuery.Kind k = kind();
            final String v = k == HexThemeQuery.Kind.KEYWORD ? keyword.getSelectedItem() : value.getText();
            return new HexThemeQuery.Condition(k, op.getSelectedItem(), v, exclude.isSelected());
        }
    }

    /** A kind as the list of kinds shows it. */
    private final class KindItem {
        final HexThemeQuery.Kind kind;

        KindItem(final HexThemeQuery.Kind kind0) {
            kind = kind0;
        }

        @Override
        public String toString() {
            return t(kind.labelKey());
        }
    }

    private void addRow(final HexThemeQuery.Condition c) {
        final Row row = new Row(c);
        rows.add(row);
        pnlConditions.add(row.panel);
        btnAdd.setEnabled(rows.size() < MAX_CONDITIONS);
    }

    /** The conditions of a search; one empty condition if there are none. */
    private void fillConditions(final HexThemeQuery query) {
        filling = true;
        try {
            rows.clear();
            pnlConditions.removeAll();
            (query.any ? rbAny : rbAll).setSelected(true);
            for (final HexThemeQuery.Condition c : query.conditions) {
                addRow(c);
            }
            if (rows.isEmpty()) {
                addRow(new HexThemeQuery.Condition(HexThemeQuery.Kind.TYPE, null, "", false));
            }
        } finally {
            filling = false;
        }
    }

    /** A condition changed: the search they make is written anew. */
    private void conditionsChanged() {
        btnAdd.setEnabled(rows.size() < MAX_CONDITIONS);
        if (filling || textMode) {
            return;
        }
        final HexThemeQuery query = new HexThemeQuery();
        query.any = rbAny.isSelected();
        for (final Row row : rows) {
            query.conditions.add(row.condition());
        }
        final String text = query.toQuery();
        if (!text.equals(txtQuery.getText())) {
            txtQuery.setText(text); // counts anew
        }
    }

    // ------------------------------------------------------------------ conditions or text

    /** From the conditions to the search as text; back again only if the search is one the conditions can say. */
    private void toggleMode() {
        if (!textMode) {
            textMode = true;
        } else {
            final HexThemeQuery parsed = HexThemeQuery.parse(HexTheme.cleanQuery(txtQuery.getText()));
            if (parsed == null) {
                txtHint.setText(t("lblHexQueryTooComplex") + "\n" + t("lblHexQueryTextHelp"));
                txtHint.setCaretPosition(0);
                return;
            }
            textMode = false;
            fillConditions(parsed);
            conditionsChanged();
        }
        showMode();
        relayout();
    }

    private void showMode() {
        pnlBuilder.setEnabled(!textMode);
        for (final java.awt.Component c : new java.awt.Component[] { rbAll, rbAny, btnAdd }) {
            c.setEnabled(!textMode);
        }
        btnAdd.setEnabled(!textMode && rows.size() < MAX_CONDITIONS);
        for (final Row row : rows) {
            for (final java.awt.Component c : row.panel.getComponents()) {
                c.setEnabled(!textMode);
            }
        }
        txtQuery.setEditable(textMode);
        txtQuery.setFocusable(textMode);
        txtHint.setText(t(textMode ? "lblHexQueryTextHelp" : "lblHexQueryBuilderHelp"));
        txtHint.setCaretPosition(0);
        btnMode.setText(t(textMode ? "lblHexQueryAsConditions" : "lblHexQueryAsText"));
    }

    /** A condition came or went: the list of them is laid out anew (it scrolls; the dialog keeps its size). */
    private void relayout() {
        pnlConditions.revalidate();
        pnlConditions.repaint();
    }

    // ------------------------------------------------------------------ counting

    /** Counts what the theme as it stands holds, in the background, and says so. */
    private void check() {
        final int check = ++checks;
        final String name = txtName.getText();
        final String query = txtQuery.getText();
        if (HexTheme.cleanName(name).isEmpty() || HexTheme.cleanQuery(query).isEmpty()) {
            show(check, null, t(HexTheme.cleanQuery(query).isEmpty() ? "lblHexCustomThemeNoQuery" : "lblHexCustomThemeNoName"));
            return;
        }
        final HexTheme theme = HexTheme.custom(name, query);
        if (theme == null) {
            show(check, null, t("lblHexCustomThemeUnreadable"));
            return;
        }
        txtResult.setText(t("lblHexCustomThemeCounting"));
        FThreads.invokeInBackgroundThread(() -> {
            final HexContent content = HexContent.get();
            final List<String> counts = new ArrayList<>();
            final List<String> offered = new ArrayList<>();
            for (final HexColor color : HexColor.values()) {
                final int cards = content.themeCardCount(color, theme);
                final String colour = t("lblHexQueryColour_" + color.getSymbol());
                counts.add(colour + " " + cards);
                if (cards >= HexContent.THEME_MIN_CARDS) {
                    offered.add(colour);
                }
            }
            final StringBuilder sb = new StringBuilder(t("lblHexCustomThemeCounts", String.join(" · ", counts)));
            final boolean ok = HexCampaign.usableCustomTheme(theme);
            sb.append("\n\n").append(ok ? t("lblHexCustomThemeOffered", String.join(", ", offered))
                    : t("lblHexCustomThemeTooFew", String.valueOf(HexContent.THEME_MIN_CARDS)));
            final List<String> sample = content.themeSample(theme, SAMPLE);
            if (!sample.isEmpty()) {
                sb.append("\n\n").append(t("lblHexCustomThemeSample", String.join(", ", sample)));
            }
            show(check, ok ? theme : null, sb.toString());
        });
    }

    /** Shows the result of a check (unless a newer one was started), on the Swing thread. */
    private void show(final int check, final HexTheme theme, final String text) {
        SwingUtilities.invokeLater(() -> {
            if (check != checks) {
                return;
            }
            usable = theme;
            txtResult.setText(text);
            txtResult.setCaretPosition(0);
            if (pane != null) {
                pane.setButtonEnabled(0, theme != null);
            }
        });
    }
}
