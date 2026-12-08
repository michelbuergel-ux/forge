package forge.ai;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.phase.TeamReady;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.gamemodes.match.input.InputPassPriority;
import forge.gui.interfaces.IGuiGame;
import forge.player.PlayerControllerHuman;

/**
 * Hydra fights (shared team turns, streamlined priority): once a head said OK to the enemies' spell, its mates'
 * prompts say OK by themselves after a short countdown, unless they hold.
 */
public class TeamOkCountdownTest extends AITest {

    /** A head asked at the same time as its mates, answering through a script. */
    private static final class ScriptedHead extends PlayerControllerAi {
        volatile java.util.function.Supplier<List<SpellAbility>> script = () -> null;

        ScriptedHead(final Game game, final Player p) {
            super(game, p, p.getLobbyPlayer());
        }

        @Override
        public List<SpellAbility> chooseSpellAbilityToPlay() {
            return script.get();
        }

        @Override
        public boolean canChooseSpellAbilityConcurrently() {
            return true;
        }
    }

    /** A screen that shows nothing and chooses nothing. */
    private static IGuiGame silentScreen() {
        return (IGuiGame) Proxy.newProxyInstance(IGuiGame.class.getClassLoader(), new Class<?>[] { IGuiGame.class }, (proxy, method, args) -> {
            final Class<?> type = method.getReturnType();
            if (type == boolean.class) {
                return false;
            } else if (type == int.class || type == long.class || type == short.class || type == byte.class) {
                return 0;
            } else if (type == double.class || type == float.class) {
                return 0.0;
            } else if (type == char.class) {
                return ' ';
            } else if (type == List.class) {
                return java.util.Collections.emptyList();
            } else if ("hashCode".equals(method.getName())) {
                return System.identityHashCode(proxy);
            } else if ("equals".equals(method.getName())) {
                return proxy == args[0];
            }
            return null;
        });
    }

    private void castBy(final Game game, final Player p) {
        final Card bears = addCardToZone("Grizzly Bears", p, ZoneType.Hand);
        final SpellAbility sa = bears.getSpellAbilities().get(0);
        sa.setActivatingPlayer(p);
        game.getStack().addAndUnfreeze(sa);
    }

    private static void await(final CountDownLatch latch) {
        try {
            AssertJUnit.assertTrue("timed out", latch.await(20, TimeUnit.SECONDS));
        } catch (final InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean closesWithin(final InputPassPriority prompt, final long millis) throws InterruptedException {
        final long until = System.currentTimeMillis() + millis;
        while (System.currentTimeMillis() < until) {
            if (!prompt.isOpen()) {
                return true;
            }
            Thread.sleep(100);
        }
        return !prompt.isOpen();
    }

    /**
     * Runs one round of team priority: a2 (scripted) says OK when told to; a1 is a person's prompt, handed to the
     * check while the round is on. The round ends when a1's prompt said OK (or the check made it).
     */
    private void round(final Game game, final boolean a2SaysOkFirst, final BiConsumer<InputPassPriority, Runnable> check) {
        final Player a1 = game.getPlayers().get(0);
        final Player a2 = game.getPlayers().get(2);
        final ScriptedHead c1 = new ScriptedHead(game, a1);
        final ScriptedHead c2 = new ScriptedHead(game, a2);
        a1.dangerouslySetController(c1);
        a2.dangerouslySetController(c2);
        game.getRules().setStreamlinedPriority(true);

        final CountDownLatch a2Ok = new CountDownLatch(1);
        final CountDownLatch mayOk = new CountDownLatch(a2SaysOkFirst ? 0 : 1);
        final CountDownLatch a2Done = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        c2.script = () -> {
            await(mayOk);
            final TeamReady team = game.getPhaseHandler().getTeamReady();
            if (team.ready(a2, a2Done::countDown)) {
                a2Ok.countDown();
                await(a2Done);
            } else {
                a2Ok.countDown();
            }
            return null;
        };
        c1.script = () -> {
            try {
                if (a2SaysOkFirst) {
                    await(a2Ok);
                }
                final PlayerControllerHuman human = new PlayerControllerHuman(game, a1, new forge.player.LobbyPlayerHuman("a1"));
                human.setGui(silentScreen());
                final InputPassPriority prompt = new InputPassPriority(human);
                final Method watch = forge.gamemodes.match.input.InputSyncronizedBase.class.getDeclaredMethod("watchTeam");
                watch.setAccessible(true);
                watch.invoke(prompt);
                prompt.showMessage();
                check.accept(prompt, mayOk::countDown);
                mayOk.countDown();
                if (prompt.isOpen()) {
                    prompt.passPriority(); // the check is over: the round ends
                }
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
                mayOk.countDown();
                final TeamReady team = game.getPhaseHandler().getTeamReady();
                if (team != null) {
                    team.answered(a1);
                }
            }
            return null;
        };
        game.getPhaseHandler().mainLoopStep();
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }

    @Test(timeOut = 60000)
    public void testAMatesOkToAnEnemySpellCountsAfterTheCountdown() {
        final Game game = initAndCreateTeamGame();
        castBy(game, game.getPlayers().get(1)); // b1, an enemy
        round(game, true, (prompt, mateOk) -> {
            try {
                AssertJUnit.assertTrue("not at once", prompt.isOpen());
                AssertJUnit.assertTrue("the mate's OK counts for a1 after the countdown",
                        closesWithin(prompt, InputPassPriority.TEAM_AUTO_OK_SECONDS * 1000L + 3000));
            } catch (final InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test(timeOut = 60000)
    public void testTheCountdownStartsWhenTheMateSaysOkWhileThePromptIsOpen() {
        final Game game = initAndCreateTeamGame();
        castBy(game, game.getPlayers().get(1));
        round(game, false, (prompt, mateOk) -> {
            try {
                AssertJUnit.assertFalse("nobody said OK yet: no countdown", closesWithin(prompt, 1500));
                mateOk.run();
                AssertJUnit.assertTrue("a2's OK starts a1's countdown on the open prompt",
                        closesWithin(prompt, InputPassPriority.TEAM_AUTO_OK_SECONDS * 1000L + 3000));
            } catch (final InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
        AssertJUnit.assertFalse("the team passed", game.getPhaseHandler().getPriorityPlayer().sameTeam(game.getPlayers().get(0)));
    }

    @Test(timeOut = 60000)
    public void testHoldStopsTheCountdown() {
        final Game game = initAndCreateTeamGame();
        castBy(game, game.getPlayers().get(1));
        round(game, true, (prompt, mateOk) -> {
            try {
                final Method cancel = InputPassPriority.class.getDeclaredMethod("onCancel");
                cancel.setAccessible(true);
                cancel.invoke(prompt); // Hold
                AssertJUnit.assertFalse("held: a1 decides itself",
                        closesWithin(prompt, InputPassPriority.TEAM_AUTO_OK_SECONDS * 1000L + 1500));
            } catch (final Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test(timeOut = 60000)
    public void testNoCountdownInTheOwnTurnWithAnEmptyStack() {
        final Game game = initAndCreateTeamGame(); // a1's main phase
        round(game, true, (prompt, mateOk) -> {
            try {
                AssertJUnit.assertFalse("the own turn: a mate's OK does not end a1's main phase",
                        closesWithin(prompt, InputPassPriority.TEAM_AUTO_OK_SECONDS * 1000L + 1500));
            } catch (final InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
    }
}
