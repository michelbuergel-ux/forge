package forge.ai;

import java.util.ArrayList;
import java.util.List;

import com.google.common.collect.Lists;

import forge.GuiDesktop;
import forge.StaticData;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.GameRules;
import forge.game.GameStage;
import forge.game.GameType;
import forge.game.Match;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.card.CardFactory;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.gui.GuiBase;
import forge.item.IPaperCard;
import forge.item.PaperToken;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;

import org.testng.annotations.BeforeMethod;

public class AITest {
    private static boolean initialized = false;

    // One-time card DB load must run outside any @Test(timeOut) window, or a timeout interrupt mid-load corrupts the shared StaticData cache.
    @BeforeMethod
    public void initializeModel() {
        if (initialized) {
            return;
        }
        // a fight broken off in a test writes its record of a stuck fight here, not into the user's folder
        if (System.getProperty("forge.hex.dumpDir") == null) {
            System.setProperty("forge.hex.dumpDir", new java.io.File(System.getProperty("java.io.tmpdir"), "forge-test-hex-dumps").getPath());
        }
        // and the campaigns saved in a test (with their backups) go here
        if (System.getProperty("forge.hex.saveDir") == null) {
            System.setProperty("forge.hex.saveDir", new java.io.File(System.getProperty("java.io.tmpdir"), "forge-test-hex-saves").getPath());
        }
        GuiBase.setInterface(new GuiDesktop());
        FModel.initialize(null, preferences -> {
            preferences.setPref(FPref.LOAD_CARD_SCRIPTS_LAZILY, false);
            preferences.setPref(FPref.UI_LANGUAGE, "en-US");
            return null;
        });
        initialized = true;
    }

    protected Game initAndCreateGame() {
        // need to be done after FModel.initialize, or the Localizer isn't loaded yet
        List<RegisteredPlayer> players = Lists.newArrayList();
        // one deck each: with a shared Deck, a key card list set for one player was the list of both (#13037)
        players.add(new RegisteredPlayer(new Deck()).setPlayer(new LobbyPlayerAi("p2", null)));
        players.add(new RegisteredPlayer(new Deck()).setPlayer(new LobbyPlayerAi("p1", null)));
        GameRules rules = new GameRules(GameType.Constructed);
        Match match = new Match(rules, players, "Test");
        Game game = new Game(players, rules, match);
        Player p = game.getPlayers().get(1);
        game.setAge(GameStage.Play);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p);
        game.getPhaseHandler().onStackResolved();
        // game.getAction().checkStateEffects(true);

        return game;
    }

    protected Game initAndCreateThreePlayerGame() {
        initAndCreateGame();

        List<RegisteredPlayer> players = Lists.newArrayList();
        Deck d1 = new Deck();
        players.add(new RegisteredPlayer(d1).setPlayer(new LobbyPlayerAi("opponent", null)));
        players.add(new RegisteredPlayer(d1).setPlayer(new LobbyPlayerAi("ai", null)));
        players.add(new RegisteredPlayer(d1).setPlayer(new LobbyPlayerAi("ally", null)));

        GameRules rules = new GameRules(GameType.Constructed);
        Match match = new Match(rules, players, "Test");
        Game game = new Game(players, rules, match);
        Player ai = game.getPlayers().get(1);
        game.setAge(GameStage.Play);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        game.getPhaseHandler().onStackResolved();
        return game;
    }

    /**
     * A 2-vs-2 game with shared team turns (Multi-Headed Giant): seats a1, b1, a2, b2, the teams
     * sitting alternately; it is a1's (and so team a's) first main phase.
     */
    protected Game initAndCreateTeamGame() {
        initAndCreateGame();
        List<RegisteredPlayer> players = Lists.newArrayList();
        final String[] names = {"a1", "b1", "a2", "b2"};
        for (int i = 0; i < names.length; i++) {
            final RegisteredPlayer rp = new RegisteredPlayer(new Deck()).setPlayer(new LobbyPlayerAi(names[i], null));
            rp.setTeamNumber(i % 2);
            players.add(rp);
        }
        GameRules rules = new GameRules(GameType.Constructed);
        rules.setSharedTeamTurns(true);
        Match match = new Match(rules, players, "Test");
        Game game = new Game(players, rules, match);
        game.setAge(GameStage.Play);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, game.getPlayers().get(0));
        game.getPhaseHandler().onStackResolved();
        return game;
    }

    protected void gameLoopUntilNextPhase(Game game) {
        int maxIterations = 100;
        int iterations = 0;
        PhaseType currentPhase = game.getPhaseHandler().getPhase();
        while (!game.isGameOver() && iterations < maxIterations) {
            game.getPhaseHandler().mainLoopStep();
            iterations++;
            if (!game.getPhaseHandler().is(currentPhase)) {
                break;
            }
        }
    }

    protected int countCardsWithName(Game game, String name) {
        return countCardsWithName(game, name, ZoneType.Battlefield);
    }

    protected int countCardsWithName(Game game, String name, ZoneType type) {
        int i = 0;
        for (Card c : game.getCardsIn(type)) {
            if (c.getName().equals(name)) {
                i++;
            }
        }
        return i;
    }

    protected Card findCardWithName(Game game, String name) {
        for (Card c : game.getCardsIn(ZoneType.Battlefield)) {
            if (c.getName().equals(name)) {
                return c;
            }
        }
        return null;
    }

    protected SpellAbility findSAWithPrefix(Card c, String prefix) {
        return findSAWithPrefix(c.getSpellAbilities(), prefix);
    }
    protected SpellAbility findSAWithPrefix(Iterable<SpellAbility> abilities, String prefix) {
        for (SpellAbility sa : abilities) {
            if (sa.getDescription().startsWith(prefix)) {
                return sa;
            }
        }
        return null;
    }

    protected Card createCard(String name, Player p) {
        IPaperCard paperCard = FModel.getMagicDb().getCommonCards().getCard(name);
        if (paperCard == null) {
            StaticData.instance().attemptToLoadCard(name);
            paperCard = FModel.getMagicDb().getCommonCards().getCard(name);
        }
        return Card.fromPaperCard(paperCard, p);
    }

    protected Card addCardToZone(String name, Player p, ZoneType zone) {
        Card c = createCard(name, p);
        // card need a new Timestamp otherwise Static Abilities might collide
        c.setGameTimestamp(p.getGame().getNextTimestamp());
        p.getZone(zone).add(c);
        return c;
    }

    protected Card addCard(String name, Player p) {
        return addCardToZone(name, p, ZoneType.Battlefield);
    }

    protected List<Card> addCards(String name, int count, Player p) {
        List<Card> cards = Lists.newArrayList();
        for (int i = 0; i < count; i++) {
            cards.add(addCard(name, p));
        }
        return cards;
    }

    protected Card createToken(String name, Player p) {
        PaperToken token = FModel.getMagicDb().getAllTokens().getToken(name);
        if (token == null) {
            System.out.println("Failed to find token name " + name);
            return null;
        }
        return CardFactory.getCard(token, p, p.getGame());
    }

    protected List<Card> addTokens(String name, int amount, Player p) {
        List<Card> cards = new ArrayList<>();

        for(int i = 0; i < amount; i++) {
            cards.add(addToken(name, p));
        }

        return cards;
    }

    protected Card addToken(String name, Player p) {
        Card c = createToken(name, p);
        // card need a new Timestamp otherwise Static Abilities might collide
        c.setGameTimestamp(p.getGame().getNextTimestamp());
        p.getZone(ZoneType.Battlefield).add(c);
        return c;
    }

    protected void fillLibrary(Player player, int count) {
        for (int i = 0; i < count; i++) {
            addCardToZone("Runeclaw Bear", player, ZoneType.Library);
        }
    }

    protected void moveToMain2(Game game, Player player) {
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, player);
        game.getAction().checkStateEffects(true);
    }

    protected void playUntilStackClear(Game game) {
        do {
            game.getPhaseHandler().mainLoopStep();
        } while (!game.isGameOver() && !game.getStack().isEmpty());
    }

    protected void playUntilPhase(Game game, PhaseType phase) {
        do {
            game.getPhaseHandler().mainLoopStep();
        } while (!game.isGameOver() && !game.getPhaseHandler().is(phase));
    }

    protected void playUntilNextTurn(Game game) {
        Player current = game.getPhaseHandler().getPlayerTurn();
        do {
            game.getPhaseHandler().mainLoopStep();
        } while (!game.isGameOver() && game.getPhaseHandler().isPlayerTurn(current));
    }

    protected String gameStateToString(Game game) {
        StringBuilder sb = new StringBuilder();
        for (ZoneType zone : ZoneType.values()) {
            CardCollectionView cards = game.getCardsIn(zone);
            if (!cards.isEmpty()) {
                sb.append("Zone ").append(zone.name()).append(":\n");
                for (Card c : game.getCardsIn(zone)) {
                    sb.append("  ").append(c);
                    if (c.isTapped()) {
                        sb.append(" (T)");
                    }
                    sb.append("\n");
                }
            }
        }
        return sb.toString();
    }
}
