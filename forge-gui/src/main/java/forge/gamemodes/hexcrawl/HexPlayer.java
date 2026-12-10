package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.List;

/** One head of the party: a name, a purse, a deck, a sideboard and the relics it carries. */
public class HexPlayer {
    public String name;
    /** Played by the computer (a companion) instead of a person. */
    public boolean ai;
    public int gold;
    /** Card names of the deck, one entry per copy. */
    public List<String> deck = new ArrayList<>();
    /** Cards the head owns but does not play, one entry per copy. Not touched by losses. */
    public List<String> sideboard = new ArrayList<>();
    /** Cards of the sideboard marked for sale (all their copies there), sold together in the next town. */
    public List<String> forSale = new ArrayList<>();
    /** The cards the head lost in defeats in this cycle and has not won back (see HexCampaign#maybeOpenVault). */
    public List<String> lostCards = new ArrayList<>();
    /**
     * The head's decks, by name (empty in older saves: then its deck is the only one). The one it plays is
     * {@link #activeDeck}; its cards are {@link #deck}. See {@link HexDeck}.
     */
    public List<HexDeck> decks = new ArrayList<>();
    public int activeDeck;
    /** An event that waits for this head's choice (HexEvent name), or null; and the colour of its field. */
    public String eventOffer;
    public HexColor eventColor;
    /**
     * What that event offers the head: the cards (a camp's to choose from, a caravan's stall), the relics (a ruined
     * shrine) and the gold (a camp's, instead of a card). Empty in older saves: then the event does what it did.
     */
    public List<String> eventCards = new ArrayList<>();
    public List<String> eventRelics = new ArrayList<>();
    public int eventGold;
    /** What a ley line gave the head for the next fight: cards more in its opening hand, lands of its deck in play. */
    public int boostHand;
    public int boostDeckLand;
    /**
     * The head's last trade at an event, shown on its screen once (a counter for it): the card it gave, and the
     * cards (a caravan), the relic or the gold (a ruined shrine) it got for it.
     */
    public List<String> gifts = new ArrayList<>();
    public int giftSerial;
    public String giftGiven;
    public String giftRelic;
    public int giftGold;
    /** The gold the head paid at a caravan's stall, on top of its card. */
    public int giftPaid;
    /** The event of that trade (HexEvent name; null in older saves: a shrine or a caravan). */
    public String giftEvent;
    /**
     * The cards the head bought during this visit of a town (the town's field and the party's step count), with what
     * it paid: sold back, each brings that again.
     */
    public List<HexShopOffer> bought = new ArrayList<>();
    public List<Integer> boughtPaid = new ArrayList<>();
    public String boughtTown;
    public int boughtStep;
    /** Names of the relics the head carries, at most one per slot. */
    public List<String> relics = new ArrayList<>();
    /** The trophies of the bosses the head has beaten: the boss's colour (HexColor name) to the trophy's tier (1 to 3). */
    public java.util.Map<String, Integer> trophies = new java.util.LinkedHashMap<>();
    /** The two shop themes the head picked (HexTheme ids, null if none yet). */
    public String[] themes = new String[HexCampaign.PICKED_THEMES];
    /** The head's own shop theme (the key of a HexTheme#custom theme), null if it made none; see HexCampaign#customThemesUnlocked. */
    public String customTheme;
    /** For each picked theme: the number of fights fought when it was picked (it can change after the next fight). */
    public int[] themesPickedAt = { -1, -1 };
    /** Where the head's own tabs import from: a colour (HexColor name), the five-colour town (HexCampaign.IMPORT_RAINBOW), or null for the town's own goods. */
    public String importFrom;
    /** How often the head paid for new shelves (it changes what its own tabs hold; see HexCampaign#restock). */
    public int restocks;
    /** The perks the head has taken (HexPerk names, one entry per stack). */
    public List<String> perks = new ArrayList<>();
    /** The perks the head may choose from right now (empty if no choice is due). */
    public List<String> perkOffer = new ArrayList<>();
    /** What the head did in this cycle of the campaign (New Game Plus starts it anew), and in the whole campaign. */
    public HexHeadStats stats = new HexHeadStats();
    public HexHeadStats totalStats = new HexHeadStats();

    /**
     * The head's auto-yields and "Always Yes"/"Always No" trigger decisions, kept for the whole campaign (see
     * CampaignAutoDecisions). Missing in older saves.
     */
    public forge.player.CampaignAutoDecisions.Decisions autoDecisions = new forge.player.CampaignAutoDecisions.Decisions();

    public HexPlayer() { }

    /** The head's kept decisions (made if an older save has none). */
    public forge.player.CampaignAutoDecisions.Decisions autoDecisions() {
        if (autoDecisions == null) {
            autoDecisions = new forge.player.CampaignAutoDecisions.Decisions();
        }
        return autoDecisions;
    }

    public HexPlayer(final String name0, final boolean ai0) { name = name0; ai = ai0; }

    /** How many decks the head has (at least one: an older save's deck). */
    public int deckCount() {
        return Math.max(1, decks.size());
    }

    /** The number of the deck the head plays. */
    public int activeDeckIndex() {
        return decks.isEmpty() ? 0 : Math.max(0, Math.min(activeDeck, decks.size() - 1));
    }

    /** The name of a deck; null for an older save's deck that has none (the main deck). */
    public String deckName(final int index) {
        return index < 0 || index >= decks.size() ? null : decks.get(index).name;
    }

    /** The cards a deck should hold: the deck played, or the list of another one. */
    public List<String> deckCards(final int index) {
        return index == activeDeckIndex() || index < 0 || index >= decks.size() ? deck : decks.get(index).cards;
    }

    /** The decks (their numbers, the one played first) whose list holds the card. */
    public List<Integer> decksUsing(final String card) {
        final List<Integer> using = new ArrayList<>();
        final int active = activeDeckIndex();
        if (deck.contains(card)) {
            using.add(active);
        }
        for (int i = 0; i < decks.size(); i++) {
            if (i != active && decks.get(i).cards.contains(card)) {
                using.add(i);
            }
        }
        return using;
    }

    /** Every card the head owns: its deck and its sideboard. */
    public List<String> ownedCards() {
        final List<String> all = new ArrayList<>(deck);
        all.addAll(sideboard);
        return all;
    }

    /** How many cards a deck has when the head picks it: those of its list the head still owns. */
    public int deckSize(final int index) {
        if (index == activeDeckIndex()) {
            return deck.size();
        }
        final List<String> pool = ownedCards();
        int n = 0;
        for (final String card : deckCards(index)) {
            if (pool.remove(card)) {
                n++;
            }
        }
        return n;
    }

    /** Gives an older save's head the list of its decks (one, the deck it plays). */
    void ensureDecks() {
        if (decks.isEmpty()) {
            decks.add(new HexDeck(null));
            activeDeck = 0;
        }
        activeDeck = activeDeckIndex();
    }
}
