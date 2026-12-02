/*
 * Forge: Play Magic: the Gathering.
 * Copyright (C) 2011  Forge Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package forge.screens.match.views;

import java.awt.Font;
import java.awt.Insets;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;

import forge.game.card.CardView;
import forge.gui.framework.DragCell;
import forge.gui.framework.DragTab;
import forge.gui.framework.EDocID;
import forge.gui.framework.IVDoc;
import forge.localinstance.properties.ForgePreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.screens.match.controllers.CPrompt;
import forge.toolbox.FButton;
import forge.toolbox.FHtmlViewer;
import forge.toolbox.FLabel;
import forge.toolbox.FScrollPane;
import forge.toolbox.FSkin;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

/**
 * Assembles Swing components of message report.
 * 
 * <br><br><i>(V at beginning of class name denotes a view class.)</i>
 */
public class VPrompt implements IVDoc<CPrompt> {

    // Fields used with interface IVDoc
    private DragCell parentCell;
    final Localizer localizer = Localizer.getInstance();
    private final DragTab tab = new DragTab(localizer.getMessage("lblPrompt"));

    // Various components
    private final FButton btnOK = new FButton(localizer.getMessage("lblOK"));
    private final FButton btnCancel = new FButton(localizer.getMessage("lblCancel"));
    /** Team games: what a team mate just signalled ("Hold!"), on a coloured strip for a few seconds. */
    private final FLabel lblSignal = new FLabel.Builder().fontSize(13).fontStyle(Font.BOLD).fontAlign(SwingConstants.CENTER).opaque().build();
    /** Team games: quick signals to the team mates. */
    private final JPanel pnlTeam = new JPanel(new MigLayout("insets 0, gap 2px!, fillx"));
    private final java.util.Map<forge.gamemodes.match.TeamSignal, FButton> signalButtons = new java.util.EnumMap<>(forge.gamemodes.match.TeamSignal.class);
    /** A game mode's own buttons below the signals (see MatchModeExtras). */
    private final JPanel pnlMode = new JPanel(new MigLayout("insets 0, gap 2px!, fillx"));
    private final FHtmlViewer tarMessage = new FHtmlViewer();
    private final FScrollPane messageScroller = new FScrollPane(tarMessage, false,
    		ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    private final JLabel lblGames;
    // Only visible while a confirmation has affected cards to look at
    private final FButton btnAffectedCards = new FButton(localizer.getMessage("lblShowAffectedCards"));
    private Runnable affectedCardsAction;
    private CardView card = null;

    public void setCardView(final CardView card) {
        this.card = card;
    }

    private KeyAdapter buttonKeyAdapter = new KeyAdapter() {
        @Override
        public void keyPressed(final KeyEvent e) {
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE
                    && btnCancel.isEnabled()
                    && (FModel.getPreferences().getPrefBoolean(FPref.UI_ALLOW_ESC_TO_END_TURN)
                            || !btnCancel.getText().equals(Localizer.getInstance().getMessage("lblEndTurn")))) {
                btnCancel.doClick();
                e.consume();
            }
        }
    };

    private final CPrompt controller;

    public VPrompt(final CPrompt controller) {
        this.controller = controller;

        lblGames = new FLabel.Builder()
                .fontSize(12)
                .fontStyle(Font.PLAIN)
                .fontAlign(SwingConstants.CENTER)
                .opaque()
                .build();

        btnAffectedCards.setVisible(false);
        btnAffectedCards.addActionListener(e -> {
            if (affectedCardsAction != null) {
                affectedCardsAction.run();
            }
        });

        btnAffectedCards.addKeyListener(buttonKeyAdapter);
        btnOK.addKeyListener(buttonKeyAdapter);
        btnCancel.addKeyListener(buttonKeyAdapter);

        tarMessage.setForeground(FSkin.getColor(FSkin.Colors.CLR_TEXT));
        tarMessage.setMargin(new Insets(3, 3, 3, 3));
        tarMessage.getAccessibleContext().setAccessibleName("Prompt");
        tarMessage.setFocusable(true); // Allow tab to navigate to the prompt.
        messageScroller.getViewport().getView().addMouseListener(new MouseAdapter() {
        	@Override 
        	public void mouseEntered(final MouseEvent e) {
        		if (card != null) {
                    controller.getMatchUI().setCard(card);
        		}
        	}
        });
    }

    /* (non-Javadoc)
     * @see forge.gui.framework.IVDoc#populate()
     */
    @Override
    public void populate() {
    	ForgePreferences prefs = FModel.getPreferences();
        JPanel container = parentCell.getBody();

        // wrap   : 2 columns required for btnOk and btnCancel.
        container.setLayout(new MigLayout("wrap 2, gap 0px!, insets 1px 1px 3px 1px"));
        if (prefs.getPrefBoolean(FPref.UI_COMPACT_PROMPT)) { //hide header and use smaller font if compact prompt
            tarMessage.setFont(FSkin.getFont());
        }
        else {
        	container.add(lblGames, "span 2, w 10:100%, h 22px!");
            tarMessage.setFont(FSkin.getRelativeFont(14));
        }
        lblGames.setText(localizer.getMessage("lblGameSetup"));

        lblSignal.setVisible(false);
        lblSignal.setBackground(new java.awt.Color(0x1F6F43));
        lblSignal.setForeground(java.awt.Color.WHITE);
        container.add(lblSignal, "span 2, w 10:100%, h 26px!, hidemode 3");
        container.add(messageScroller, "span 2, w 10:100%, h 0:100%");

        boolean largerButtons = prefs.getPrefBoolean(FPref.UI_TOUCHSCREEN_OPTIMIZE);
        String constraints = largerButtons ? "w 10:50%, h 40%:40%:60px" : "w 10:50%, hmin 24px";
        constraints += ", gaptop 2px!";

        container.add(btnAffectedCards, "span 2, w 10:100%, h 26px!, gaptop 2px, hidemode 3");

        container.add(btnOK, constraints);
        container.add(btnCancel, constraints);
        if (pnlTeam.getComponentCount() == 0) {
            pnlTeam.setOpaque(false);
            for (final forge.gamemodes.match.TeamSignal signal : forge.gamemodes.match.TeamSignal.BUTTONS) {
                final FButton b = new FButton(localizer.getMessage(signal.getLabelKey()));
                b.setFont(FSkin.getFont(11));
                signalButtons.put(signal, b);
                pnlTeam.add(b, "h 22px!, growx, sg signal");
            }
            pnlMode.setOpaque(false);
            pnlMode.setVisible(false);
            pnlTeam.add(pnlMode, "newline, span, growx, hidemode 3");
            // how to point a team mate at a card: easy to forget, so it stays in sight
            final FLabel pingHint = new FLabel.Builder().text(localizer.getMessage("lblPingHint")).fontSize(11)
                    .fontAlign(SwingConstants.CENTER).build();
            pnlTeam.add(pingHint, "newline, span, growx, h 16px!");
            pnlTeam.setVisible(false);
        }
        container.add(pnlTeam, "span 2, w 10:100%, gaptop 2px!, hidemode 3");
    }

    /* (non-Javadoc)
     * @see forge.gui.framework.IVDoc#setParentCell()
     */
    @Override
    public void setParentCell(final DragCell cell0) {
        this.parentCell = cell0;
    }

    /* (non-Javadoc)
     * @see forge.gui.framework.IVDoc#getParentCell()
     */
    @Override
    public DragCell getParentCell() {
        return this.parentCell;
    }

    /* (non-Javadoc)
     * @see forge.gui.framework.IVDoc#getDocumentID()
     */
    @Override
    public EDocID getDocumentID() {
        return EDocID.REPORT_MESSAGE;
    }

    /* (non-Javadoc)
     * @see forge.gui.framework.IVDoc#getLayoutControl()
     */
    @Override
    public CPrompt getLayoutControl() {
        return controller;
    }

    /* (non-Javadoc)
     * @see forge.gui.framework.IVDoc#getTabLabel()
     */
    @Override
    public DragTab getTabLabel() {
        return tab;
    }

    /** @param action opens the affected-cards view, or null to remove the button */
    public void setAffectedCardsAction(final Runnable action) {
        affectedCardsAction = action;
        btnAffectedCards.setVisible(action != null);
        if (parentCell != null) {
            parentCell.getBody().revalidate();
            parentCell.getBody().repaint();
        }
    }

    //========= Retrieval methods
    /** @return {@link javax.swing.JButton} */
    public FButton getBtnOK() {
        return this.btnOK;
    }

    /** @return {@link javax.swing.JButton} */
    public FButton getBtnCancel() {
        return this.btnCancel;
    }

    public FLabel getLblSignal() {
        return this.lblSignal;
    }

    public JPanel getPnlTeam() {
        return this.pnlTeam;
    }

    /** Shows these buttons below the team signals (none: the row is hidden). */
    public void setModeButtons(final java.util.List<? extends javax.swing.JComponent> buttons) {
        final java.util.List<java.awt.Component> shown = java.util.Arrays.asList(pnlMode.getComponents());
        if (!shown.equals(buttons)) {
            pnlMode.removeAll();
            for (final javax.swing.JComponent b : buttons) {
                pnlMode.add(b, "h 22px!, growx, sg mode");
            }
        }
        pnlMode.setVisible(!buttons.isEmpty());
    }

    public java.util.Map<forge.gamemodes.match.TeamSignal, FButton> getSignalButtons() {
        return this.signalButtons;
    }

    /** @return {@link javax.swing.JTextArea} */
    public FHtmlViewer getTarMessage() {
        return this.tarMessage;
    }

    /** @return {@link javax.swing.JLabel} */
    public JLabel getLblGames() {
        return this.lblGames;
    }
}
