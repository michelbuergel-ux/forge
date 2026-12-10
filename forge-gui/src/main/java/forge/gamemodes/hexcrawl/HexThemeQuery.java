package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The search of a head's own shop theme (see {@link HexTheme#custom}) as the theme workshop builds it: a list of
 * conditions ("the type line has Goblin", "the mana value is at most 3", ...), of which a card must match all or any.
 * It is written as the deck editor's search ({@link #toQuery()}), and such a search is read back into conditions if it
 * is one the workshop could have written ({@link #parse}); any other search is edited as text.
 */
public final class HexThemeQuery {

    /** What a condition looks at, and the key of the search it is written with. */
    public enum Kind {
        TYPE("t", false), TEXT("o", false), NAME("name", false), KEYWORD("kw", false),
        MANA_VALUE("mv", true), POWER("pow", true), TOUGHNESS("tou", true);

        public final String key;
        /** Compares a number (with an {@link Op}), else looks for a text. */
        public final boolean numeric;

        Kind(final String key0, final boolean numeric0) {
            key = key0;
            numeric = numeric0;
        }

        public String labelKey() {
            return "lblHexQueryKind_" + name();
        }
    }

    /** How a number is compared. */
    public enum Op {
        AT_MOST("<=", "≤"), EXACTLY("=", "="), AT_LEAST(">=", "≥");

        public final String symbol;
        /** As the workshop shows it. */
        public final String shown;

        Op(final String symbol0, final String shown0) {
            symbol = symbol0;
            shown = shown0;
        }

        @Override
        public String toString() {
            return shown;
        }
    }

    /** One condition: what it looks at, how a number is compared, the value, and whether a card must not match it. */
    public static final class Condition {
        public Kind kind;
        public Op op = Op.AT_MOST;
        public String value;
        public boolean exclude;

        public Condition(final Kind kind0, final Op op0, final String value0, final boolean exclude0) {
            kind = kind0;
            op = op0 == null ? Op.AT_MOST : op0;
            value = value0;
            exclude = exclude0;
        }

        /** The value as it can be searched for: trimmed, without quotes; a number for a numeric kind (else empty). */
        public String cleanValue() {
            final String v = value == null ? "" : value.replace("\"", "").replace("\\", "").replaceAll("\\s+", " ").trim();
            if (kind.numeric) {
                return v.matches("\\d{1,2}") ? String.valueOf(Integer.parseInt(v)) : "";
            }
            return v;
        }

        /** Says nothing yet: no value (or, for a number, none that is one). */
        public boolean isEmpty() {
            return cleanValue().isEmpty();
        }

        /** The condition as a term of the search, e.g. t:goblin, -o:"draw a card", mv<=3; null if it is empty. */
        public String toTerm() {
            final String v = cleanValue();
            if (v.isEmpty()) {
                return null;
            }
            final String lower = v.toLowerCase(Locale.ROOT);
            final String term = kind.numeric ? kind.key + op.symbol + v : kind.key + ":" + (PLAIN.matcher(lower).matches() ? lower : "\"" + lower + "\"");
            return exclude ? "-" + term : term;
        }
    }

    /** A value written without quotes: letters (any language), digits and a few signs; anything else is quoted. */
    private static final Pattern PLAIN = Pattern.compile("[\\p{L}\\p{N}'+/.]+");
    /** A term of a search the workshop could have written. */
    private static final Pattern TERM = Pattern.compile(
            "(-)?(t|type|o|oracle|name|kw|keyword|mv|manavalue|pow|power|tou|toughness)(<=|>=|:|=|<|>)(\"[^\"]*\"|[^\"\\s()|]+)",
            Pattern.CASE_INSENSITIVE);

    /** The keywords the workshop offers to pick from. */
    public static final List<String> KEYWORDS = Collections.unmodifiableList(Arrays.asList(
            "Flying", "First Strike", "Double Strike", "Deathtouch", "Lifelink", "Trample", "Haste", "Vigilance", "Menace",
            "Reach", "Hexproof", "Indestructible", "Ward", "Flash", "Defender", "Prowess", "Infect", "Toxic", "Wither",
            "Flanking", "Bushido", "Exalted", "Undying", "Persist", "Flashback", "Cycling", "Kicker", "Convoke", "Delve",
            "Cascade", "Storm", "Affinity", "Madness", "Morph", "Ninjutsu", "Evoke", "Suspend", "Unearth", "Escape",
            "Embalm", "Eternalize", "Dash", "Blitz", "Mutate", "Equip", "Crew", "Riot", "Afterlife", "Partner"));

    /** All the conditions must match ("and"), else any of them ("or"). */
    public boolean any;
    public final List<Condition> conditions = new ArrayList<>();

    public HexThemeQuery() { }

    public HexThemeQuery(final boolean any0, final Condition... conditions0) {
        any = any0;
        conditions.addAll(Arrays.asList(conditions0));
    }

    /** The search the conditions make: their terms, joined by spaces (all) or "or" (any); empty conditions left out. */
    public String toQuery() {
        final List<String> terms = new ArrayList<>();
        for (final Condition c : conditions) {
            final String term = c.toTerm();
            if (term != null) {
                terms.add(term);
            }
        }
        return String.join(any ? " or " : " ", terms);
    }

    /**
     * The conditions of a search, if the workshop could have written it: terms of the kinds above, joined all by
     * spaces (or "and") or all by "or". Null for any other search (brackets, plain words, other keys, both joins).
     * An empty search makes no conditions.
     */
    public static HexThemeQuery parse(final String query) {
        final HexThemeQuery result = new HexThemeQuery();
        final String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return result;
        }
        final List<String> words = words(q);
        if (words == null) {
            return null;
        }
        Boolean any = null;
        boolean expectTerm = true;
        for (final String word : words) {
            final String w = word.toLowerCase(Locale.ROOT);
            if (!expectTerm && ("or".equals(w) || "and".equals(w))) {
                final boolean or = "or".equals(w);
                if (any != null && any != or) {
                    return null; // both joins: brackets would be needed to say which comes first
                }
                any = or;
                expectTerm = true;
                continue;
            }
            if (!expectTerm && any != null && any) {
                return null; // "a or b c": an "and" among "or"s
            }
            final Condition c = condition(word);
            if (c == null) {
                return null;
            }
            if (!expectTerm) {
                any = Boolean.FALSE; // joined by a space
            }
            result.conditions.add(c);
            expectTerm = false;
        }
        if (expectTerm) {
            return null; // ends with a join
        }
        result.any = any != null && any;
        return result;
    }

    /** The words of a search: split at spaces outside quotes; null if a quote is left open. */
    private static List<String> words(final String q) {
        final List<String> words = new ArrayList<>();
        final StringBuilder sb = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < q.length(); i++) {
            final char ch = q.charAt(i);
            if (ch == '"') {
                quoted = !quoted;
            }
            if (ch == ' ' && !quoted) {
                if (sb.length() > 0) {
                    words.add(sb.toString());
                    sb.setLength(0);
                }
            } else {
                sb.append(ch);
            }
        }
        if (quoted) {
            return null;
        }
        if (sb.length() > 0) {
            words.add(sb.toString());
        }
        return words;
    }

    /** One term as a condition, or null if it is not one the workshop writes. */
    private static Condition condition(final String word) {
        final Matcher m = TERM.matcher(word);
        if (!m.matches()) {
            return null;
        }
        final boolean exclude = m.group(1) != null;
        final Kind kind = kindOf(m.group(2).toLowerCase(Locale.ROOT));
        final String sign = m.group(3);
        String value = m.group(4);
        if (value.startsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        if (!kind.numeric) {
            return ":".equals(sign) || "=".equals(sign) ? new Condition(kind, null, value, exclude) : null;
        }
        if (!value.matches("\\d{1,2}")) {
            return null;
        }
        final int n = Integer.parseInt(value);
        switch (sign) {
            case "<=": return new Condition(kind, Op.AT_MOST, String.valueOf(n), exclude);
            case "<": return n > 0 ? new Condition(kind, Op.AT_MOST, String.valueOf(n - 1), exclude) : null;
            case ">=": return new Condition(kind, Op.AT_LEAST, String.valueOf(n), exclude);
            case ">": return new Condition(kind, Op.AT_LEAST, String.valueOf(n + 1), exclude);
            default: return new Condition(kind, Op.EXACTLY, String.valueOf(n), exclude);
        }
    }

    private static Kind kindOf(final String key) {
        switch (key) {
            case "t": case "type": return Kind.TYPE;
            case "o": case "oracle": return Kind.TEXT;
            case "name": return Kind.NAME;
            case "kw": case "keyword": return Kind.KEYWORD;
            case "mv": case "manavalue": return Kind.MANA_VALUE;
            case "pow": case "power": return Kind.POWER;
            default: return Kind.TOUGHNESS;
        }
    }
}
