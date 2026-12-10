package forge.screens.home.hexcrawl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexColor;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexTheme;
import forge.gui.FThreads;
import forge.toolbox.FLabel;
import forge.toolbox.FOptionPane;
import forge.toolbox.FScrollPane;
import forge.toolbox.FSkin;
import forge.toolbox.FTextArea;
import forge.toolbox.FTextField;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

/**
 * The theme workshop: a head names its own shop theme and writes the search that says which cards fit it, as in the
 * deck editor's search box. While it types, the dialog counts the cards the shops of every colour would sell in it and
 * shows some of them; it keeps the theme only if the shops of at least one colour have enough cards for it.
 */
final class HexCustomThemeDialog {
    /** Cards shown as examples of what the theme holds. */
    private static final int SAMPLE = 12;
    /** How long after the last key the cards are counted (counting takes a moment). */
    private static final int DELAY_MS = 450;

    private final Localizer loc = Localizer.getInstance();
    private final FTextField txtName;
    private final FTextField txtQuery;
    private final FTextArea txtResult = new FTextArea();
    private final Timer debounce;
    private FOptionPane pane;
    /** The theme the result shows, if it can be kept; null otherwise. */
    private volatile HexTheme usable;
    /** Counts every check: a check's result is shown only if no newer one was started. */
    private int checks;

    HexCustomThemeDialog(final HexTheme current) {
        txtName = new FTextField.Builder().maxLength(HexTheme.CUSTOM_NAME_MAX).ghostText(t("lblHexCustomThemeNameGhost"))
                .text(current == null ? "" : current.getLabel()).build();
        txtQuery = new FTextField.Builder().maxLength(HexTheme.CUSTOM_QUERY_MAX).ghostText(t("lblHexCustomThemeQueryGhost"))
                .text(current == null ? "" : current.getQuery()).build();
        debounce = new Timer(DELAY_MS, e -> check());
        debounce.setRepeats(false);
    }

    private String t(final String key, final Object... args) {
        return loc.getMessage(key, args);
    }

    /** Shows the dialog; the key of the theme the head keeps, or null if it keeps none. */
    String show() {
        final JPanel panel = new JPanel(new MigLayout("insets 0, gap 6, wrap 2", "[110!][560!, fill]"));
        panel.setOpaque(false);
        final FTextArea intro = new FTextArea(t("lblHexCustomThemeIntro", String.valueOf(HexContent.THEME_MIN_CARDS)));
        intro.setFont(FSkin.getFont(13).getBaseFont());
        panel.add(intro, "span 2, growx");
        panel.add(new FLabel.Builder().text(t("lblHexCustomThemeName")).fontSize(13).build());
        panel.add(txtName, "h 28!");
        panel.add(new FLabel.Builder().text(t("lblHexCustomThemeQuery")).fontSize(13).build());
        panel.add(txtQuery, "h 28!");
        txtResult.setFont(FSkin.getFont(12).getBaseFont());
        panel.add(new FScrollPane(txtResult, true), "span 2, h 210!, gaptop 6");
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

    /** Counts what the theme as typed holds, in the background, and says so. */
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
                counts.add(t(color.getLabelKey()) + " " + cards);
                if (cards >= HexContent.THEME_MIN_CARDS) {
                    offered.add(t(color.getLabelKey()));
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
