package forge.gamemodes.hexcrawl;

/** An enemy the party has to fight. */
public class HexEncounter {
    public String enemyName;
    /** Deck file below the adventure "common" folder, e.g. decks/standard/bandit.dck. */
    public String deckPath;
    public int life;
    public boolean boss;
    /** Arzakon, the secret lord behind the archmages (a boss too; see {@link HexCampaign#arzakonWaits}). */
    public boolean secretBoss;
    public HexColor color;
    /** Gold each head may take as its reward. */
    public int gold;
    /** Field the fight is about. */
    public int q;
    public int r;
    /** The task this fight belongs to, or 0. */
    public int questId;
    /** Cards and tokens the enemy starts the fight with on the battlefield (its equipment). */
    public java.util.List<String> startCards = new java.util.ArrayList<>();
    /** Hunts the party: steps one field toward it after each of its steps (shown with a red ring). */
    public boolean roaming;
    /** A roaming enemy caught the party: the heads may look at their decks before the fight. */
    public boolean ambush;
    /** The enemy of an archenemy task: alone, with a deck of schemes it sets in motion every turn. */
    public boolean archenemy;
    /** A doppelganger: its heads fight with the decks of the party's heads (see HexCampaign#mirroredHeads). */
    public boolean doppelganger;
    /** The Collector, the Vault of the Lost's guardian: its deck holds some of the party's lost cards (see HexBattle). */
    public boolean collector;
    /** A boss's own words before the fight and after beating the party (Adventure data), or null. */
    public String intro;
    public String insult;
    /** Besieges a town: the party has to beat it to enter (see {@link HexTile#siege}). */
    public boolean siege;
    /** A siege that began during the cycle (after a won fight), not with the map. */
    public boolean lateSiege;
    /** A fight in a dungeon: {@link HexDungeon#GUARD} or {@link HexDungeon#BOSS}; 0 elsewhere. */
    public int dungeonStage;
    /** A fight in a dungeon: the room of the labyrinth it waits in. */
    public int roomX;
    public int roomY;
    /** Escalation: the affixes rolled for the enemy (HexThreat option ids); empty without escalation. */
    public java.util.List<String> affixes = new java.util.ArrayList<>();
    /** Escalation: the budget the affixes were rolled from (more gold, see HexCampaign#THREAT_GOLD_PERCENT). */
    public int threat;
    /** Escalation: a stronger enemy than the threat level (more affixes, a card more to choose from as its reward). */
    public boolean elite;
    /** Escalation: the relics its relic affix gave it, chosen when it was rolled. */
    public java.util.List<String> threatRelics = new java.util.ArrayList<>();
    /** Escalation: the creature its conjure affix puts onto the battlefield, chosen when it was rolled, or null. */
    public String conjured;

    /**
     * Bosses, the enemies of tasks, besiegers and the guardians of dungeons fight with copies of
     * themselves as their other heads (the same deck and equipment); every other enemy brings
     * followers of its colour.
     */
    public boolean headsAlike() {
        return boss || questId != 0 || siege || isGuardian();
    }

    /** The last enemy of a dungeon, which guards its chest. */
    public boolean isGuardian() {
        return dungeonStage == HexDungeon.BOSS;
    }
}
