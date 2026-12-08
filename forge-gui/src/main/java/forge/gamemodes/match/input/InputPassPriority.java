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
package forge.gamemodes.match.input;

import forge.game.Game;
import forge.game.GameView;
import forge.game.card.Card;
import forge.game.card.CardView;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.player.PlayerView;
import forge.game.player.actions.PassPriorityAction;
import forge.game.spellability.SpellAbility;
import forge.game.spellability.StackItemView;
import forge.game.undo.UndoManager;
import forge.gamemodes.match.DeclineScope;
import forge.gamemodes.match.SuggestionType;
import forge.gamemodes.match.YieldController;
import forge.gamemodes.match.YieldUpdate;
import forge.gamemodes.net.server.HostingServer;
import forge.gamemodes.net.server.HostingServer.AfkTimeout;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.util.collect.FCollectionView;
import forge.model.FModel;
import forge.player.GamePlayerUtil;
import forge.game.spellability.SpellAbilityStackInstance;
import forge.player.PlayerControllerHuman;
import forge.util.ITriggerEvent;
import forge.util.Localizer;
import forge.util.ThreadUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * Input_PassPriority class.
 * </p>
 * 
 * @author Forge
 * @version $Id: InputPassPriority.java 24769 2014-02-09 13:56:04Z Hellfish $
 */
public class InputPassPriority extends InputSyncronizedBase {
    /** Constant <code>serialVersionUID=-581477682214137181L</code>. */
    private static final long serialVersionUID = -581477682214137181L;

    private List<SpellAbility> chosenSa;
    private volatile boolean interrupted;

    private SuggestionType pendingSuggestion = null;
    private String pendingSuggestionMessage = null;

    /** Team games with streamlined priority: a team mate's spell or ability is OK'd by itself after this many seconds. */
    public static final int PARTNER_AUTO_OK_SECONDS = 2;
    /** Team play: a team mate's spell waiting for this player's OK (see PartnerPrompt). */
    private final PartnerPrompt partner = new PartnerPrompt(this);
    /** Team play: a team mate acting while this prompt stays open (see MateActing). */
    private final MateActing mate = new MateActing(this);
    /** Shared team turns (Hydra Adventure): a mate's OK to the enemies' action counts for this player after this many seconds. */
    public static final int TEAM_AUTO_OK_SECONDS = 2;
    /** Team play: a mate said OK to the enemies' action, this prompt OKs by itself after a countdown (see TeamOkPrompt). */
    private final TeamOkPrompt teamOk = new TeamOkPrompt(this);

    public InputPassPriority(final PlayerControllerHuman controller) {
        super(controller);
    }

    @Override
    protected void onStop() {
        partner.cancel();
        teamOk.cancel();
    }

    @Override
    public void showAndWait() {
        final AfkTimeout timeout = HostingServer.armAfkTimeout(getController(), this);
        try {
            super.showAndWait();
        } catch (final RuntimeException e) {
            // it failed while being shown (a shared team prompt may be asked again): no dead prompt left on screen
            if (!isFinished()) {
                try {
                    stop();
                } catch (final RuntimeException again) {
                    e.addSuppressed(again);
                }
            }
            throw e;
        } finally {
            timeout.cancel();
            // interrupted before it was even shown: don't leave it behind on the queue
            if (interrupted && getController().getInputQueue().getInput() == this) {
                getController().getInputQueue().removeInput(this);
            }
        }
    }

    /** Shared team priority: a team mate acted first, this prompt ends without a decision. */
    public void interrupt() {
        interrupted = true;
        partner.cancel();
        teamOk.cancel();
        if (isFinished()) return;
        chosenSa = null;
        stop();
    }

    public boolean isInterrupted() {
        return interrupted;
    }

    /** {@inheritDoc} */
    @Override
    public final void showMessage() {
        if (mate.isActive()) {
            mate.showPrompt();
            return;
        }
        if (isWaitingForMates()) {
            showWaitingForMates();
            return;
        }
        if (!getController().isMacroActive() && !isAlreadyYielding()) {
            // Suppress one prompt after a yield ends — avoids "yielded → ended → yield again?" loop
            if (getController().getYieldController().getBoolPref(FPref.YIELD_SUPPRESS_AFTER_END)
                    && getController().getYieldController().didYieldJustEnd()) {
                showNormalPrompt();
                return;
            }

            if (getController().getYieldController().getBoolPref(FPref.YIELD_AUTO_PASS_NO_ACTIONS)) {
                showNormalPrompt();
                return;
            }

            // Both scopes NEVER → skip including stack-transition tracking (no decline state to maintain)
            DeclineScope stackScope = getController().getYieldController().getDeclineScope(FPref.YIELD_DECLINE_SCOPE_STACK_YIELD);
            DeclineScope noActionsScope = getController().getYieldController().getDeclineScope(FPref.YIELD_DECLINE_SCOPE_NO_ACTIONS);
            if (stackScope == DeclineScope.NEVER && noActionsScope == DeclineScope.NEVER) {
                showNormalPrompt();
                return;
            }

            GameView gvForStack = getGameView();
            boolean stackNonEmpty = gvForStack != null && gvForStack.getStack() != null
                    && !gvForStack.getStack().isEmpty();
            getController().getYieldController().onPriorityReceived(stackNonEmpty);

            Localizer loc = Localizer.getInstance();

            if (!getController().getYieldController().isSuggestionDeclined(SuggestionType.STACK_YIELD)
                    && shouldShowStackYieldPrompt()) {
                pendingSuggestion = SuggestionType.STACK_YIELD;
                pendingSuggestionMessage = loc.getMessage("lblCannotRespondToStackYieldPrompt");
                showYieldSuggestionPrompt();
                return;
            }
            if (!getController().getYieldController().isSuggestionDeclined(SuggestionType.NO_ACTIONS)
                    && shouldShowNoActionsPrompt()) {
                pendingSuggestion = SuggestionType.NO_ACTIONS;
                pendingSuggestionMessage = loc.getMessage("lblNoActionsAvailableYieldPrompt");
                showYieldSuggestionPrompt();
                return;
            }
        }

        showNormalPrompt();
    }

    /** Is this prompt still open (not answered or interrupted)? */
    public boolean isOpen() {
        return !isFinished() && !interrupted;
    }

    // ------------------------------------------------------------------ team play (the work is done in MateActing, PartnerPrompt)

    /** A team mate acts: the prompt says so and shows its card; no OK meanwhile, and a card picked waits for the mate. */
    public void showMateActing(final String what, final CardView card) {
        mate.show(what, card);
    }

    public boolean hasQueuedCard() {
        return mate.hasQueuedCard();
    }

    /** The mate's action is done: the prompt shows the new state, and a card picked meanwhile is played now. */
    public void mateDone() {
        mate.done();
    }

    /** "Always OK my partner" was switched on while a team mate's item waits: OK it now. */
    public void onAlwaysOkPartnerChanged() {
        partner.onAlwaysOkChanged();
    }

    /** For the team parts: the prompt shows no choice of its own (a mate's item is shown). */
    void clearChosen() {
        chosenSa = null;
    }

    /** For MateActing: the card picked meanwhile is played now. */
    void replayCard(final Card card, final List<Card> others, final ITriggerEvent event) {
        if (!isFinished()) {
            onCardSelected(card, others, event);
        }
    }

    /** For MateActing: no countdown for a partner's item while a mate acts. */
    void partnerCancel() {
        partner.cancel();
    }

    /** For MateActing: the partner's hold ends and the OK said before is void (the game changed). */
    void newTeamRound() {
        partner.release();
        teamOk.cancel();
        teamOk.release();
        forgetOk();
        watchTeam();
    }

    /**
     * A mate said OK or took it back: the prompt shows it, and the countdown that makes a mate's OK to the
     * enemies' action count for this player starts or stops.
     */
    @Override
    protected void onTeamChanged() {
        if (isFinished() || interrupted || mate.isActive() || isWaitingForMates() || pendingSuggestion != null || partner.item() != null) {
            reshowMessage();
            return;
        }
        final boolean counting = teamOk.isCounting();
        if (!teamOk.isHeld() && teamOk.applies()) {
            if (counting) {
                reshowMessage();
            } else {
                showNormalPrompt();
            }
        } else if (counting) {
            teamOk.cancel();
            showNormalPrompt();
        } else {
            reshowMessage();
        }
    }

    @Override
    protected String teamOkHint() {
        return teamOk.hint();
    }

    /** For TeamOkPrompt: the countdown's second changed. */
    void reshowTeamMessage() {
        reshowMessage();
    }

    /** For TeamOkPrompt: the countdown ended without an OK (the mates' OK no longer counts). */
    void reshowNormalPrompt() {
        if (isOpen() && !isWaitingForMates() && !mate.isActive()) {
            showNormalPrompt();
        }
    }

    /** Ends this prompt without an action; the game thread then performs a pending undo. */
    public void restartPrompt() {
        if (isFinished()) return;
        chosenSa = new ArrayList<>();   // non-null: no end-turn auto-pass, no awaitNextInput
        stop();
    }

    private void showYieldSuggestionPrompt() {
        // State may have flipped between the initial check and now (e.g. async multiplayer click).
        if (isAlreadyYielding()) {
            pendingSuggestion = null;
            pendingSuggestionMessage = null;
            showNormalPrompt();
            return;
        }

        Localizer loc = Localizer.getInstance();
        String fullMessage = pendingSuggestionMessage;
        DeclineScope scope = getController().getYieldController().getDeclineScope(pendingSuggestion.scopePref());
        if (scope == DeclineScope.STACK) {
            fullMessage += "\n" + loc.getMessage("lblYieldSuggestionDeclineHintStack");
        } else if (scope == DeclineScope.TURN) {
            fullMessage += "\n" + loc.getMessage("lblYieldSuggestionDeclineHint");
        }
        showMessage(fullMessage);
        chosenSa = null;
        getController().getGui().updateButtons(getOwner(),
                loc.getMessage("lblAccept"),
                loc.getMessage("lblDecline"),
                true, true, true);
        getController().getGui().alertUser();
    }

    @Override
    protected List<CardView> getActionable() {
        return pendingSuggestion == null ? getController().getActionableCards(false, null) : List.of();
    }

    private void showNormalPrompt() {
        pendingSuggestion = null;
        pendingSuggestionMessage = null;

        showSelection();
        final SpellAbilityStackInstance partnerItem = partner.item();
        if (partnerItem != null) {
            partner.show(partnerItem);
            return;
        }
        showMessage(getTurnPhasePriorityMessage(getController().getGame()));
        chosenSa = null;
        Localizer localizer = Localizer.getInstance();
        /*if (getController().canUndoLastAction()) { //allow undoing with cancel button if can undo last action
            getController().getGui().updateButtons(getOwner(), localizer.getMessage("lblOK"), localizer.getMessage("lblUndo") + " (" + getController().getGame().getStack().getUndoStackSize() + ")", true, true, true);
        }*/
        if (getController().canUndoLastAction()) {
            final UndoManager um = getController().getGame().getUndoManager();
            final int n = um.undosLeft();
            final String undoLabel = localizer.getMessage("lblUndo") + (n > 0 ? " (" + n + ")" : "");
            getController().getGui().updateButtons(getOwner(), localizer.getMessage("lblOK"), undoLabel, true, true, true, true);
        }
        else { //otherwise allow ending turn with cancel button
            getController().getGui().updateButtons(getOwner(), localizer.getMessage("lblOK"), localizer.getMessage("lblEndTurn"), true, true, true);
        }
        // a mate said OK to the enemies' action: OK (n) and Hold, the OK comes by itself
        teamOk.show();
        if (teamOk.isCounting()) {
            reshowMessage(); // with the countdown's hint
        }

        getController().getGui().alertUser();
    }

    private boolean isAlreadyYielding() {
        return getController().getYieldController().isYieldActive();
    }

    private GameView getGameView() {
        return getController().getGui().getGameView();
    }

    private boolean checkHasAvailableActions() {
        Player player = getController().getPlayer();
        if (player == null) return false;
        // Freshened upstream in chooseSpellAbilityToPlay; don't recompute
        return player.getView().hasAvailableActions();
    }

    private boolean shouldShowStackYieldPrompt() {
        GameView gv = getGameView();
        if (gv == null) return false;
        FCollectionView<StackItemView> stack = gv.getStack();
        if (stack == null || stack.isEmpty()) return false;
        return !checkHasAvailableActions();
    }

    private boolean shouldShowNoActionsPrompt() {
        GameView gv = getGameView();
        PlayerView pv = getOwner();
        if (gv == null || pv == null) return false;
        FCollectionView<StackItemView> stack = gv.getStack();
        if (stack != null && !stack.isEmpty()) return false;
        PlayerView currentTurn = gv.getPlayerTurn();
        if (pv.sharesTeamWith(currentTurn)) {
            // Always suppress on player's first turn (no lands/mana yet)
            if (gv.getTurn() <= gv.getPlayers().size()) return false;
            if (getController().getYieldController().getBoolPref(FPref.YIELD_SUPPRESS_ON_OWN_TURN)) return false;
        }
        return !checkHasAvailableActions();
    }

    /** {@inheritDoc} */
    @Override
    protected final void onOk() {
        if (isWaitingForMates() || mate.isActive()) {
            return; // OK said already, or a mate acts: wait
        }
        if (pendingSuggestion != null) {
            // Defensive: state may have flipped (e.g. async multiplayer click).
            if (isAlreadyYielding()) {
                pendingSuggestion = null;
                pendingSuggestionMessage = null;
                stop();
                return;
            }
            // APINA flipped on between display and accept — drop the now-redundant accept (host-local only)
            if (!getController().isRemoteClient()
                    && getController().getYieldController().getBoolPref(FPref.YIELD_AUTO_PASS_NO_ACTIONS)) {
                pendingSuggestion = null;
                pendingSuggestionMessage = null;
                stop();
                return;
            }
            SuggestionType accepted = pendingSuggestion;
            pendingSuggestion = null;
            pendingSuggestionMessage = null;

            PlayerView self = getOwner();
            YieldController yc = getController().getYieldController();
            if (accepted == SuggestionType.STACK_YIELD) {
                yc.setAutoPassUntilStackEmpty(true, true);
                if (self != null) getController().getGui().applyYieldUpdate(
                        new YieldUpdate.StackYield(self, true, true));
            } else if (accepted == SuggestionType.NO_ACTIONS) {
                // UPKEEP because UNTAP has no priority pass — a marker on UNTAP could never fire.
                if (self != null) {
                    boolean atOrPast = YieldController.isPriorityAtOrPastMarker(
                            getGameView(), self, PhaseType.UPKEEP);
                    yc.setMarker(self, PhaseType.UPKEEP, atOrPast);
                    if (getController().isRemoteClient()) getController().getGui().applyYieldUpdate(
                            new YieldUpdate.SetMarker(self, PhaseType.UPKEEP, atOrPast));
                }
            }
            if (isAlreadyYielding()) {
                stop();
            } else {
                showNormalPrompt();
            }
            return;
        }

        passPriority();
    }

    /** Distinct from clicking OK, which accepts a yield suggestion when one is on screen. */
    public void passPriority() {
        if (isFinished()) return;
        passPriority(() -> {
            // with team mates asked at the same time the pass waits for theirs, and may be taken back until then
            okWithMates(() -> {
                getController().macros().addRememberedAction(new PassPriorityAction(
                        getController().getGame().getStack().isEmpty(),
                        getController().getGame().getPhaseHandler().getPhase()));
                stop();
            });
        });
    }

    /** {@inheritDoc} */
    @Override
    protected final void onCancel() {
        if (mate.isActive()) {
            mate.dropQueued(); // the card picked is dropped again
            return;
        }
        if (isWaitingForMates()) {
            if (takeBackOk()) {
                showNormalPrompt();
            }
            return;
        }
        if (teamOk.isCounting()) {
            // "Hold": no OK by itself, the player wants to respond to the enemies' action
            teamOk.hold();
            showNormalPrompt();
            return;
        }
        if (partner.item() != null && !partner.isHeld()) {
            // "Hold": no countdown, the player wants to respond to the team mate's spell
            partner.hold();
            showNormalPrompt();
            return;
        }
        if (pendingSuggestion != null) {
            getController().getYieldController().declineSuggestion(pendingSuggestion);
            pendingSuggestion = null;
            pendingSuggestionMessage = null;
            showNormalPrompt();
            return;
        }

        if (!getController().tryUndoLastAction()) { //undo if possible
            //otherwise end turn; with team mates asked at the same time it waits for theirs, and may be taken back until then
            passPriority(() -> okWithMates(() -> {
                getController().autoPassUntilEndOfTurn();
                stop();
            }));
        }
    }

    @Override
    protected boolean allowAwaitNextInput() {
        return chosenSa == null && !getController().mayAutoPass(); //don't allow awaiting next input if player chose to end the turn or if a spell/ability is chosen
    }

    private void passPriority(final Runnable runnable) {
        if (FModel.getPreferences().getPrefBoolean(FPref.UI_MANA_LOST_PROMPT)) {
            //if gui player has mana floating that will be lost if phase ended right now, prompt before passing priority
            final Game game = getController().getGame();
            if (game.getStack().isEmpty()) { //phase can't end right now if stack isn't empty
                Player player = getController().getPlayer();
                if (player != null && player.getManaPool().willManaBeLostAtEndOfPhase() && player.getLobbyPlayer() == GamePlayerUtil.getGuiPlayer()) {
                    //must invoke in game thread so dialog can be shown on mobile game
                    ThreadUtil.invokeInGameThread(() -> {
                        Localizer localizer = Localizer.getInstance();
                        String message = localizer.getMessage("lblYouHaveManaFloatingInYourManaPoolCouldBeLostIfPassPriority");
                        if (player.getManaPool().hasBurn()) {
                            message += " " + localizer.getMessage("lblYouWillTakeManaBurnDamageEqualAmountFloatingManaLostThisWay");
                        }
                        if (getController().getGui().showConfirmDialog(message, localizer.getMessage("lblManaFloating"), localizer.getMessage("lblOK"), localizer.getMessage("lblCancel"))) {
                            runnable.run();
                        }
                    });
                    return;
                }
            }
        }
        runnable.run(); //just pass priority immediately if no mana floating that would be lost
    }

    public List<SpellAbility> getChosenSa() { return chosenSa; }

    @Override
    protected boolean onCardSelected(final Card card, final List<Card> otherCardsToSelect, final ITriggerEvent triggerEvent) {
        // remove unplayable unless triggerEvent specified, in which case unplayable may be shown as disabled options
        // (so shortcuts are constant regardless of game state)
        List<SpellAbility> abilities = card.getAllPossibleAbilities(getController().getPlayer(), triggerEvent == null); 
        if (abilities.isEmpty()) {
            return false;
        }
        if (mate.isActive()) {
            // the mate is in the middle of its action: the card is played right after it
            mate.queue(card, otherCardsToSelect, triggerEvent);
            return true;
        }
        if (isWaitingForMates()) {
            if (!takeBackOk()) {
                return false; // too late: the team passed
            }
            showNormalPrompt(); // acting takes the pass back
        }
        // no OK for a team mate's spell while the player chooses what to play
        final boolean partnerWaiting = partner.item() != null && !partner.isHeld();
        partner.hold();
        // nor does a mate's OK count for the player
        final boolean teamWaiting = teamOk.isCounting();
        teamOk.hold();

        final SpellAbility ability = getController().getAbilityToPlay(card, abilities, triggerEvent);
        if (ability == null && !isFinished()) {
            // nothing chosen after all: the mates' OK counts again (a mate may have said OK during the choice)
            teamOk.release();
            if (partnerWaiting || teamWaiting || teamOk.applies()) {
                // and the team mate's spell is OK'd by itself again (and so is an OK taken back)
                if (partnerWaiting) {
                    partner.release();
                }
                showNormalPrompt();
            }
        }
        if (ability != null) {
            chosenSa = new ArrayList<>();
            chosenSa.add(ability);
            if (otherCardsToSelect != null && ability.isManaAbility()) {
                //if mana ability activated, activate same ability on other cards to select if possible
                String abStr = ability.toUnsuppressedString();
                for (Card c : otherCardsToSelect) {
                    for (SpellAbility ab : c.getAllPossibleAbilities(getController().getPlayer(), true)) {
                        if (ab.toUnsuppressedString().equals(abStr)) {
                            chosenSa.add(ab);
                            break;
                        }
                    }
                }
            }
            stop();
    	}
        return true; //still return true if user cancelled selecting an ability to prevent selecting another card
    }

    @Override
    public String getActivateAction(final Card card) {
        final List<SpellAbility> abilities = card.getAllPossibleAbilities(getController().getPlayer(), true); 
        if (abilities.isEmpty()) {
            return null;
        }
        final SpellAbility sa = abilities.get(0);
        if (sa.isSpell()) {
            return Localizer.getInstance().getMessage("lblCastSpell");
        }
        if (sa.isLandAbility()) {
            return Localizer.getInstance().getMessage("lblPlayLand");
        }
        return Localizer.getInstance().getMessage("lblActivateAbility");
    }

    @Override
    public boolean selectAbility(final SpellAbility ab) {
    	if (ab != null) {
            if (mate.isActive()) {
                return false; // a mate acts: pick its card instead, it waits
            }
            if (isWaitingForMates() && !takeBackOk()) {
                return false; // too late: the team passed
            }
            partner.hold();
            teamOk.hold();
    	    chosenSa = new ArrayList<>();
            chosenSa.add(ab);
            stop();
            return true;
        }
    	return false;
    }
}
