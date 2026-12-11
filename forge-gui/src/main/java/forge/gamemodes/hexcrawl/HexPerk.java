package forge.gamemodes.hexcrawl;

import forge.util.Localizer;

/**
 * A small lasting bonus of one head, chosen every few won fights (see
 * {@link HexCampaign#PERK_EVERY_WINS}). Most of them can be taken more than once, up to a limit.
 */
public enum HexPerk {
    /** +2 life for the whole party in every fight. */
    TEAM_LIFE(5),
    /** One more card in the opening hand. */
    EXTRA_CARD(3),
    /** 10% off in the town shops. */
    DISCOUNT(6),
    /** +20% gold from fights and bounties. */
    GOLD_BONUS(5),
    /** Starts every fight with a basic land in play; only offered late (see {@link #fromWins}). */
    START_LAND(2, 30),
    /** The shops pay 50% more for cards sold. */
    SELL_BONUS(4),
    /** An emblem in every fight: creatures you control get +1/+0 (one emblem per time taken). */
    BATTLE_HYMN(2),
    /** An emblem in every fight: ward {1} for the head itself (one emblem per time taken). */
    WARDED_HYDRA(2),
    /** An emblem in every fight: the first spell the head casts each turn costs {1} less. */
    THRIFT(1),
    /** Escalation: an elite gives 50% more gold and a card more to choose from. */
    ELITE_HUNTER(2, 0, true),
    /** Escalation: the party has 1 life more per point of the enemy's threat (at most 10) in every fight. */
    IRON_WILL(1, 0, true),
    /** A card more to choose from after every won fight. */
    SCAVENGER(2),
    /** The party gets 2 life more back between two fights in a dungeon. */
    FIELD_MEDIC(3),
    /** 50% more gold from bounties. */
    BOUNTY_HUNTER(2),
    /** One more mulligan each fight costs no card (on top of the free first one of a team game). */
    FREE_MULLIGAN(2);

    public static final int TEAM_LIFE_PER_STACK = 2;
    public static final int DISCOUNT_PERCENT = 10;
    public static final int GOLD_BONUS_PERCENT = 20;
    public static final int SELL_BONUS_PERCENT = 50;
    public static final int ELITE_HUNTER_GOLD_PERCENT = 50;
    /** Iron Will: life per point of the enemy's threat, and the most it gives. */
    public static final int IRON_WILL_PER_THREAT = 1;
    public static final int IRON_WILL_MAX = 10;
    public static final int FIELD_MEDIC_LIFE = 2;
    public static final int BOUNTY_HUNTER_PERCENT = 50;

    /** How often a head can take it. */
    public final int maxStacks;
    /** It is offered only from this many won fights on (0: from the first perk). */
    public final int fromWins;
    /** It does something only with escalation (see HexCampaign#escalation), so it is offered only then. */
    public final boolean needsEscalation;

    HexPerk(final int maxStacks0) {
        this(maxStacks0, 0, false);
    }

    HexPerk(final int maxStacks0, final int fromWins0) {
        this(maxStacks0, fromWins0, false);
    }

    HexPerk(final int maxStacks0, final int fromWins0, final boolean needsEscalation0) {
        maxStacks = maxStacks0;
        fromWins = fromWins0;
        needsEscalation = needsEscalation0;
    }

    /** The emblem the perk puts into the head's command zone in every fight (res/hexcrawl/cards), or null. */
    public String emblem() {
        switch (this) {
            case BATTLE_HYMN: return "Perk: Battle Hymn";
            case WARDED_HYDRA: return "Perk: Warded Hydra";
            case THRIFT: return "Perk: Thrift";
            default: return null;
        }
    }

    /** How often the heads of the party have taken it together. */
    public int count(final java.util.List<HexPlayer> heads) {
        int n = 0;
        for (final HexPlayer p : heads) {
            n += count(p);
        }
        return n;
    }

    public String getLabel() {
        return Localizer.getInstance().getMessage("lblHexPerk_" + name());
    }

    public String getDescription() {
        return Localizer.getInstance().getMessage("lblHexPerkDesc_" + name());
    }

    /** How often the head has taken this perk. */
    public int count(final HexPlayer p) {
        int n = 0;
        if (p != null) {
            for (final String perk : p.perks) {
                if (name().equals(perk)) {
                    n++;
                }
            }
        }
        return n;
    }

    public static HexPerk of(final String name) {
        try {
            return name == null ? null : valueOf(name);
        } catch (final IllegalArgumentException e) {
            return null; // from a newer version
        }
    }
}
