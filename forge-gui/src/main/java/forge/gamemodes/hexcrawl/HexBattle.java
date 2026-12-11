package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import forge.LobbyPlayer;
import forge.deck.Deck;
import forge.game.GameRules;
import forge.game.GameType;
import forge.game.player.RegisteredPlayer;
import forge.gamemodes.match.HostedMatch;
import forge.gui.GuiBase;
import forge.gui.interfaces.IGuiGame;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.player.GamePlayerUtil;

/**
 * Starts the fight of a campaign: all heads of the party as one Multi-Headed Giant team
 * (shared turns and life) against the enemy, on this computer. Heads marked as companions,
 * and every head after the first human one, are played by the AI.
 */
public final class HexBattle {
    static {
        forge.gamemodes.match.FleeVote.setCounter(HexBattle::voteFlee);
    }

    public static final int PARTY_TEAM = 0;
    public static final int ENEMY_TEAM = 1;

    /** How a fight ended for the party. */
    public enum Result { WON, LOST, FLED }

    /** Told (on the game thread) how a fight ended and what every head did in it. */
    public interface FightEnd {
        void finished(Result result, HexFightSummary summary);
    }

    private static Result resultOf(final HexFight fight, final forge.game.Game game) {
        if (fight.hasFled()) {
            return Result.FLED;
        }
        return partyWon(game) ? Result.WON : Result.LOST;
    }

    /** A head of the party votes to flee from the fight running on this computer (or to fight on). */
    public static void voteFlee(final forge.game.player.Player voter, final boolean flee) {
        final HexFight fight = HexFight.current();
        if (fight != null) {
            fight.vote(voter, flee);
        }
    }

    private HexBattle() { }

    /** The players of the fight, in seat order: the heads first, the enemy last. */
    public static List<RegisteredPlayer> createPlayers(final HexCampaign campaign, final HexEncounter enc, final boolean allAi) {
        final HexContent content = HexContent.get();
        campaign.readyDecksForFight(); // a deck still being built does not fight
        final List<RegisteredPlayer> players = new ArrayList<>();
        boolean humanSeated = allAi;
        int avatar = 0;
        for (final HexPlayer p : campaign.players) {
            final Deck deck = content.toDeck(p.name, p.deck);
            final RegisteredPlayer rp = new RegisteredPlayer(deck);
            final LobbyPlayer lobbyPlayer;
            if (!p.ai && !humanSeated) {
                humanSeated = true;
                lobbyPlayer = GamePlayerUtil.getGuiPlayer(p.name, avatar, 0, false);
            } else {
                lobbyPlayer = GamePlayerUtil.createAiPlayer(p.name, avatar);
            }
            avatar++;
            rp.setPlayer(lobbyPlayer);
            rp.setTeamNumber(PARTY_TEAM);
            rp.setStartingLife(campaign.partyStartLife());
            applyRelics(campaign, p, rp);
            applyPerksAndEvents(campaign, p, rp);
            players.add(rp);
        }
        addEnemies(campaign, enc, players, avatar);
        return players;
    }

    /**
     * The enemy side: the enemy itself with its equipment in play and, against a party of
     * several heads, more heads: copies of a boss or task enemy, the followers of any other enemy.
     * They are one team with shared turns and a shared life total.
     */
    private static void addEnemies(final HexCampaign campaign, final HexEncounter enc, final List<RegisteredPlayer> players, final int firstAvatar) {
        final HexContent content = HexContent.get();
        final int life = campaign.enemyLife(enc);
        int avatar = firstAvatar;
        final RegisteredPlayer enemy = new RegisteredPlayer(enc.doppelganger ? mirrorDeck(campaign, enc, 0)
                : enc.collector ? collectorDeck(campaign, enc) : content.loadEnemyDeck(enc));
        enemy.setPlayer(GamePlayerUtil.createAiPlayer(enc.enemyName, avatar++));
        enemy.setTeamNumber(ENEMY_TEAM);
        enemy.setStartingLife(life);
        addEquipment(enemy, enc);
        if (enc.doppelganger) {
            mirrorRelics(campaign, enc, 0, enemy, players);
        }
        if (enc.collector) {
            // the Collector casts a spell for free every turn (and from New Game Plus on, from the party's own libraries too)
            final List<forge.item.IPaperCard> engine = new ArrayList<>();
            addStartCards(engine, campaign.cycle > 1 ? java.util.Arrays.asList(HexCampaign.COLLECTOR_ENGINE, HexCampaign.COLLECTOR_ENGINE_HARD)
                    : java.util.Collections.singletonList(HexCampaign.COLLECTOR_ENGINE));
            enemy.addExtraCardsOnBattlefield(engine);
        }
        // an archmage brings its presence and the card that awakens it at half life (the lead head only:
        // the life total is shared, and one awakening is enough)
        final List<forge.item.IPaperCard> bossCards = content.bossCommandCards(enc, campaign.cycle);
        if (!bossCards.isEmpty()) {
            enemy.addExtraCardsInCommandZone(bossCards);
        }
        applyEnemyRelics(campaign, enemy);
        applyCycle(campaign, enc, enemy, 1);
        if (enc.secretBoss) {
            enemy.setEnableETBCountersEffect(true); // Arzakon's planeswalker enters with its loyalty (else it dies at once)
        }
        // a dungeon's enchantments or artifacts (the five-colour dungeon has two): on the enemy's side, they affect everybody
        final List<forge.item.IPaperCard> rules = new java.util.ArrayList<>();
        for (final String ruleCard : campaign.dungeonRuleCards(enc)) {
            final forge.item.IPaperCard rule = content.findStartCard(ruleCard);
            if (rule != null) {
                rules.add(rule);
            }
        }
        if (!rules.isEmpty()) {
            enemy.addExtraCardsOnBattlefield(rules);
        }
        players.add(enemy);
        if (enc.archenemy) {
            // an archenemy fights alone, with a deck of schemes (the same ones each time this fight is set up)
            enemy.setSchemes(content.schemeDeck(new java.util.Random(campaign.seed * 31 + campaign.fights() * 7919L + enc.questId)));
            return;
        }
        if (enc.doppelganger) {
            // every head of a doppelganger plays the deck of another head of the party, and wears its relics
            for (int n = 2; n <= campaign.enemyHeads(); n++) {
                final RegisteredPlayer rp = new RegisteredPlayer(mirrorDeck(campaign, enc, n - 1));
                rp.setPlayer(GamePlayerUtil.createAiPlayer(enc.enemyName + " " + n, avatar++));
                rp.setTeamNumber(ENEMY_TEAM);
                rp.setStartingLife(life);
                mirrorRelics(campaign, enc, n - 1, rp, players);
                applyCycle(campaign, enc, rp, n);
                players.add(rp);
            }
            return;
        }
        if (enc.headsAlike()) {
            for (int n = 2; n <= campaign.enemyHeads(); n++) {
                final RegisteredPlayer rp = new RegisteredPlayer(enc.collector ? collectorDeck(campaign, enc) : content.loadEnemyDeck(enc));
                rp.setPlayer(GamePlayerUtil.createAiPlayer(enc.enemyName + " " + n, avatar++)); // every player needs a name of its own
                rp.setTeamNumber(ENEMY_TEAM);
                rp.setStartingLife(life);
                addEquipment(rp, enc);
                applyCycle(campaign, enc, rp, n);
                players.add(rp);
            }
            return;
        }
        int head = 2;
        for (final HexEncounter follower : content.followers(enc, campaign.enemyHeads() - 1)) {
            final RegisteredPlayer rp = new RegisteredPlayer(content.loadEnemyDeck(follower));
            rp.setPlayer(GamePlayerUtil.createAiPlayer(follower.enemyName, avatar++));
            rp.setTeamNumber(ENEMY_TEAM);
            rp.setStartingLife(life);
            applyCycle(campaign, enc, rp, head++);
            players.add(rp);
        }
    }

    /**
     * The Collector's deck: its own deck (an Adventure enemy's, of the vault's colour), with up to a third of its spells
     * swapped for spells the party lost that suit its colours, each for one of the same kind and a similar cost. The
     * same every time the fight is set up.
     */
    static Deck collectorDeck(final HexCampaign campaign, final HexEncounter enc) {
        final HexContent content = HexContent.get();
        final Deck own = content.loadEnemyDeck(enc);
        final List<String> names = new ArrayList<>();
        for (final java.util.Map.Entry<forge.item.PaperCard, Integer> e : own.getMain()) {
            for (int i = 0; i < e.getValue(); i++) {
                names.add(e.getKey().getName());
            }
        }
        final byte colours = content.deckColors(names);
        final List<String> lost = new ArrayList<>();
        for (final HexPlayer p : campaign.players) {
            for (final String card : p.lostCards) {
                final forge.item.PaperCard paper = content.getCard(card);
                if (paper == null || paper.getRules().getType().isLand()) {
                    continue; // lands lie in its hoard
                }
                final byte bits = paper.getRules().getColor().getColor();
                if ((bits & ~colours) == 0) {
                    lost.add(card); // of its colours (or colourless)
                }
            }
        }
        java.util.Collections.sort(lost);
        java.util.Collections.shuffle(lost, new java.util.Random(campaign.seed * 31L + enc.q * 977L + enc.r));
        int spells = 0;
        for (final String name : names) {
            final forge.item.PaperCard paper = content.getCard(name);
            spells += paper != null && !paper.getRules().getType().isLand() ? 1 : 0;
        }
        final int swaps = Math.min(lost.size(), spells / 3);
        for (int i = 0; i < swaps; i++) {
            final forge.item.PaperCard in = content.getCard(lost.get(i));
            final boolean creature = in.getRules().getType().isCreature();
            final int cost = in.getRules().getManaCost().getCMC();
            int best = -1;
            for (int j = 0; j < names.size(); j++) {
                final forge.item.PaperCard out = content.getCard(names.get(j));
                if (out == null || out.getRules().getType().isLand() || out.getRules().getType().isCreature() != creature
                        || lost.subList(0, i).contains(names.get(j))) {
                    continue;
                }
                final int diff = Math.abs(out.getRules().getManaCost().getCMC() - cost);
                if (best < 0 || diff < Math.abs(content.getCard(names.get(best)).getRules().getManaCost().getCMC() - cost)) {
                    best = j;
                }
            }
            if (best >= 0) {
                names.set(best, lost.get(i));
            }
        }
        return content.toDeck(enc.enemyName, names);
    }

    /** The deck a doppelganger's head plays (0 for the first): the deck of a head of the party (see HexCampaign#mirroredHeads). */
    private static Deck mirrorDeck(final HexCampaign campaign, final HexEncounter enc, final int head) {
        final List<HexPlayer> heads = campaign.mirroredHeads(enc);
        final HexPlayer p = heads.get(head % heads.size());
        return HexContent.get().toDeck(enc.enemyName, p.deck);
    }

    /**
     * A doppelganger's head (0 for the first) wears the relics of the head of the party it mirrors, as that head does:
     * cards in play and in the command zone, an avatar, a different hand (their life is in the enemy's shared life,
     * see HexCampaign#enemyLife). What those relics do to their wearer's enemy is done to the party: the cards go to
     * the mirrored head (its life is in the party's, see HexCampaign#partyStartLife).
     * @param players the players seated so far: the heads of the party first, in the campaign's order
     */
    private static void mirrorRelics(final HexCampaign campaign, final HexEncounter enc, final int head, final RegisteredPlayer rp,
            final List<RegisteredPlayer> players) {
        final List<HexPlayer> heads = campaign.mirroredHeads(enc);
        final HexPlayer p = heads.get(head % heads.size());
        applyRelics(campaign, p, rp);
        final int seat = campaign.players.indexOf(p);
        if (head >= heads.size() || seat < 0 || seat >= players.size()) {
            return; // a head mirrored twice turns its relics against the party once
        }
        final List<forge.item.IPaperCard> againstParty = new ArrayList<>();
        for (final String name : p.relics) {
            final HexRelic relic = HexContent.get().getRelic(name);
            if (relic != null) {
                addStartCards(againstParty, relic.enemyBattlefield);
            }
        }
        if (!againstParty.isEmpty()) {
            players.get(seat).addExtraCardsOnBattlefield(againstParty);
        }
    }

    /**
     * New Game Plus: what every enemy head gets in this cycle (the extra life is in the shared
     * life total already). The cards in play are the same each time the fight is set up.
     */
    private static void applyCycle(final HexCampaign campaign, final HexEncounter enc, final RegisteredPlayer rp, final int head) {
        final HexContent content = HexContent.get();
        final int hand = campaign.advantage(HexAdvantage.HAND);
        if (hand > 0) {
            rp.setStartingHand(rp.getStartingHand() + hand);
        }
        final List<forge.item.IPaperCard> inPlay = new ArrayList<>();
        // New Game Plus: the region's rule (swamp: a Zombie, plains: a Soldier, mountain: a Goblin)
        final HexBiomeRule biome = HexBiomeRule.forFight(campaign, enc);
        if (biome != null && biome.enemyToken != null) {
            final forge.item.IPaperCard token = content.findStartCard(biome.enemyToken);
            if (token != null) {
                inPlay.add(token);
            }
        }
        final forge.item.PaperCard land = content.getCard(enc.color.getBasicLand());
        for (int i = 0; land != null && i < campaign.advantage(HexAdvantage.LANDS); i++) {
            inPlay.add(land);
        }
        final java.util.Random rnd = new java.util.Random(enc.enemyName.hashCode() * 31L + enc.q * 131L + enc.r * 17L
                + campaign.cycle * 7919L + head * 104729L);
        for (int i = 0; i < campaign.advantage(HexAdvantage.BATTLEFIELD); i++) {
            final forge.item.IPaperCard card = content.advantageCard(enc.color, rnd);
            if (card != null) {
                inPlay.add(card);
            }
        }
        if (!inPlay.isEmpty()) {
            rp.addExtraCardsOnBattlefield(inPlay);
        }
        rp.setExtraDrawsPerTurn(campaign.advantage(HexAdvantage.DRAW));
        applyThreat(campaign, enc, rp, head);
    }

    /**
     * Escalation: what the enemy's affixes do at the start of a fight. The emblems, lands and extra cards that are
     * the head's own go to every head (each has its own permanents, mana and hand); a token, a tax, a drain, the
     * player's ward, the relics and the conjured creature to the first head only, as they would stack. Its extra life
     * is in the shared life total already (HexCampaign#enemyLife).
     */
    private static void applyThreat(final HexCampaign campaign, final HexEncounter enc, final RegisteredPlayer rp, final int head) {
        final List<HexThreat.Option> affixes = campaign.affixes(enc);
        if (affixes.isEmpty()) {
            return;
        }
        final HexContent content = HexContent.get();
        final List<forge.item.IPaperCard> inPlay = new ArrayList<>();
        final List<forge.item.IPaperCard> emblems = new ArrayList<>();
        int hand = 0;
        for (final HexThreat.Option o : affixes) {
            if (!HexThreatCards.onHead(o, head)) {
                continue;
            }
            if (o.isEmblem()) {
                final forge.item.IPaperCard emblem = content.findStartCard(HexThreatCards.cardName(o));
                if (emblem != null) {
                    emblems.add(emblem);
                }
            }
            if (o.category == HexThreat.Category.LAND) {
                final forge.item.PaperCard land = content.getCard(enc.color.getBasicLand());
                for (int i = 0; land != null && i < o.count; i++) {
                    inPlay.add(land);
                }
            } else if (o.category == HexThreat.Category.EXTRA_CARDS) {
                hand += o.cards;
            }
        }
        if (head <= 1) {
            if (enc.conjured != null) {
                final forge.item.IPaperCard creature = content.findStartCard(enc.conjured);
                if (creature != null) {
                    inPlay.add(creature);
                }
            }
            if (!enc.threatRelics.isEmpty()) {
                // the relics work as on a head of the party: cards in play and in the command zone, a different hand
                final HexPlayer wearer = new HexPlayer(enc.enemyName, true);
                wearer.relics.addAll(enc.threatRelics);
                applyRelics(campaign, wearer, rp);
            }
        }
        if (hand > 0) {
            rp.setStartingHand(rp.getStartingHand() + hand);
        }
        if (!inPlay.isEmpty()) {
            rp.addExtraCardsOnBattlefield(inPlay);
        }
        if (!emblems.isEmpty()) {
            rp.addExtraCardsInCommandZone(emblems);
        }
    }

    /** The cards and tokens the enemy starts the fight with (its equipment). */
    private static void addEquipment(final RegisteredPlayer rp, final HexEncounter enc) {
        final List<forge.item.IPaperCard> equipment = new ArrayList<>();
        addStartCards(equipment, enc.startCards);
        if (!equipment.isEmpty()) {
            rp.addExtraCardsOnBattlefield(equipment);
        }
    }

    /** What the relics of a head do at the start of a fight: cards in play and a different hand size. */
    private static void applyRelics(final HexCampaign campaign, final HexPlayer p, final RegisteredPlayer rp) {
        final HexContent content = HexContent.get();
        final List<forge.item.IPaperCard> inPlay = new ArrayList<>();
        final List<forge.item.IPaperCard> inCommand = new ArrayList<>();
        int hand = 0;
        for (final String name : p.relics) {
            final HexRelic relic = content.getRelic(name);
            if (relic == null) {
                continue;
            }
            hand += relic.hand;
            addStartCards(inPlay, relic.battlefield);
            addStartCards(inCommand, relic.command);
            if (!relic.randomCards.isEmpty()) {
                // New Game Plus: some of these cards, new ones every fight, more with every cycle
                final List<String> drawn = new ArrayList<>();
                final java.util.Random rnd = java.util.concurrent.ThreadLocalRandom.current();
                for (int i = 0; i < relic.randomPerCycle * campaign.cycle; i++) {
                    drawn.add(relic.randomCards.get(rnd.nextInt(relic.randomCards.size())));
                }
                addStartCards(inPlay, drawn);
            }
            if (relic.avatar != null) {
                // a Vanguard avatar: in the command zone, where its abilities work; its hand size is counted
                // above, its life in the party's shared life (HexCampaign.fightLife)
                final forge.item.PaperCard avatar = content.findAvatar(relic.avatar);
                if (avatar != null) {
                    rp.addExtraCardsInCommandZone(java.util.Collections.singletonList(avatar));
                }
            }
        }
        if (!inPlay.isEmpty()) {
            rp.addExtraCardsOnBattlefield(inPlay);
        }
        if (!inCommand.isEmpty()) {
            rp.addExtraCardsInCommandZone(inCommand); // the campaign's emblems: they work from there
        }
        if (hand != 0) {
            rp.setStartingHand(Math.max(1, rp.getStartingHand() + hand));
        }
    }

    /** Perks of the head and events of the campaign: more cards in the opening hand, a land in play. */
    private static void applyPerksAndEvents(final HexCampaign campaign, final HexPlayer p, final RegisteredPlayer rp) {
        // New Game Plus: the region's rule (forest: a land, island: a card)
        final HexBiomeRule biome = HexBiomeRule.forFight(campaign, campaign.pendingEncounter);
        final int hand = HexPerk.EXTRA_CARD.count(p) + campaign.boostHand + p.boostHand + (biome == null ? 0 : biome.partyHand)
                + campaign.dungeonBuff("HAND");
        if (hand != 0) {
            rp.setStartingHand(Math.max(1, rp.getStartingHand() + hand));
        }
        // the perks with an emblem (one per time taken) and free mulligans
        final List<forge.item.IPaperCard> perkEmblems = new ArrayList<>();
        for (final HexPerk perk : HexPerk.values()) {
            final forge.item.IPaperCard emblem = perk.emblem() == null ? null : HexContent.get().findStartCard(perk.emblem());
            for (int i = 0; emblem != null && i < perk.count(p); i++) {
                perkEmblems.add(emblem);
            }
        }
        if (!perkEmblems.isEmpty()) {
            rp.addExtraCardsInCommandZone(perkEmblems);
        }
        rp.setExtraFreeMulligans(HexPerk.FREE_MULLIGAN.count(p));
        int lands = HexPerk.START_LAND.count(p) + (campaign.boostLand ? 1 : 0) + (biome == null ? 0 : biome.partyLands)
                + campaign.dungeonBuff("LAND");
        // a ley line: a land of the head's own deck, taken out of its library (a basic land, as above, if it has none)
        lands += landsOfDeckInPlay(campaign, p, rp);
        if (lands > 0) {
            final List<forge.item.IPaperCard> inPlay = new ArrayList<>();
            for (final String land : freeBasicLands(p.deck, lands)) {
                final forge.item.PaperCard card = HexContent.get().getCard(land);
                if (card != null) {
                    inPlay.add(card);
                }
            }
            if (!inPlay.isEmpty()) {
                rp.addExtraCardsOnBattlefield(inPlay);
            }
        }
    }

    /**
     * The basic lands a head gets for free (a perk, an event, a region): of the colours its spells ask for, shared by
     * their mana symbols (the colour with the most symbols first), whether or not the deck holds such basic lands. A
     * deck whose spells ask for no colour gets the basic land it has most of; Wastes only if it has none either.
     */
    static List<String> freeBasicLands(final List<String> deck, final int count) {
        final int[] symbols = new int[HexColor.COLORS.length];
        final Map<String, Integer> basics = new HashMap<>();
        for (final String name : deck) {
            if (HexContent.get().isBasicLand(name)) {
                basics.merge(name, 1, Integer::sum);
                continue;
            }
            final forge.item.PaperCard card = HexContent.get().getCard(name);
            if (card == null || card.getRules().getType().isLand()) {
                continue;
            }
            for (final forge.card.mana.ManaCostShard shard : card.getRules().getManaCost()) {
                for (int c = 0; c < HexColor.COLORS.length; c++) {
                    if (shard.isColor(forge.card.MagicColor.fromName(HexColor.COLORS[c].getSymbol()))) {
                        symbols[c]++;
                    }
                }
            }
        }
        final List<String> result = new ArrayList<>();
        int total = 0;
        for (final int n : symbols) {
            total += n;
        }
        if (total == 0) {
            String land = HexColor.COLORLESS.getBasicLand();
            int most = 0;
            for (final Map.Entry<String, Integer> e : basics.entrySet()) {
                if (e.getValue() > most || (e.getValue() == most && e.getKey().compareTo(land) < 0)) {
                    most = e.getValue();
                    land = e.getKey();
                }
            }
            for (int i = 0; i < count; i++) {
                result.add(land);
            }
            return result;
        }
        // each land to the colour that has the most symbols per land given to it so far (as seats are shared out)
        final int[] given = new int[HexColor.COLORS.length];
        for (int i = 0; i < count; i++) {
            int best = 0;
            for (int c = 1; c < HexColor.COLORS.length; c++) {
                if ((long) symbols[c] * (given[best] + 1) > (long) symbols[best] * (given[c] + 1)) {
                    best = c;
                }
            }
            given[best]++;
            result.add(HexColor.COLORS[best].getBasicLand());
        }
        return result;
    }

    /** Puts the lands of a ley line onto the battlefield: random lands of the deck, out of it. Returns how many it had none for. */
    private static int landsOfDeckInPlay(final HexCampaign campaign, final HexPlayer p, final RegisteredPlayer rp) {
        if (p.boostDeckLand <= 0 || rp.getDeck() == null) {
            return Math.max(0, p.boostDeckLand);
        }
        final forge.deck.CardPool main = rp.getDeck().getMain();
        final List<forge.item.IPaperCard> inPlay = new ArrayList<>();
        final java.util.Random rnd = campaign.random();
        int missing = 0;
        for (int n = 0; n < p.boostDeckLand; n++) {
            final List<forge.item.PaperCard> lands = new ArrayList<>();
            for (final forge.item.PaperCard card : main.toFlatList()) {
                if (card.getRules().getType().isLand()) {
                    lands.add(card);
                }
            }
            if (lands.isEmpty()) {
                missing++;
                continue;
            }
            final forge.item.PaperCard land = lands.get(rnd.nextInt(lands.size()));
            main.remove(land);
            inPlay.add(land);
        }
        if (!inPlay.isEmpty()) {
            rp.addExtraCardsOnBattlefield(inPlay);
        }
        return missing;
    }

    /** Some relics also put something onto the enemy's side. */
    private static void applyEnemyRelics(final HexCampaign campaign, final RegisteredPlayer enemy) {
        final List<forge.item.IPaperCard> inPlay = new ArrayList<>();
        for (final HexPlayer p : campaign.players) {
            for (final String name : p.relics) {
                final HexRelic relic = HexContent.get().getRelic(name);
                if (relic != null) {
                    addStartCards(inPlay, relic.enemyBattlefield);
                }
            }
        }
        if (!inPlay.isEmpty()) {
            enemy.addExtraCardsOnBattlefield(inPlay);
        }
    }

    private static void addStartCards(final List<forge.item.IPaperCard> target, final List<String> names) {
        for (final String cardName : names) {
            final forge.item.IPaperCard card = HexContent.get().findStartCard(cardName);
            if (card != null) {
                target.add(card);
            }
        }
    }

    /**
     * Did the party win the game? Asked of the players themselves: the "winning team" of an
     * outcome is only filled in when a team has several members, not for a single head.
     */
    public static boolean partyWon(final forge.game.Game game) {
        if (game == null || game.getOutcome() == null || game.getOutcome().isDraw()) {
            return false;
        }
        for (final forge.game.player.Player p : game.getRegisteredPlayers()) {
            if (p.getTeam() == PARTY_TEAM && p.getOutcome() != null && p.getOutcome().hasWon()) {
                return true;
            }
        }
        return false;
    }

    /** The rules of a fight of this campaign: {@link #createRules()}, and the campaign's team permanents. */
    public static GameRules createRules(final HexCampaign campaign) {
        final GameRules rules = createRules();
        rules.setTeamSharedPermanents(campaign != null && campaign.teamPermanents);
        return rules;
    }

    public static GameRules createRules() {
        final GameRules rules = new GameRules(GameType.Constructed);
        rules.setAppliedVariants(EnumSet.of(GameType.Constructed, GameType.MultiHeadedGiant));
        rules.setGamesPerMatch(1);
        rules.setPlayForAnte(false); // the campaign handles ante itself
        rules.setStreamlinedPriority(true); // fewer OK clicks: auto-pass, no delays, lean phase stops
        rules.setManaBurn(FModel.getPreferences().getPrefBoolean(FPref.LEGACY_MANABURN));
        rules.setOrderCombatants(FModel.getPreferences().getPrefBoolean(FPref.LEGACY_ORDER_COMBATANTS));
        rules.setUseGrayText(FModel.getPreferences().getPrefBoolean(FPref.UI_GRAY_INACTIVE_TEXT));
        return rules;
    }

    /**
     * Starts the pending fight over the network: the host and every connected guest play their
     * own head on their own computer, all other heads are played by the AI.
     * @param onFinished called (on the game thread) with true if the party won, once the game is over
     */
    public static HostedMatch startHosted(final HexSession session, final forge.gamemodes.match.GameLobby lobby, final FightEnd onFinished,
            final Runnable onAborted) {
        final HexCampaign campaign = session.getCampaign();
        final HexEncounter enc = campaign.pendingEncounter;
        if (enc == null) {
            throw new IllegalStateException("No fight pending");
        }
        final HexContent content = HexContent.get();
        final List<RegisteredPlayer> players = new ArrayList<>();
        final Map<RegisteredPlayer, Integer> humanSeats = new java.util.LinkedHashMap<>();
        int avatar = 0;
        for (final HexPlayer p : campaign.players) {
            final RegisteredPlayer rp = new RegisteredPlayer(content.toDeck(p.name, p.deck));
            int seat = -1;
            if (!session.isAiHead(p.name)) {
                for (int i = 0; i < lobby.getNumberOfSlots(); i++) {
                    final forge.gamemodes.match.LobbySlot slot = lobby.getSlot(i);
                    final boolean hostSeat = slot.getType() == forge.gamemodes.match.LobbySlotType.LOCAL && p.name.equals(session.getHostHead());
                    final boolean guestSeat = slot.getType() == forge.gamemodes.match.LobbySlotType.REMOTE && p.name.equals(slot.getName());
                    if (hostSeat || guestSeat) {
                        seat = i;
                        break;
                    }
                }
            }
            if (seat >= 0) {
                final forge.gamemodes.match.LobbySlot slot = lobby.getSlot(seat);
                rp.setPlayer(GamePlayerUtil.getGuiPlayer(p.name, slot.getAvatarIndex(), slot.getSleeveIndex(), false));
                humanSeats.put(rp, seat);
            } else {
                rp.setPlayer(GamePlayerUtil.createAiPlayer(p.name, avatar));
            }
            avatar++;
            rp.setTeamNumber(PARTY_TEAM);
            rp.setStartingLife(campaign.partyStartLife());
            applyRelics(campaign, p, rp);
            applyPerksAndEvents(campaign, p, rp);
            players.add(rp);
        }
        addEnemies(campaign, enc, players, avatar);

        final HostedMatch[] holder = new HostedMatch[1];
        final HexFight fight = new HexFight(campaign, enc, onAborted);
        // a guest who drops out is played by the AI until they are back
        forge.gamemodes.net.server.FServerManager.getInstance().setAiStandInWhileDisconnected(true);
        keepDecisions(session.getCampaign());
        final Runnable hook = () -> {
            forge.player.CampaignAutoDecisions.deactivate();
            if (fight.isAborted()) {
                fight.endWithoutResult(); // the host broke it off: no result
                return;
            }
            forge.gamemodes.net.server.FServerManager.getInstance().setAiStandInWhileDisconnected(false);
            final HostedMatch match = holder[0];
            final Result result = resultOf(fight, match == null ? null : match.getGame());
            onFinished.finished(result, fight.end(result));
        };
        try {
            holder[0] = lobby.startPreparedMatch(createRules(campaign), players, humanSeats, hook, HexMusic.fightPlaylist(campaign, enc));
        } catch (final RuntimeException | Error e) {
            forge.player.CampaignAutoDecisions.deactivate();
            throw e;
        }
        fight.begin(holder[0].getGame());
        return holder[0];
    }

    /**
     * During the fight the auto-yields and "Always Yes"/"Always No" decisions of the heads are those kept with the
     * campaign (and saved with it): set once, they hold for all of its fights. A guest's own come from the host.
     */
    private static void keepDecisions(final HexCampaign campaign) {
        forge.player.CampaignAutoDecisions.activate(head -> {
            final HexPlayer p = campaign.player(head);
            return p == null ? null : p.autoDecisions();
        }, null);
    }

    /**
     * Starts the pending fight of the campaign with the local player at the table.
     * @param onFinished called (on the game thread) with true if the party won, once the game is over
     * @param onAborted called instead if the fight was broken off without a result (see {@link HexFight#abort})
     */
    public static HostedMatch start(final HexCampaign campaign, final FightEnd onFinished, final Runnable onAborted) {
        final HexEncounter enc = campaign.pendingEncounter;
        if (enc == null) {
            throw new IllegalStateException("No fight pending");
        }
        final List<RegisteredPlayer> players = createPlayers(campaign, enc, false);
        final Map<RegisteredPlayer, IGuiGame> guis = new HashMap<>();
        for (final RegisteredPlayer rp : players) {
            if (rp.getPlayer() instanceof forge.player.LobbyPlayerHuman) {
                guis.put(rp, GuiBase.getInterface().getNewGuiGame());
            }
        }
        final HostedMatch match = GuiBase.getInterface().hostMatch();
        final HexFight fight = new HexFight(campaign, enc, onAborted);
        keepDecisions(campaign);
        match.setEndGameHook(() -> {
            forge.player.CampaignAutoDecisions.deactivate();
            if (fight.isAborted()) {
                fight.endWithoutResult();
                return;
            }
            final Result result = resultOf(fight, match.getGame());
            onFinished.finished(result, fight.end(result));
        });
        try {
            match.startMatch(createRules(campaign), null, players, guis, HexMusic.fightPlaylist(campaign, enc));
        } catch (final RuntimeException | Error e) {
            forge.player.CampaignAutoDecisions.deactivate();
            throw e;
        }
        fight.begin(match.getGame());
        return match;
    }
}
