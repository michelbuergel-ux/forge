package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import forge.StaticData;
import forge.gamemodes.hexcrawl.HexThreat.Option;

/**
 * Escalation: the emblems of the affixes (see {@link HexThreat}), written as card scripts from the numbers of
 * threat.json and added to the card database with the campaign's other cards (HexCustomCards). Each works from the
 * enemy's command zone; its text follows the Oracle wording of the real cards that do the same (Wondrous Crucible,
 * Amulet of Safekeeping, Grand Arbiter Augustin IV, Ghoulraiser...). Options with the same numbers share a card.
 */
public final class HexThreatCards {
    /** Every card name starts with this. */
    public static final String PREFIX = "Threat: ";

    private HexThreatCards() { }

    /** Adds the emblems to the card database (called by HexCustomCards.loadOnce, once per database). */
    static void register(final StaticData data) {
        for (final Map.Entry<String, List<String>> e : scripts().entrySet()) {
            HexCustomCards.register(e.getValue(), "hex_threat_" + e.getKey().substring(PREFIX.length())
                    .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), data);
        }
    }

    /** The script of every emblem, by card name. */
    public static Map<String, List<String>> scripts() {
        final Map<String, List<String>> result = new LinkedHashMap<>();
        for (final Option o : HexThreat.get().options()) {
            if (o.isEmblem()) {
                result.putIfAbsent(cardName(o), script(o));
            }
        }
        return result;
    }

    /** The name of an option's emblem card, or null if it brings none. */
    public static String cardName(final Option o) {
        if (o == null || !o.isEmblem()) {
            return null;
        }
        switch (o.category) {
            case PERMANENT_WARD: return PREFIX + "Warded Permanents (" + costName(o.mana, o.life) + ")";
            case PLAYER_WARD: return PREFIX + "Warded Lord (" + costName(o.mana, o.life) + ")";
            case ANTHEM: return PREFIX + "Anthem +" + o.power + " +" + o.toughness;
            case TOKEN: return PREFIX + "Horrors " + o.power + "-" + o.toughness + (o.keywords.isEmpty() ? "" : " " + String.join(" ", o.keywords));
            case EXTRA_CARDS: return PREFIX + "Insight " + o.draws;
            case KEYWORDS: return PREFIX + String.join(" and ", o.keywords);
            case PARTY_TAX: return PREFIX + "Toll " + o.mana + (o.noncreature ? " (Noncreature)" : "");
            case DRAIN: return PREFIX + "Drain " + o.life;
            case GROWTH: return PREFIX + "Growth " + (o.each ? "(Each Creature)" : String.valueOf(o.counters));
            case RECURSION: return PREFIX + "Recursion (" + (o.battlefield ? "Battlefield" : "Hand") + ")";
            default: return null;
        }
    }

    /** The token script an option's emblem creates (res/tokenscripts), e.g. c_2_2_horror_flying. */
    public static String tokenScript(final Option o) {
        final StringBuilder sb = new StringBuilder("c_").append(o.power).append('_').append(o.toughness).append("_horror");
        for (final String keyword : o.keywords) {
            sb.append('_').append(keyword.toLowerCase(Locale.ROOT).replace(" ", ""));
        }
        return sb.toString();
    }

    /** The emblem's rules text: what its card says. */
    public static String text(final Option o) {
        switch (o.category) {
            case PERMANENT_WARD:
                return o.life == 0 ? "Permanents you control have ward {" + o.mana + "}."
                        : "Permanents you control have \"Ward—" + (o.mana > 0 ? "{" + o.mana + "}, " : "") + "Pay " + o.life + " life.\"";
            case PLAYER_WARD:
                return "Whenever you become the target of a spell or ability an opponent controls, counter that spell or ability unless its controller pays "
                        + (o.mana > 0 && o.life > 0 ? "{" + o.mana + "} and " + o.life + " life"
                                : o.mana > 0 ? "{" + o.mana + "}" : o.life + " life") + ".";
            case ANTHEM:
                return "Creatures you control get +" + o.power + "/+" + o.toughness + ".";
            case TOKEN:
                return "At the beginning of your upkeep, create a " + o.power + "/" + o.toughness + " colorless Horror creature token"
                        + (o.keywords.isEmpty() ? "" : " with " + keywordList(o.keywords)) + ".";
            case EXTRA_CARDS:
                return "At the beginning of your draw step, draw " + (o.draws == 1 ? "an additional card" : number(o.draws) + " additional cards") + ".";
            case KEYWORDS:
                return "Creatures you control have " + keywordList(o.keywords) + ".";
            case PARTY_TAX:
                return (o.noncreature ? "Noncreature spells" : "Spells") + " your opponents cast cost {" + o.mana + "} more to cast.";
            case DRAIN:
                return "At the beginning of your upkeep, target opponent loses " + o.life + " life and you gain " + o.life + " life.";
            case GROWTH:
                return "At the beginning of combat on your turn, put " + (o.each ? "a +1/+1 counter on each creature you control"
                        : (o.counters == 1 ? "a +1/+1 counter" : number(o.counters) + " +1/+1 counters") + " on target creature you control") + ".";
            case RECURSION:
                return "At the beginning of your end step, return a creature card at random from your graveyard "
                        + (o.battlefield ? "to the battlefield" : "to your hand") + ".";
            default:
                return "";
        }
    }

    /** The card script of an option's emblem. */
    public static List<String> script(final Option o) {
        final String text = text(o);
        final List<String> lines = new ArrayList<>();
        lines.add("Name:" + cardName(o));
        lines.add("ManaCost:no cost");
        lines.add("Types:Enchantment");
        switch (o.category) {
            case PERMANENT_WARD:
                lines.add("S:Mode$ Continuous | EffectZone$ Command | Affected$ Permanent.YouCtrl | AddKeyword$ Ward:" + cost(o.mana, o.life)
                        + " | Description$ " + text);
                break;
            case PLAYER_WARD:
                lines.add("T:Mode$ BecomesTarget | ValidSource$ SpellAbility.OppCtrl | ValidTarget$ You | TriggerZones$ Command"
                        + " | Execute$ TrigCounter | TriggerDescription$ " + text);
                lines.add("SVar:TrigCounter:DB$ Counter | Defined$ TriggeredSourceSA | UnlessCost$ " + cost(o.mana, o.life)
                        + " | UnlessPayer$ TriggeredSourceSAController");
                break;
            case ANTHEM:
                lines.add("S:Mode$ Continuous | EffectZone$ Command | AffectedZone$ Battlefield | Affected$ Creature.YouCtrl | AddPower$ " + o.power
                        + (o.toughness != 0 ? " | AddToughness$ " + o.toughness : "") + " | Description$ " + text);
                break;
            case TOKEN:
                lines.add("T:Mode$ Phase | Phase$ Upkeep | ValidPlayer$ You | TriggerZones$ Command | Execute$ TrigToken | TriggerDescription$ " + text);
                lines.add("SVar:TrigToken:DB$ Token | TokenScript$ " + tokenScript(o) + " | TokenOwner$ You");
                break;
            case EXTRA_CARDS:
                lines.add("T:Mode$ Phase | Phase$ Draw | ValidPlayer$ You | TriggerZones$ Command | Execute$ TrigDraw | TriggerDescription$ " + text);
                lines.add("SVar:TrigDraw:DB$ Draw | NumCards$ " + o.draws);
                break;
            case KEYWORDS:
                lines.add("S:Mode$ Continuous | EffectZone$ Command | AffectedZone$ Battlefield | Affected$ Creature.YouCtrl | AddKeyword$ "
                        + String.join(" & ", o.keywords) + " | Description$ " + text);
                break;
            case PARTY_TAX:
                lines.add("S:Mode$ RaiseCost | EffectZone$ Command" + (o.noncreature ? " | ValidCard$ Card.nonCreature" : "")
                        + " | Activator$ Opponent | Type$ Spell | Amount$ " + o.mana + " | Description$ " + text);
                break;
            case DRAIN:
                lines.add("T:Mode$ Phase | Phase$ Upkeep | ValidPlayer$ You | TriggerZones$ Command | Execute$ TrigDrain | TriggerDescription$ " + text);
                lines.add("SVar:TrigDrain:DB$ LoseLife | ValidTgts$ Opponent | LifeAmount$ " + o.life + " | SubAbility$ DBGainLife");
                lines.add("SVar:DBGainLife:DB$ GainLife | Defined$ You | LifeAmount$ " + o.life);
                break;
            case GROWTH:
                lines.add("T:Mode$ Phase | Phase$ BeginCombat | ValidPlayer$ You | TriggerZones$ Command | Execute$ TrigPutCounter | TriggerDescription$ " + text);
                lines.add(o.each ? "SVar:TrigPutCounter:DB$ PutCounterAll | ValidCards$ Creature.YouCtrl | CounterType$ P1P1 | CounterNum$ " + o.counters
                        : "SVar:TrigPutCounter:DB$ PutCounter | ValidTgts$ Creature.YouCtrl | TgtPrompt$ Select target creature you control"
                                + " | CounterType$ P1P1 | CounterNum$ " + o.counters);
                break;
            case RECURSION:
                lines.add("T:Mode$ Phase | Phase$ End of Turn | ValidPlayer$ You | TriggerZones$ Command | Execute$ TrigReturn | TriggerDescription$ " + text);
                lines.add("SVar:TrigReturn:DB$ ChangeZone | ChangeType$ Creature.YouOwn | Origin$ Graveyard | Destination$ "
                        + (o.battlefield ? "Battlefield" : "Hand") + " | Hidden$ True | AtRandom$ True");
                break;
            default:
                break;
        }
        lines.add("Oracle:" + text);
        return lines;
    }

    /** A ward or unless cost in script syntax: 2, 2 PayLife<1>, PayLife<4>. */
    private static String cost(final int mana, final int life) {
        if (life <= 0) {
            return String.valueOf(mana);
        }
        return (mana > 0 ? mana + " " : "") + "PayLife<" + life + ">";
    }

    private static String costName(final int mana, final int life) {
        if (life <= 0) {
            return String.valueOf(mana);
        }
        return (mana > 0 ? mana + " + " : "") + life + " Life";
    }

    /** Keywords as rules text: "flying", "flying and trample", "first strike". */
    private static String keywordList(final List<String> keywords) {
        final List<String> lower = new ArrayList<>();
        for (final String k : keywords) {
            lower.add(k.toLowerCase(Locale.ROOT));
        }
        return String.join(" and ", lower);
    }

    private static String number(final int n) {
        final String[] words = { "zero", "one", "two", "three", "four", "five" };
        return n >= 0 && n < words.length ? words[n] : String.valueOf(n);
    }

    /** Does an option's category go on this enemy head (1 = the first)? */
    static boolean onHead(final Option o, final int head) {
        return head <= 1 || o.category.everyHead();
    }
}
