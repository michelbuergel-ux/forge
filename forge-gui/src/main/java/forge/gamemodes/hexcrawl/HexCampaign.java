package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

import forge.util.Localizer;

/**
 * The state and the rules of a hex campaign: a party of one or more heads travels a hex map,
 * fights random encounters as one Multi-Headed Giant team, trades in towns, and has to beat
 * the five archmages before the final boss in the centre.
 *
 * This class only knows the campaign; it does not start matches or show anything.
 */
public class HexCampaign {
    public static final int MIN_DECK_SIZE = 40;
    public static final int MAX_HEADS = 4;
    public static final int BASIC_LAND_PRICE = 5;
    public static final int START_GOLD = 60;
    /** Every head of the party after the first adds this much to its shared life. */
    public static final int LIFE_PER_EXTRA_HEAD = 10;
    /** A lost fight costs every head a card worth less than this (the valuable ones are never lost). */
    public static final int ANTE_MAX_PRICE = 500;
    /** How many heads the enemy fights with, by the number of heads of the party (1 to 4). */
    public static final int[] ENEMY_HEADS = { 1, 2, 3, 3 };
    /** Of the wandering enemies that turn up, this many in a hundred are a doppelganger. */
    public static final int DOPPELGANGER_CHANCE = 5;
    /** Escalation: chance in percent that an enemy with affixes is an elite (two more points of budget, two affixes at least). */
    public static final int ELITE_CHANCE = 10;
    /** Escalation: the budget points an elite has beyond the threat level. */
    public static final int ELITE_BUDGET = 2;
    /** Escalation: more gold from a fight per point of the enemy's budget, in percent. */
    public static final int THREAT_GOLD_PERCENT = 2;
    /** What the enemy side gets on top of the enemy's own life, by the number of heads of the party (1 to 4). */
    public static final int[] ENEMY_EXTRA_LIFE = { 0, 5, 10, 40 };
    public static final int QUESTS_PER_TOWN = 2;
    /** One in this many new tasks is an archenemy (at most one per notice board). */
    public static final int ARCHENEMY_ODDS = 3;
    /** An archenemy's bounty, in percent of an ordinary task's. */
    public static final int ARCHENEMY_BOUNTY_PERCENT = 150;
    /** An archenemy fights alone: this much life for every head it does without. */
    public static final int ARCHENEMY_LIFE_PER_MISSING_HEAD = 10;
    public static final int MAX_ACTIVE_QUESTS = 3;
    /** A town gets new goods and tasks after this many won fights. */
    public static final int RESTOCK_AFTER_WINS = 4;
    /** What a head pays to have all shops of a town restocked at once. */
    public static final int RESTOCK_PRICE = 50;
    /** Shop themes every head picks for itself, besides the town's theme and the random one. */
    public static final int PICKED_THEMES = 2;
    /** The gold multipliers a new campaign can be started with (starting gold, fight rewards, bounties). */
    public static final int[] GOLD_MULTIPLIERS = { 1, 2, 3, 5, 10, 20 };
    /** The starting gold a new campaign can be set up with, apart from its gold multiplier. */
    public static final int[] START_GOLDS = { 180, 300, 600, 1200, 2500, 5000 };
    /** The usual starting gold: what five times the gold gave when the two were one setting. */
    public static final int DEFAULT_START_GOLD = 300;
    /** Every head picks a perk after this many won fights. */
    public static final int PERK_EVERY_WINS = 10;
    /** Perks came this often before: a campaign saved then keeps what it earned so (see {@link #perkBaseWins}). */
    static final int OLD_PERK_EVERY_WINS = 3;
    /** Perks offered to choose from. */
    public static final int PERK_CHOICES = 3;
    /** Cards from the enemy's deck a head may choose its reward from. */
    public static final int REWARD_CHOICES = 3;
    /** Chance in percent that an empty field holds an event when the party sees it for the first time, early in a cycle. */
    public static final int EVENT_CHANCE = 12;
    /** The event chance stays at EVENT_CHANCE for this many won fights of a cycle, then falls (see {@link #eventChance}). */
    public static final int EVENT_FADE_FROM = 10;
    /** ... one point every this many won fights more ... */
    public static final int EVENT_FADE_EVERY = 5;
    /** ... down to this: the party needs the help less once its decks are strong. */
    public static final int EVENT_CHANCE_MIN = 5;
    /** Chance in percent that a new enemy far enough from the start roams toward the party. */
    public static final int ROAMING_CHANCE = 15;
    /** At most this many roaming enemies on the map. */
    public static final int MAX_ROAMERS = 3;
    /** Roaming enemies only hunt a party this close. */
    public static final int ROAM_RANGE = 4;
    /** Only the tougher enemies roam: those on fields at least this dangerous (0 to 1). */
    public static final double ROAMING_DANGER = 0.35;
    /** What every head pays to travel to another town it has been to. */
    public static final int FAST_TRAVEL_GOLD = 10;
    /** New Game Plus: the enemies' extra life per cycle after the first. */
    public static final int LIFE_PER_CYCLE = 10;
    /** New Game Plus: the advantages every new cycle rolls for the enemies. */
    public static final int ADVANTAGES_PER_CYCLE = 2;
    /** New Game Plus: more gold per cycle after the first, in percent. */
    public static final int GOLD_PERCENT_PER_CYCLE = 25;
    /** A freed town's shops sell this much cheaper for the rest of the cycle, in percent. */
    public static final int SIEGE_DISCOUNT_PERCENT = 25;
    /** The slot the bosses' trophies are worn in. */
    public static final String TROPHY_SLOT = "Head";
    /** A besieger has this much more life for every head of the party. */
    public static final int SIEGE_LIFE_PER_HEAD = 5;
    /** Chance in percent, after every won fight, that an army besieges one more town. */
    public static final int SIEGE_CHANCE_PERCENT = 17;
    /** Besieged towns a map starts with. */
    public static final int START_SIEGES = 1;
    /** A dungeon's boss is tougher by this much life per head. */
    public static final int DUNGEON_GUARDIAN_LIFE_PER_HEAD = 5;
    /** A treasure room's gold, for every head. */
    public static final int DUNGEON_TREASURE_GOLD = 100;
    /** Won fights of a cycle after which the five-colour dungeon opens: at random, at least so many and at most so many. */
    public static final int RAINBOW_MIN_WINS = 10;
    public static final int RAINBOW_MAX_WINS = 30;
    /** Won fights of a cycle after which the five-colour town opens: at random, at least so many and at most so many. */
    public static final int RAINBOW_TOWN_MIN_WINS = 10;
    public static final int RAINBOW_TOWN_MAX_WINS = 30;
    /** Cards the party lost in a cycle after which the Vault of the Lost opens. */
    public static final int VAULT_LOST_CARDS = 15;
    /**
     * The Tower of the Archivist: the price to open it is this many gold times the gold setting (200,000 on Normal), for
     * the players who already have most of what they want; each Archivist's seal takes a share off, up to a limit.
     */
    public static final int TOWER_PRICE = 200000;
    public static final int TOWER_SEAL_PERCENT = 5;
    public static final int TOWER_MAX_SEALS = 10;
    /** In the tower a card costs this many times the wandering archivist's price. */
    public static final int TOWER_CARD_FACTOR = 2;
    /**
     * An import route costs this much gold on every gold setting (the setting speeds the game up, so routes come
     * sooner with it, like the shop's cards); the five-colour town's route more.
     */
    public static final int IMPORT_ROUTE_PRICE = 1000;
    public static final int IMPORT_RAINBOW_ROUTE_PRICE = 2500;
    /** The theme workshop, bought once for the party: every head may then make a shop theme of its own (see HexTheme#custom). */
    public static final int CUSTOM_THEMES_PRICE = 3000;
    /**
     * Bigger shelves, bought tier by tier for the party, for good: each tier adds SHELF_TIER_CARDS cards to every card
     * shop of every tab (8, then 12, 16, 20). The price of each tier, on every gold setting.
     */
    public static final int[] SHELF_TIER_PRICES = { 1000, 2000, 4000 };
    public static final int SHELF_TIER_CARDS = 4;
    /**
     * Fog of war: without a lantern the party sees the fields next to it; each magic lantern, bought in a town for the
     * party and for good, lets it see one field further. The price of each lantern, on every gold setting.
     */
    public static final int BASE_SIGHT = 1;
    public static final int[] LANTERN_PRICES = { 250, 500, 1000, 2000, 4000 };
    /** The Collector starts with these in play; the second only from New Game Plus on. */
    public static final String COLLECTOR_ENGINE = "Maelstrom Nexus";
    public static final String COLLECTOR_ENGINE_HARD = "Mind's Dilation";
    /** The five-colour dungeon's chest holds this many times the gold of another one. */
    public static final int RAINBOW_CHEST_GOLD = 2;
    /** A shrine's life (for the rest of the visit, even above full life), and what weakens the enemies. */
    public static final int DUNGEON_SHRINE_LIFE = 5;
    public static final int DUNGEON_WEAKEN_LIFE = 5;
    /** Between two fights of a dungeon the party catches its breath: this much life back (up to its full life). */
    public static final int DUNGEON_HEAL = 5;
    /** The gold in a dungeon's chest, for every head. */
    public static final int DUNGEON_CHEST_GOLD = 150;

    public enum MoveResult { NOTHING, TOWN, ENCOUNTER, NOT_ADJACENT, LOCKED, BUSY, DUNGEON }

    public String name;
    public long seed;
    public HexMap map;
    public int partyQ;
    public int partyR;
    public int prevQ;
    public int prevR;
    public List<HexPlayer> players = new ArrayList<>();
    public Set<HexColor> defeatedBosses = EnumSet.noneOf(HexColor.class);
    public boolean won;
    public int battlesWon;
    public int battlesLost;
    /** Fights the party fled from in the first turns. */
    public int battlesFled;
    /** The head whose vote decides where the party goes (the others' votes are suggestions), or null. */
    public String leader;
    /** What every head did in the last fight (shown once on every screen), or null. */
    public HexFightSummary lastFight;
    public int steps;
    /** Shared life total of the party at the start of a fight. */
    public int teamLife = 20;
    /** Multiplies all gold rewards (fights and bounties); 1 = normal. The starting gold is {@link #startGold}. */
    public int goldMultiplier = 1;
    /**
     * The gold every head starts with, also a friend who joins later (in New Game Plus with the cycle's bonus), chosen
     * apart from the gold multiplier. -1 in campaigns saved before it was: those keep the base times their multiplier.
     */
    public int startGold = -1;
    /**
     * Team permanents, chosen when the campaign starts: in its fights the permanents of a whole team count as the
     * ones "you control" for every head of the team (the enemy's too); see GameRules#hasTeamSharedPermanents.
     */
    public boolean teamPermanents;
    /**
     * Escalation, chosen when the campaign starts: the ordinary enemies get affixes from a budget that grows with
     * the won fights of the cycle (see {@link #threatLevel}). False in a campaign saved before there was escalation.
     */
    public boolean escalation;
    /** Loaded from the backup of this time (yyyyMMdd-HHmmss) as the save could not be read; not saved. See HexCampaignIO#load. */
    public transient String restoredFrom;
    /** How hard the campaign is (null: saved before there were levels, plays as Normal); see difficulty(). */
    public HexDifficulty difficulty;
    /** New Game Plus: the run of the campaign, 1 for the first; every new one makes the enemies stronger. */
    public int cycle = 1;
    /** New Game Plus: the steps of every advantage the enemies have (HexAdvantage names). */
    public Map<String, Integer> enemyAdvantages = new HashMap<>();
    /** New Game Plus: what the start of the current cycle added (HexAdvantage names), for the screen. */
    public List<String> newAdvantages = new ArrayList<>();

    // what events grant for the next fight (cleared when it is over)
    /** Extra life of the party. */
    public int boostLife;
    /** Extra cards in every head's opening hand. */
    public int boostHand;
    /** Every head starts with a basic land in play. */
    public boolean boostLand;
    /** Extra life of the enemy side. */
    public int boostEnemyLife;
    /** The gold reward is doubled. */
    public boolean boostDoubleGold;
    /** The last event the party came across (shown to everybody once), and a counter for it. */
    public String lastEvent;
    public int eventSerial;
    /** The cards the last event gave, and the head that got each (side by side). */
    public List<String> lastEventCards = new ArrayList<>();
    public List<String> lastEventOwners = new ArrayList<>();
    /** Ready check: the heads that looked at their deck since the pending fight came up. */
    public List<String> deckChecked = new ArrayList<>();
    /**
     * How far the party scouts: on fields up to this many steps away it is decided whether an enemy roams there. They
     * show on the map only while their field is in sight (see {@link #sightRange()}), and lanterns do not scout further.
     */
    public static final int SIGHT = 2;
    /** Chance in percent that an enemy roams a field when the party sees it for the first time. */
    public int encounterChance = 30;
    /** Chance in percent, per step, that a new enemy turns up on an empty field in sight (0 = never). */
    public int encounterChanceExplored = 0;

    /** The fight the party is facing right now, if any. */
    public HexEncounter pendingEncounter;
    /** Rewards of the last won fight that have not been chosen yet. */
    public List<HexReward> pendingRewards = new ArrayList<>();
    /** Town stock by field key. */
    public Map<String, List<HexShopOffer>> shops = new HashMap<>();
    /** Number of won fights at the time a town was stocked, by field key. */
    public Map<String, Integer> stockedAt = new HashMap<>();
    /** Number of fights fought when a theme's shelves of a town were stocked, by "field key|theme id". */
    public Map<String, Integer> themeStockedAt = new HashMap<>();
    /** Tasks on the notice boards of the towns, by field key. */
    public Map<String, List<HexQuest>> questOffers = new HashMap<>();
    /** Tasks the party has taken on. */
    public List<HexQuest> quests = new ArrayList<>();
    public int questsDone;
    /** The enemies the party has beaten in this cycle, in order. */
    public List<HexDefeat> defeated = new ArrayList<>();
    /** Enemies beaten in the whole campaign. */
    public int defeatedTotal;
    /** The numbers of every finished cycle (New Game Plus). */
    public List<HexCycleRecord> cycleHistory = new ArrayList<>();
    /** The towns of this map got their sieges (false in saves from before there were sieges). */
    public boolean siegesPlaced;
    /** The dungeons of this map are placed (false in saves from before there were dungeons). */
    public boolean dungeonsPlaced;
    /** Won fights of this cycle after which the five-colour dungeon opens (0: not rolled yet, see {@link #rainbowAt()}). */
    public int rainbowAt;
    /** The five-colour dungeon of this cycle has opened. */
    public boolean rainbowPlaced;
    /** Won fights of this cycle after which the five-colour town opens (0: not rolled yet, see {@link #rainbowTownAt()}). */
    public int rainbowTownAt;
    /** The five-colour town of this cycle has opened. */
    public boolean rainbowTownPlaced;
    /** Arzakon waits on the centre field: Emrakul is beaten and every dungeon cleared, the five-colour one too. */
    public boolean arzakonAwake;
    /** Arzakon was beaten in this cycle: the campaign's true ending. */
    public boolean arzakonBeaten;
    /** Cards the party bought from the wandering archivist, ever: each one a seal that lowers the tower's price. */
    public int archivistSeals;
    /** The Tower of the Archivist is open, for good: on this map and on the map of every following cycle. */
    public boolean towerUnlocked;
    /** The theme workshop is bought, for good: every head may make a shop theme of its own (HexPlayer#customTheme). */
    public boolean customThemesUnlocked;
    /**
     * The import routes the party bought, for good (colour names, IMPORT_RAINBOW): a head imports only from these.
     * Null in a save from before routes were bought: see {@link #importRoutes()}.
     */
    public List<String> importRoutes;
    /** The tiers of bigger shelves the party bought (0 to SHELF_TIER_PRICES.length), for good. */
    public int shelfTier;
    /** The magic lanterns the party bought (0 to LANTERN_PRICES.length), for good: see {@link #sightRange()}. */
    public int lanterns;
    /** The fog of war lies over this map (false in a save from before there was fog: see {@link #layFog()}). */
    public boolean fogLaid;
    /** The party lost to Arzakon in this cycle: he withdrew and does not return before the next one. */
    public boolean arzakonWithdrew;
    /** The last town the party freed (thanked once on every screen), and a counter for it. */
    public String freedTown;
    public String freedFrom;
    public int freedSerial;
    private int nextQuestId = 1;
    public List<String> journal = new ArrayList<>();
    private long rngCounter;

    public HexCampaign() { }

    public static HexCampaign create(final String name, final long seed, final int radius, final List<HexPlayer> players) {
        return create(name, seed, radius, players, 1);
    }

    public static HexCampaign create(final String name, final long seed, final int radius, final List<HexPlayer> players, final int goldMultiplier) {
        return create(name, seed, radius, players, goldMultiplier, HexDifficulty.NORMAL);
    }

    /** A campaign whose heads start with the base gold times the multiplier, as when the two were one setting. */
    public static HexCampaign create(final String name, final long seed, final int radius, final List<HexPlayer> players,
            final int goldMultiplier, final HexDifficulty difficulty0) {
        return create(name, seed, radius, players, START_GOLD * Math.max(1, goldMultiplier), goldMultiplier, difficulty0);
    }

    /** A new campaign: its heads start with this much gold, and its gold rewards are multiplied by the multiplier. */
    public static HexCampaign create(final String name, final long seed, final int radius, final List<HexPlayer> players,
            final int startGold, final int goldMultiplier, final HexDifficulty difficulty0) {
        final HexCampaign c = new HexCampaign();
        c.name = name;
        c.perkBaseWins = 0; // perks every PERK_EVERY_WINS won fights from the start
        c.perkBasePerks = 0;
        c.goldMultiplier = Math.max(1, goldMultiplier);
        c.startGold = Math.max(0, startGold);
        c.importRoutes = new ArrayList<>(); // imports are bought, route by route
        c.difficulty = HexDifficulty.of(difficulty0);
        c.teamLife = c.difficulty.teamLife;
        c.seed = seed;
        c.newMap(seed, radius);
        // the harder levels: advantages from the first fight on, as New Game Plus rolls them (not yet the extra draws)
        c.rollAdvantages(c.difficulty.startAdvantages, 2, null);
        final HexContent content = HexContent.get();
        for (final HexPlayer p : players) {
            p.gold = c.startingGold();
            p.deck = content.starterDeck(c.random());
            c.players.add(p);
        }
        c.tile().explored = true;
        c.scout();
        c.log(msg("lblHexJournalStart", c.tile().name));
        return c;
    }

    /** A new map with the party at its start: towns get names and themes, the strongholds their archmages. */
    private void newMap(final long mapSeed, final int radius) {
        map = HexMap.generate(mapSeed, radius);
        partyQ = prevQ = map.startQ;
        partyR = prevR = map.startR;
        fogLaid = true; // a new map lies in the fog: the party sees it as it goes (see scout())
        final HexContent content = HexContent.get();
        final Set<String> townNames = new java.util.HashSet<>();
        final java.util.Map<String, Integer> partsUsed = new java.util.HashMap<>();
        for (final HexTile t : map.tiles.values()) {
            if (t.poi == HexPoi.BOSS) {
                t.name = content.getBossName(t.color);
            } else if (t.poi == HexPoi.TOWN) {
                t.name = townName(random(), townNames, partsUsed);
                t.theme = rollTheme(t, null).id; // every town is known for something
            }
        }
        siegesPlaced = false;
        placeSieges(new Random(mapSeed * 131L + 17L)); // its own random: the map's other rolls stay as they were
        dungeonsPlaced = false;
        placeDungeons(new Random(mapSeed * 131L + 29L));
    }

    // ------------------------------------------------------------------ dungeons

    /**
     * Every colour gets a dungeon, once per map: on an empty field half way out or further, never next to a
     * town or a stronghold, and on none the party has been to (saves from before there were dungeons get
     * theirs the first time they are played on). A small region without such a field takes one nearer
     * the centre, and at last one next to its stronghold (never next to a town).
     */
    void placeDungeons(final Random rnd) {
        if (dungeonsPlaced) {
            return;
        }
        dungeonsPlaced = true;
        for (final HexColor color : HexColor.COLORS) {
            final List<HexTile> fields = new ArrayList<>();
            for (int pass = 0; pass < 3 && fields.isEmpty(); pass++) {
                for (final HexTile t : map.region(color)) {
                    final int out = HexMap.distance(t.q, t.r, 0, 0);
                    final boolean far = pass == 0 ? out >= map.radius / 2 && out <= map.radius - 1 : out >= 2;
                    if (t.poi == HexPoi.NONE && !t.explored && t != tile() && questAt(t.q, t.r) == null
                            && far && farFromPlaces(t, pass < 2)) {
                        fields.add(t);
                    }
                }
            }
            fields.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
            if (fields.isEmpty()) {
                continue;
            }
            final HexTile t = fields.get(rnd.nextInt(fields.size()));
            final HexDungeon dungeon = new HexDungeon();
            dungeon.color = color;
            HexLabyrinth.build(dungeon, t.q, t.r, rnd, cycle);
            t.poi = HexPoi.DUNGEON;
            t.dungeon = dungeon;
            t.enemy = null;
            t.event = null;
        }
    }

    /** No town or other dungeon next to this field (nor a stronghold, if asked). */
    private boolean farFromPlaces(final HexTile t, final boolean strongholds) {
        for (final HexTile other : map.tiles.values()) {
            if (other.poi != HexPoi.NONE && (strongholds || other.poi != HexPoi.BOSS) && HexMap.distance(t.q, t.r, other.q, other.r) < 2) {
                return false;
            }
        }
        return true;
    }

    /** The dungeons of the map, in a stable order. */
    public List<HexTile> dungeons() {
        final List<HexTile> result = new ArrayList<>(map.tilesWith(HexPoi.DUNGEON));
        result.sort((a, b) -> a.key().compareTo(b.key()));
        return result;
    }

    /** The dungeon of the party's field, or null. */
    public HexDungeon dungeonHere() {
        final HexTile t = tile();
        return t == null ? null : t.dungeon;
    }

    /** The party is inside the labyrinth of the dungeon on its field. */
    public boolean inLabyrinth() {
        final HexDungeon d = dungeonHere();
        return d != null && d.inside;
    }

    /** The party stands on a dungeon's field, outside, and may go in. */
    public boolean canEnterLabyrinth() {
        final HexDungeon d = dungeonHere();
        return d != null && !d.cleared && !d.inside && !isBusy();
    }

    /**
     * The party goes into the dungeon: to its entrance, with its full life; from now on its decks stay as they
     * are. A dungeon of a save from before there were labyrinths gets its labyrinth now.
     */
    public MoveResult enterLabyrinth() {
        if (!canEnterLabyrinth()) {
            return MoveResult.BUSY;
        }
        final HexDungeon d = dungeonHere();
        if (d.rooms.isEmpty()) {
            HexLabyrinth.build(d, partyQ, partyR, dungeonRandom(), cycle);
        }
        d.reset();
        for (final HexRoom room : d.rooms) {
            if (room.guard != null && room.guard.dungeonStage == HexDungeon.GUARD) {
                rollThreat(room.guard, "dungeon " + partyQ + "," + partyR + " " + room.x + "," + room.y); // escalation: its affixes
            }
        }
        d.inside = true;
        d.lifeLeft = fightLife();
        d.see(d.entrance());
        final forge.item.IPaperCard rule = d.ruleCard == null ? null : HexContent.get().findStartCard(d.ruleCard);
        log(msg("lblHexJournalDungeonEnter", rule == null ? "-" : rule.getName()));
        return MoveResult.DUNGEON;
    }

    /** May the party step into this room of its dungeon (next to its own, through an open door)? */
    public boolean canStepRoom(final int x, final int y) {
        final HexDungeon d = dungeonHere();
        return d != null && d.inside && !isBusy() && d.nextToParty(d.room(x, y));
    }

    /**
     * The room holds a treasure the party may still take. Each dungeon gives its own treasure rooms once a cycle
     * ({@link HexLabyrinth#TREASURES}): a taken one stays empty when the party leaves and comes back, so they cannot
     * be farmed; the next cycle's labyrinths are new.
     */
    public boolean treasureWaits(final HexRoom room) {
        return room != null && room.kind == HexRoom.Kind.TREASURE && room.full();
    }

    /**
     * The party steps into a room of the labyrinth: it sees down the ways behind its doors; an enemy in it
     * fights the party, a treasure or a shrine without one is the party's at once.
     */
    public MoveResult stepRoom(final int x, final int y) {
        if (!canStepRoom(x, y)) {
            return MoveResult.NOT_ADJACENT;
        }
        final HexDungeon d = dungeonHere();
        d.prevX = d.x;
        d.prevY = d.y;
        d.x = x;
        d.y = y;
        steps++;
        final HexRoom room = d.here();
        d.see(room);
        if (room.guarded()) {
            deckChecked.clear();
            pendingEncounter = room.guard;
            pendingEncounter.ambush = false; // the decks are locked in here: nothing to look at first
            pendingEncounter.q = partyQ;
            pendingEncounter.r = partyR;
            log(msg(pendingEncounter.isGuardian() ? "lblHexJournalDungeonBoss" : "lblHexJournalDungeonGuard", pendingEncounter.enemyName));
            return MoveResult.ENCOUNTER;
        }
        if (room.kind == HexRoom.Kind.SHRINE && room.full()) {
            giveBuff(d, room);
        } else if (treasureWaits(room)) {
            takeTreasure(d, room);
        }
        return MoveResult.NOTHING;
    }

    /** A treasure no enemy keeps: every head gets their share at once (shown like a reward, without a choice). */
    private void takeTreasure(final HexDungeon d, final HexRoom room) {
        final Set<String> taken = new java.util.HashSet<>();
        final Random rnd = new Random(seed * 131L + cycle * 7919L + steps * 61L);
        for (final HexPlayer p : players) {
            final HexReward reward = new HexReward();
            reward.playerName = p.name;
            openTreasure(p, reward, room.content, d.roomColor(room), rnd, taken);
            pendingRewards.add(reward);
        }
        room.looted = true;
    }

    /** The party may leave its dungeon: it stands at the entrance. */
    public boolean canLeaveLabyrinth() {
        final HexDungeon d = dungeonHere();
        return d != null && d.inside && !isBusy() && d.x == d.entranceX && d.y == d.entranceY;
    }

    /** The party leaves the dungeon; it starts anew (what was taken stays taken). */
    public boolean leaveLabyrinth() {
        if (!canLeaveLabyrinth()) {
            return false;
        }
        dungeonHere().reset();
        log(msg("lblHexJournalDungeonLeft"));
        return true;
    }

    /** A shrine gives its buff for the rest of the visit. */
    private void giveBuff(final HexDungeon d, final HexRoom room) {
        d.buffs.add(room.content);
        room.looted = true;
        if ("LIFE".equals(room.content)) {
            d.lifeLeft += DUNGEON_SHRINE_LIFE;
        }
        log(msg("lblHexJournalShrine" + room.content, String.valueOf(DUNGEON_SHRINE_LIFE), String.valueOf(DUNGEON_WEAKEN_LIFE)));
    }

    /** How often the shrines of the dungeon of the coming fight gave this buff (0 outside dungeons). */
    public int dungeonBuff(final String buff) {
        final HexDungeon d = pendingEncounter == null ? null : dungeonOf(pendingEncounter);
        return d == null ? 0 : d.buffCount(buff);
    }

    /** The rule cards in play in this fight: those of the dungeon it is fought in (one, or the five-colour dungeon's two). */
    public List<String> dungeonRuleCards(final HexEncounter enc) {
        final HexDungeon d = enc == null || enc.dungeonStage == 0 ? null : dungeonOf(enc);
        return d == null ? new ArrayList<>() : d.ruleCards();
    }


    /** Inside a dungeon the decks stay as they are: no cards change between deck and sideboard. */
    public boolean deckLocked() {
        return inLabyrinth();
    }

    /**
     * The party's life at the start of the next fight: what it has left in a dungeon, else its full life (against a
     * doppelganger, changed by what the relics it copied do to their wearer's enemy).
     */
    public int partyStartLife() {
        final HexEncounter enc = pendingEncounter;
        final HexDungeon d = enc == null ? null : dungeonOf(enc);
        if (d != null && d.lifeLeft > 0) {
            return d.lifeLeft + ironWillLife(enc);
        }
        int life = fightLife() + ironWillLife(enc);
        for (final HexRelic relic : mirroredRelics(enc)) {
            life += relic.enemyLife;
        }
        return Math.max(1, life);
    }

    /** The Iron Will perk: life for every head that has it, by the enemy's threat (escalation), up to its most. */
    public int ironWillLife(final HexEncounter enc) {
        if (enc == null || enc.threat <= 0) {
            return 0;
        }
        return HexPerk.IRON_WILL.count(players) * Math.min(HexPerk.IRON_WILL_MAX, HexPerk.IRON_WILL_PER_THREAT * enc.threat);
    }

    /** The relics a doppelganger copied from the heads it mirrors (none for any other enemy). */
    public List<HexRelic> mirroredRelics(final HexEncounter enc) {
        final List<HexRelic> result = new ArrayList<>();
        if (enc == null || !enc.doppelganger) {
            return result;
        }
        for (final HexPlayer p : mirroredHeads(enc)) {
            for (final String name : p.relics) {
                final HexRelic relic = HexContent.get().getRelic(name);
                if (relic != null) {
                    result.add(relic);
                }
            }
        }
        return result;
    }

    /** A random of its own for dungeons placed later (old saves), so they do not change the other rolls. */
    private Random dungeonRandom() {
        return new Random(seed * 131L + cycle * 7919L + 29L + steps);
    }

    /**
     * The chest of a cleared dungeon, for one head: a very valuable card of the colour (or an artifact) that no
     * other head got, gold, and a relic for a free slot (else its worth in gold).
     */
    private void openChest(final HexPlayer p, final HexReward reward, final HexColor color, final Random rnd, final Set<String> taken,
            final boolean rich) {
        treasureCard(p, reward, color, rnd, taken);
        reward.chestGold = withGoldBonus(p, gold(DUNGEON_CHEST_GOLD * (rich ? RAINBOW_CHEST_GOLD : 1)));
        earn(p, reward.chestGold);
        treasureRelic(p, reward, rnd);
        log(msg("lblHexJournalChest", p.name, reward.chestCard == null ? "-" : reward.chestCard,
                String.valueOf(reward.chestGold), reward.chestRelic == null ? "-" : reward.chestRelic));
    }

    /** A treasure room of a labyrinth, for one head: what its kind holds (CARD, GOLD or RELIC). */
    private void openTreasure(final HexPlayer p, final HexReward reward, final String kind, final HexColor color, final Random rnd,
            final Set<String> taken) {
        if ("CARD".equals(kind)) {
            treasureCard(p, reward, color, rnd, taken);
        } else if ("GOLD".equals(kind)) {
            reward.chestGold = withGoldBonus(p, gold(DUNGEON_TREASURE_GOLD));
            earn(p, reward.chestGold);
        } else {
            treasureRelic(p, reward, rnd);
        }
        log(msg("lblHexJournalTreasure", p.name, reward.chestCard != null ? reward.chestCard
                : reward.chestRelic != null ? reward.chestRelic : msg("lblHexGoldAmount", String.valueOf(reward.chestGold))));
    }

    /** A very valuable card of the colour (or an artifact) that no other head got, into the sideboard. */
    private void treasureCard(final HexPlayer p, final HexReward reward, final HexColor color, final Random rnd, final Set<String> taken) {
        final String card = HexContent.get().treasureCardFor(p, color, players.size(), taken, rnd);
        if (card != null) {
            taken.add(card);
            p.sideboard.add(card);
            reward.chestCard = card;
        }
    }

    /** A relic for a free slot, else its worth in gold. */
    private void treasureRelic(final HexPlayer p, final HexReward reward, final Random rnd) {
        final HexContent content = HexContent.get();
        final List<HexRelic> relics = content.eventRelics(cycle); // no Mox, no Black Lotus: the dealers sell those
        if (relics.isEmpty()) {
            return;
        }
        final HexRelic relic = content.upgrade(relics.get(rnd.nextInt(relics.size())), cycle, rnd);
        reward.chestRelic = relic.name;
        final HexRelic worn = relicInSlot(p, relic.slot);
        if (!p.relics.contains(relic.name) && worn == null) {
            p.relics.add(relic.name);
        } else if (!p.relics.contains(relic.name) && worn.trophy == null) {
            reward.chestRelicWorn = worn.name; // the head chooses which of the two it keeps (see chooseChestRelic)
        } else {
            reward.chestRelicGold = content.relicSellPrice(relic.name);
            reward.chestRelicSold = relic.name;
            earn(p, reward.chestRelicGold);
        }
    }

    /**
     * A chest's relic whose slot is taken: the head keeps the new one (the worn one is sold) or the worn one (the new
     * one is sold).
     */
    public boolean chooseChestRelic(final String playerName, final boolean takeNew) {
        final HexReward reward = pendingReward(playerName);
        final HexPlayer p = player(playerName);
        if (reward == null || p == null || reward.chestRelicWorn == null) {
            return false;
        }
        final String sold = takeNew ? reward.chestRelicWorn : reward.chestRelic;
        if (takeNew) {
            p.relics.remove(reward.chestRelicWorn);
            p.relics.add(reward.chestRelic);
        }
        reward.chestRelicWorn = null;
        reward.chestRelicSold = sold;
        reward.chestRelicGold = HexContent.get().relicSellPrice(sold);
        earn(p, reward.chestRelicGold);
        log(msg("lblHexJournalSold", p.name, sold, String.valueOf(reward.chestRelicGold)));
        return true;
    }

    // ------------------------------------------------------------------ sieges

    /**
     * A map starts with one besieged town, once per map: one the party has not been to, preferably
     * not a town near the centre, so the first steps stay open. Saves from before there were sieges
     * get theirs the first time they are played on (none if they have one already).
     */
    void placeSieges(final Random rnd) {
        if (siegesPlaced) {
            return;
        }
        siegesPlaced = true;
        final List<HexTile> towns = new ArrayList<>();
        final List<HexTile> outer = new ArrayList<>();
        for (final HexTile t : map.tilesWith(HexPoi.TOWN)) {
            if (!t.explored && t.siege == null && !t.freed && t != tile() && !(t.q == map.startQ && t.r == map.startR)) {
                towns.add(t);
                if (HexMap.distance(t.q, t.r, 0, 0) > HexMap.CENTER_TOWN_REACH) {
                    outer.add(t);
                }
            }
        }
        towns.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
        outer.sort((a, b) -> a.key().compareTo(b.key()));
        final List<HexTile> pool = outer.isEmpty() ? towns : outer;
        for (int i = besiegedTowns().size(); i < START_SIEGES && !pool.isEmpty(); i++) {
            besiege(pool.remove(rnd.nextInt(pool.size())), rnd, false);
        }
    }

    /** Towns besieged at the same time: never more than there are heads in the party. */
    public int maxSieges() {
        return Math.max(1, players.size());
    }

    /** An enemy of the town's colour sets up camp before its gates (before the five-colour town: one of any colour). */
    private boolean besiege(final HexTile town, final Random rnd, final boolean late) {
        final HexColor color = town.rainbow ? HexColor.COLORS[rnd.nextInt(HexColor.COLORS.length)] : town.color;
        final HexEncounter enc = HexContent.get().siegeEncounter(color, rnd, cycle);
        if (enc == null) {
            return false;
        }
        enc.q = town.q;
        enc.r = town.r;
        enc.lateSiege = late;
        town.siege = enc;
        return true;
    }

    /** The ordinary towns besieged right now, in a stable order (the five-colour town's siege is its own, never counted). */
    public List<HexTile> besiegedTowns() {
        final List<HexTile> result = new ArrayList<>();
        for (final HexTile t : map.tilesWith(HexPoi.TOWN)) {
            if (t.siege != null && !t.rainbow) {
                result.add(t);
            }
        }
        result.sort((a, b) -> a.key().compareTo(b.key()));
        return result;
    }

    /**
     * After a won fight: now and then an army besieges one more town, never one the party stands
     * in or next to, never one it freed in this cycle, and only while fewer towns are besieged
     * than there are heads in the party.
     */
    private void maybeBesiegeAnotherTown(final Random rnd) {
        if (besiegedTowns().size() >= maxSieges() || rnd.nextInt(100) >= SIEGE_CHANCE_PERCENT) {
            return;
        }
        final List<HexTile> towns = new ArrayList<>();
        for (final HexTile t : map.tilesWith(HexPoi.TOWN)) {
            if (t.siege == null && !t.freed && HexMap.distance(t.q, t.r, partyQ, partyR) >= 2) {
                towns.add(t);
            }
        }
        towns.sort((a, b) -> a.key().compareTo(b.key()));
        if (!towns.isEmpty()) {
            final HexTile town = towns.get(rnd.nextInt(towns.size()));
            if (besiege(town, rnd, true)) {
                log(msg("lblHexJournalNewSiege", town.name, town.siege.enemyName));
            }
        }
    }

    /** Won fights of this cycle after which its five-colour dungeon opens: rolled once a cycle, from the seed. */
    public int rainbowAt() {
        if (rainbowAt == 0) {
            rainbowAt = RAINBOW_MIN_WINS + new Random(seed * 131L + cycle * 7919L + 53L).nextInt(RAINBOW_MAX_WINS - RAINBOW_MIN_WINS + 1);
        }
        return rainbowAt;
    }

    /** Won fights of this cycle after which its five-colour town opens: rolled once a cycle, from the seed. */
    public int rainbowTownAt() {
        if (rainbowTownAt == 0) {
            rainbowTownAt = RAINBOW_TOWN_MIN_WINS
                    + new Random(seed * 131L + cycle * 7919L + 71L).nextInt(RAINBOW_TOWN_MAX_WINS - RAINBOW_TOWN_MIN_WINS + 1);
        }
        return rainbowTownAt;
    }

    /** The five-colour town of this cycle, or null while it has not opened. */
    public HexTile rainbowTown() {
        for (final HexTile t : map.tilesWith(HexPoi.TOWN)) {
            if (t.rainbow) {
                return t;
            }
        }
        return null;
    }

    /**
     * After a won fight: once the cycle has its {@link #rainbowTownAt()} wins, the five-colour town opens on a free field
     * away from the party and the other places, besieged (once a cycle; should there be no field, after the next win).
     */
    void maybeOpenRainbowTown() {
        if (rainbowTownPlaced || cycleBattles(HexBattle.Result.WON) < rainbowTownAt()) {
            return;
        }
        final Random rnd = new Random(seed * 131L + cycle * 7919L + battlesWon * 41L + 73L);
        for (int pass = 0; pass < 2; pass++) {
            final List<HexTile> fields = new ArrayList<>();
            for (final HexTile t : map.tiles.values()) {
                if (t.poi == HexPoi.NONE && t != tile() && HexMap.distance(t.q, t.r, partyQ, partyR) >= 2 && questAt(t.q, t.r) == null
                        && enemyAt(t) == null && t.color != HexColor.COLORLESS && farFromPlaces(t, pass == 0)) {
                    fields.add(t);
                }
            }
            if (fields.isEmpty()) {
                continue;
            }
            fields.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
            final HexTile t = fields.get(rnd.nextInt(fields.size()));
            t.poi = HexPoi.TOWN;
            t.rainbow = true;
            t.name = msg("lblHexRainbowTownName");
            t.enemy = null;
            t.event = null;
            final List<HexTheme> worlds = new ArrayList<>();
            for (final HexTheme theme : HexTheme.all()) {
                if (theme.isMulticoloured()) {
                    worlds.add(theme);
                }
            }
            t.theme = worlds.isEmpty() ? rollTheme(t, null).id : worlds.get(rnd.nextInt(worlds.size())).id;
            besiege(t, rnd, true);
            rainbowTownPlaced = true;
            log(msg("lblHexJournalRainbowTown", t.name, t.siege == null ? "-" : t.siege.enemyName));
            return;
        }
    }

    /** Arzakon waits on this field: the centre's, once Emrakul is beaten and every dungeon cleared. */
    public boolean arzakonWaits(final HexTile t) {
        return arzakonAwake && t != null && t.poi == HexPoi.BOSS && t.color == HexColor.COLORLESS;
    }

    /** The five-colour dungeon of this cycle has opened and its lord is beaten. */
    public boolean rainbowCleared() {
        final HexTile t = rainbowDungeon();
        return t != null && t.dungeon.cleared;
    }

    /** Every dungeon of the map is cleared, the five-colour one (opened in the course of the cycle) as well. */
    public boolean allDungeonsCleared() {
        if (!rainbowCleared()) {
            return false;
        }
        for (final HexTile t : dungeons()) {
            if (t.dungeon != null && !t.dungeon.vault && !t.dungeon.cleared) {
                return false;
            }
        }
        return true;
    }

    /**
     * Arzakon steps through the gate at the centre once Emrakul is beaten and every dungeon is cleared, in whichever
     * order the party does it (once a cycle; not after he was beaten or withdrew). Returns whether he woke now.
     */
    boolean wakeArzakonIfReady() {
        if (arzakonAwake || arzakonBeaten || arzakonWithdrew || !defeatedBosses.contains(HexColor.COLORLESS) || !allDungeonsCleared()
                || HexContent.get().arzakonEncounter() == null) {
            return false;
        }
        arzakonAwake = true;
        for (final HexTile t : map.tilesWith(HexPoi.BOSS)) {
            if (t.color == HexColor.COLORLESS) {
                t.name = HexContent.ARZAKON;
            }
        }
        return true;
    }

    /** The last enemy of this cycle's victory: Arzakon, if the party beat him, else Emrakul. */
    public String finalBossName() {
        return arzakonBeaten ? HexContent.ARZAKON : HexContent.get().getBossName(HexColor.COLORLESS);
    }

    /** The five-colour dungeon of this cycle, or null while it has not opened (or in a save from before it). */
    public HexTile rainbowDungeon() {
        for (final HexTile t : dungeons()) {
            if (t.dungeon != null && t.dungeon.multicolor) {
                return t;
            }
        }
        return null;
    }

    /**
     * After a won fight: once the cycle has its {@link #rainbowAt()} wins, the five-colour dungeon opens on a free field
     * away from the party, the towns and the other dungeons (once a cycle; should there be no field, after the next win).
     */
    /** The cards the party lost in this cycle and has not won back. */
    public int lostCardsInParty() {
        int n = 0;
        for (final HexPlayer p : players) {
            n += p.lostCards.size();
        }
        return n;
    }

    /** The Vault of the Lost that is open now (not cleared), or null. */
    public HexTile openVault() {
        for (final HexTile t : dungeons()) {
            if (t.dungeon != null && t.dungeon.vault && !t.dungeon.cleared) {
                return t;
            }
        }
        return null;
    }

    /** The colour most of the party's lost cards share (colourless if none has a colour). */
    HexColor lostCardsColour() {
        final int[] count = new int[HexColor.COLORS.length];
        for (final HexPlayer p : players) {
            for (final String card : p.lostCards) {
                final forge.item.PaperCard paper = HexContent.get().getCard(card);
                final byte bits = paper == null ? 0 : paper.getRules().getColor().getColor();
                for (int i = 0; i < HexColor.COLORS.length; i++) {
                    if ((bits & HexContent.bitOf(HexColor.COLORS[i])) != 0) {
                        count[i]++;
                    }
                }
            }
        }
        int best = -1;
        for (int i = 0; i < count.length; i++) {
            if (count[i] > 0 && (best < 0 || count[i] > count[best])) {
                best = i;
            }
        }
        return best < 0 ? HexColor.COLORLESS : HexColor.COLORS[best];
    }

    /**
     * After a lost fight: once the party has lost VAULT_LOST_CARDS cards in this cycle (never on a level where nothing
     * is lost), the Vault of the Lost opens on a free field, of the colour most of them share; its guardian is the
     * Collector. One at a time: a new one only after the last was cleared and enough was lost again.
     */
    void maybeOpenVault() {
        if (difficulty().cardsLost <= 0 || lostCardsInParty() < VAULT_LOST_CARDS || openVault() != null) {
            return;
        }
        final Random rnd = new Random(seed * 131L + cycle * 7919L + (battlesWon + battlesLost) * 43L + 79L);
        for (int pass = 0; pass < 2; pass++) {
            final List<HexTile> fields = new ArrayList<>();
            for (final HexTile t : map.tiles.values()) {
                if (t.poi == HexPoi.NONE && t != tile() && HexMap.distance(t.q, t.r, partyQ, partyR) >= 2 && questAt(t.q, t.r) == null
                        && enemyAt(t) == null && farFromPlaces(t, pass == 0)) {
                    fields.add(t);
                }
            }
            if (fields.isEmpty()) {
                continue;
            }
            fields.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
            final HexTile t = fields.get(rnd.nextInt(fields.size()));
            final HexDungeon dungeon = new HexDungeon();
            dungeon.vault = true;
            dungeon.color = lostCardsColour();
            HexLabyrinth.build(dungeon, t.q, t.r, rnd, cycle);
            final HexRoom keep = dungeon.room(dungeon.bossX, dungeon.bossY);
            if (keep != null) {
                final HexEncounter collector = collectorGuardian(dungeon.color, rnd);
                collector.collector = true;
                collector.enemyName = msg("lblHexCollector");
                collector.intro = msg("lblHexCollectorIntro");
                keep.guard = collector;
            }
            t.poi = HexPoi.DUNGEON;
            t.dungeon = dungeon;
            t.enemy = null;
            t.event = null;
            log(msg("lblHexJournalVaultOpens"));
            return;
        }
    }

    /**
     * The Collector's own deck: a dungeon guardian's whose deck plays the vault's colour (so that the lost cards fit
     * in), else an ordinary enemy of that colour; any guardian for a colourless vault.
     */
    private HexEncounter collectorGuardian(final HexColor color, final Random rnd) {
        final HexContent content = HexContent.get();
        final byte bit = HexContent.bitOf(color);
        for (int i = 0; i < 12; i++) {
            final HexEncounter enc = content.dungeonGuardian(color, rnd, cycle);
            final List<String> names = new ArrayList<>();
            for (final java.util.Map.Entry<forge.item.PaperCard, Integer> e : content.loadEnemyDeck(enc).getMain()) {
                names.add(e.getKey().getName());
            }
            if (bit == 0 || (content.deckColors(names) & bit) != 0) {
                return enc;
            }
        }
        final HexEncounter enc = content.randomEncounter(color, 1.0, rnd);
        enc.dungeonStage = HexDungeon.BOSS;
        return enc;
    }

    void maybeOpenRainbowDungeon() {
        if (rainbowPlaced || cycleBattles(HexBattle.Result.WON) < rainbowAt()) {
            return;
        }
        final Random rnd = new Random(seed * 131L + cycle * 7919L + battlesWon * 37L + 61L);
        for (int pass = 0; pass < 2; pass++) {
            final List<HexTile> fields = new ArrayList<>();
            for (final HexTile t : map.tiles.values()) {
                if (t.poi == HexPoi.NONE && t != tile() && HexMap.distance(t.q, t.r, partyQ, partyR) >= 2 && questAt(t.q, t.r) == null
                        && enemyAt(t) == null && farFromPlaces(t, pass == 0)) {
                    fields.add(t);
                }
            }
            if (fields.isEmpty()) {
                continue;
            }
            fields.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
            final HexTile t = fields.get(rnd.nextInt(fields.size()));
            final HexDungeon dungeon = new HexDungeon();
            dungeon.multicolor = true;
            dungeon.color = HexColor.COLORLESS;
            HexLabyrinth.build(dungeon, t.q, t.r, rnd, cycle);
            t.poi = HexPoi.DUNGEON;
            t.dungeon = dungeon;
            t.enemy = null;
            t.event = null;
            rainbowPlaced = true;
            log(msg("lblHexJournalRainbowDungeon"));
            return;
        }
    }

    /** A random of its own for the sieges, so they do not change the other rolls of the campaign. */
    private Random siegeRandom() {
        return new Random(seed * 131L + cycle * 7919L + battlesWon * 31L + steps);
    }

    /** What a head pays in the town the party is in: a freed town sells cheaper. */
    public int townPrice(final int price) {
        final HexTile t = tile();
        return t != null && t.freed ? Math.max(1, price * (100 - SIEGE_DISCOUNT_PERCENT) / 100) : price;
    }

    // ------------------------------------------------------------------ difficulty

    /** The level of the campaign (Normal for a campaign saved before there were levels). */
    public HexDifficulty difficulty() {
        return HexDifficulty.of(difficulty);
    }

    // ------------------------------------------------------------------ New Game Plus

    /** The steps of an advantage the enemies have in this cycle. */
    public int advantage(final HexAdvantage a) {
        final Integer n = enemyAdvantages.get(a.name());
        return n == null ? 0 : Math.max(0, Math.min(a.getCap(), n));
    }

    /**
     * Rolls advantages for the enemies, one step each, among those open in this cycle and not at their cap (and not
     * rolled in this go); returns how many it rolled. The rolled names go to rolled when it is given.
     */
    private int rollAdvantages(final int count, final int forCycle, final List<String> rolled) {
        if (count <= 0) {
            return 0; // no draw from the campaign's random numbers: a Normal campaign is the same as before the levels
        }
        final Random rnd = random();
        final List<String> now = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final List<HexAdvantage> open = new ArrayList<>();
            for (final HexAdvantage a : HexAdvantage.values()) {
                if (forCycle >= a.getFromCycle() && advantage(a) < a.getCap() && !now.contains(a.name())) {
                    open.add(a);
                }
            }
            if (open.isEmpty()) {
                break; // everything at its cap: from now on only the life grows
            }
            final HexAdvantage a = open.get(rnd.nextInt(open.size()));
            enemyAdvantages.put(a.name(), advantage(a) + 1);
            now.add(a.name());
        }
        if (rolled != null) {
            rolled.addAll(now);
        }
        return now.size();
    }

    /** The extra life the enemies have in this cycle. */
    public int cycleLife() {
        return LIFE_PER_CYCLE * Math.max(0, cycle - 1);
    }

    /** What the enemies of this cycle have, one line each; empty in the first run on Normal. */
    public List<String> cycleAdvantages() {
        final List<String> result = new ArrayList<>();
        if (cycle > 1) {
            result.add(msg("lblHexAdvLife", String.valueOf(cycleLife())));
        }
        for (final HexAdvantage a : HexAdvantage.values()) {
            if (advantage(a) > 0) {
                result.add(msg(a.getLabelKey(), String.valueOf(advantage(a))));
            }
        }
        return result;
    }

    /**
     * After the victory: the party starts again on a new map, with its decks, sideboards, gold,
     * relics and perks. The archmages and the last enemy are back, and all enemies are stronger:
     * more life, and two more advantages (rolled among those not at their cap).
     */
    public boolean startNewGamePlus() {
        if (!won || isBusy() || inLabyrinth()) {
            return false; // not before everybody has taken the reward of the last fight, nor inside a dungeon
        }
        cycle++;
        newAdvantages.clear();
        rollAdvantages(ADVANTAGES_PER_CYCLE, cycle, newAdvantages);

        final HexCycleRecord record = new HexCycleRecord();
        record.cycle = cycle - 1;
        record.battlesWon = cycleBattles(HexBattle.Result.WON);
        record.battlesLost = cycleBattles(HexBattle.Result.LOST);
        record.battlesFled = cycleBattles(HexBattle.Result.FLED);
        record.questsDone = cycleQuests();
        record.defeated = defeated.size();
        cycleHistory.add(record);
        defeated.clear();
        for (final HexPlayer p : players) {
            p.stats = new HexHeadStats();
        }

        won = false;
        rainbowAt = 0; // the new cycle rolls when its five-colour dungeon opens
        rainbowPlaced = false;
        rainbowTownAt = 0;
        rainbowTownPlaced = false;
        arzakonAwake = false;
        arzakonBeaten = false;
        arzakonWithdrew = false;
        for (final HexPlayer p : players) {
            p.lostCards.clear(); // what the last cycle lost stays lost
        }
        defeatedBosses.clear();
        pendingEncounter = null;
        pendingRewards.clear();
        shops.clear();
        stockedAt.clear();
        themeStockedAt.clear();
        questOffers.clear();
        quests.clear();
        boostLife = 0;
        boostHand = 0;
        boostLand = false;
        boostEnemyLife = 0;
        boostDoubleGold = false;
        clearHeadBoosts();
        lastEvent = null;
        lastEventCards.clear();
        lastEventOwners.clear();
        deckChecked.clear();
        for (final HexPlayer p : players) {
            p.themes = new String[PICKED_THEMES]; // the towns of the new map have other colours
        }
        // a party that grew meanwhile gets a bigger map; a map never shrinks
        newMap(seed * 31L + cycle * 7919L, Math.max(map.radius, HexMap.radiusFor(players.size())));
        if (towerUnlocked) {
            placeTower(); // bought for good: it stands on every map from now on
        }
        tile().explored = true;
        scout();
        final List<String> added = new ArrayList<>();
        for (final String name : newAdvantages) {
            final HexAdvantage a = HexAdvantage.valueOf(name);
            added.add(msg(a.getLabelKey(), String.valueOf(advantage(a))));
        }
        log(msg("lblHexJournalNewGamePlus", String.valueOf(cycle - 1), String.valueOf(cycleLife()),
                added.isEmpty() ? "–" : String.join(", ", added)));
        log(msg("lblHexJournalStart", tile().name));
        return true;
    }

    private static final String[] TOWN_A = { "Alt", "Neu", "Hoch", "Nieder", "Grau", "Stein", "Wind", "Nebel", "Dorn", "Eichen", "Raben", "Silber",
        "Rosen", "Falken", "Wolfs", "Kupfer", "Gold", "Schatten", "Tannen", "Mond" };
    private static final String[] TOWN_B = { "furt", "hafen", "burg", "tal", "wacht", "heim", "brück", "feld", "hain", "stein", "markt", "quell",
        "au", "dorf", "eck", "rode", "kirch", "berg" };

    /**
     * A name no other town of the map has, made of parts the other towns use as little as possible
     * (not five towns called Eichen-something).
     */
    private static String townName(final Random rnd, final Set<String> taken, final java.util.Map<String, Integer> partsUsed) {
        String best = null;
        String bestA = null;
        String bestB = null;
        int bestUse = Integer.MAX_VALUE;
        for (int i = 0; i < 60; i++) {
            final String a = TOWN_A[rnd.nextInt(TOWN_A.length)];
            final String b = TOWN_B[rnd.nextInt(TOWN_B.length)];
            final int use = partsUsed.getOrDefault(a, 0) + partsUsed.getOrDefault("-" + b, 0);
            if (!taken.contains(a + b) && use < bestUse) {
                best = a + b;
                bestA = a;
                bestB = b;
                bestUse = use;
            }
        }
        if (best == null) { // cannot really happen: far more names than towns
            best = TOWN_A[rnd.nextInt(TOWN_A.length)] + TOWN_B[rnd.nextInt(TOWN_B.length)] + " " + (taken.size() + 1);
        } else {
            partsUsed.merge(bestA, 1, Integer::sum);
            partsUsed.merge("-" + bestB, 1, Integer::sum);
        }
        taken.add(best);
        return best;
    }

    /** A new head joins the party (a friend connecting to a running campaign) with a starter deck. */
    public HexPlayer addPlayer(final String playerName) {
        final HexPlayer p = new HexPlayer(playerName, false);
        p.gold = startingGold();
        p.deck = HexContent.get().starterDeck(random());
        players.add(p);
        log(msg("lblHexJournalJoined", playerName));
        offerPerks();
        return p;
    }

    /** Can the party step onto this field right now? */
    public boolean canEnter(final HexTile target) {
        if (target != null && target == tile()) {
            return canEnterLabyrinth(); // standing before a dungeon: in
        }
        if (target == null || isHeld() || !isAdjacent(target) || inLabyrinth()) {
            return false;
        }
        return !(target.poi == HexPoi.BOSS && target.color == HexColor.COLORLESS && !allArchmagesDefeated());
    }

    /** A fresh random generator; the sequence is fixed by the campaign seed, so a campaign replays the same way. */
    Random random() {
        return new Random(seed * 31 + (++rngCounter) * 7919);
    }

    private static String msg(final String key, final Object... args) {
        return Localizer.getInstance().getMessage(key, args);
    }

    private void log(final String text) {
        journal.add(text);
        while (journal.size() > 200) {
            journal.remove(0);
        }
    }

    public HexTile tile() {
        return map.get(partyQ, partyR);
    }

    public HexPlayer player(final String playerName) {
        for (final HexPlayer p : players) {
            if (p.name.equals(playerName)) {
                return p;
            }
        }
        return null;
    }

    public boolean allArchmagesDefeated() {
        for (final HexColor c : HexColor.COLORS) {
            if (!defeatedBosses.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /** Fights and unclaimed rewards have to be dealt with before the party can travel or trade. */
    public boolean isBusy() {
        return pendingEncounter != null || !pendingRewards.isEmpty();
    }

    /**
     * Does something keep the party on its field? A fight or an unclaimed reward does, except Arzakon: he gives one try
     * a cycle, so the party may walk away from his field and come back better prepared.
     */
    public boolean isHeld() {
        return !pendingRewards.isEmpty() || pendingEncounter != null && !arzakonWaitsForParty();
    }

    /** The party stands on Arzakon's field and his fight has not begun: it may still leave. */
    public boolean arzakonWaitsForParty() {
        return pendingEncounter != null && pendingEncounter.secretBoss;
    }

    public boolean isAdjacent(final HexTile target) {
        return target != null && HexMap.distance(partyQ, partyR, target.q, target.r) == 1;
    }

    /**
     * How dangerous a field is for the enemy chosen there: 0 at the start, 1 at the rim of the map; the harder levels
     * add to it (stronger decks earlier), the easy one takes from it.
     */
    public double danger(final HexTile t) {
        return Math.max(0.0, Math.min(1.0, distanceDanger(t) + difficulty().dangerShift));
    }

    /** The danger by distance alone (where roaming enemies may appear), the same on every level. */
    public double distanceDanger(final HexTile t) {
        final int fromStart = HexMap.distance(t.q, t.r, map.startQ, map.startR);
        return Math.min(1.0, fromStart / (double) Math.max(1, map.radius + 2));
    }

    /** The enemy the party would have to fight on this field (boss, besieger, wanted enemy or roaming enemy), or null. */
    public HexEncounter enemyAt(final HexTile t) {
        if (t == null) {
            return null;
        }
        if (t.poi == HexPoi.TOWN) {
            return t.siege;
        }
        if (t.poi == HexPoi.BOSS) {
            if (arzakonWaits(t)) {
                return HexContent.get().arzakonEncounter();
            }
            return t.cleared ? null : HexContent.get().bossEncounter(t.color);
        }
        if (t.poi == HexPoi.DUNGEON) {
            return null; // its enemies wait inside
        }
        final HexQuest quest = questAt(t.q, t.r);
        if (quest != null) {
            return HexContent.get().questEncounter(quest);
        }
        return t.enemy;
    }

    /**
     * Looks around: for every ordinary field in sight it is decided, once, whether an enemy
     * roams there; the enemy then stays on the map until the next fight or town visit
     * (see {@link #reshuffleEnemies()}).
     */
    public void scout() {
        reveal();
        final List<HexTile> inSight = new ArrayList<>();
        for (final HexTile t : map.tiles.values()) {
            final int far = HexMap.distance(t.q, t.r, partyQ, partyR);
            if (far >= 1 && far <= SIGHT) {
                inSight.add(t);
            }
        }
        inSight.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
        final Random rnd = random();
        for (final HexTile t : inSight) {
            final boolean first = !t.scouted;
            t.scouted = true;
            if (t.poi != HexPoi.NONE || t.enemy != null || questAt(t.q, t.r) != null) {
                continue;
            }
            if (t.event != null) {
                continue;
            }
            if (rnd.nextInt(100) < (first ? encounterChance : encounterChanceExplored)) {
                t.enemy = HexContent.get().randomEncounter(t.color, danger(t), rnd);
                t.enemy.q = t.q;
                t.enemy.r = t.r;
                // now and then a doppelganger in its place (decided apart from rnd, so the rest of the map stays as it was)
                if (Math.floorMod(java.util.Objects.hash(seed, t.key(), battlesWon, cycle), 100) < DOPPELGANGER_CHANCE) {
                    final HexEncounter mirror = HexContent.get().doppelganger(t.enemy);
                    if (mirror != null) {
                        t.enemy = mirror;
                    }
                }
                rollThreat(t.enemy, t.key()); // escalation: its affixes
                // a few of the tougher ones hunt the party
                if (distanceDanger(t) >= ROAMING_DANGER && roamers().size() < MAX_ROAMERS && rnd.nextInt(100) < ROAMING_CHANCE) {
                    t.enemy.roaming = true;
                }
            } else if (first && rnd.nextInt(100) < eventChance() && !arzakonAwake) {
                t.event = HexEvent.random(rnd).name(); // none while Arzakon waits: the land holds its breath
            }
        }
    }

    /**
     * Chance in percent that an empty field holds an event when the party sees it for the first time: EVENT_CHANCE
     * in the first won fights of a cycle, then a point less every few wins, down to EVENT_CHANCE_MIN.
     */
    public int eventChance() {
        final int wins = cycleBattles(HexBattle.Result.WON);
        return Math.max(EVENT_CHANCE_MIN, EVENT_CHANCE - Math.max(0, wins - EVENT_FADE_FROM) / EVENT_FADE_EVERY);
    }

    /** The fields with an enemy that hunts the party, in a stable order. */
    public List<HexTile> roamers() {
        final List<HexTile> result = new ArrayList<>();
        for (final HexTile t : map.tiles.values()) {
            if (t.enemy != null && t.enemy.roaming) {
                result.add(t);
            }
        }
        result.sort((a, b) -> a.key().compareTo(b.key()));
        return result;
    }

    /**
     * After every step of the party: each roaming enemy close enough steps one field toward it,
     * never onto a town, a stronghold, a task's field, an event or another enemy. Returns the one
     * that reached the party's field (it catches the party), or null.
     */
    HexEncounter moveRoamers() {
        final HexTile party = tile();
        if (party.poi != HexPoi.NONE) {
            return null; // towns and strongholds are safe from them
        }
        HexEncounter caught = null;
        for (final HexTile from : roamers()) {
            final int far = HexMap.distance(from.q, from.r, partyQ, partyR);
            if (far == 0 || far > ROAM_RANGE || from.enemy == null) {
                continue;
            }
            HexTile to = null;
            final List<HexTile> next = new ArrayList<>(map.neighbors(from));
            next.sort((a, b) -> a.key().compareTo(b.key()));
            for (final HexTile t : next) {
                final boolean isParty = t == party;
                final boolean free = t.poi == HexPoi.NONE && t.enemy == null && t.event == null && questAt(t.q, t.r) == null;
                if (HexMap.distance(t.q, t.r, partyQ, partyR) == far - 1 && (isParty ? caught == null && party.enemy == null : free)) {
                    to = t;
                    break;
                }
            }
            if (to == null) {
                continue; // nowhere to go this time
            }
            to.enemy = from.enemy;
            from.enemy = null;
            to.enemy.q = to.q;
            to.enemy.r = to.r;
            to.scouted = true;
            if (to == party) {
                caught = to.enemy;
                caught.ambush = true; // no time to choose: but a moment to look at the decks
                log(msg("lblHexJournalCaught", caught.enemyName));
            }
        }
        return caught;
    }

    /**
     * All roaming enemies leave the map and what the party sees is rolled anew. Happens after
     * every fight and whenever the party enters a town. Bosses and wanted enemies stay.
     */
    public void reshuffleEnemies() {
        for (final HexTile t : map.tiles.values()) {
            t.enemy = null;
            t.event = null;
            t.scouted = false;
        }
        scout();
    }

    // ------------------------------------------------------------------ the fog of war

    /** How far the party sees: the fields next to it, and one further for each lantern it bought. */
    public int sightRange() {
        return BASE_SIGHT + Math.max(0, Math.min(lanterns, LANTERN_PRICES.length));
    }

    /** Is the field in sight of the party right now (its enemies and events show)? */
    public boolean inSight(final HexTile t) {
        return t != null && HexMap.distance(t.q, t.r, partyQ, partyR) <= sightRange();
    }

    /**
     * Does the party know this field: it is in sight, or was once? The places that open in the course of a cycle, the
     * five-colour town and dungeon and the Vault of the Lost, are known as soon as they open, and so is the tower the
     * party paid for: the journal tells where they are. The final boss's stronghold in the centre is always known.
     */
    public boolean isKnown(final HexTile t) {
        if (t == null) {
            return false;
        }
        return t.discovered || inSight(t) || t.rainbow || t.poi == HexPoi.TOWER
                || t.poi == HexPoi.BOSS && t.color == HexColor.COLORLESS
                || t.poi == HexPoi.DUNGEON && t.dungeon != null && (t.dungeon.multicolor || t.dungeon.vault);
    }

    /**
     * Does the map show what stands on this field? An enemy or an event only while it is in sight; the guard of a
     * place (a besieger, an archmage) wherever the place is known; a wanted enemy anywhere (the notice board said where).
     */
    public boolean showsOccupant(final HexTile t) {
        if (t == null) {
            return false;
        }
        return questAt(t.q, t.r) != null || inSight(t) || t.poi != HexPoi.NONE && isKnown(t);
    }

    /** Every field in sight is discovered: it stays on the map from now on. */
    public void reveal() {
        layFog();
        final int range = sightRange();
        for (final HexTile t : map.tiles.values()) {
            if (!t.discovered && HexMap.distance(t.q, t.r, partyQ, partyR) <= range) {
                t.discovered = true;
            }
        }
    }

    /**
     * A save from before there was fog gets it: the party knows the fields it has been to and those next to them, the
     * fields it sees around it and the strongholds it has beaten; the rest lies in the fog.
     */
    public void layFog() {
        if (fogLaid || map == null) {
            return;
        }
        fogLaid = true;
        for (final HexTile t : map.tiles.values()) {
            if (t.explored) {
                t.discovered = true;
                for (final HexTile n : map.neighbors(t)) {
                    n.discovered = true;
                }
            }
            if (t.scouted || t.poi == HexPoi.BOSS && t.cleared) {
                t.discovered = true;
            }
        }
        reveal();
    }

    /** All the lanterns are bought. */
    public boolean lanternsFull() {
        return lanterns >= LANTERN_PRICES.length;
    }

    /** What the next lantern costs (0 once all are bought). */
    public int lanternPrice() {
        return lanternsFull() ? 0 : LANTERN_PRICES[Math.max(0, lanterns)];
    }

    /** May a head buy the next magic lantern now: in a town (not besieged), a lantern left, and it can pay? */
    public boolean mayBuyLantern(final String playerName) {
        final HexPlayer p = player(playerName);
        return p != null && !lanternsFull() && inTown() && tile().siege == null && p.gold >= lanternPrice();
    }

    /** A head buys the next magic lantern for the party, for good: it sees a field further, at once. */
    public boolean buyLantern(final String playerName) {
        if (!mayBuyLantern(playerName)) {
            return false;
        }
        final HexPlayer p = player(playerName);
        final int price = lanternPrice();
        spend(p, price);
        lanterns++;
        reveal();
        log(msg("lblHexJournalLantern", p.name, String.valueOf(lanterns), String.valueOf(sightRange()), String.valueOf(price)));
        return true;
    }

    // ------------------------------------------------------------------ marching

    /**
     * The shortest way from the party to a field (the fields to step on, the goal last), or null.
     * Strongholds that are not cleared and the locked centre are only allowed as the goal.
     */
    public List<HexTile> route(final HexTile goal) {
        if (goal == null || goal == tile()) {
            return null;
        }
        final Map<HexTile, HexTile> from = new HashMap<>();
        final java.util.ArrayDeque<HexTile> todo = new java.util.ArrayDeque<>();
        from.put(tile(), tile());
        todo.add(tile());
        while (!todo.isEmpty()) {
            final HexTile t = todo.poll();
            if (t == goal) {
                break;
            }
            final List<HexTile> next = new ArrayList<>(map.neighbors(t));
            next.sort((a, b) -> a.key().compareTo(b.key())); // the same way on every computer
            for (final HexTile n : next) {
                if (from.containsKey(n)) {
                    continue;
                }
                final boolean blocked = n.poi == HexPoi.BOSS && !n.cleared
                        || n.poi == HexPoi.DUNGEON && n.dungeon != null && !n.dungeon.cleared; // marching never stumbles into one
                if (blocked && n != goal) {
                    continue;
                }
                from.put(n, t);
                todo.add(n);
            }
        }
        if (!from.containsKey(goal)) {
            return null;
        }
        final List<HexTile> path = new ArrayList<>();
        for (HexTile t = goal; t != tile(); t = from.get(t)) {
            path.add(0, t);
        }
        return path;
    }

    /** May the party set out for this far field (one it knows, not next to it, not a fast-travel town)? */
    public boolean canRoute(final HexTile goal) {
        if (goal == null || isHeld() || inLabyrinth() || goal == tile() || isAdjacent(goal) || !isKnown(goal)) {
            return false;
        }
        if (canFastTravel(goal)) {
            return false; // that is fast travel
        }
        if (goal.poi == HexPoi.BOSS && goal.color == HexColor.COLORLESS && !allArchmagesDefeated()) {
            return false;
        }
        return route(goal) != null;
    }

    /**
     * The party walks toward a far field, one step at a time, and stops on the way at the first
     * town, enemy, event or hunter that catches it. Returns the result of the last step.
     */
    public MoveResult march(final HexTile goal) {
        final List<HexTile> path = route(goal);
        if (path == null) {
            return MoveResult.NOT_ADJACENT;
        }
        MoveResult result = MoveResult.NOTHING;
        int walked = 0;
        for (final HexTile t : path) {
            final int events = eventSerial;
            result = moveTo(t.q, t.r);
            if (result == MoveResult.BUSY || result == MoveResult.LOCKED || result == MoveResult.NOT_ADJACENT) {
                break;
            }
            walked++;
            if (result != MoveResult.NOTHING || eventSerial != events || pendingEncounter != null || isBusy()) {
                break;
            }
        }
        if (walked > 0) {
            log(msg("lblHexJournalMarch", goal.name != null ? goal.name : msg(goal.color.getLabelKey()), String.valueOf(walked)));
        }
        return result;
    }

    /** The journal notes a vote for fast travel, so everybody sees where somebody wants to go. */
    public void noteTravelVote(final String head, final HexTile town) {
        if (town != null && town.name != null) {
            log(msg("lblHexJournalVoteTravel", head, town.name, String.valueOf(FAST_TRAVEL_GOLD)));
        }
    }

    /** Moves the party one field. */
    public MoveResult moveTo(final int q, final int r) {
        final HexTile target = map.get(q, r);
        if (isHeld() || inLabyrinth()) {
            return MoveResult.BUSY;
        }
        if (!isAdjacent(target)) {
            return MoveResult.NOT_ADJACENT;
        }
        if (arzakonWaitsForParty()) {
            // the party walks away from Arzakon: he waits on his field for its one try
            log(msg("lblHexJournalArzakonLeft"));
            pendingEncounter = null;
        }
        final boolean finalBoss = target.poi == HexPoi.BOSS && target.color == HexColor.COLORLESS;
        if (finalBoss && !allArchmagesDefeated()) {
            return MoveResult.LOCKED;
        }
        placeSieges(siegeRandom()); // a save from before there were sieges gets them now
        placeDungeons(dungeonRandom()); // the same for dungeons
        prevQ = partyQ;
        prevR = partyR;
        partyQ = q;
        partyR = r;
        steps++;
        target.explored = true;
        final boolean besieged = target.poi == HexPoi.TOWN && target.siege != null;
        if (target.poi == HexPoi.TOWN && !besieged) {
            reshuffleEnemies(); // while the party rests in town, the land around changes
        } else {
            scout();
            moveRoamers(); // the hunters close in (one that reaches the party fights it below)
        }

        if (besieged) {
            // the gates stay shut until the besieger is beaten
            deckChecked.clear();
            pendingEncounter = target.siege;
            pendingEncounter.q = q;
            pendingEncounter.r = r;
            log(msg("lblHexJournalBesieged", target.name, pendingEncounter.enemyName));
            return MoveResult.ENCOUNTER;
        }
        if (target.poi == HexPoi.TOWN) {
            log(msg("lblHexJournalTown", target.name));
            shop(); // stock the shelves now, so everybody at the table sees the same offers
            return MoveResult.TOWN;
        }
        if (target.poi == HexPoi.DUNGEON) {
            if (target.dungeon == null || target.dungeon.cleared) {
                return MoveResult.NOTHING;
            }
            return enterLabyrinth(); // into its labyrinth, at the entrance
        }
        if (target.poi == HexPoi.TOWER) {
            log(msg("lblHexJournalTowerReached"));
            return MoveResult.NOTHING;
        }
        final HexContent content = HexContent.get();
        final HexQuest quest = questAt(q, r);
        if (target.event != null && quest == null && target.poi == HexPoi.NONE && target.enemy == null) {
            triggerEvent(target);
            return MoveResult.NOTHING;
        }
        deckChecked.clear();
        if (arzakonWaits(target)) {
            pendingEncounter = content.arzakonEncounter(); // the secret lord, behind Emrakul
        } else if (target.poi == HexPoi.BOSS && !target.cleared) {
            pendingEncounter = content.bossEncounter(target.color);
        } else if (quest != null) {
            pendingEncounter = content.questEncounter(quest); // the enemy the party was sent for
        } else if (target.enemy != null) {
            pendingEncounter = target.enemy; // the enemy everybody could see on the map
        }
        if (pendingEncounter == null) {
            return MoveResult.NOTHING;
        }
        pendingEncounter.q = q;
        pendingEncounter.r = r;
        if (pendingEncounter.boss) {
            // one line for everybody, chosen now (a guest shows the host's choice)
            pendingEncounter.intro = HexContent.get().bossIntro(pendingEncounter, random());
        }
        log(msg(pendingEncounter.boss ? "lblHexJournalBoss" : "lblHexJournalEncounter", pendingEncounter.enemyName));
        return MoveResult.ENCOUNTER;
    }

    // ------------------------------------------------------------------ the Tower of the Archivist

    /** The seals that count for the tower's price (no more than TOWER_MAX_SEALS). */
    public int towerSeals() {
        return Math.min(Math.max(0, archivistSeals), TOWER_MAX_SEALS);
    }

    /**
     * What it costs to open the tower: TOWER_PRICE on every gold setting (the setting speeds the game up, so the tower
     * comes sooner with it), less TOWER_SEAL_PERCENT for each seal.
     */
    public int towerPrice() {
        return (int) ((long) TOWER_PRICE * (100 - TOWER_SEAL_PERCENT * towerSeals()) / 100);
    }

    /** May a head open the tower now: in a town (not besieged), the tower still closed, and it can pay? */
    public boolean mayUnlockTower(final String playerName) {
        final HexPlayer p = player(playerName);
        return p != null && !towerUnlocked && inTown() && tile().siege == null && p.gold >= towerPrice();
    }

    /** A head pays to open the tower for the whole party, for good; it rises on this map at once. */
    public boolean unlockTower(final String playerName) {
        if (!mayUnlockTower(playerName)) {
            return false;
        }
        final HexPlayer p = player(playerName);
        final int price = towerPrice();
        spend(p, price);
        towerUnlocked = true;
        final HexTile t = placeTower();
        log(msg("lblHexJournalTowerUnlocked", p.name, String.valueOf(price)));
        if (t != null) {
            t.explored = true; // the party learns where it stands
        }
        return true;
    }

    /** The cards every card shop of every tab holds: HexContent.CARDS_PER_SHOP, more with each tier of bigger shelves. */
    public int shelfSize() {
        return HexContent.CARDS_PER_SHOP + SHELF_TIER_CARDS * Math.max(0, Math.min(shelfTier, SHELF_TIER_PRICES.length));
    }

    /** All tiers of bigger shelves are bought. */
    public boolean shelvesFull() {
        return shelfTier >= SHELF_TIER_PRICES.length;
    }

    /** What the next tier of bigger shelves costs (0 once all are bought). */
    public int shelfTierPrice() {
        return shelvesFull() ? 0 : SHELF_TIER_PRICES[Math.max(0, shelfTier)];
    }

    /** May a head buy the next tier of bigger shelves now: in a town (not besieged), a tier left, and it can pay? */
    public boolean mayUpgradeShelves(final String playerName) {
        final HexPlayer p = player(playerName);
        return p != null && !shelvesFull() && inTown() && tile().siege == null && p.gold >= shelfTierPrice();
    }

    /**
     * A head buys the next tier of bigger shelves for the party, for good. The shelves of the town the party is in
     * get the new cards at once (what is on them stays); every other shelf is stocked bigger from now on.
     */
    public boolean upgradeShelves(final String playerName) {
        if (!mayUpgradeShelves(playerName)) {
            return false;
        }
        final HexPlayer p = player(playerName);
        final int price = shelfTierPrice();
        final int before = shelfSize();
        spend(p, price);
        shelfTier++;
        topUpShelves(before);
        log(msg("lblHexJournalShelves", p.name, String.valueOf(shelfTier), String.valueOf(shelfSize()), String.valueOf(price)));
        return true;
    }

    /** Adds the cards of the bigger shelves to every card shop of the town the party is in, beside what is on offer. */
    private void topUpShelves(final int before) {
        final int more = shelfSize() - before;
        if (more <= 0 || !inTown()) {
            return;
        }
        final List<HexShopOffer> stock = shop();
        final Map<String, String> themes = new java.util.LinkedHashMap<>(); // tab -> its theme
        for (final HexShopOffer o : stock) {
            if (o.shop != HexShopType.RELIC && o.tab != null && o.theme != null) {
                themes.putIfAbsent(o.tab, o.theme);
            }
        }
        for (final Map.Entry<String, String> e : themes.entrySet()) {
            final String tab = e.getKey();
            final HexPlayer owner = player(ownerOfTab(tab));
            if (owner == null) {
                continue;
            }
            final boolean own = !tab.equals(tabKey(owner.name, TAB_TOWN));
            final List<HexShopOffer> fresh = drawTab(e.getValue(), own ? importColours(owner) : null,
                    own ? ownShelfRandom(owner, tab, e.getValue()) : random());
            for (final HexShopType type : HexShopType.CARD_SHOPS) {
                final java.util.Set<String> there = new java.util.HashSet<>();
                for (final HexShopOffer o : stock) {
                    if (o.shop == type && tab.equals(o.tab)) {
                        there.add(o.card);
                    }
                }
                for (final HexShopOffer o : owner.bought) {
                    if (o.shop == type && tab.equals(o.tab)) {
                        there.add(o.card); // bought on this visit: not offered again
                    }
                }
                int added = 0;
                for (final HexShopOffer o : fresh) {
                    if (added < more && o.shop == type && there.add(o.card)) {
                        o.tab = tab;
                        if (o.theme == null) {
                            o.theme = e.getValue();
                        }
                        stock.add(o);
                        added++;
                    }
                }
            }
        }
    }

    /** The tower's field on this map, or null. */
    public HexTile towerTile() {
        for (final HexTile t : map.tiles.values()) {
            if (t.poi == HexPoi.TOWER) {
                return t;
            }
        }
        return null;
    }

    /** Does the party stand at the tower, free to shop there? */
    public boolean atTower() {
        return towerUnlocked && tile().poi == HexPoi.TOWER && !isBusy() && !inLabyrinth();
    }

    /**
     * Raises the tower on a free field away from the party and from the other places (so that going there is a
     * journey); one per map. Returns its field, or null if the map has none free.
     */
    HexTile placeTower() {
        final HexTile standing = towerTile();
        if (standing != null) {
            return standing;
        }
        final Random rnd = new Random(seed * 151L + cycle * 7919L + 97L);
        for (int pass = 0; pass < 2; pass++) {
            final List<HexTile> fields = new ArrayList<>();
            for (final HexTile t : map.tiles.values()) {
                if (t.poi == HexPoi.NONE && t != tile() && HexMap.distance(t.q, t.r, partyQ, partyR) >= (pass == 0 ? 4 : 2)
                        && questAt(t.q, t.r) == null && farFromPlaces(t, pass == 0)) {
                    fields.add(t);
                }
            }
            if (fields.isEmpty()) {
                continue;
            }
            fields.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
            final HexTile t = fields.get(rnd.nextInt(fields.size()));
            t.poi = HexPoi.TOWER;
            t.name = msg("lblHexTower");
            t.enemy = null;
            t.event = null;
            return t;
        }
        return null;
    }

    /** What a card costs in the tower: TOWER_CARD_FACTOR times the wandering archivist's price. */
    public static int towerCardPrice(final String cardName) {
        return HexContent.get().archivistPrice(cardName) * TOWER_CARD_FACTOR;
    }

    /** A head buys any card in the tower: into the deck played, or the sideboard (always while the decks are locked). */
    public boolean buyAtTower(final String playerName, final String card, final boolean toSideboard) {
        final HexPlayer p = player(playerName);
        if (p == null || !atTower() || !HexContent.get().archivistSells(card)) {
            return false;
        }
        final int price = towerCardPrice(card);
        if (price > p.gold) {
            return false;
        }
        spend(p, price);
        (toSideboard || deckLocked() ? p.sideboard : p.deck).add(card);
        log(msg("lblHexJournalTowerBuy", p.name, card, String.valueOf(price)));
        return true;
    }

    /** Gold a head gets (rewards, bounties, finds, sales): counted in its statistics. Gifts of other heads are not. */
    private static void earn(final HexPlayer p, final int amount) {
        p.gold += amount;
        tally(p, s -> s.goldEarned += amount);
    }

    /** Gold a head pays (shops, travel, fleeing): counted in its statistics. */
    private static void spend(final HexPlayer p, final int amount) {
        p.gold -= amount;
        tally(p, s -> s.goldSpent += amount);
    }

    /** Counts something in the head's statistics of this cycle and of the whole campaign. */
    private static void tally(final HexPlayer p, final Consumer<HexHeadStats> count) {
        count.accept(p.stats);
        count.accept(p.totalStats);
    }

    /** Fights won, lost or fled in this cycle. */
    public int cycleBattles(final HexBattle.Result result) {
        int total = result == HexBattle.Result.WON ? battlesWon : result == HexBattle.Result.LOST ? battlesLost : battlesFled;
        for (final HexCycleRecord r : cycleHistory) {
            total -= result == HexBattle.Result.WON ? r.battlesWon : result == HexBattle.Result.LOST ? r.battlesLost : r.battlesFled;
        }
        return Math.max(0, total);
    }

    /**
     * Escalation: the threat level, the budget of an ordinary enemy's affixes. It rises by one every few won fights
     * of the cycle, faster on the harder levels and in later cycles (see HexDifficulty#threatEvery); 0 without
     * escalation.
     */
    public int threatLevel() {
        return escalation ? cycleBattles(HexBattle.Result.WON) / Math.max(1, difficulty().threatEvery(cycle)) : 0;
    }

    /** Escalation: the won fights until the threat level rises. */
    public int winsToNextThreat() {
        final int every = Math.max(1, difficulty().threatEvery(cycle));
        return every - cycleBattles(HexBattle.Result.WON) % every;
    }

    /** Escalation: does this enemy get affixes? Not the bosses, the enemies of tasks, besiegers, dungeon lords nor the Collector. */
    public static boolean takesAffixes(final HexEncounter enc) {
        return enc != null && !enc.boss && enc.questId == 0 && !enc.siege && !enc.isGuardian() && !enc.collector && !enc.archenemy;
    }

    /**
     * Escalation: rolls the affixes of an ordinary enemy as it appears, from the threat level (two points more for an
     * elite). The relics and the conjured creature are chosen now, so the map can tell them and a reload keeps them.
     * Decided apart from {@link #random()}, so a campaign without escalation plays as before.
     */
    void rollThreat(final HexEncounter enc, final String where) {
        if (enc == null) {
            return;
        }
        enc.affixes.clear();
        enc.threatRelics.clear();
        enc.conjured = null;
        enc.elite = false;
        enc.threat = 0;
        final int level = threatLevel();
        if (level <= 0 || !takesAffixes(enc)) {
            return;
        }
        // scrambled: the hashes of neighbouring fields lie close together, and so would Random's first numbers
        final Random rnd = new Random(java.util.Objects.hash(seed, where, battlesWon, cycle, "threat") * 0x9E3779B97F4A7C15L);
        enc.elite = rnd.nextInt(100) < ELITE_CHANCE;
        enc.threat = level + (enc.elite ? ELITE_BUDGET : 0);
        final HexContent content = HexContent.get();
        for (final HexThreat.Option o : HexThreat.get().roll(enc.threat, enc.elite, rnd)) {
            enc.affixes.add(o.id);
            if (o.category == HexThreat.Category.RELIC) {
                enc.threatRelics.addAll(content.enemyRelics(o.count, enc.threatRelics, cycle, rnd));
            } else if (o.category == HexThreat.Category.CONJURE && enc.conjured == null) {
                enc.conjured = content.conjureCreature(enc.color, o.mv, o.tier >= HexThreat.MAX_TIER, rnd);
            }
        }
    }

    /** Escalation: the affixes of an enemy (none for one of a campaign without escalation). */
    public List<HexThreat.Option> affixes(final HexEncounter enc) {
        return enc == null ? new ArrayList<>() : HexThreat.get().resolve(enc.affixes);
    }

    /** Escalation: the threat level and the wins until it rises, for the screen; null without escalation. */
    public String threatInfo() {
        return escalation ? msg("lblHexThreatInfo", String.valueOf(threatLevel()), String.valueOf(winsToNextThreat())) : null;
    }

    /** Escalation: what an enemy's affixes do, one short line each (its extra life added up into one). */
    public List<String> affixLabels(final HexEncounter enc) {
        final List<String> result = new ArrayList<>();
        final List<HexThreat.Option> affixes = affixes(enc);
        int life = 0;
        for (final HexThreat.Option o : affixes) {
            switch (o.category) {
                case PERMANENT_WARD:
                    result.add(msg("lblHexAffixPermanentWard", wardCost(o)));
                    break;
                case PLAYER_WARD:
                    result.add(msg("lblHexAffixPlayerWard", wardCost(o)));
                    break;
                case ANTHEM:
                    result.add(msg("lblHexAffixAnthem", String.valueOf(o.power), String.valueOf(o.toughness)));
                    break;
                case TOKEN:
                    result.add(o.keywords.isEmpty() ? msg("lblHexAffixToken", String.valueOf(o.power), String.valueOf(o.toughness))
                            : msg("lblHexAffixTokenWith", String.valueOf(o.power), String.valueOf(o.toughness), keywordNames(o.keywords)));
                    break;
                case LAND:
                    result.add(msg("lblHexAdvLands", String.valueOf(o.count)));
                    break;
                case RELIC:
                    break; // the relics by name, below
                case LIFE:
                    life += o.life;
                    break;
                case EXTRA_CARDS:
                    result.add(o.draws > 0 ? msg("lblHexAdvDraw", String.valueOf(o.draws)) : msg("lblHexAdvHand", String.valueOf(o.cards)));
                    break;
                case CONJURE:
                    break; // the creature by name, below
                case KEYWORDS:
                    result.add(msg("lblHexAffixKeywords", keywordNames(o.keywords)));
                    break;
                case PARTY_TAX:
                    result.add(msg(o.noncreature ? "lblHexAffixTaxNoncreature" : "lblHexAffixTax", "{" + o.mana + "}"));
                    break;
                case DRAIN:
                    result.add(msg("lblHexAffixDrain", String.valueOf(o.life)));
                    break;
                case GROWTH:
                    result.add(o.each ? msg("lblHexAffixGrowthEach") : msg("lblHexAffixGrowth", String.valueOf(o.counters)));
                    break;
                case RECURSION:
                    result.add(msg(o.battlefield ? "lblHexAffixRecursionBattlefield" : "lblHexAffixRecursion"));
                    break;
                default:
                    break;
            }
        }
        if (!enc.threatRelics.isEmpty()) {
            result.add(msg("lblHexAffixRelics", String.join(", ", enc.threatRelics)));
        }
        if (enc.conjured != null) {
            result.add(msg("lblHexAffixConjure", enc.conjured));
        }
        if (life > 0) {
            result.add(msg("lblHexAdvLife", String.valueOf(life)));
        }
        return result;
    }

    /** A ward cost for the screen: {2}, {2} and 1 life, 4 life. */
    private static String wardCost(final HexThreat.Option o) {
        final String mana = "{" + o.mana + "}";
        if (o.life <= 0) {
            return mana;
        }
        final String life = msg("lblHexAffixLife", String.valueOf(o.life));
        return o.mana > 0 ? msg("lblHexAffixAnd", mana, life) : life;
    }

    private static String keywordNames(final List<String> keywords) {
        final List<String> names = new ArrayList<>();
        for (final String k : keywords) {
            names.add(msg("lblHexKeyword" + k.replace(" ", "")));
        }
        return String.join(", ", names);
    }

    /** Tasks done in this cycle. */
    public int cycleQuests() {
        int total = questsDone;
        for (final HexCycleRecord r : cycleHistory) {
            total -= r.questsDone;
        }
        return Math.max(0, total);
    }

    /** Applies a won or lost fight (see {@link #resolveBattle(HexBattle.Result)}). */
    public void resolveBattle(final boolean partyWon) {
        resolveBattle(partyWon ? HexBattle.Result.WON : HexBattle.Result.LOST);
    }

    /** Keeps what every head did in the fight, and names the best of them in the journal. */
    public void recordFight(final HexFightSummary summary) {
        if (summary == null) {
            return;
        }
        summary.serial = lastFight == null ? 1 : lastFight.serial + 1;
        lastFight = summary;
        for (final HexFightSummary.Head h : summary.heads) {
            final HexPlayer p = player(h.name);
            if (p != null) {
                final boolean mvp = h.name.equals(summary.mvp);
                tally(p, s -> s.add(h, summary.enemyName, mvp));
            }
        }
        if (summary.mvp != null && players.size() > 1) {
            final HexFightSummary.Head h = summary.head(summary.mvp);
            log(h.topCard == null
                    ? msg("lblHexJournalMvp", h.name, String.valueOf(h.damage))
                    : msg("lblHexJournalMvpCard", h.name, String.valueOf(h.damage), h.topCard));
        }
    }

    /**
     * Applies the outcome of the pending fight. A win offers every head gold or a card of the
     * enemy's deck; a loss costs every head a random card and sends the party back; fleeing in the
     * first turns costs every head a little gold and sends the party back as well.
     */
    public void resolveBattle(final HexBattle.Result result) {
        final HexEncounter enc = pendingEncounter;
        if (enc == null) {
            return;
        }
        pendingEncounter = null;
        final HexContent content = HexContent.get();
        if (result == HexBattle.Result.FLED) {
            battlesFled++;
            final int price = gold(HexFight.FLEE_GOLD);
            for (final HexPlayer p : players) {
                spend(p, Math.min(p.gold, price));
            }
            log(msg("lblHexJournalFled", enc.enemyName, String.valueOf(price)));
            final HexDungeon fledFrom = dungeonOf(enc);
            if (fledFrom != null && fledFrom.inside) {
                fledFrom.x = fledFrom.prevX; // back to the room the party came from: still inside
                fledFrom.y = fledFrom.prevY;
            } else {
                partyQ = prevQ;
                partyR = prevR;
            }
        } else if (result == HexBattle.Result.WON) {
            battlesWon++;
            defeated.add(new HexDefeat(enc.enemyName, HexDefeat.kindOf(enc), enc.color, cycle,
                    lastFight != null && enc.enemyName.equals(lastFight.enemyName) ? lastFight.turns : 0));
            defeatedTotal++;
            log(msg("lblHexJournalWon", enc.enemyName));
            final HexTile besieged = enc.siege ? map.get(enc.q, enc.r) : null;
            if (besieged != null && besieged.siege != null) {
                // the town is free: its people thank the party, and its shops sell cheaper
                besieged.siege = null;
                besieged.freed = true;
                freedTown = besieged.name;
                freedFrom = enc.enemyName;
                freedSerial++;
                log(msg("lblHexJournalFreed", besieged.name, String.valueOf(SIEGE_DISCOUNT_PERCENT)));
                if (besieged.rainbow) {
                    log(msg("lblHexJournalImportsOpen")); // its merchants bring every colour to every town from now on
                }
            } else {
                maybeBesiegeAnotherTown(siegeRandom());
            }
            maybeOpenRainbowDungeon();
            maybeOpenRainbowTown();
            final HexDungeon dungeon = dungeonOf(enc);
            final HexRoom room = dungeon == null ? null : dungeon.room(enc.roomX, enc.roomY);
            if (room != null) {
                // a fight in a dungeon won: on with the life the party has left (and a breath)
                room.beaten = true;
                if (dungeon.inside) {
                    dungeon.see(dungeon.here()); // the enemy no longer blocks the view
                }
                final int left = lastFight != null && lastFight.partyLife > 0 ? lastFight.partyLife : fightLife();
                dungeon.lifeLeft = Math.min(fightLife() + DUNGEON_SHRINE_LIFE * dungeon.buffCount("LIFE"),
                        left + difficulty().dungeonHeal + HexPerk.FIELD_MEDIC_LIFE * HexPerk.FIELD_MEDIC.count(players));
                if (enc.isGuardian()) {
                    dungeon.cleared = true;
                    dungeon.reset(); // the party is out again, on the dungeon's field
                    log(msg("lblHexJournalDungeonCleared", enc.enemyName));
                    if (wakeArzakonIfReady()) {
                        // the last dungeon after Emrakul's fall: the gate at the centre opens now
                        log(msg("lblHexJournalArzakonWakesLate"));
                    }
                }
            }
            final boolean treasure = treasureWaits(room);
            final Set<String> treasures = new java.util.HashSet<>();
            final Random chestRandom = new Random(seed * 131L + cycle * 7919L + battlesWon * 53L);
            for (final HexPlayer p : players) {
                final HexReward reward = new HexReward();
                reward.playerName = p.name;
                // escalation: a little more gold for every point of the enemy's budget
                reward.gold = withGoldBonus(p, gold(enc.gold) * (boostDoubleGold ? 2 : 1) * (100 + THREAT_GOLD_PERCENT * enc.threat
                        + (enc.elite ? HexPerk.ELITE_HUNTER_GOLD_PERCENT * HexPerk.ELITE_HUNTER.count(p) : 0)) / 100);
                final Random rnd = random();
                if (enc.doppelganger) {
                    // a copy of any card of the head's own deck
                    reward.copy = true;
                    reward.cards.addAll(doppelgangerCopies(p));
                }
                // an elite: one card more to choose from (and one more per elite hunter perk); the scavenger perk: one more
                final int choices = REWARD_CHOICES + (enc.elite ? 1 + HexPerk.ELITE_HUNTER.count(p) : 0) + HexPerk.SCAVENGER.count(p);
                for (int i = 0; !enc.doppelganger && i < choices * 4 && reward.cards.size() < choices; i++) {
                    final String card = content.randomAnteCard(enc, rnd);
                    if (card == null) {
                        break;
                    }
                    if (!reward.cards.contains(card)) {
                        reward.cards.add(card);
                    }
                }
                if (enc.boss) {
                    reward.trophy = awardTrophy(p, enc.secretBoss ? HexContent.ARZAKON_TROPHY : enc.color.name());
                }
                if (enc.secretBoss) {
                    // the angel he conjured in this cycle, for every head (into the sideboard)
                    final String angel = HexContent.arzakonAngel(cycle);
                    if (content.getCard(angel) != null) {
                        p.sideboard.add(angel);
                        reward.bossCard = angel;
                        log(msg("lblHexJournalBossCard", p.name, angel));
                    }
                }
                if (room != null && enc.isGuardian() && dungeon.vault) {
                    // the Collector beaten: every head gets back what it lost (into the sideboard)
                    reward.recovered.addAll(p.lostCards);
                    p.sideboard.addAll(p.lostCards);
                    if (!p.lostCards.isEmpty()) {
                        log(msg("lblHexJournalRecovered", p.name, String.join(", ", p.lostCards)));
                    }
                    p.lostCards.clear();
                } else if (room != null && enc.isGuardian()) {
                    openChest(p, reward, dungeon.roomColor(room), chestRandom, treasures, dungeon.multicolor);
                } else if (treasure) {
                    openTreasure(p, reward, room.content, dungeon.roomColor(room), chestRandom, treasures);
                }
                pendingRewards.add(reward);
            }
            if (treasure) {
                room.looted = true;
            } else if (room != null && room.kind == HexRoom.Kind.SHRINE && room.full()) {
                giveBuff(dungeon, room); // the shrine its enemy kept
            }
            final HexQuest quest = quest(enc.questId);
            if (quest != null) {
                quests.remove(quest);
                questsDone++;
                for (final HexPlayer p : players) {
                    // the bounty: the same for every head (plus perks: the gold bonus, the bounty hunter)
                    earn(p, withGoldBonus(p, gold(quest.gold) * (100 + HexPerk.BOUNTY_HUNTER_PERCENT * HexPerk.BOUNTY_HUNTER.count(p)) / 100));
                }
                log(msg("lblHexJournalQuestDone", quest.enemyName, String.valueOf(gold(quest.gold))));
            }
            if (enc.boss) {
                final HexTile t = map.get(enc.q, enc.r);
                if (t != null) {
                    t.cleared = true;
                }
                if (enc.secretBoss) {
                    // the true ending
                    arzakonAwake = false;
                    arzakonBeaten = true;
                    won = true;
                    log(msg("lblHexJournalArzakonBeaten"));
                    log(msg("lblHexJournalVictory"));
                } else {
                    defeatedBosses.add(enc.color);
                    if (enc.color == HexColor.COLORLESS && wakeArzakonIfReady()) {
                        // Emrakul was only the gatekeeper: the ground splits, throws the party back, and Arzakon steps through
                        partyQ = prevQ;
                        partyR = prevR;
                        log(msg("lblHexJournalArzakonWakes"));
                    } else if (enc.color == HexColor.COLORLESS) {
                        won = true;
                        log(msg("lblHexJournalVictory"));
                    } else if (allArchmagesDefeated()) {
                        log(msg("lblHexJournalCenterOpen"));
                    }
                }
            }
        } else {
            battlesLost++;
            log(msg("lblHexJournalLost", enc.enemyName));
            if (enc.boss) {
                log(msg("lblHexJournalBossInsult", enc.enemyName, HexContent.get().bossInsult(enc, random())));
            }
            if (enc.secretBoss) {
                // one try a cycle: he withdraws, and Emrakul's fall still wins the cycle
                arzakonAwake = false;
                arzakonWithdrew = true;
                won = true;
                log(msg("lblHexJournalArzakonWithdraws"));
                log(msg("lblHexJournalVictory"));
            }
            // the summary of this fight (just recorded) shows what every head lost
            final HexFightSummary summary = lastFight != null && "LOST".equals(lastFight.result)
                    && enc.enemyName != null && enc.enemyName.equals(lastFight.enemyName) ? lastFight : null;
            final HexDifficulty level = difficulty();
            final HexDungeon lostAt = dungeonOf(enc);
            final boolean inVault = lostAt != null && lostAt.vault; // the Collector holds enough already: nothing more is lost
            for (final HexPlayer p : players) {
                final HexFightSummary.Head h = summary == null ? null : summary.head(p.name);
                for (int i = 0; i < level.cardsLost && !inVault; i++) {
                    final String lost = loseRandomCard(p, level.lossMaxPrice);
                    if (lost == null) {
                        break;
                    }
                    p.lostCards.add(lost);
                    log(msg("lblHexJournalAnteLost", p.name, lost));
                    if (h != null) {
                        h.lostCards().add(lost);
                        if (h.lostCard == null) {
                            h.lostCard = lost; // the first, as summaries before the levels had it
                        }
                    }
                }
            }
            maybeOpenVault();
            final HexDungeon lostIn = dungeonOf(enc);
            if (lostIn != null && lostIn.inside) {
                lostIn.reset(); // thrown out: the dungeon starts anew
                log(msg("lblHexJournalDungeonOut"));
            }
            partyQ = prevQ;
            partyR = prevR;
        }
        // what events promised for this fight is used up
        boostLife = 0;
        boostHand = 0;
        boostLand = false;
        boostEnemyLife = 0;
        boostDoubleGold = false;
        clearHeadBoosts();
        deckChecked.clear();
        reshuffleEnemies();
        if (inTownField()) {
            shop(); // a freed town: stock the shelves now, so everybody at the table sees the same offers
        }
        offerPerks();
    }

    /** The dungeon a fight belongs to, or null. */
    private HexDungeon dungeonOf(final HexEncounter enc) {
        final HexTile t = enc.dungeonStage <= 0 ? null : map.get(enc.q, enc.r);
        return t == null ? null : t.dungeon;
    }

    /** The party stands on a town's field (busy or not). */
    private boolean inTownField() {
        final HexTile t = tile();
        return t != null && t.poi == HexPoi.TOWN && t.siege == null;
    }

    /**
     * Removes a random card that is not a basic land and is worth less than maxPrice (null if there is none); a
     * deck at minimum size gets a basic land in return.
     */
    private String loseRandomCard(final HexPlayer p, final int maxPrice) {
        final HexContent content = HexContent.get();
        final List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < p.deck.size(); i++) {
            final String card = p.deck.get(i);
            if (!content.isBasicLand(card) && content.price(card) < maxPrice && !HexContent.isArzakonAngel(card)) {
                candidates.add(i);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        final Random rnd = random();
        final String lost = p.deck.remove((int) candidates.get(rnd.nextInt(candidates.size())));
        if (p.deck.size() < MIN_DECK_SIZE) {
            final List<String> basics = new ArrayList<>();
            for (final String card : p.deck) {
                if (content.isBasicLand(card)) {
                    basics.add(card);
                }
            }
            p.deck.add(basics.isEmpty() ? HexColor.COLORLESS.getBasicLand() : basics.get(rnd.nextInt(basics.size())));
        }
        return lost;
    }

    /** What a beaten doppelganger copies for a head: any card of its deck, once each, no basic lands nor Arzakon's angels. */
    public static List<String> doppelgangerCopies(final HexPlayer p) {
        final List<String> result = new ArrayList<>();
        for (final String card : new java.util.TreeSet<>(p.deck)) {
            if (canPickForEvent(HexEvent.MIRROR, card)) {
                result.add(card);
            }
        }
        return result;
    }

    /**
     * The heads whose decks a doppelganger's heads play, in seat order: all of them, or, when it brings fewer heads than
     * the party has, some of them (the same ones every time it is asked for on that field).
     */
    public List<HexPlayer> mirroredHeads(final HexEncounter enc) {
        final List<HexPlayer> heads = new ArrayList<>(players);
        final Random rnd = new Random(seed * 7919L + enc.q * 131L + enc.r);
        while (heads.size() > Math.max(1, enemyHeads(enc))) {
            heads.remove(rnd.nextInt(heads.size()));
        }
        return heads;
    }

    public HexReward pendingReward(final String playerName) {
        for (final HexReward r : pendingRewards) {
            if (r.playerName.equals(playerName)) {
                return r;
            }
        }
        return null;
    }

    /** A head takes its reward: the first card on offer (if any and it wants one), otherwise the gold. */
    public void chooseReward(final String playerName, final boolean takeCard) {
        chooseReward(playerName, takeCard ? 0 : -1);
    }

    /**
     * A head takes its reward: the card with this index among those on offer, or the gold (index -1). The card goes
     * into the deck; the reward's treasure cards (a chest's card, Arzakon's angel) stay in the sideboard.
     */
    public void chooseReward(final String playerName, final int cardIndex) {
        chooseReward(playerName, cardIndex, false, true);
    }

    /**
     * A head takes its reward, as {@link #chooseReward(String, int)}, and says where its new cards go: the card chosen
     * and the reward's treasure cards (a chest's card, Arzakon's angel) into the deck or the sideboard.
     */
    public void chooseReward(final String playerName, final int cardIndex, final boolean toSideboard) {
        chooseReward(playerName, cardIndex, toSideboard, toSideboard);
    }

    private void chooseReward(final String playerName, final int cardIndex, final boolean cardToSideboard, final boolean treasureToSideboard) {
        final HexReward reward = pendingReward(playerName);
        final HexPlayer p = player(playerName);
        if (reward == null || p == null) {
            return;
        }
        chooseChestRelic(playerName, false); // not chosen: the worn relic stays
        pendingRewards.remove(reward);
        final List<String> options = reward.options();
        if (!treasureToSideboard) {
            // the treasure cards were put into the sideboard when found: into the deck now
            for (final String treasure : new String[] { reward.chestCard, reward.bossCard }) {
                if (treasure != null && p.sideboard.remove(treasure)) {
                    p.deck.add(treasure);
                }
            }
        }
        if (cardIndex >= 0 && cardIndex < options.size()) {
            (cardToSideboard ? p.sideboard : p.deck).add(options.get(cardIndex));
            log(msg(reward.copy ? "lblHexJournalDoppelCopy" : "lblHexJournalRewardCard", p.name, options.get(cardIndex)));
        } else {
            earn(p, reward.gold);
            if (reward.gold > 0) { // a treasure found without a fight has none
                log(msg("lblHexJournalRewardGold", p.name, String.valueOf(reward.gold)));
            }
        }
    }

    /** An AI head takes the most valuable card on offer. */
    public void chooseRewardForAi(final String playerName) {
        final HexReward reward = pendingReward(playerName);
        if (reward == null) {
            return;
        }
        if (reward.chestRelicWorn != null) {
            // the more valuable relic stays
            final HexContent content = HexContent.get();
            chooseChestRelic(playerName, content.relicSellPrice(reward.chestRelic) > content.relicSellPrice(reward.chestRelicWorn));
        }
        final List<String> options = reward.options();
        int best = -1;
        for (int i = 0; i < options.size(); i++) {
            if (best < 0 || HexContent.get().price(options.get(i)) > HexContent.get().price(options.get(best))) {
                best = i;
            }
        }
        chooseReward(playerName, best);
    }

    // ------------------------------------------------------------------ perks

    /**
     * Won fights from which on a perk comes every {@link #PERK_EVERY_WINS}, and the perks earned until then. Null in a
     * campaign saved when perks came every {@link #OLD_PERK_EVERY_WINS} won fights: it keeps what it earned so, and the
     * next perk comes {@link #PERK_EVERY_WINS} won fights after that (see {@link #settlePerks}).
     */
    public Integer perkBaseWins;
    public Integer perkBasePerks;

    /** A campaign saved before perks came every {@link #PERK_EVERY_WINS} won fights: from now on they do. */
    public void settlePerks() {
        if (perkBaseWins == null || perkBasePerks == null) {
            perkBaseWins = battlesWon;
            perkBasePerks = battlesWon / OLD_PERK_EVERY_WINS;
        }
    }

    /** How many perks the head may still choose (one every {@link #PERK_EVERY_WINS} won fights). */
    public int perkPicksDue(final HexPlayer p) {
        if (p == null) {
            return 0;
        }
        settlePerks();
        final int earned = perkBasePerks + Math.max(0, battlesWon - perkBaseWins) / PERK_EVERY_WINS;
        return Math.max(0, earned - p.perks.size());
    }

    /** Gives every head that has a perk due a choice of perks (if it has none to choose from yet). */
    public void offerPerks() {
        for (final HexPlayer p : players) {
            if (perkPicksDue(p) <= 0 || !p.perkOffer.isEmpty()) {
                continue;
            }
            final List<HexPerk> open = new ArrayList<>();
            for (final HexPerk perk : HexPerk.values()) {
                if (perk.count(p) < perk.maxStacks && battlesWon >= perk.fromWins && (escalation || !perk.needsEscalation)) {
                    open.add(perk);
                }
            }
            final Random rnd = random();
            while (!open.isEmpty() && p.perkOffer.size() < PERK_CHOICES) {
                p.perkOffer.add(open.remove(rnd.nextInt(open.size())).name());
            }
        }
    }

    /** A head takes one of the perks offered to it. */
    public boolean choosePerk(final String playerName, final String perkName) {
        final HexPlayer p = player(playerName);
        final HexPerk perk = HexPerk.of(perkName);
        if (p == null || perk == null || !p.perkOffer.contains(perk.name()) || perkPicksDue(p) <= 0) {
            return false;
        }
        p.perks.add(perk.name());
        p.perkOffer.clear();
        log(msg("lblHexJournalPerk", p.name, perk.getLabel()));
        offerPerks(); // there may be another one due
        return true;
    }

    /** An AI head takes the first perk offered. */
    public void choosePerkForAi(final String playerName) {
        final HexPlayer p = player(playerName);
        if (p != null && !p.perkOffer.isEmpty()) {
            choosePerk(playerName, p.perkOffer.get(0));
        }
    }

    /** A gold reward of a head with its gold perks. */
    public int withGoldBonus(final HexPlayer p, final int gold) {
        return gold * (100 + HexPerk.GOLD_BONUS_PERCENT * HexPerk.GOLD_BONUS.count(p)) / 100;
    }

    /** A card outside the town's colour costs this much more, in percent, for every town of its colour not visited yet ... */
    public static final int IMPORT_PERCENT_PER_TOWN = 10;
    /** ... and this much more for every town of its colour that is besieged. */
    public static final int IMPORT_PERCENT_PER_SIEGE = 20;

    /** The towns of a colour besieged right now (the five-colour town is of no colour). */
    public int besiegedTowns(final HexColor color) {
        int n = 0;
        for (final HexTile t : map.tiles.values()) {
            if (t.poi == HexPoi.TOWN && !t.rainbow && t.siege != null && t.color == color) {
                n++;
            }
        }
        return n;
    }

    /** The towns of a colour on this map. */
    public int towns(final HexColor color) {
        int n = 0;
        for (final HexTile t : map.tiles.values()) {
            if (t.poi == HexPoi.TOWN && !t.rainbow && t.color == color) {
                n++;
            }
        }
        return n;
    }

    /** The towns of a colour the party has stood in on this map. */
    public int visitedTowns(final HexColor color) {
        int n = 0;
        for (final HexTile t : map.tiles.values()) {
            if (t.poi == HexPoi.TOWN && !t.rainbow && t.explored && t.color == color) {
                n++;
            }
        }
        return n;
    }

    /**
     * What a card costs more in the town the party is in, in percent: nothing for a colourless card or one of the
     * town's colour; else the highest surcharge of its colours: IMPORT_PERCENT_PER_TOWN for every town of that colour
     * on the map the party has not been to yet, and IMPORT_PERCENT_PER_SIEGE for every one of them that is besieged.
     */
    public int importSurcharge(final String card) {
        final forge.item.PaperCard paper = card == null || tile().poi != HexPoi.TOWN || tile().rainbow ? null : HexContent.get().getCard(card);
        if (paper == null) {
            return 0;
        }
        final byte bits = paper.getRules().getColor().getColor();
        if (bits == 0 || (bits & HexContent.bitOf(tile().color)) != 0) {
            return 0;
        }
        int worst = 0;
        for (final HexColor c : HexColor.COLORS) {
            if ((bits & HexContent.bitOf(c)) != 0) {
                worst = Math.max(worst, IMPORT_PERCENT_PER_TOWN * Math.max(0, towns(c) - visitedTowns(c))
                        + IMPORT_PERCENT_PER_SIEGE * besiegedTowns(c));
            }
        }
        return worst;
    }

    /** What a head pays for an offer in the town the party is in: an import costs its surcharge, then the head's perks count. */
    public int priceFor(final HexPlayer p, final HexShopOffer offer) {
        if (offer.shop == HexShopType.RELIC) {
            return priceFor(p, offer.price);
        }
        return priceFor(p, offer.price * (100 + importSurcharge(offer.card)) / 100);
    }

    /** What a head pays for an offer in the shops, with its discount perks (and less in a freed town). */
    public int priceFor(final HexPlayer p, final int price) {
        return townPrice(Math.max(1, price * (100 - HexPerk.DISCOUNT_PERCENT * HexPerk.DISCOUNT.count(p)) / 100));
    }

    /** What a shop pays a head for a card, with its sell perks. */
    public int sellPriceFor(final HexPlayer p, final String card) {
        return HexContent.get().sellPrice(card) * (100 + HexPerk.SELL_BONUS_PERCENT * HexPerk.SELL_BONUS.count(p)) / 100;
    }

    // ------------------------------------------------------------------ events

    /** The party steps onto a field with an event: it happens, and the field is empty afterwards. */
    private void triggerEvent(final HexTile t) {
        final HexEvent event = HexEvent.of(t.event);
        t.event = null;
        if (event == null) {
            return;
        }
        final StringBuilder text = new StringBuilder(event.getLabel()).append(": ").append(event.getDescription());
        lastEventCards.clear();
        lastEventOwners.clear();
        switch (event) {
            case SHRINE:
                boostLife += HexEvent.SHRINE_LIFE;
                break;
            case CHEST:
                for (final HexPlayer p : players) {
                    earn(p, gold(HexEvent.CHEST_GOLD));
                }
                text.append(' ').append(msg("lblHexEventGold", String.valueOf(gold(HexEvent.CHEST_GOLD))));
                break;
            case BLESSING:
                boostHand = Math.max(boostHand, 1);
                break;
            case ALTAR:
                boostEnemyLife += HexEvent.ALTAR_ENEMY_LIFE;
                boostDoubleGold = true;
                break;
            case CAMP:
            case LEY_LINE:
            case RUINED_SHRINE:
            case CARAVAN:
            case MIRROR:
            case ARCHIVIST:
                // every head decides for itself; companions take the camp's best card and the ley line's land, and leave the rest
                final Random rnd = random();
                for (final HexPlayer p : players) {
                    if (p.ai) {
                        companionAtEvent(p, event, t.color, rnd, text);
                    } else {
                        offerEvent(p, event, t.color, rnd);
                    }
                }
                text.append('\n').append(msg("lblHexEventChoose"));
                break;
            default:
                break;
        }
        lastEvent = text.toString();
        eventSerial++;
        log(msg("lblHexJournalEvent", event.getLabel()));
    }

    /** What an event offers a head that decides for itself: a camp's cards, a caravan's stall, a ruined shrine's relics. */
    private void offerEvent(final HexPlayer p, final HexEvent event, final HexColor color, final Random rnd) {
        final HexContent content = HexContent.get();
        p.eventOffer = event.name();
        p.eventColor = color;
        p.eventCards = new ArrayList<>();
        p.eventRelics = new ArrayList<>();
        p.eventGold = 0;
        if (event == HexEvent.CAMP) {
            p.eventCards = content.eventCards(p, color, HexContent.CAMP_RARITIES, HexEvent.CAMP_CARDS, null, rnd);
            p.eventGold = campGold(p.eventCards);
        } else if (event == HexEvent.CARAVAN) {
            p.eventCards = content.eventCards(p, color, HexContent.EVENT_RARITIES, HexEvent.STALL_CARDS, null, rnd);
        } else if (event == HexEvent.RUINED_SHRINE) {
            final List<HexRelic> free = freeRelics(p);
            while (!free.isEmpty() && p.eventRelics.size() < HexEvent.SHRINE_RELICS) {
                final HexRelic relic = free.remove(rnd.nextInt(free.size()));
                p.eventRelics.add(content.upgrade(relic, cycle, rnd).name); // New Game Plus: maybe a stronger one
            }
        }
    }

    /** A companion at an event: the camp's best card, the ley line's land; it leaves the trades alone. */
    private void companionAtEvent(final HexPlayer p, final HexEvent event, final HexColor color, final Random rnd, final StringBuilder text) {
        if (event == HexEvent.CAMP) {
            String best = null;
            for (final String card : HexContent.get().eventCards(p, color, HexContent.CAMP_RARITIES, HexEvent.CAMP_CARDS, null, rnd)) {
                if (best == null || HexContent.get().price(card) > HexContent.get().price(best)) {
                    best = card;
                }
            }
            if (best != null) {
                p.sideboard.add(best);
                lastEventCards.add(best);
                lastEventOwners.add(p.name);
                text.append('\n').append(msg("lblHexEventFound", p.name, best));
            }
        } else if (event == HexEvent.LEY_LINE) {
            p.boostDeckLand++;
        }
    }

    /** The gold a camp offers instead of a card: what its cards would sell for, on average. */
    private static int campGold(final List<String> cards) {
        int sum = 0;
        for (final String card : cards) {
            sum += HexContent.get().sellPrice(card);
        }
        return cards.isEmpty() ? 0 : Math.max(1, sum / cards.size());
    }

    /** The relics a ruined shrine may give a head: not carried yet, for a slot that is free, no Mox nor Black Lotus. */
    private List<HexRelic> freeRelics(final HexPlayer p) {
        final List<HexRelic> free = new ArrayList<>();
        for (final HexRelic relic : HexContent.get().eventRelics(cycle)) {
            if (!p.relics.contains(relic.name) && relicInSlot(p, relic.slot) == null) {
                free.add(relic);
            }
        }
        return free;
    }

    /**
     * What a head pays at a caravan's stall for a card, on top of the card it gives: the difference of their shop prices
     * (the card given counts with its full price). Nothing if the card given is worth as much or more.
     */
    public static int stallSurcharge(final String stallCard, final String given) {
        final HexContent content = HexContent.get();
        return given == null ? content.price(stallCard) : Math.max(0, content.price(stallCard) - content.price(given));
    }

    /** The head is done with its event: the offer is gone. */
    private static void clearEventOffer(final HexPlayer p) {
        p.eventOffer = null;
        p.eventColor = null;
        p.eventCards = new ArrayList<>();
        p.eventRelics = new ArrayList<>();
        p.eventGold = 0;
    }

    /** What ley lines gave the heads for a fight is used up. */
    private void clearHeadBoosts() {
        for (final HexPlayer p : players) {
            p.boostHand = 0;
            p.boostDeckLand = 0;
        }
    }

    /** A head takes up the offer of a ruined shrine, a caravan or a mirror for one of its cards (see the next). */
    public boolean chooseEvent(final String playerName, final String card, final boolean fromSideboard) {
        return chooseEvent(playerName, card, fromSideboard, 0);
    }

    /**
     * A head decides at its event. A camp: the card with the number pick (from 1), or its gold ({@link HexEvent#PICK_GOLD});
     * the card goes into the sideboard if the flag says so (or the deck is locked), else into the deck. A ley line:
     * {@link HexEvent#PICK_HAND} or {@link HexEvent#PICK_LAND}. A ruined shrine (the relic with the number pick, or, with
     * 0 or all slots taken, a random relic or gold), a caravan (the stall's card with the number pick, paying
     * {@link #stallSurcharge}; with 0 two random cards, as older builds ask for) or a mirror: one of the head's cards that
     * is not a basic land, from its sideboard if the flag says so. A deck may not fall below the minimum size.
     */
    public boolean chooseEvent(final String playerName, final String card, final boolean fromSideboard, final int pick) {
        final HexPlayer p = player(playerName);
        final HexEvent event = p == null ? null : HexEvent.of(p.eventOffer);
        final HexContent content = HexContent.get();
        if (event == null) {
            return false;
        }
        if (event == HexEvent.CAMP) {
            if (pick == HexEvent.PICK_GOLD && p.eventGold > 0) {
                earn(p, p.eventGold);
                log(msg("lblHexJournalCampGold", p.name, String.valueOf(p.eventGold)));
            } else if (pick >= 1 && pick <= p.eventCards.size()) {
                final String found = p.eventCards.get(pick - 1);
                (fromSideboard || deckLocked() ? p.sideboard : p.deck).add(found);
                log(msg("lblHexJournalCamp", p.name, found));
            } else {
                return false;
            }
            clearEventOffer(p);
            return true;
        }
        if (event == HexEvent.LEY_LINE) {
            if (pick == HexEvent.PICK_HAND) {
                p.boostHand++;
            } else if (pick == HexEvent.PICK_LAND) {
                p.boostDeckLand++;
            } else {
                return false;
            }
            log(msg(pick == HexEvent.PICK_HAND ? "lblHexJournalLeyHand" : "lblHexJournalLeyLand", p.name));
            clearEventOffer(p);
            return true;
        }
        if (event == HexEvent.ARCHIVIST) {
            // the card the head names, for the archivist's price; into the sideboard if the flag says so (or the deck is locked)
            if (!content.archivistSells(card) || content.archivistPrice(card) > p.gold) {
                return false;
            }
            final int price = content.archivistPrice(card);
            spend(p, price);
            (fromSideboard || deckLocked() ? p.sideboard : p.deck).add(card);
            log(msg("lblHexJournalArchivist", p.name, card, String.valueOf(price)));
            archivistSeals++;
            if (!towerUnlocked) {
                log(msg("lblHexJournalArchivistSeal", String.valueOf(archivistSeals), String.valueOf(towerPrice())));
            }
            clearEventOffer(p);
            return true;
        }
        if (!canPickForEvent(event, card)) {
            return false;
        }
        if (fromSideboard ? !p.sideboard.contains(card) : event.takesCard() && p.deck.size() <= MIN_DECK_SIZE || !p.deck.contains(card)) {
            return false;
        }
        final String stallCard = event == HexEvent.CARAVAN && pick >= 1 && pick <= p.eventCards.size() ? p.eventCards.get(pick - 1) : null;
        final int surcharge = stallCard == null ? 0 : stallSurcharge(stallCard, card);
        if (surcharge > p.gold) {
            return false; // the head cannot pay the difference
        }
        if (event.takesCard()) {
            (fromSideboard ? p.sideboard : p.deck).remove(card);
        }
        final Random rnd = random();
        // the trade, shown on the head's screen
        p.giftGiven = card;
        p.gifts = new ArrayList<>();
        p.giftRelic = null;
        p.giftGold = 0;
        p.giftPaid = 0;
        p.giftEvent = event.name();
        if (event == HexEvent.MIRROR) {
            // the head keeps its card; the copy goes into the sideboard
            p.sideboard.add(card);
            p.gifts.add(card);
            log(msg("lblHexJournalMirror", p.name, card));
        } else if (event == HexEvent.RUINED_SHRINE) {
            final List<HexRelic> free = freeRelics(p);
            final HexRelic chosen = pick >= 1 && pick <= p.eventRelics.size() ? content.getRelic(p.eventRelics.get(pick - 1)) : null;
            if (chosen != null && !p.relics.contains(chosen.name) && relicInSlot(p, chosen.slot) == null) {
                p.relics.add(chosen.name);
                p.giftRelic = chosen.name;
                log(msg("lblHexJournalShrine", p.name, card, chosen.name));
            } else if (free.isEmpty()) {
                earn(p, gold(HexEvent.CHEST_GOLD));
                p.giftGold = gold(HexEvent.CHEST_GOLD);
                log(msg("lblHexJournalShrineGold", p.name, card, String.valueOf(gold(HexEvent.CHEST_GOLD))));
            } else {
                final HexRelic relic = content.upgrade(free.get(rnd.nextInt(free.size())), cycle, rnd); // New Game Plus: maybe a stronger one
                p.relics.add(relic.name);
                p.giftRelic = relic.name;
                log(msg("lblHexJournalShrine", p.name, card, relic.name));
            }
        } else if (stallCard != null) {
            // the caravan's stall: the card chosen, for the card given and the difference in gold
            spend(p, surcharge);
            p.sideboard.add(stallCard);
            p.gifts.add(stallCard);
            p.giftPaid = surcharge;
            log(msg("lblHexJournalStall", p.name, card, stallCard, String.valueOf(surcharge)));
        } else {
            final List<String> got = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                final String c = content.randomCardOfColor(p.eventColor == null ? tile().color : p.eventColor, rnd);
                if (c != null) {
                    p.sideboard.add(c);
                    got.add(c);
                }
            }
            log(msg("lblHexJournalCaravan", p.name, card, String.join(", ", got)));
            p.gifts = got;
        }
        p.giftSerial++;
        clearEventOffer(p);
        return true;
    }

    /**
     * May a head pick this card at the event? Never a basic land; and the mirror copies no card that only beating
     * Arzakon gives.
     */
    public static boolean canPickForEvent(final HexEvent event, final String card) {
        if (card == null || HexContent.get().isBasicLand(card)) {
            return false;
        }
        return event != HexEvent.MIRROR || !HexContent.isArzakonAngel(card);
    }

    /** A head leaves the shrine or caravan alone. */
    public void skipEvent(final String playerName) {
        final HexPlayer p = player(playerName);
        if (p != null) {
            clearEventOffer(p);
        }
    }

    /** What the next fight brings thanks to events, for the party panel; empty if nothing. */
    public List<String> fightBoosts() {
        final List<String> result = new ArrayList<>();
        if (boostLife > 0) {
            result.add(msg("lblHexBoostLife", String.valueOf(boostLife)));
        }
        if (boostHand > 0) {
            result.add(msg("lblHexBoostHand", String.valueOf(boostHand)));
        }
        if (boostLand) {
            result.add(msg("lblHexBoostLand"));
        }
        for (final HexPlayer p : players) {
            if (p.boostHand > 0) {
                result.add(msg("lblHexBoostHeadHand", p.name, String.valueOf(p.boostHand)));
            }
            if (p.boostDeckLand > 0) {
                result.add(msg("lblHexBoostHeadLand", p.name, String.valueOf(p.boostDeckLand)));
            }
        }
        if (boostDoubleGold) {
            result.add(msg("lblHexBoostAltar", String.valueOf(boostEnemyLife)));
        }
        return result;
    }

    // ------------------------------------------------------------------ ready check

    /** A head looked at its deck while a fight is pending (shown in the ready check). */
    public void markDeckChecked(final String playerName) {
        if (pendingEncounter != null && player(playerName) != null && !deckChecked.contains(playerName)) {
            deckChecked.add(playerName);
        }
    }

    // ------------------------------------------------------------------ trading

    /** In town a head gives gold to a team mate. */
    public boolean giveGold(final String from, final String to, final int amount) {
        final HexPlayer giver = player(from);
        final HexPlayer taker = player(to);
        if (!inTown() || giver == null || taker == null || giver == taker || amount <= 0 || giver.gold < amount) {
            return false;
        }
        giver.gold -= amount;
        taker.gold += amount;
        log(msg("lblHexJournalGaveGold", giver.name, taker.name, String.valueOf(amount)));
        return true;
    }

    /**
     * May the head give this relic to the team mate in town? Only one it wears that is not a boss's trophy, and only
     * if the mate's slot for it is free (and an avatar only to a companion that can play it).
     */
    public boolean canGiveRelic(final String from, final String to, final String relicName) {
        final HexPlayer giver = player(from);
        final HexPlayer taker = player(to);
        final HexRelic relic = relicName == null ? null : HexContent.get().getRelic(relicName);
        if (!inTown() || giver == null || taker == null || giver == taker || relic == null || relic.trophy != null) {
            return false;
        }
        if (!giver.relics.contains(relic.name) || taker.relics.contains(relic.name) || relicInSlot(taker, relic.slot) != null) {
            return false;
        }
        return relic.avatar == null || !taker.ai || relic.aiPlayable;
    }

    /** In town a head gives a relic it wears to a team mate whose slot for it is free. */
    public boolean giveRelic(final String from, final String to, final String relicName) {
        if (!canGiveRelic(from, to, relicName)) {
            return false;
        }
        player(from).relics.remove(relicName);
        player(to).relics.add(relicName);
        log(msg("lblHexJournalGaveRelic", from, to, relicName));
        return true;
    }

    /** In town a head gives a card of its deck or sideboard to a team mate (it goes to the mate's sideboard). */
    public boolean giveCard(final String from, final String to, final String card, final boolean fromSideboard) {
        final HexPlayer giver = player(from);
        final HexPlayer taker = player(to);
        if (!inTown() || giver == null || taker == null || giver == taker || card == null) {
            return false;
        }
        if (fromSideboard ? !giver.sideboard.remove(card) : giver.deck.size() <= MIN_DECK_SIZE || !giver.deck.remove(card)) {
            return false;
        }
        taker.sideboard.add(card);
        log(msg("lblHexJournalGaveCard", giver.name, taker.name, card));
        return true;
    }

    // ------------------------------------------------------------------ fast travel

    /** Can the party travel from the town it is in to this town it has been to before? Every head pays a little gold. */
    public boolean canFastTravel(final HexTile target) {
        // the five-colour town: from any town, once its siege is lifted
        if (target == null || !inTown() || target == tile() || target.poi != HexPoi.TOWN || !(target.explored || target.rainbow)
                || target.siege != null) {
            return false;
        }
        for (final HexPlayer p : players) {
            if (p.gold < FAST_TRAVEL_GOLD) {
                return false;
            }
        }
        return true;
    }

    /** Travels to another town the party has been to. */
    public boolean fastTravel(final int q, final int r) {
        final HexTile target = map.get(q, r);
        if (!canFastTravel(target)) {
            return false;
        }
        for (final HexPlayer p : players) {
            spend(p, FAST_TRAVEL_GOLD);
        }
        prevQ = partyQ;
        prevR = partyR;
        partyQ = q;
        partyR = r;
        steps++;
        reshuffleEnemies();
        log(msg("lblHexJournalFastTravel", target.name, String.valueOf(FAST_TRAVEL_GOLD)));
        shop();
        return true;
    }

    // ------------------------------------------------------------------ towns

    public boolean inTown() {
        return tile().poi == HexPoi.TOWN && !isBusy();
    }

    /** The theme tabs of a town's card shops: the town's own, the random one, then the two each head picked. */
    public static final int TAB_TOWN = 0;
    public static final int TAB_RANDOM = 1;
    public static final int TAB_PICKED = 2;
    /**
     * The "theme" of the random tab: no theme at all, any cards of the town's colour (and a few colourless
     * ones), so that cards that fit no theme can be bought too.
     */
    public static final String ANY_CARDS = "any";

    /**
     * The key of a theme tab of a head in the stock (HexShopOffer.tab). Every head has shelves of
     * its own in every tab, even where the theme is the same as another head's.
     */
    public static String tabKey(final String head, final int tab) {
        if (tab == TAB_TOWN) {
            return "town|" + head;
        }
        if (tab == TAB_RANDOM) {
            return "random|" + head;
        }
        return "pick|" + head + "|" + (tab - TAB_PICKED);
    }

    /** The key of a head's shelf at the relic dealer. */
    public static String relicTabKey(final String head) {
        return "relic|" + head;
    }

    /** The head whose shelf a tab key belongs to, or null. */
    public static String ownerOfTab(final String tab) {
        if (tab == null) {
            return null;
        }
        final String[] parts = tab.split("\\|");
        return parts.length >= 2 ? parts[1] : null;
    }

    /** The theme of a tab of the given head in the town the party is in (a HexTheme id), or null if it has none yet. */
    public String tabTheme(final String head, final int tab) {
        if (tile().poi != HexPoi.TOWN) {
            return null;
        }
        if (tab == TAB_TOWN) {
            return townTheme().id;
        }
        if (tab == TAB_RANDOM) {
            return ANY_CARDS;
        }
        final HexPlayer p = player(head);
        final int slot = tab - TAB_PICKED;
        return p == null || slot < 0 || slot >= PICKED_THEMES || HexTheme.get(p.themes[slot]) == null ? null : p.themes[slot];
    }

    /**
     * The stock of the town the party is in: every head has shelves of its own in every shop and
     * theme tab, and at the relic dealer. They are created at the first visit; the town's tab and
     * the relics are renewed for everybody now and then, the random tab and the picked tabs after
     * every fight; a head can also pay for new shelves of its own (restock).
     */
    public List<HexShopOffer> shop() {
        if (tile().poi != HexPoi.TOWN) {
            return new ArrayList<>();
        }
        final String key = tile().key();
        List<HexShopOffer> stock = shops.get(key);
        final Integer since = stockedAt.get(key);
        boolean stale = stock == null || since == null || battlesWon - since >= RESTOCK_AFTER_WINS;
        if (stock != null) {
            for (final HexShopOffer o : stock) {
                // a save from before the towns had several shops, before the shops had themes, or before every head had shelves of its own
                stale |= o.shop == null || (o.shop != HexShopType.RELIC && o.theme == null) || ownerOfTab(o.tab) == null;
            }
        }
        if (stale) {
            stock = new ArrayList<>();
            shops.put(key, stock);
            stockedAt.put(key, battlesWon);
            themeStockedAt.keySet().removeIf(k -> k.startsWith(key + "|"));
            questOffers.put(key, newQuests(tile()));
        }
        for (final HexPlayer p : players) {
            // the relics and the town's tab: until the town is restocked (or the head pays for it)
            if (!themeStockedAt.containsKey(key + "|" + relicTabKey(p.name) + "|relics")) {
                stockRelics(stock, p.name);
            }
            final String town = tabKey(p.name, TAB_TOWN);
            if (!themeStockedAt.containsKey(key + "|" + town + "|" + townTheme().id)) {
                stockTab(stock, town, townTheme().id);
            }
            // the random tab and the picked ones get fresh shelves after every fight, and when their theme changes
            final Map<String, String> wanted = new java.util.LinkedHashMap<>();
            wanted.put(tabKey(p.name, TAB_RANDOM), ANY_CARDS);
            for (int slot = 0; slot < PICKED_THEMES; slot++) {
                final String id = tabTheme(p.name, TAB_PICKED + slot);
                if (id != null) {
                    wanted.put(tabKey(p.name, TAB_PICKED + slot), id);
                }
            }
            for (final Map.Entry<String, String> e : wanted.entrySet()) {
                final Integer at = themeStockedAt.get(key + "|" + e.getKey() + "|" + e.getValue());
                if (at == null || at != fights()) {
                    stockOwnTab(stock, p, e.getKey(), e.getValue()); // from where the head imports
                }
            }
        }
        return stock;
    }

    /** New relics on a head's shelf at the relic dealer of the town the party is in. */
    private void stockRelics(final List<HexShopOffer> stock, final String head) {
        final String key = tile().key();
        final String tab = relicTabKey(head);
        stock.removeIf(o -> tab.equals(o.tab));
        final HexPlayer p = player(head);
        for (final HexShopOffer o : HexContent.get().relicStock(random(), cycle, p != null && p.ai)) {
            o.tab = tab;
            stock.add(o);
        }
        themeStockedAt.put(key + "|" + tab + "|relics", fights());
    }

    /** How far a town looks for the regions of other colours: those it borders sell their colour pairs there. */
    public static final int BORDER_REACH = 2;

    /** The colours of the other regions within reach of a town (not the colourless centre): a border town's neighbours. */
    public java.util.Set<HexColor> borderColours(final HexTile town) {
        final java.util.Set<HexColor> result = java.util.EnumSet.noneOf(HexColor.class);
        if (town.color == HexColor.COLORLESS) {
            return result;
        }
        for (final HexTile t : map.tiles.values()) {
            if (t.color != town.color && t.color != HexColor.COLORLESS && HexMap.distance(t.q, t.r, town.q, town.r) <= BORDER_REACH) {
                result.add(t.color);
            }
        }
        return result;
    }

    /** The import source of the five-colour town (see HexPlayer#importFrom). */
    public static final String IMPORT_RAINBOW = "RAINBOW";

    /** The five-colour town of this cycle has opened and its siege is lifted: it may be imported from. */
    public boolean importsOpen() {
        final HexTile town = rainbowTown();
        return town != null && town.siege == null;
    }

    /**
     * The import routes the party owns. A save from before they were bought keeps what its heads import from now
     * (nobody loses a source that worked), the rest is bought from here on.
     */
    public List<String> importRoutes() {
        if (importRoutes == null) {
            importRoutes = new ArrayList<>();
            for (final HexPlayer p : players) {
                if (p.importFrom != null && !importRoutes.contains(p.importFrom)) {
                    importRoutes.add(p.importFrom);
                }
            }
        }
        return importRoutes;
    }

    public boolean hasImportRoute(final String source) {
        return source != null && importRoutes().contains(source);
    }

    /** What an import route costs: IMPORT_ROUTE_PRICE (the five-colour town's: IMPORT_RAINBOW_ROUTE_PRICE), on every gold setting. */
    public int importRoutePrice(final String source) {
        return IMPORT_RAINBOW.equals(source) ? IMPORT_RAINBOW_ROUTE_PRICE : IMPORT_ROUTE_PRICE;
    }

    /**
     * The route the town the party is in sells, or null: a colour's route in a town of that colour, the five-colour
     * route in the five-colour town once it is free; none the party owns already.
     */
    public String importRouteForSale() {
        if (!inTown() || tile().siege != null) {
            return null;
        }
        final String route = tile().rainbow ? IMPORT_RAINBOW : tile().color == HexColor.COLORLESS ? null : tile().color.name();
        return route == null || hasImportRoute(route) ? null : route;
    }

    /** A head buys the town's import route for the party, for good (every head may import from it from now on). */
    public boolean buyImportRoute(final String playerName) {
        final HexPlayer p = player(playerName);
        final String route = importRouteForSale();
        if (p == null || route == null || p.gold < importRoutePrice(route)) {
            return false;
        }
        final int price = importRoutePrice(route);
        spend(p, price);
        importRoutes().add(route);
        log(msg("lblHexJournalImportRoute", p.name, IMPORT_RAINBOW.equals(route) ? msg("lblHexRainbowTown")
                : msg(HexColor.valueOf(route).getLabelKey()), String.valueOf(price)));
        return true;
    }

    /** Where the head imports from right now: its choice while it still holds (the five-colour town only while free), else null. */
    public String importSource(final HexPlayer p) {
        if (p.importFrom == null || !hasImportRoute(p.importFrom)) {
            return null;
        }
        if (IMPORT_RAINBOW.equals(p.importFrom)) {
            return importsOpen() ? IMPORT_RAINBOW : null;
        }
        final HexColor c = HexColor.valueOf(p.importFrom);
        return c == tile().color ? null : p.importFrom; // the town's own colour is no import
    }

    /** May the head choose where to import from? As often as it likes (its shelves for each source stay the same until the next fight). */
    public boolean mayChooseImport(final String playerName) {
        return player(playerName) != null;
    }

    /**
     * The random of one of a head's own tabs: the same for the same town, fights, tab, theme, import source and paid
     * restocks, so that switching sources back and forth shows the same shelves again instead of new ones.
     */
    private Random ownShelfRandom(final HexPlayer p, final String tab, final String themeId) {
        return new Random(java.util.Objects.hash(seed, tile().key(), fights(), tab, themeId, String.valueOf(importSource(p)), p.restocks));
    }

    /**
     * A head chooses where its own tabs import from: a colour's towns (any from the start), the five-colour town (once it
     * is free), or null for the town's own goods, as often as it likes. The tabs show that source's shelves at once.
     */
    public boolean chooseImport(final String playerName, final String source) {
        final HexPlayer p = player(playerName);
        if (!inTown() || p == null || !mayChooseImport(playerName)) {
            return false;
        }
        if (source != null && (!hasImportRoute(source) || !(IMPORT_RAINBOW.equals(source) ? importsOpen()
                : java.util.Arrays.stream(HexColor.COLORS).anyMatch(c -> c.name().equals(source))))) {
            return false; // only over a route the party bought
        }
        p.importFrom = source;
        final List<HexShopOffer> stock = shop();
        stockOwnTab(stock, p, tabKey(p.name, TAB_RANDOM), ANY_CARDS);
        for (int slot = 0; slot < PICKED_THEMES; slot++) {
            final String id = tabTheme(p.name, TAB_PICKED + slot);
            if (id != null) {
                stockOwnTab(stock, p, tabKey(p.name, TAB_PICKED + slot), id);
            }
        }
        return true;
    }

    /** The colours a head's own tabs stock: those of its import source, or null (the town's own goods). */
    private List<HexColor> importColours(final HexPlayer p) {
        final String source = importSource(p);
        if (source == null) {
            return null;
        }
        return IMPORT_RAINBOW.equals(source) ? java.util.Arrays.asList(HexColor.COLORS) : java.util.Collections.singletonList(HexColor.valueOf(source));
    }

    /** New shelves for one theme tab of the town the party is in: the town's own tab in its colour. */
    private void stockTab(final List<HexShopOffer> stock, final String tab, final String themeId) {
        stockTab(stock, tab, themeId, null, random());
    }

    /** New shelves for one of a head's own tabs: from its import source, the same ones for the same source (see ownShelfRandom). */
    private void stockOwnTab(final List<HexShopOffer> stock, final HexPlayer p, final String tab, final String themeId) {
        stockTab(stock, tab, themeId, importColours(p), ownShelfRandom(p, tab, themeId));
    }

    /** New shelves for one theme tab: in the town's colour, or (a head's own tab) in the colours of the head's deck. */
    private void stockTab(final List<HexShopOffer> stock, final String tab, final String themeId, final List<HexColor> deckColours,
            final Random rnd) {
        final String key = tile().key();
        stock.removeIf(o -> tab.equals(o.tab));
        for (final HexShopOffer o : drawTab(themeId, deckColours, rnd)) {
            o.tab = tab;
            if (o.theme == null) {
                o.theme = themeId; // the random tab's any cards: marked, or the stock would look like an old save's
            }
            stock.add(o);
        }
        themeStockedAt.keySet().removeIf(k -> k.startsWith(key + "|" + tab + "|"));
        themeStockedAt.put(key + "|" + tab + "|" + themeId, fights());
    }

    /** The cards of one theme tab, shelfSize() in every card shop: in the town's colour, or in the given colours (a head's own tab). */
    private List<HexShopOffer> drawTab(final String themeId, final List<HexColor> deckColours, final Random rnd) {
        final HexTheme theme = HexTheme.get(themeId);
        final int size = shelfSize();
        return deckColours == null && tile().rainbow
                ? HexContent.get().deckStock(java.util.Arrays.asList(HexColor.COLORS), theme, rnd, size)
                : deckColours == null
                ? HexContent.get().themeStock(tile().color, borderColours(tile()), theme, rnd, size)
                : HexContent.get().deckStock(deckColours, theme, rnd, size);
    }

    /** What one shop of the town the party is in has on offer for the given head in a theme tab (relics: the head's shelf). */
    public List<HexShopOffer> shop(final HexShopType type, final String head, final int tab) {
        final String tabKey = type == HexShopType.RELIC ? relicTabKey(head) : tabKey(head, tab);
        final List<HexShopOffer> result = new ArrayList<>();
        for (final HexShopOffer o : shop()) {
            if (o.shop == type && tabKey.equals(o.tab)) {
                result.add(o);
            }
        }
        return result;
    }

    /** A head pays for new shelves of its own in the town the party is in: new cards in every tab, new relics. */
    public boolean restock(final String playerName) {
        final HexPlayer p = player(playerName);
        final int price = townPrice(RESTOCK_PRICE);
        if (!inTown() || p == null || p.gold < price) {
            return false;
        }
        final List<HexShopOffer> stock = shop();
        final String key = tile().key();
        spend(p, price);
        p.restocks++; // the head's own tabs get shelves they never had
        stock.removeIf(o -> playerName.equals(ownerOfTab(o.tab)));
        themeStockedAt.keySet().removeIf(k -> k.startsWith(key + "|") && playerName.equals(ownerOfTab(k.substring(key.length() + 1))));
        shop(); // the shelves of this head, new
        log(msg("lblHexJournalRestock", p.name, String.valueOf(price)));
        return true;
    }

    /** A gold reward (a fight's reward, a bounty) with the campaign's gold multiplier. */
    public int gold(final int base) {
        return cycleGold(base * Math.max(1, goldMultiplier));
    }

    /** The gold a head starts with: the campaign's starting gold (not multiplied), in New Game Plus with the cycle's bonus. */
    public int startingGold() {
        return cycleGold(startGold >= 0 ? startGold : START_GOLD * Math.max(1, goldMultiplier));
    }

    /** Gold with the bonus of New Game Plus: GOLD_PERCENT_PER_CYCLE more for every cycle after the first. */
    private int cycleGold(final int gold) {
        return gold * (100 + GOLD_PERCENT_PER_CYCLE * Math.max(0, cycle - 1)) / 100;
    }

    // ------------------------------------------------------------------ shop themes

    /** All fights fought so far, won or lost. */
    public int fights() {
        return battlesWon + battlesLost + battlesFled;
    }

    /** A theme that suits the town's colour, other than the given one. */
    private HexTheme rollTheme(final HexTile town, final String except) {
        final List<HexTheme> choices = new ArrayList<>(HexContent.get().themesFor(town.color));
        if (choices.size() > 1) {
            choices.removeIf(t -> t.id.equals(except));
        }
        if (choices.stream().anyMatch(t -> !t.isStrict())) {
            choices.removeIf(HexTheme::isStrict); // a town is not renowned for expensive cards; heads may still pick that theme
        }
        return choices.get(random().nextInt(choices.size()));
    }

    /** The theme the shops of the town the party is in always offer. */
    public HexTheme townTheme() {
        final HexTile t = tile();
        HexTheme theme = HexTheme.get(t.theme);
        if (theme == null) {
            theme = rollTheme(t, null); // a save from before the shops had themes
            t.theme = theme.id;
        }
        return theme;
    }

    /** The themes a head may pick in the town the party is in: those that suit the town's colour. */
    public List<HexTheme> themeChoices() {
        return HexContent.get().themesFor(tile().color);
    }

    /** The themes this head may pick in the town the party is in: those that suit the town's colour, and its own if it has enough cards here. */
    public List<HexTheme> themeChoices(final String playerName) {
        final List<HexTheme> result = new ArrayList<>(themeChoices());
        final HexTheme own = customTheme(playerName);
        if (own != null && HexContent.get().themeCardCount(tile().color, own) >= HexContent.THEME_MIN_CARDS) {
            result.add(0, own);
        }
        return result;
    }

    // ------------------------------------------------------------------ the heads' own themes

    /** May a head buy the theme workshop now: in a town (not besieged), not bought yet, and it can pay? */
    public boolean mayUnlockCustomThemes(final String playerName) {
        final HexPlayer p = player(playerName);
        return p != null && !customThemesUnlocked && inTown() && tile().siege == null && p.gold >= CUSTOM_THEMES_PRICE;
    }

    /** A head buys the theme workshop for the party, for good: every head may make a shop theme of its own from now on. */
    public boolean unlockCustomThemes(final String playerName) {
        if (!mayUnlockCustomThemes(playerName)) {
            return false;
        }
        final HexPlayer p = player(playerName);
        spend(p, CUSTOM_THEMES_PRICE);
        customThemesUnlocked = true;
        log(msg("lblHexJournalCustomThemesUnlocked", p.name, String.valueOf(CUSTOM_THEMES_PRICE)));
        return true;
    }

    /** The head's own shop theme, or null if it has none (or the workshop is not bought). */
    public HexTheme customTheme(final String playerName) {
        final HexPlayer p = player(playerName);
        if (p == null || !customThemesUnlocked) {
            return null;
        }
        final HexTheme theme = HexTheme.get(p.customTheme);
        return theme != null && theme.isCustom() ? theme : null;
    }

    /**
     * Could a head keep this theme as its own? One of its own, with enough cards ({@link HexContent#THEME_MIN_CARDS}) to
     * stock the shops of at least one colour: in the towns of those colours a head may pick it.
     */
    public static boolean usableCustomTheme(final HexTheme theme) {
        if (theme == null || !theme.isCustom()) {
            return false;
        }
        for (final HexColor color : HexColor.values()) {
            if (HexContent.get().themeCardCount(color, theme) >= HexContent.THEME_MIN_CARDS) {
                return true;
            }
        }
        return false;
    }

    /**
     * A head makes (or changes) its own shop theme: the key of a theme of {@link HexTheme#custom}. A tab that shows its
     * old one keeps it until the head picks a theme for it again.
     */
    public boolean setCustomTheme(final String playerName, final String themeId) {
        final HexPlayer p = player(playerName);
        final HexTheme theme = HexTheme.get(themeId);
        if (p == null || !customThemesUnlocked || !usableCustomTheme(theme)) {
            return false;
        }
        if (theme.id.equals(p.customTheme)) {
            return true;
        }
        p.customTheme = theme.id;
        log(msg("lblHexJournalCustomTheme", p.name, theme.getLabel(), theme.getQuery()));
        return true;
    }

    /** May the head pick a (new) theme for this slot? Once per fight: after picking, at the next fight again. */
    public boolean mayPickTheme(final String playerName, final int slot) {
        final HexPlayer p = player(playerName);
        return p != null && slot >= 0 && slot < PICKED_THEMES && p.themesPickedAt[slot] != fights();
    }

    /** A head picks a theme for one of its two theme tabs; its shelves are stocked right away. */
    public boolean pickTheme(final String playerName, final int slot, final String themeId) {
        final HexPlayer p = player(playerName);
        final HexTheme theme = HexTheme.get(themeId);
        if (!inTown() || p == null || theme == null || !mayPickTheme(playerName, slot) || !themeChoices(playerName).contains(theme)) {
            return false;
        }
        p.themes[slot] = theme.id;
        p.themesPickedAt[slot] = fights();
        stockOwnTab(shop(), p, tabKey(p.name, TAB_PICKED + slot), theme.id); // a fresh assortment
        log(msg("lblHexJournalTheme", p.name, theme.getLabel()));
        return true;
    }

    public boolean buy(final String playerName, final HexShopOffer offer) {
        return buy(playerName, offer, false);
    }

    /** Buys an offer of the head's shelves; a card goes into the deck played, or into the sideboard. */
    public boolean buy(final String playerName, final HexShopOffer offer, final boolean toSideboard) {
        final HexPlayer p = player(playerName);
        final List<HexShopOffer> stock = shop();
        if (!inTown() || p == null || !stock.contains(offer) || !playerName.equals(ownerOfTab(offer.tab))) {
            return false; // only from the head's own shelves
        }
        if (offer.shop == HexShopType.RELIC) {
            return buyRelic(p, offer, stock);
        }
        final int price = priceFor(p, offer);
        if (p.gold < price) {
            return false;
        }
        spend(p, price);
        tally(p, s -> s.cardsBought++);
        (toSideboard ? p.sideboard : p.deck).add(offer.card);
        stock.remove(offer);
        // remembered for this visit: a misclick is sold back at what it cost
        if (steps != p.boughtStep || !tile().key().equals(p.boughtTown)) {
            p.bought.clear();
            p.boughtPaid.clear();
            p.boughtTown = tile().key();
            p.boughtStep = steps;
        }
        p.bought.add(offer);
        p.boughtPaid.add(price);
        log(msg("lblHexJournalBought", p.name, offer.card, String.valueOf(price)));
        return true;
    }

    /**
     * Buys the offer for the named card (or relic) in the given shop and theme tab of the buyer
     * (TAB_TOWN, TAB_RANDOM, TAB_PICKED + slot; -1 for any tab), if the town has one.
     */
    public boolean buy(final String playerName, final HexShopType type, final int tab, final String card) {
        return buy(playerName, type, tab, card, false);
    }

    /** The same; the card goes into the sideboard instead of the deck played if asked. */
    public boolean buy(final String playerName, final HexShopType type, final int tab, final String card, final boolean toSideboard) {
        final String tabKey = tab < 0 ? null : tabKey(playerName, tab);
        for (final HexShopOffer offer : shop()) {
            if (offer.card.equals(card) && (type == null || offer.shop == type) && playerName.equals(ownerOfTab(offer.tab))
                    && (tabKey == null || offer.shop == HexShopType.RELIC || tabKey.equals(offer.tab))) {
                return buy(playerName, offer, toSideboard);
            }
        }
        return false;
    }

    /** Buys the offer for the named card, whichever shop sells it. */
    public boolean buy(final String playerName, final String card) {
        return buy(playerName, null, -1, card);
    }

    // ------------------------------------------------------------------ relics

    /** The relic a head wears in the given slot, or null. */
    public HexRelic relicInSlot(final HexPlayer p, final String slot) {
        for (final String name : p.relics) {
            final HexRelic relic = HexContent.get().getRelic(name);
            if (relic != null && relic.slot.equals(slot)) {
                return relic;
            }
        }
        return null;
    }

    /** A relic replaces the one worn in the same slot; the dealer takes the old one in part exchange. */
    private boolean buyRelic(final HexPlayer p, final HexShopOffer offer, final List<HexShopOffer> stock) {
        final HexContent content = HexContent.get();
        final HexRelic relic = content.getRelic(offer.card);
        if (relic == null || p.relics.contains(relic.name)) {
            return false;
        }
        final HexRelic old = relicInSlot(p, relic.slot);
        final boolean trophy = old != null && old.trophy != null; // a trophy is put away, not sold
        final int refund = old == null || trophy ? 0 : content.relicSellPrice(old.name);
        final int price = priceFor(p, offer.price);
        if (p.gold + refund < price) {
            return false;
        }
        if (old != null) {
            p.relics.remove(old.name);
            if (!trophy) {
                log(msg("lblHexJournalSold", p.name, old.name, String.valueOf(refund)));
            }
        }
        earn(p, refund);
        spend(p, price);
        tally(p, s -> s.relicsBought++);
        p.relics.add(relic.name);
        stock.remove(offer);
        log(msg("lblHexJournalBought", p.name, relic.name, String.valueOf(price)));
        return true;
    }

    public boolean sellRelic(final String playerName, final String relicName) {
        final HexPlayer p = player(playerName);
        if (!inTown() || p == null || HexContent.get().isTrophy(relicName) || !p.relics.remove(relicName)) {
            return false;
        }
        final int price = HexContent.get().relicSellPrice(relicName);
        earn(p, price);
        log(msg("lblHexJournalSold", p.name, relicName, String.valueOf(price)));
        return true;
    }

    // ------------------------------------------------------------------ trophies

    /**
     * A beaten boss leaves the head its trophy; beaten again in a later cycle, the trophy grows a tier (up to III).
     * A head that wears the trophy wears the stronger one at once; a head with nothing on that slot puts it on, and
     * an AI head always wears its newest trophy (but keeps a relic it bought). Returns the trophy's name, or null.
     */
    private String awardTrophy(final HexPlayer p, final String key) {
        final HexContent content = HexContent.get();
        final int tier = Math.min(HexContent.MAX_RELIC_TIER, p.trophies.getOrDefault(key, 0) + 1);
        final HexRelic relic = content.trophy(key, tier);
        if (relic == null) {
            return null;
        }
        p.trophies.put(key, tier);
        final HexRelic worn = relicInSlot(p, relic.slot);
        if (worn == null || key.equals(worn.trophy) || p.ai && worn.trophy != null) {
            if (worn != null) {
                p.relics.remove(worn.name);
            }
            p.relics.add(relic.name);
        }
        log(msg("lblHexJournalTrophy", p.name, relic.name));
        return relic.name;
    }

    /** The trophy a head owns of this colour's boss (at its tier), or null. */
    public HexRelic ownedTrophy(final HexPlayer p, final HexColor color) {
        return ownedTrophy(p, color.name());
    }

    /** The trophy a head owns by its key (a boss's colour, or Arzakon's), at its tier, or null. */
    public HexRelic ownedTrophy(final HexPlayer p, final String key) {
        final Integer tier = key == null ? null : p.trophies.get(key);
        return tier == null ? null : HexContent.get().trophy(key, tier);
    }

    /**
     * A head wears one of its trophies (its key: a boss's colour, or Arzakon's), or none (null). It goes on the trophies' slot: a trophy worn
     * there is put away, a relic bought for it is sold to make room.
     */
    public boolean wearTrophy(final String playerName, final String color) {
        final HexPlayer p = player(playerName);
        if (p == null || pendingEncounter != null || deckLocked()) {
            return false;
        }
        HexRelic relic = null;
        if (color != null) {
            relic = ownedTrophy(p, color);
            if (relic == null || p.relics.contains(relic.name)) {
                return false;
            }
        }
        final HexRelic worn = relicInSlot(p, relic != null ? relic.slot : TROPHY_SLOT);
        if (worn != null) {
            if (relic == null && worn.trophy == null) {
                return false; // taking off a trophy: there is none on
            }
            p.relics.remove(worn.name);
            if (worn.trophy == null) {
                final int refund = HexContent.get().relicSellPrice(worn.name);
                earn(p, refund);
                log(msg("lblHexJournalSold", p.name, worn.name, String.valueOf(refund)));
            }
        } else if (relic == null) {
            return false;
        }
        if (relic != null) {
            p.relics.add(relic.name);
            log(msg("lblHexJournalWearTrophy", p.name, relic.name));
        }
        return true;
    }

    // ------------------------------------------------------------------ tasks

    public HexQuest quest(final int id) {
        for (final HexQuest quest : quests) {
            if (quest.id == id && id != 0) {
                return quest;
            }
        }
        return null;
    }

    /** The task whose enemy waits on this field, or null. */
    public HexQuest questAt(final int q, final int r) {
        for (final HexQuest quest : quests) {
            if (quest.q == q && quest.r == r) {
                return quest;
            }
        }
        return null;
    }

    /** The tasks on the notice board of the town the party is in. */
    public List<HexQuest> questOffers() {
        if (tile().poi != HexPoi.TOWN) {
            return new ArrayList<>();
        }
        shop(); // fills the board together with the shops
        final List<HexQuest> offers = questOffers.get(tile().key());
        return offers == null ? new ArrayList<>() : offers;
    }

    /** New tasks for a town: named enemies camping on ordinary fields a few steps away. */
    private List<HexQuest> newQuests(final HexTile town) {
        final List<HexQuest> result = new ArrayList<>();
        final Random rnd = random();
        final List<HexTile> fields = new ArrayList<>();
        for (final HexTile t : map.tiles.values()) {
            final int far = HexMap.distance(t.q, t.r, town.q, town.r);
            if (t.poi == HexPoi.NONE && t.enemy == null && far >= 2 && far <= 4 && questAt(t.q, t.r) == null && !isOffered(t)) {
                fields.add(t);
            }
        }
        fields.sort((a, b) -> a.key().compareTo(b.key())); // a stable order, so seeds are reproducible
        final java.util.Set<String> names = new java.util.HashSet<>();
        for (final HexQuest active : quests) {
            names.add(active.enemyName);
        }
        int guard = 50;
        while (result.size() < QUESTS_PER_TOWN && !fields.isEmpty() && guard-- > 0) {
            final HexTile t = fields.remove(rnd.nextInt(fields.size()));
            final HexQuest quest = HexContent.get().questEnemy(t.color, rnd, cycle);
            if (quest == null || !names.add(quest.enemyName)) {
                continue;
            }
            quest.id = nextQuestId++;
            quest.q = t.q;
            quest.r = t.r;
            quest.town = town.name;
            quest.gold += 10 * HexMap.distance(t.q, t.r, town.q, town.r);
            // now and then an archenemy: alone, with a deck of schemes, and a bigger bounty (one per board)
            if (result.stream().noneMatch(o -> o.archenemy) && rnd.nextInt(ARCHENEMY_ODDS) == 0) {
                quest.archenemy = true;
                quest.gold = quest.gold * ARCHENEMY_BOUNTY_PERCENT / 100;
            }
            result.add(quest);
        }
        return result;
    }

    private boolean isOffered(final HexTile t) {
        for (final List<HexQuest> offers : questOffers.values()) {
            for (final HexQuest quest : offers) {
                if (quest.q == t.q && quest.r == t.r) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The party takes on a task from the board of the town it is in. */
    public boolean acceptQuest(final int id) {
        if (!inTown() || quests.size() >= MAX_ACTIVE_QUESTS) {
            return false;
        }
        final List<HexQuest> offers = questOffers();
        for (final HexQuest quest : offers) {
            if (quest.id == id) {
                offers.remove(quest);
                quests.add(quest);
                final HexTile camp = map.get(quest.q, quest.r);
                if (camp != null) {
                    camp.enemy = null; // the wanted enemy has driven off whoever roamed there
                }
                log(msg("lblHexJournalQuestTaken", quest.enemyName));
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ fights

    /**
     * Shared life of the party at the start of a fight: the base life, ten more for every head
     * after the first, and what the relics of all heads add.
     */
    public int fightLife() {
        int life = teamLife + LIFE_PER_EXTRA_HEAD * Math.max(0, players.size() - 1) + boostLife;
        for (final HexPlayer p : players) {
            life += HexPerk.TEAM_LIFE_PER_STACK * HexPerk.TEAM_LIFE.count(p);
            for (final String name : p.relics) {
                final HexRelic relic = HexContent.get().getRelic(name);
                life += relic == null ? 0 : relic.life;
            }
        }
        return Math.max(1, life);
    }

    /** The number of heads an enemy brings against the party as it is now. */
    public int enemyHeads() {
        return ENEMY_HEADS[Math.max(1, Math.min(ENEMY_HEADS.length, players.size())) - 1];
    }

    /** The heads of this fight's enemy: an archenemy fights alone, every other enemy with enemyHeads(). */
    public int enemyHeads(final HexEncounter enc) {
        return enc != null && enc.archenemy ? 1 : enemyHeads();
    }

    /**
     * Shared life of the enemy side of a fight: the life of the enemy, ten more for every
     * follower, what the relics of the party do to it, and a doppelganger's copies of their relics.
     */
    public int enemyLife(final HexEncounter enc) {
        // the level scales the enemy's own life; the bonuses below are the same on every level
        int life = Math.max(1, (int) Math.round(enc.life * difficulty().enemyLifePercent / 100.0)) + ENEMY_EXTRA_LIFE[Math.max(1, Math.min(ENEMY_EXTRA_LIFE.length, players.size())) - 1] + boostEnemyLife + cycleLife();
        if (enc.archenemy && !enc.secretBoss) {
            life += ARCHENEMY_LIFE_PER_MISSING_HEAD * (enemyHeads() - 1); // alone instead of with heads (Arzakon keeps his own)
        }
        if (enc.siege) {
            life += SIEGE_LIFE_PER_HEAD * players.size(); // a besieger is tougher than a wanted enemy
        }
        if (enc.isGuardian()) {
            life += DUNGEON_GUARDIAN_LIFE_PER_HEAD * players.size(); // and so is a dungeon's boss
        }
        final HexDungeon dungeon = dungeonOf(enc);
        if (dungeon != null) {
            life -= DUNGEON_WEAKEN_LIFE * dungeon.buffCount("WEAKEN"); // a shrine weakened the dungeon's enemies
        }
        final HexBiomeRule biome = HexBiomeRule.forFight(this, enc);
        if (biome != null) {
            life += biome.enemyLife; // New Game Plus: the wastes
        }
        for (final HexPlayer p : players) {
            for (final String name : p.relics) {
                final HexRelic relic = HexContent.get().getRelic(name);
                life += relic == null ? 0 : relic.enemyLife;
            }
        }
        for (final HexRelic relic : mirroredRelics(enc)) {
            life += relic.life; // a doppelganger's heads wear the relics of the heads they mirror
        }
        // escalation: its life affixes, and the life of the relics its relic affix gave it
        life += HexThreat.sum(affixes(enc), HexThreat.Category.LIFE, o -> o.life);
        for (final String name : enc.threatRelics) {
            final HexRelic relic = HexContent.get().getRelic(name);
            life += relic == null ? 0 : relic.life;
        }
        return Math.max(1, life);
    }

    /**
     * Moves one copy of a card between the deck and the sideboard of a head; a deck may not
     * fall below the minimum size. Whether a fight is running is for the caller to check.
     */
    /** The deck of the head's with the most cards that is big enough for a fight, other than the one played; -1 if none. */
    public int bestFightDeck(final HexPlayer p) {
        int best = -1;
        for (int i = 0; i < p.deckCount(); i++) {
            if (i != p.activeDeckIndex() && p.deckSize(i) >= MIN_DECK_SIZE && (best < 0 || p.deckSize(i) > p.deckSize(best))) {
                best = i;
            }
        }
        return best;
    }

    /**
     * May the deck played lose a card? Always while it has more than the minimum; below that only if the head has
     * another deck big enough to fight with (a new deck is built up from nothing).
     */
    public boolean mayShrinkDeck(final HexPlayer p) {
        return p.deck.size() > MIN_DECK_SIZE || bestFightDeck(p) >= 0;
    }

    /**
     * Before a fight: a head whose deck has too few cards fights with its biggest deck that has enough; should it have
     * none, its deck is filled up with basic lands (as for a deck that lost cards).
     */
    public void readyDecksForFight() {
        for (final HexPlayer p : players) {
            if (p.deck.size() >= MIN_DECK_SIZE) {
                continue;
            }
            final int best = bestFightDeck(p);
            if (best >= 0) {
                final String small = p.deckName(p.activeDeckIndex());
                selectDeck(p.name, best);
                log(msg("lblHexJournalDeckTooSmall", p.name, small == null ? msg("lblHexDeckMain") : small, p.deckName(best) == null
                        ? msg("lblHexDeckMain") : p.deckName(best)));
            } else {
                final String basic = basicLandFor(p.deck);
                while (p.deck.size() < MIN_DECK_SIZE) {
                    p.sideboard.remove(basic); // the sideboard's own copies first, else new ones
                    p.deck.add(basic);
                }
            }
        }
    }

    public boolean moveCard(final String playerName, final String card, final boolean toSideboard) {
        final HexPlayer p = player(playerName);
        if (p == null || deckLocked()) {
            return false;
        }
        if (toSideboard) {
            if (!mayShrinkDeck(p) || !p.deck.remove(card)) {
                return false;
            }
            p.sideboard.add(card);
        } else {
            if (!p.sideboard.remove(card)) {
                return false;
            }
            p.deck.add(card);
        }
        return true;
    }

    // ------------------------------------------------------------------ several decks

    /** The most decks a head may have, and the longest name of one. */
    public static final int MAX_DECKS = 12;
    public static final int DECK_NAME_MAX = 32;

    private static String deckNameOf(final String name) {
        if (name == null) {
            return null;
        }
        final String trimmed = name.replaceAll("\\s+", " ").trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > DECK_NAME_MAX ? trimmed.substring(0, DECK_NAME_MAX).trim() : trimmed;
    }

    /**
     * A head plays another of its decks: the deck it played keeps its list, and the new one takes its cards from all
     * the head owns (deck and sideboard); what the head no longer owns is left out, and a deck below the minimum size
     * is filled up with basic lands. The rest goes to the sideboard. Allowed in a dungeon too (the cards themselves
     * do not change hands there); whether a fight is running is for the caller to check.
     */
    public boolean selectDeck(final String playerName, final int index) {
        final HexPlayer p = player(playerName);
        if (p == null) {
            return false;
        }
        p.ensureDecks();
        if (index < 0 || index >= p.decks.size()) {
            return false;
        }
        if (index == p.activeDeck) {
            return true;
        }
        final List<String> pool = p.ownedCards();
        p.decks.get(p.activeDeck).cards = new ArrayList<>(p.deck);
        final List<String> next = new ArrayList<>();
        for (final String card : p.decks.get(index).cards) {
            if (pool.remove(card)) {
                next.add(card);
            }
        }
        p.deck = next;
        p.sideboard = pool;
        p.decks.get(index).cards = new ArrayList<>();
        p.activeDeck = index;
        return true;
    }

    /** The basic land a deck has most of; else the one of its most common colour; else the colourless one. */
    private static String basicLandFor(final List<String> cards) {
        final HexContent content = HexContent.get();
        final java.util.Map<String, Integer> basics = new java.util.HashMap<>();
        final byte[] bits = { forge.card.MagicColor.WHITE, forge.card.MagicColor.BLUE, forge.card.MagicColor.BLACK,
                forge.card.MagicColor.RED, forge.card.MagicColor.GREEN }; // in the order of HexColor.COLORS
        final int[] colors = new int[HexColor.COLORS.length];
        for (final String card : cards) {
            if (content.isBasicLand(card)) {
                basics.merge(card, 1, Integer::sum);
            }
            final forge.item.PaperCard pc = content.getCard(card);
            if (pc != null) {
                for (int i = 0; i < colors.length; i++) {
                    if (pc.getRules().getColor().hasAnyColor(bits[i])) {
                        colors[i]++;
                    }
                }
            }
        }
        String best = null;
        for (final java.util.Map.Entry<String, Integer> e : basics.entrySet()) {
            if (best == null || e.getValue() > basics.get(best)) {
                best = e.getKey();
            }
        }
        if (best != null) {
            return best;
        }
        int top = -1;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] > 0 && (top < 0 || colors[i] > colors[top])) {
                top = i;
            }
        }
        return top < 0 ? HexColor.COLORLESS.getBasicLand() : HexColor.COLORS[top].getBasicLand();
    }

    /**
     * A head makes a new deck, a copy of the one it plays, and plays it from now on (so it can change it at once).
     * Nothing changes hands, so a dungeon allows it too.
     */
    public boolean newDeck(final String playerName, final String name) {
        final HexPlayer p = player(playerName);
        final String clean = deckNameOf(name);
        if (p == null || clean == null) {
            return false;
        }
        p.ensureDecks();
        if (p.decks.size() >= MAX_DECKS) {
            return false;
        }
        p.decks.get(p.activeDeck).cards = new ArrayList<>(p.deck);
        p.decks.add(new HexDeck(clean));
        p.activeDeck = p.decks.size() - 1;
        p.sideboard.addAll(p.deck); // the new deck starts empty: it is built from the sideboard
        p.deck = new ArrayList<>();
        return true;
    }

    public boolean renameDeck(final String playerName, final int index, final String name) {
        final HexPlayer p = player(playerName);
        final String clean = deckNameOf(name);
        if (p == null || clean == null) {
            return false;
        }
        p.ensureDecks();
        if (index < 0 || index >= p.decks.size()) {
            return false;
        }
        p.decks.get(index).name = clean;
        return true;
    }

    /** A head throws a deck away (never its last one); its cards stay where they are. The deck played: the first other. */
    public boolean deleteDeck(final String playerName, final int index) {
        final HexPlayer p = player(playerName);
        if (p == null) {
            return false;
        }
        p.ensureDecks();
        if (p.decks.size() <= 1 || index < 0 || index >= p.decks.size()) {
            return false;
        }
        if (index == p.activeDeck && !selectDeck(playerName, index == 0 ? 1 : 0)) {
            return false;
        }
        p.decks.remove(index);
        if (p.activeDeck > index) {
            p.activeDeck--;
        }
        return true;
    }

    public boolean buyBasicLand(final String playerName, final HexColor color) {
        final HexPlayer p = player(playerName);
        final int price = townPrice(BASIC_LAND_PRICE);
        if (!inTown() || p == null || p.gold < price) {
            return false;
        }
        spend(p, price);
        p.deck.add(color.getBasicLand());
        return true;
    }

    /** Sells one copy of a card of the deck; a deck may not fall below the minimum size. */
    public boolean sell(final String playerName, final String card) {
        return sell(playerName, card, false);
    }

    /** Sells one copy of a card of the deck or the sideboard; a deck may not fall below the minimum size. */
    public boolean sell(final String playerName, final String card, final boolean fromSideboard) {
        final HexPlayer p = player(playerName);
        if (!inTown() || p == null) {
            return false;
        }
        if (fromSideboard ? !p.sideboard.remove(card) : p.deck.size() <= MIN_DECK_SIZE || !p.deck.remove(card)) {
            return false;
        }
        final int back = boughtHere(p, card);
        if (back >= 0) {
            // bought during this visit: the price paid comes back, and the card goes back on the shelf
            final int paid = p.boughtPaid.remove(back);
            final HexShopOffer offer = p.bought.remove(back);
            earn(p, paid);
            tally(p, s -> s.cardsBought--);
            shop().add(offer);
            log(msg("lblHexJournalSoldBack", p.name, card, String.valueOf(paid)));
            return true;
        }
        final int price = sellPriceFor(p, card);
        earn(p, price);
        tally(p, s -> s.cardsSold++);
        log(msg("lblHexJournalSold", p.name, card, String.valueOf(price)));
        return true;
    }

    /** Marks a card of the head's sideboard for sale (all its copies there), or takes the mark away. */
    public boolean markForSale(final String playerName, final String card, final boolean mark) {
        final HexPlayer p = player(playerName);
        if (p == null || card == null) {
            return false;
        }
        if (!mark) {
            return p.forSale.remove(card);
        }
        if (!p.sideboard.contains(card) || p.forSale.contains(card)) {
            return false;
        }
        p.forSale.add(card);
        return true;
    }

    /** The cards the head marked for sale that are still in its sideboard (a card moved to the deck keeps no mark). */
    public List<String> markedForSale(final HexPlayer p) {
        p.forSale.removeIf(card -> !p.sideboard.contains(card));
        return p.forSale;
    }

    /** What selling the marked cards brings the head: every copy in its sideboard. */
    public int markedSaleValue(final HexPlayer p) {
        int gold = 0;
        for (final String card : markedForSale(p)) {
            gold += sellBackPrice(p, card) * java.util.Collections.frequency(p.sideboard, card);
        }
        return gold;
    }

    /** Sells every copy in the sideboard of each card the head marked for sale; the marks are gone. Returns the gold it brought. */
    public int sellMarked(final String playerName) {
        final HexPlayer p = player(playerName);
        if (!inTown() || p == null) {
            return 0;
        }
        final int before = p.gold;
        for (final String card : new ArrayList<>(markedForSale(p))) {
            final int copies = java.util.Collections.frequency(p.sideboard, card);
            for (int i = 0; i < copies; i++) {
                sell(playerName, card, true);
            }
        }
        p.forSale.clear();
        return p.gold - before;
    }

    /** Where a card the head bought during this visit of the town is in its purchases (the last copy), or -1. */
    private int boughtHere(final HexPlayer p, final String card) {
        if (!inTown() || steps != p.boughtStep || !tile().key().equals(p.boughtTown)) {
            return -1;
        }
        for (int i = p.bought.size() - 1; i >= 0; i--) {
            if (p.bought.get(i).card.equals(card)) {
                return i;
            }
        }
        return -1;
    }

    /** Did the head buy this card during this visit of the town (so it is sold back at what it cost)? */
    public boolean isBoughtHere(final HexPlayer p, final String card) {
        return boughtHere(p, card) >= 0;
    }

    /** What selling the card brings the head: what it paid if it bought it during this visit, else the usual. */
    public int sellBackPrice(final HexPlayer p, final String card) {
        final int i = boughtHere(p, card);
        return i >= 0 ? p.boughtPaid.get(i) : sellPriceFor(p, card);
    }
}
