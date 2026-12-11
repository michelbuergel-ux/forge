package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.google.gson.Gson;


/**
 * A running campaign with the people playing it. On the host (or when playing alone) the
 * session owns the campaign and applies every action; on a guest it mirrors the host's state
 * and sends the guest's actions to the host.
 *
 * Every human head has the same rights: each votes where to go, each confirms a fight, each
 * picks its own reward and trades for itself. Heads without a person at the table (companions,
 * or players who are not connected) are played by the AI and never hold the others up.
 */
public class HexSession {
    public interface Listener {
        /** Something changed (may be called from any thread). */
        void sessionChanged();
        /** Host only: everybody is ready, start the pending fight now. */
        void startFight();
    }

    /** What the host sends to the guests. */
    public static final class State {
        public String campaignJson;
        public Map<String, String> votes = new LinkedHashMap<>();
        public List<String> fightReady = new ArrayList<>();
        public List<String> present = new ArrayList<>();
        public List<String> shopping = new ArrayList<>();
        public Map<String, String> pings = new LinkedHashMap<>();
        public boolean fightRunning;
        public String hostHead;
        /** The build of the host (see {@link HexNet#BUILD_ID}). */
        public String buildId;
        /** Seconds until the open vote ends (-1: no vote open). */
        public int voteSecondsLeft = -1;
    }

    /** A vote on where to go ends this long after its first vote; then the field with the most votes wins. */
    public static final int VOTE_SECONDS = 15;

    private static final Gson GSON = new Gson();

    private HexCampaign campaign;
    private final boolean guest;
    private String myHead;
    private String hostHead;
    private final Map<String, String> votes = new LinkedHashMap<>();
    private final Set<String> fightReady = new LinkedHashSet<>();
    private final Set<String> present = new LinkedHashSet<>();
    /** The people with the town window open. */
    private final Set<String> shopping = new LinkedHashSet<>();
    /** Each person's last ping on the map: the field's key and a running number ("q,r#7"), so a new ping is seen as one. */
    private final Map<String, String> pings = new LinkedHashMap<>();
    private int pingSerial;
    private boolean fightRunning;
    /** Host: the last fight was broken off (or could not start); the next one starts once somebody presses Fight. */
    private boolean fightHeld;
    /** When the open vote ends (this computer's clock, ms), 0 if no vote is open. */
    private long voteDeadline;
    private String hostBuild;
    private Listener listener;

    /** A session on the computer that owns the campaign. */
    public HexSession(final HexCampaign campaign0) {
        campaign = campaign0;
        guest = false;
        for (final HexPlayer p : campaign.players) {
            if (!p.ai) {
                myHead = p.name;
                break;
            }
        }
        if (myHead == null) {
            myHead = campaign.players.get(0).name;
        }
        hostHead = myHead;
        present.add(myHead);
        // a campaign opened with a fight waiting (saved before it, in a dungeon too): the fight does not start by
        // itself, so friends can join the table first; it starts once somebody presses Fight
        fightHeld = campaign.pendingEncounter != null;
    }

    private HexSession() {
        guest = true;
    }

    /** A session on a guest's computer; it is empty until the first state arrives. */
    public static HexSession forGuest() {
        return new HexSession();
    }

    public void setListener(final Listener listener0) { listener = listener0; }
    public HexCampaign getCampaign() { return campaign; }
    public boolean isGuest() { return guest; }
    public String getMyHead() { return myHead; }
    public String getHostHead() { return hostHead; }
    public synchronized Map<String, String> getVotes() { return new LinkedHashMap<>(votes); }
    public synchronized Set<String> getFightReady() { return new LinkedHashSet<>(fightReady); }
    public synchronized Set<String> getPresent() { return new LinkedHashSet<>(present); }
    public synchronized Set<String> getShopping() { return new LinkedHashSet<>(shopping); }
    public synchronized Map<String, String> getPings() { return new LinkedHashMap<>(pings); }
    public boolean isFightRunning() { return fightRunning; }

    /** Seconds until the open vote ends, or -1 if no vote is open. */
    public synchronized int voteSecondsLeft(final long now) {
        if (voteDeadline <= 0 || votes.isEmpty()) {
            return -1;
        }
        return (int) Math.max(0, (voteDeadline - now + 999) / 1000);
    }

    private void clearVotes() {
        votes.clear();
        voteDeadline = 0;
    }
    /** Guest: does the host run the same build as this program? */
    public boolean sameBuildAsHost() { return !guest || HexNet.buildId().equals(hostBuild); }

    /** Host: the guests whose program is not the same build as the host's (they cannot play a fight together). */
    public synchronized Set<String> guestsWithOtherBuild() {
        final Set<String> result = new java.util.TreeSet<>();
        for (final Map.Entry<String, String> e : guestBuilds.entrySet()) {
            if (present.contains(e.getKey()) && !HexNet.buildId().equals(e.getValue())) {
                result.add(e.getKey());
            }
        }
        return result;
    }

    /** Host: the build of each guest, as their last action told it. */
    private final Map<String, String> guestBuilds = new LinkedHashMap<>();

    /** True for heads played by the AI in a fight: companions and people who are not connected. */
    public synchronized boolean isAiHead(final String head) {
        final HexPlayer p = campaign == null ? null : campaign.player(head);
        return p == null || p.ai || !present.contains(head);
    }

    /** May the given person act for the given head? Everyone for themselves; the host also for AI heads. */
    public synchronized boolean mayActFor(final String actor, final String head) {
        if (actor == null || head == null || campaign == null || campaign.player(head) == null) {
            return false;
        }
        return actor.equals(head) || (actor.equals(hostHead) && isAiHead(head));
    }

    // ------------------------------------------------------------------ what a player can do

    public void vote(final int q, final int r) {
        act(new HexActionEvent(HexActionEvent.VOTE, q, r, null, false, null));
    }

    public void readyToFight() {
        act(new HexActionEvent(HexActionEvent.FIGHT, 0, 0, null, true, null));
    }

    public void chooseReward(final boolean takeCard) {
        chooseReward(takeCard ? 0 : -1);
    }

    /** Takes the reward card with this index, or the gold (-1). */
    public void chooseReward(final int cardIndex) {
        act(new HexActionEvent(HexActionEvent.REWARD, cardIndex, 0, null, cardIndex >= 0, null));
    }

    /** Takes the reward card with this index, or the gold (-1); its new cards go into the deck or the sideboard. */
    public void chooseReward(final int cardIndex, final boolean toSideboard) {
        act(new HexActionEvent(HexActionEvent.REWARD, cardIndex, toSideboard ? REWARD_TO_SIDEBOARD : REWARD_TO_DECK, null,
                cardIndex >= 0, null));
    }

    /** REWARD's second number: where the new cards go (0, as sent by older builds: the card to the deck, treasure to the sideboard). */
    static final int REWARD_TO_DECK = 1;
    static final int REWARD_TO_SIDEBOARD = 2;

    /** A chest's relic whose slot is taken: keep the new one (the worn one is sold), or the worn one. */
    public void chooseChestRelic(final boolean takeNew) {
        act(new HexActionEvent(HexActionEvent.CHEST_RELIC, 0, 0, null, takeNew, null));
    }

    public void choosePerk(final String perk) {
        act(new HexActionEvent(HexActionEvent.PERK, 0, 0, perk, false, null));
    }

    /** In town: gives gold to a team mate. */
    public void giveGold(final String head, final String to, final int amount) {
        act(new HexActionEvent(HexActionEvent.GIVE, amount, indexOf(to), null, false, head));
    }

    /** In town: gives a relic the head wears to a team mate whose slot for it is free. */
    public void giveRelic(final String head, final String to, final String relic) {
        act(new HexActionEvent(HexActionEvent.GIVE_RELIC, 0, indexOf(to), relic, false, head));
    }

    /** In town: gives a card of the deck or the sideboard to a team mate. */
    public void giveCard(final String head, final String to, final String card, final boolean fromSideboard) {
        act(new HexActionEvent(HexActionEvent.GIVE, 0, indexOf(to), card, fromSideboard, head));
    }

    /** The host renames the campaign (and its save). */
    public void rename(final String name) {
        act(new HexActionEvent(HexActionEvent.RENAME, 0, 0, name, false, null));
    }

    /** Points at a field of the map for the others. */
    public void ping(final int q, final int r) {
        act(new HexActionEvent(HexActionEvent.PING, q, r, null, false, null));
    }

    /** This person opened (or closed) the town window. */
    public void setShopping(final boolean open) {
        act(new HexActionEvent(HexActionEvent.SHOPPING, 0, 0, null, open, null));
    }

    /** Ready check: this person has looked at their deck. */
    public void deckSeen() {
        act(new HexActionEvent(HexActionEvent.DECK_SEEN, 0, 0, null, false, null));
    }

    private int indexOf(final String head) {
        for (int i = 0; campaign != null && i < campaign.players.size(); i++) {
            if (campaign.players.get(i).name.equals(head)) {
                return i;
            }
        }
        return -1;
    }

    /** Buys a card or a relic; the shop may be null if it does not matter which shop sells it. */
    public void buy(final String head, final HexShopType shop, final int tab, final String card) {
        buy(head, shop, tab, card, false);
    }

    /** Buys a card of the head's shelves; it goes into the sideboard instead of the deck played if asked. */
    public void buy(final String head, final HexShopType shop, final int tab, final String card, final boolean toSideboard) {
        act(new HexActionEvent(HexActionEvent.BUY, shop == null ? -1 : shop.ordinal(), tab, card, toSideboard, head));
    }

    public void buy(final String head, final String card) {
        buy(head, null, -1, card);
    }

    /** A head gives a card to a ruined shrine or a caravan. */
    public void chooseEvent(final String head, final String card, final boolean fromSideboard) {
        chooseEvent(head, card, fromSideboard, 0);
    }

    /** A head decides at its event, with the number of what it picks (see {@link HexCampaign#chooseEvent(String, String, boolean, int)}). */
    public void chooseEvent(final String head, final String card, final boolean flag, final int pick) {
        act(new HexActionEvent(HexActionEvent.EVENT_CHOICE, 0, pick, card, flag, head));
    }

    /** A head leaves the shrine or caravan alone. */
    public void skipEvent(final String head) {
        act(new HexActionEvent(HexActionEvent.EVENT_CHOICE, 1, 0, null, false, head));
    }

    /** After the victory the host starts the next New Game Plus cycle. */
    public void newGamePlus() {
        act(new HexActionEvent(HexActionEvent.NEW_GAME_PLUS, 0, 0, null, false, null));
    }

    /** A head buys the town's import route for the party. */
    public void buyImportRoute(final String head) {
        act(new HexActionEvent(HexActionEvent.IMPORT_ROUTE, 0, 0, null, false, head));
    }

    /** A head buys the next tier of bigger shelves for the party. */
    public void upgradeShelves(final String head) {
        act(new HexActionEvent(HexActionEvent.SHELVES, 0, 0, null, false, head));
    }

    /** A head buys the next magic lantern for the party. */
    public void buyLantern(final String head) {
        act(new HexActionEvent(HexActionEvent.LANTERN, 0, 0, null, false, head));
    }

    /** A head buys the theme workshop for the party. */
    public void unlockCustomThemes(final String head) {
        act(new HexActionEvent(HexActionEvent.CUSTOM_THEME, 0, 0, null, false, head));
    }

    /** A head makes (or changes) its own shop theme: the key of a HexTheme#custom theme. */
    public void setCustomTheme(final String head, final String themeId) {
        act(new HexActionEvent(HexActionEvent.CUSTOM_THEME, 1, 0, themeId, false, head));
    }

    /** A head pays to open the Tower of the Archivist for the party. */
    public void unlockTower(final String head) {
        act(new HexActionEvent(HexActionEvent.TOWER, 0, 0, null, false, head));
    }

    /** A head buys a card in the Tower of the Archivist (into the sideboard if asked). */
    public void buyAtTower(final String head, final String card, final boolean toSideboard) {
        act(new HexActionEvent(HexActionEvent.TOWER, 1, 0, card, toSideboard, head));
    }

    /** A head pays for a whole new stock of the town (every theme tab and the relics). */
    public void restock(final String head) {
        act(new HexActionEvent(HexActionEvent.RESTOCK, 0, 0, null, false, head));
    }

    /** A head picks the theme of one of its two theme tabs (slot 0 or 1). */
    public void pickTheme(final String head, final int slot, final String theme) {
        act(new HexActionEvent(HexActionEvent.THEME, slot, 0, theme, false, head));
    }

    /** Inside a dungeon: a vote for a room next to the party's. */
    public void voteRoom(final int x, final int y) {
        act(new HexActionEvent(HexActionEvent.VOTE, x, y, ROOM, false, null));
    }

    /** Inside a dungeon, at its entrance: a vote to leave it. */
    public void voteExit() {
        act(new HexActionEvent(HexActionEvent.VOTE, 0, 0, EXIT, false, null));
    }

    /** The votes inside a dungeon: for a room, or for the way out. */
    static final String ROOM = "ROOM";
    static final String EXIT = "EXIT";
    public static final String ROOM_KEY = "room:";
    public static final String EXIT_KEY = "room:exit";

    public void sellRelic(final String head, final String relic) {
        act(new HexActionEvent(HexActionEvent.SELL_RELIC, 0, 0, relic, false, head));
    }

    /** A head wears the trophy of the boss of this colour (HexColor name), or none (null); not while a fight runs. */
    public void wearTrophy(final String head, final String color) {
        act(new HexActionEvent(HexActionEvent.WEAR, 0, 0, color, false, head));
    }

    /** The party takes on a task of the town; every person at the table may do that. */
    public void acceptQuest(final int questId) {
        act(new HexActionEvent(HexActionEvent.QUEST, questId, 0, null, false, null));
    }

    public void sell(final String head, final String card) {
        sell(head, card, false);
    }

    public void sell(final String head, final String card, final boolean fromSideboard) {
        act(new HexActionEvent(HexActionEvent.SELL, 0, 0, card, fromSideboard, head));
    }

    /** Moves a card between the deck and the sideboard of a head; not while a fight runs. */
    /** Chooses where a head's own tabs import from (null: the town's own goods). */
    public void chooseImport(final String head, final String source) {
        act(new HexActionEvent(HexActionEvent.IMPORT_FROM, 0, 0, source, false, head));
    }

    /** Marks a card of a head's sideboard for sale (or takes the mark away). */
    public void markForSale(final String head, final String card, final boolean mark) {
        act(new HexActionEvent(HexActionEvent.MARK_SALE, 0, 0, card, mark, head));
    }

    /** Sells every card the head marked for sale (in a town). */
    public void sellMarked(final String head) {
        act(new HexActionEvent(HexActionEvent.SELL_MARKED, 0, 0, null, false, head));
    }

    public void moveCard(final String head, final String card, final boolean toSideboard) {
        act(new HexActionEvent(HexActionEvent.MOVE, 0, 0, card, toSideboard, head));
    }

    /** A head plays another of its decks (allowed in a dungeon too); not while a fight runs. */
    public void selectDeck(final String head, final int index) {
        act(new HexActionEvent(HexActionEvent.DECK, HexActionEvent.DECK_PICK, index, null, false, head));
    }

    /** A head makes a new deck, a copy of the one it plays, and plays it. */
    public void newDeck(final String head, final String name) {
        act(new HexActionEvent(HexActionEvent.DECK, HexActionEvent.DECK_NEW, 0, name, false, head));
    }

    public void renameDeck(final String head, final int index, final String name) {
        act(new HexActionEvent(HexActionEvent.DECK, HexActionEvent.DECK_RENAME, index, name, false, head));
    }

    public void deleteDeck(final String head, final int index) {
        act(new HexActionEvent(HexActionEvent.DECK, HexActionEvent.DECK_DELETE, index, null, false, head));
    }

    public void buyLand(final String head, final HexColor color) {
        act(new HexActionEvent(HexActionEvent.LAND, 0, 0, color.name(), false, head));
    }

    private void act(final HexActionEvent action) {
        if (guest) {
            HexNet.sendToHost(action);
        } else {
            handle(myHead, action);
        }
    }

    // ------------------------------------------------------------------ host side

    /** Host: applies an action of the given person. Wrong or late actions are ignored. */
    public void handle(final String actor, final HexActionEvent action) {
        if (guest || campaign == null || actor == null) {
            return;
        }
        boolean start = false;
        synchronized (this) {
            if (!actor.equals(myHead)) {
                guestBuilds.put(actor, action.getBuild());
            }
            final String head = action.getHead() == null ? actor : action.getHead();
            if (!mayActFor(actor, head) || (!present.contains(actor))) {
                return;
            }
            final String type = action.getType();
            if (HexActionEvent.VOTE.equals(type) && (ROOM.equals(action.getText()) || EXIT.equals(action.getText()))) {
                // inside a dungeon: a room next to the party's, or the way out
                final boolean exit = EXIT.equals(action.getText());
                if (!fightRunning && (exit ? campaign.canLeaveLabyrinth() : campaign.canStepRoom(action.getQ(), action.getR()))) {
                    if (votes.isEmpty()) {
                        voteDeadline = System.currentTimeMillis() + VOTE_SECONDS * 1000L;
                    }
                    votes.put(actor, exit ? EXIT_KEY : ROOM_KEY + action.getQ() + "," + action.getR());
                }
            } else if (HexActionEvent.VOTE.equals(type)) {
                final HexTile target = campaign.map.get(action.getQ(), action.getR());
                if (!fightRunning && (campaign.canEnter(target) || campaign.canFastTravel(target) || campaign.canRoute(target))) {
                    if (votes.isEmpty()) {
                        voteDeadline = System.currentTimeMillis() + VOTE_SECONDS * 1000L; // the clock starts with the first vote
                    }
                    final String before = votes.put(actor, target.key());
                    if (campaign.canFastTravel(target) && !target.key().equals(before)) {
                        campaign.noteTravelVote(actor, target);
                    }
                }
            } else if (HexActionEvent.LEADER.equals(type)) {
                if (actor.equals(hostHead)) {
                    final String leader = action.getText();
                    campaign.leader = leader == null || campaign.player(leader) == null ? null : leader;
                }
            } else if (HexActionEvent.FIGHT.equals(type)) {
                if (campaign.pendingEncounter != null && !fightRunning) {
                    fightReady.add(actor);
                }
            } else if (HexActionEvent.RENAME.equals(type)) {
                if (actor.equals(hostHead)) {
                    HexCampaignIO.rename(campaign, action.getText()); // the save lives on the host's computer
                }
            } else if (HexActionEvent.PING.equals(type)) {
                final HexTile pinged = campaign.map.get(action.getQ(), action.getR());
                if (pinged != null) {
                    pings.put(actor, pinged.key() + "#" + (++pingSerial));
                }
            } else if (HexActionEvent.CHEST_RELIC.equals(type)) {
                campaign.chooseChestRelic(head, action.getFlag());
            } else if (HexActionEvent.REWARD.equals(type)) {
                if (campaign.pendingEncounter == null) {
                    final int pick = action.getFlag() ? Math.max(0, action.getQ()) : -1;
                    if (action.getR() == REWARD_TO_DECK || action.getR() == REWARD_TO_SIDEBOARD) {
                        campaign.chooseReward(head, pick, action.getR() == REWARD_TO_SIDEBOARD);
                    } else {
                        campaign.chooseReward(head, pick);
                    }
                }
            } else if (HexActionEvent.PERK.equals(type)) {
                campaign.choosePerk(head, action.getText());
            } else if (HexActionEvent.GIVE.equals(type)) {
                final int to = action.getR();
                if (!fightRunning && to >= 0 && to < campaign.players.size()) {
                    final String taker = campaign.players.get(to).name;
                    if (action.getText() == null) {
                        campaign.giveGold(head, taker, action.getQ());
                    } else {
                        campaign.giveCard(head, taker, action.getText(), action.getFlag());
                    }
                }
            } else if (HexActionEvent.GIVE_RELIC.equals(type)) {
                final int to = action.getR();
                if (!fightRunning && to >= 0 && to < campaign.players.size()) {
                    campaign.giveRelic(head, campaign.players.get(to).name, action.getText());
                }
            } else if (HexActionEvent.DECK_SEEN.equals(type)) {
                campaign.markDeckChecked(head);
            } else if (HexActionEvent.SHOPPING.equals(type)) {
                if (action.getFlag() && campaign.inTown()) {
                    shopping.add(actor);
                } else {
                    shopping.remove(actor);
                }
            } else if (HexActionEvent.BUY.equals(type)) {
                final int shop = action.getQ();
                campaign.buy(head, shop >= 0 && shop < HexShopType.values().length ? HexShopType.values()[shop] : null,
                        action.getR(), action.getText(), action.getFlag());
            } else if (HexActionEvent.EVENT_CHOICE.equals(type)) {
                if (action.getQ() == 1) {
                    campaign.skipEvent(head);
                } else {
                    campaign.chooseEvent(head, action.getText(), action.getFlag(), action.getR());
                }
            } else if (HexActionEvent.RESTOCK.equals(type)) {
                campaign.restock(head);
            } else if (HexActionEvent.SHELVES.equals(type)) {
                if (!fightRunning) {
                    campaign.upgradeShelves(head);
                }
            } else if (HexActionEvent.LANTERN.equals(type)) {
                if (!fightRunning) {
                    campaign.buyLantern(head);
                }
            } else if (HexActionEvent.IMPORT_ROUTE.equals(type)) {
                if (!fightRunning) {
                    campaign.buyImportRoute(head);
                }
            } else if (HexActionEvent.CUSTOM_THEME.equals(type)) {
                if (!fightRunning) {
                    if (action.getQ() == 0) {
                        campaign.unlockCustomThemes(head);
                    } else {
                        campaign.setCustomTheme(head, action.getText());
                    }
                }
            } else if (HexActionEvent.TOWER.equals(type)) {
                if (!fightRunning) {
                    if (action.getQ() == 0) {
                        campaign.unlockTower(head);
                    } else {
                        campaign.buyAtTower(head, action.getText(), action.getFlag());
                    }
                }
            } else if (HexActionEvent.NEW_GAME_PLUS.equals(type)) {
                if (actor.equals(hostHead) && !fightRunning) {
                    campaign.startNewGamePlus();
                    clearVotes();
                    fightReady.clear();
                }
            } else if (HexActionEvent.THEME.equals(type)) {
                if (!fightRunning) {
                    campaign.pickTheme(head, action.getQ(), action.getText());
                }
            } else if (HexActionEvent.SELL_RELIC.equals(type)) {
                campaign.sellRelic(head, action.getText());
            } else if (HexActionEvent.WEAR.equals(type)) {
                if (!fightRunning) {
                    campaign.wearTrophy(head, action.getText());
                }
            } else if (HexActionEvent.QUEST.equals(type)) {
                campaign.acceptQuest(action.getQ());
            } else if (HexActionEvent.SELL.equals(type)) {
                campaign.sell(head, action.getText(), action.getFlag());
            } else if (HexActionEvent.IMPORT_FROM.equals(type)) {
                if (!fightRunning) {
                    campaign.chooseImport(head, action.getText());
                }
            } else if (HexActionEvent.MARK_SALE.equals(type)) {
                campaign.markForSale(head, action.getText(), action.getFlag());
            } else if (HexActionEvent.SELL_MARKED.equals(type)) {
                campaign.sellMarked(head);
            } else if (HexActionEvent.MOVE.equals(type)) {
                if (!fightRunning && !campaign.deckLocked()) {
                    campaign.moveCard(head, action.getText(), action.getFlag());
                }
            } else if (HexActionEvent.DECK.equals(type)) {
                if (!fightRunning) {
                    switch (action.getQ()) {
                        case HexActionEvent.DECK_PICK -> campaign.selectDeck(head, action.getR());
                        case HexActionEvent.DECK_NEW -> campaign.newDeck(head, action.getText());
                        case HexActionEvent.DECK_RENAME -> campaign.renameDeck(head, action.getR(), action.getText());
                        case HexActionEvent.DECK_DELETE -> campaign.deleteDeck(head, action.getR());
                        default -> { }
                    }
                }
            } else if (HexActionEvent.LAND.equals(type)) {
                try {
                    campaign.buyBasicLand(head, HexColor.valueOf(action.getText()));
                } catch (final IllegalArgumentException ignored) {
                    // not a colour
                }
            }
            start = settle();
        }
        changed();
        if (start && listener != null) {
            listener.startFight();
        }
    }

    /** The human heads that are at the table. */
    private List<String> voters() {
        final List<String> result = new ArrayList<>();
        for (final HexPlayer p : campaign.players) {
            if (!p.ai && present.contains(p.name)) {
                result.add(p.name);
            }
        }
        return result;
    }

    /** Carries out whatever is decided now. Returns true if the fight has to start. */
    private boolean settle() {
        final List<String> voters = voters();
        votes.keySet().retainAll(voters);
        fightReady.retainAll(voters);
        shopping.retainAll(voters);
        if (!campaign.inTown()) {
            shopping.clear(); // the party moved on
        }

        // AI heads never keep the others waiting: they take the best card, and a perk
        for (final HexReward reward : new ArrayList<>(campaign.pendingRewards)) {
            if (campaign.pendingEncounter == null && isAiHead(reward.playerName)) {
                campaign.chooseRewardForAi(reward.playerName);
            }
        }
        for (final HexPlayer p : campaign.players) {
            if (isAiHead(p.name)) {
                campaign.choosePerkForAi(p.name);
            }
        }

        // travelling: once everybody has voted (or the leader has), the field with the most votes wins
        final boolean leaderVoted = campaign.leader != null && voters.contains(campaign.leader) && votes.containsKey(campaign.leader);
        if (!voters.isEmpty() && (leaderVoted || votes.keySet().containsAll(voters)) && !campaign.isHeld() && !fightRunning) {
            resolveVotes();
        } else if (campaign.isHeld()) {
            clearVotes();
        }
        return fightDue(voters);
    }

    /**
     * A fight starts at once when the party steps onto an enemy (fleeing is possible in it). Only
     * when a hunter caught the party does every human head first say it is ready, so that it can
     * look at its deck.
     */
    private boolean fightDue(final List<String> voters) {
        final HexEncounter enc = campaign.pendingEncounter;
        if (enc == null || fightRunning) {
            fightHeld = fightHeld && enc != null;
            return false;
        }
        // a hunter that caught the party, and Arzakon (one try a cycle): every head first says it is ready
        if ((enc.ambush || enc.secretBoss) && (voters.isEmpty() || !fightReady.containsAll(voters))) {
            return false;
        }
        if (!fightReady.containsAll(deckChoosers(voters))) {
            return false; // a head with several decks first says which one it fights with
        }
        if (fightHeld && fightReady.isEmpty()) {
            return false; // broken off: not again by itself, but when somebody presses Fight
        }
        fightHeld = false;
        fightRunning = true;
        return true;
    }

    /** The human heads at the table that have more than one deck: before every fight they pick the one they play. */
    private List<String> deckChoosers(final List<String> voters) {
        final List<String> result = new ArrayList<>();
        for (final String name : voters) {
            final HexPlayer p = campaign.player(name);
            if (p != null && p.deckCount() > 1) {
                result.add(name);
            }
        }
        return result;
    }

    /** Must this head pick its deck before the fight that waits (it has several and has not said it is ready)? */
    public synchronized boolean mustChooseDeck(final String head) {
        final HexPlayer p = campaign == null ? null : campaign.player(head);
        return p != null && !isAiHead(head) && campaign.pendingEncounter != null && !fightRunning && p.deckCount() > 1 && !fightReady.contains(head);
    }

    /** The vote ends: the leader's choice, or the field with the most votes (a tie is decided by lot). */
    private void resolveVotes() {
        String winner = campaign.leader == null ? null : votes.get(campaign.leader);
        if (winner == null) {
            final Map<String, Integer> count = new LinkedHashMap<>();
            for (final String key : votes.values()) {
                count.merge(key, 1, Integer::sum);
            }
            int best = 0;
            for (final int n : count.values()) {
                best = Math.max(best, n);
            }
            final List<String> top = new ArrayList<>();
            for (final Map.Entry<String, Integer> e : count.entrySet()) {
                if (e.getValue() == best) {
                    top.add(e.getKey());
                }
            }
            if (top.isEmpty()) {
                clearVotes();
                return;
            }
            final Random rnd = campaign.random();
            winner = top.get(top.size() == 1 ? 0 : rnd.nextInt(top.size()));
        }
        clearVotes();
        fightReady.clear();
        if (winner.equals(EXIT_KEY)) {
            campaign.leaveLabyrinth();
            return;
        }
        if (winner.startsWith(ROOM_KEY)) {
            final String[] xy = winner.substring(ROOM_KEY.length()).split(",");
            campaign.stepRoom(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
            return;
        }
        final String[] qr = winner.split(",");
        final HexTile target = campaign.map.get(Integer.parseInt(qr[0]), Integer.parseInt(qr[1]));
        if (target == null) {
            return;
        }
        if (target == campaign.tile()) {
            campaign.enterLabyrinth(); // standing before a dungeon: in
        } else if (!campaign.isAdjacent(target) && campaign.canFastTravel(target)) {
            campaign.fastTravel(target.q, target.r); // a town the party has been to, further away
        } else if (campaign.isAdjacent(target)) {
            campaign.moveTo(target.q, target.r);
        } else {
            campaign.march(target); // a far field: step by step, stopping at whatever is on the way
        }
    }

    /**
     * Host: the clock of the open vote (called every second or so). When it has run out, the votes
     * cast so far decide. Returns true if something changed.
     */
    public boolean tick(final long now) {
        if (guest || campaign == null) {
            return false;
        }
        boolean start = false;
        synchronized (this) {
            if (voteDeadline <= 0 || now < voteDeadline || votes.isEmpty() || fightRunning) {
                return false;
            }
            if (campaign.isHeld()) {
                clearVotes();
            } else {
                resolveVotes();
                start = fightDue(voters());
            }
        }
        changed();
        if (start && listener != null) {
            listener.startFight();
        }
        return true;
    }

    /** The host chooses the head whose vote decides where the party goes (null: everybody votes). */
    public void setLeader(final String head) {
        act(new HexActionEvent(HexActionEvent.LEADER, 0, 0, head, false, null));
    }

    /** Host: the fight is over. */
    public void fightFinished(final HexBattle.Result result, final HexFightSummary summary) {
        synchronized (this) {
            campaign.recordFight(summary);
            campaign.resolveBattle(result);
            fightRunning = false;
            fightReady.clear();
            clearVotes();
            settle();
        }
        changed();
    }

    /**
     * Host: the fight could not be started, or was broken off without a result (see {@link HexFight#abort}):
     * nothing changes in the campaign, the enemy stays, and the fight starts again once somebody presses Fight.
     */
    public void fightAborted() {
        synchronized (this) {
            fightRunning = false;
            fightHeld = campaign.pendingEncounter != null;
            fightReady.clear();
        }
        changed();
    }

    /**
     * Host: the map says a fight runs, but none does any more (its end was never told, e.g. after an error).
     * A fight still running on this computer is broken off for everybody; otherwise the campaign is only
     * set back to before the fight. Not on the screen thread. Returns false if there was nothing to do.
     */
    public boolean resetFight() {
        if (guest || !fightRunning) {
            return false;
        }
        final HexFight fight = HexFight.current();
        if (fight != null) {
            fight.abort(); // ends it on every screen, and comes back to fightAborted
        }
        if (fightRunning) {
            fightAborted();
        }
        return true;
    }

    /**
     * Host: tells the session which guests are connected right now. A guest whose name is not in
     * the party yet joins it as a new head (up to four heads).
     * @return true if something changed
     */
    public boolean setGuests(final Collection<String> guestNames) {
        boolean start = false;
        boolean changed = false;
        synchronized (this) {
            final Set<String> now = new LinkedHashSet<>();
            now.add(hostHead);
            for (final String name : guestNames) {
                if (name == null || name.trim().isEmpty() || name.equals(hostHead)) {
                    continue;
                }
                HexPlayer p = campaign.player(name);
                if (p == null && campaign.players.size() < HexCampaign.MAX_HEADS) {
                    p = campaign.addPlayer(name);
                    changed = true;
                }
                if (p != null && !p.ai) {
                    now.add(name);
                }
            }
            if (!now.equals(present)) {
                present.clear();
                present.addAll(now);
                changed = true;
            }
            if (changed) {
                start = settle();
            }
        }
        if (changed) {
            changed();
        }
        if (start && listener != null) {
            listener.startFight();
        }
        return changed;
    }

    public synchronized String toStateJson() {
        final State s = new State();
        if (campaign.tile().poi == HexPoi.TOWN) {
            campaign.shop(); // guests can only see offers that exist
        }
        s.campaignJson = HexCampaignIO.toJson(campaign);
        s.votes.putAll(votes);
        s.fightReady.addAll(fightReady);
        s.present.addAll(present);
        s.shopping.addAll(shopping);
        s.pings.putAll(pings);
        s.fightRunning = fightRunning;
        s.hostHead = hostHead;
        s.buildId = HexNet.buildId();
        s.voteSecondsLeft = voteSecondsLeft(System.currentTimeMillis());
        return GSON.toJson(s);
    }

    // ------------------------------------------------------------------ guest side

    /** Guest: takes over the state the host sent. */
    public void applyState(final String stateJson, final String yourHead) {
        if (!guest) {
            return;
        }
        final State s = GSON.fromJson(stateJson, State.class);
        if (hostBuild == null) {
            // the first state: tell the host which build this program is, before anything else is done
            HexNet.sendToHost(new HexActionEvent(HexActionEvent.HELLO, 0, 0, null, false, null));
        }
        synchronized (this) {
            campaign = HexCampaignIO.fromJson(s.campaignJson);
            myHead = yourHead;
            hostHead = s.hostHead;
            votes.clear();
            votes.putAll(s.votes);
            fightReady.clear();
            fightReady.addAll(s.fightReady);
            present.clear();
            present.addAll(s.present);
            shopping.clear();
            if (s.shopping != null) {
                shopping.addAll(s.shopping);
            }
            pings.clear();
            if (s.pings != null) {
                pings.putAll(s.pings);
            }
            fightRunning = s.fightRunning;
            keepOwnDecisions();
            hostBuild = s.buildId;
            // the host's clock, counted down on this computer from now on
            voteDeadline = s.voteSecondsLeft < 0 ? 0 : System.currentTimeMillis() + s.voteSecondsLeft * 1000L;
        }
        changed();
    }

    /**
     * Guest: this program's auto-yields and "Always Yes"/"Always No" decisions, kept for the whole campaign. The host
     * saves them with its head (it learns each change during the fight) and sends them back with the campaign; they
     * are taken from there between fights, while in a fight they change only here.
     */
    private final forge.player.CampaignAutoDecisions.Decisions ownDecisions = new forge.player.CampaignAutoDecisions.Decisions();

    private void keepOwnDecisions() {
        final HexPlayer me = campaign == null ? null : campaign.player(myHead);
        if (!fightRunning) {
            ownDecisions.replaceWith(me == null ? null : me.autoDecisions());
        }
        final String head = myHead;
        forge.player.CampaignAutoDecisions.activate(name -> name.equals(head) ? ownDecisions : null, head);
    }

    private void changed() {
        if (listener != null) {
            listener.sessionChanged();
        }
    }
}
