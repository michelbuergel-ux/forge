package forge.gamemodes.match.input;

import java.util.concurrent.ScheduledFuture;

import forge.game.Game;
import forge.game.phase.TeamReady;
import forge.game.player.Player;
import forge.game.spellability.SpellAbilityStackInstance;
import forge.util.Localizer;
import forge.util.ThreadUtil;

/**
 * Shared team turns with streamlined priority (Hydra Adventure): when a team mate said OK to an enemy's spell
 * or ability (or to a stop in the enemies' turn), the other heads' prompts OK by themselves after a short
 * countdown, unless the player holds or starts to act. One OK thus counts for the whole team. Part of an
 * InputPassPriority.
 */
final class TeamOkPrompt {
    private final InputPassPriority inp;
    /** The running countdown, if any. */
    private ScheduledFuture<?> countdown;
    private int secondsLeft;
    /** The player pressed Hold (or started to act): no countdown for this prompt any more. */
    private volatile boolean held;

    TeamOkPrompt(final InputPassPriority inp0) {
        inp = inp0;
    }

    boolean isHeld() {
        return held;
    }

    /** A new round of the team's decision: the hold is over. */
    void release() {
        held = false;
    }

    /**
     * Does a mate's OK count for this player now? Only in a game with streamlined priority and shared team turns,
     * with mates asked at the same time of which one said OK already, and while the enemies act: their spell or
     * ability on top of the stack, or an empty stack in their turn.
     */
    boolean applies() {
        final Game game = inp.getController().getGame();
        final Player me = inp.getController().getPlayer();
        if (game == null || me == null || !game.getRules().hasStreamlinedPriority() || !game.getRules().hasSharedTeamTurns()) {
            return false;
        }
        final TeamReady team = game.getPhaseHandler().getTeamReady();
        if (team == null || team.readyMates(me).isEmpty()) {
            return false;
        }
        if (game.getStack().isEmpty()) {
            final Player turn = game.getPhaseHandler().getPlayerTurn();
            return turn != null && turn.isOpponentOf(me);
        }
        final SpellAbilityStackInstance top = game.getStack().peek();
        final Player by = top == null ? null : top.getActivatingPlayer();
        return by != null && by.isOpponentOf(me);
    }

    synchronized boolean isCounting() {
        return countdown != null;
    }

    /** The hint on the prompt while the countdown runs; null if none runs. */
    synchronized String hint() {
        return countdown == null ? null : Localizer.getInstance().getMessage("lblTeamOkAuto", String.valueOf(secondsLeft));
    }

    /** The prompt is shown: the countdown starts if a mate's OK counts now (it goes on if it runs already). */
    void show() {
        if (held || !applies()) {
            cancel();
            return;
        }
        synchronized (this) {
            if (countdown == null) {
                secondsLeft = InputPassPriority.TEAM_AUTO_OK_SECONDS;
                countdown = ThreadUtil.delay(1000, this::tick);
            }
        }
        showButtons();
    }

    private void showButtons() {
        final Localizer loc = Localizer.getInstance();
        final int left;
        synchronized (this) {
            left = secondsLeft;
        }
        inp.getController().getGui().updateButtons(inp.getOwner(), loc.getMessage("lblOK") + " (" + left + ")",
                loc.getMessage("lblHold"), true, true, true);
    }

    /** One second of the countdown has passed; at zero the player says OK too. */
    private void tick() {
        synchronized (this) {
            if (countdown == null || inp.isFinished() || held) {
                return;
            }
            secondsLeft--;
            if (secondsLeft > 0) {
                countdown = ThreadUtil.delay(1000, this::tick);
            } else {
                countdown = null;
            }
        }
        if (isCounting()) {
            showButtons();
            inp.reshowTeamMessage();
            return;
        }
        if (applies() && inp.isOpen()) {
            inp.passPriority();
        } else {
            inp.reshowNormalPrompt();
        }
    }

    synchronized void cancel() {
        if (countdown != null) {
            countdown.cancel(false);
            countdown = null;
        }
    }

    /** The player holds or starts to act: no countdown for this prompt any more. */
    void hold() {
        held = true;
        cancel();
    }
}
