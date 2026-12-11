package forge.gamemodes.hexcrawl;

import forge.gamemodes.net.ModeChannel;

/** Client -> server: something a guest wants to do in the hex campaign (vote, shop, reward, ...). */
public final class HexActionEvent implements ModeChannel.Message {
    private static final long serialVersionUID = 1L;

    public static final String VOTE = "VOTE";
    public static final String FIGHT = "FIGHT";
    public static final String REWARD = "REWARD";
    public static final String BUY = "BUY";
    public static final String SELL = "SELL";
    public static final String LAND = "LAND";
    public static final String SELL_RELIC = "SELL_RELIC";
    public static final String QUEST = "QUEST";
    /** Moves a card between deck and sideboard; the flag says "to the sideboard". */
    public static final String MOVE = "MOVE";
    /**
     * A head's decks: q = {@link #DECK_PICK} (play deck r), {@link #DECK_NEW} (a copy of the deck played, named text),
     * {@link #DECK_RENAME} (deck r gets the name text) or {@link #DECK_DELETE} (deck r).
     */
    public static final String DECK = "DECK";
    public static final int DECK_PICK = 0;
    public static final int DECK_NEW = 1;
    public static final int DECK_RENAME = 2;
    public static final int DECK_DELETE = 3;
    /** A head picks the theme of one of its theme tabs: q = slot, text = theme id. */
    public static final String THEME = "THEME";
    /** A head takes a perk: text = perk name. */
    public static final String PERK = "PERK";
    /** A head gives something to a team mate (index r): gold (q) or a card (text, flag = from the sideboard). */
    public static final String GIVE = "GIVE";
    /** A head looked at its deck before a fight (ready check). */
    public static final String DECK_SEEN = "DECK_SEEN";
    /** A head pays for a whole new stock of the town. */
    public static final String RESTOCK = "RESTOCK";
    /** The Tower of the Archivist: q 0 = a head opens it (in town), q 1 = a head buys the card text (flag: into the sideboard). */
    public static final String TOWER = "TOWER";
    /** A head buys the import route the town sells (a colour's in its towns, the five-colour town's there). */
    public static final String IMPORT_ROUTE = "IMPORT_ROUTE";
    /** A head buys the next tier of bigger shelves for the party. */
    public static final String SHELVES = "SHELVES";
    /** A head buys the next magic lantern for the party (it sees a field further). */
    public static final String LANTERN = "LANTERN";
    /** The theme workshop: q 0 = a head buys it for the party, q 1 = a head makes its own theme (text: the theme's key). */
    public static final String CUSTOM_THEME = "CUSTOM_THEME";
    /** After the victory: the host starts the next New Game Plus cycle. */
    public static final String NEW_GAME_PLUS = "NEW_GAME_PLUS";
    /** A head's answer to a shrine or caravan: q 1 = leave it; else text = the card given, flag = from the sideboard. */
    public static final String EVENT_CHOICE = "EVENT_CHOICE";
    /** The host names the head whose vote decides where to go (text; null = everybody votes). */
    public static final String LEADER = "LEADER";
    /** A head wears one of its trophies: text = the boss's colour (HexColor name), or null to wear none. */
    public static final String WEAR = "WEAR";
    /** A head opened (flag) or closed the town window: the others see who is still in the shops. */
    public static final String SHOPPING = "SHOPPING";
    /** A chest's relic whose slot is taken: the flag says the head keeps the new one (the worn one is sold). */
    public static final String CHEST_RELIC = "CHEST_RELIC";
    /** A head points at a field of the map (q, r) for the others. */
    public static final String PING = "PING";
    /** In town a head gives a relic it wears (text) to a team mate (index r). */
    public static final String GIVE_RELIC = "GIVE_RELIC";
    /** The host renames the campaign (text: the new name). */
    public static final String RENAME = "RENAME";
    /** A card of the sideboard marked for sale (flag) or unmarked; text: the card. */
    public static final String MARK_SALE = "MARK_SALE";
    /** Where a head's own tabs import from; text: a colour's name, IMPORT_RAINBOW, or null for the town's own goods. */
    public static final String IMPORT_FROM = "IMPORT_FROM";
    /** Every card of the head marked for sale is sold. */
    public static final String SELL_MARKED = "SELL_MARKED";
    /** A guest's first message: it only tells the host the guest's build. */
    public static final String HELLO = "HELLO";

    private final String type;
    private final int q;
    private final int r;
    private final String text;
    private final boolean flag;
    private final String head;
    /** The sender's build (see {@link forge.gamemodes.hexcrawl.HexNet#buildId()}). */
    private final String build = forge.gamemodes.hexcrawl.HexNet.buildId();

    public HexActionEvent(final String type0, final int q0, final int r0, final String text0, final boolean flag0, final String head0) {
        type = type0;
        q = q0;
        r = r0;
        text = text0;
        flag = flag0;
        head = head0;
    }

    public String getType() { return type; }
    public int getQ() { return q; }
    public int getR() { return r; }
    /** A card or relic name (BUY, SELL, SELL_RELIC, MOVE) or a colour (LAND). */
    public String getText() { return text; }
    /**
     * REWARD: take the card (its second number: 1 the new cards into the deck, 2 into the sideboard); SELL: from the
     * sideboard; MOVE: to the sideboard; BUY: into the sideboard (else the deck).
     */
    public boolean getFlag() { return flag; }
    /** The head the action is for; null means the sender's own head. */
    public String getHead() { return head; }
    /** The build of the program that sent the action. */
    public String getBuild() { return build; }
}
