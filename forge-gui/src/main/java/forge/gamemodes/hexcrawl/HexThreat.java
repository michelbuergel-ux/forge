package forge.gamemodes.hexcrawl;

import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import forge.localinstance.properties.ForgeConstants;

/**
 * Escalation: what the enemies get as the threat level grows (res/hexcrawl/threat.json). Every enemy of a campaign
 * with escalation has a budget, its threat (see {@link HexCampaign#threatLevel}), and spends it on affixes rolled at
 * random: an affix costs its tier, every affix after the first one more. An enemy has at most one affix of each
 * category (Life may come several times); an affix may bring a free one of a lower tier (its bonus).
 */
public final class HexThreat {
    public static final String THREAT_FILE = ForgeConstants.RES_DIR + "hexcrawl" + File.separator + "threat.json";
    /** The highest tier: a share of the budget beyond it becomes life. */
    public static final int MAX_TIER = 10;
    /** A bonus may bring a bonus, at most this deep. */
    public static final int BONUS_DEPTH = 3;

    public enum Category {
        /** An emblem: the enemy's permanents have ward. */
        PERMANENT_WARD,
        /** An emblem: the enemy has ward (a trigger, the engine knows no ward of players). */
        PLAYER_WARD,
        /** An emblem: the enemy's creatures get +X/+Y. */
        ANTHEM,
        /** An emblem: a creature token every upkeep. */
        TOKEN,
        /** Basic lands of the enemy's colour in play at the start. */
        LAND,
        /** Relics the enemy wears (chosen when it is rolled). */
        RELIC,
        /** More life. */
        LIFE,
        /** More cards in the opening hand, or an emblem: more cards every draw step. */
        EXTRA_CARDS,
        /** A creature of a mana value conjured onto the battlefield at the start (chosen when it is rolled). */
        CONJURE,
        /** An emblem: the enemy's creatures have keywords. */
        KEYWORDS,
        /** An emblem: the party's spells cost more. */
        PARTY_TAX,
        /** An emblem: the enemy drains life every upkeep. */
        DRAIN,
        /** An emblem: +1/+1 counters at the beginning of combat. */
        GROWTH,
        /** An emblem: a creature card back from the graveyard every end step. */
        RECURSION;

        /** Does every head of the enemy get it, not only the first? A tax, a drain or a token on every head would stack. */
        public boolean everyHead() {
            return this == PERMANENT_WARD || this == ANTHEM || this == KEYWORDS || this == GROWTH || this == LAND || this == EXTRA_CARDS;
        }
    }

    /** A free affix that comes with another one. */
    public static final class Bonus {
        public int tier;
        /** The categories it is rolled from (then also one the enemy has already), or null: any category the enemy has not. */
        public List<Category> categories;
    }

    /** One affix: what it does depends on its category, which of the numbers count too. */
    public static final class Option {
        /** Set when loaded: category, tier and number, e.g. TOKEN_3_2. */
        public String id;
        public Category category;
        public int tier;
        /** Ward or tax: the mana; ward, drain or life: the life. */
        public int mana;
        public int life;
        /** Anthem or token. */
        public int power;
        public int toughness;
        /** Token or keywords: the keywords (Forge's names). */
        public List<String> keywords = new ArrayList<>();
        /** Lands or relics. */
        public int count;
        /** Extra cards: in the opening hand, or every draw step. */
        public int cards;
        public int draws;
        /** Conjure: the mana value (the highest tier: this or more). */
        public int mv;
        /** Growth: the counters, on one target creature or on each creature. */
        public int counters;
        public boolean each;
        /** Tax: on noncreature spells only. */
        public boolean noncreature;
        /** Recursion: onto the battlefield, not into the hand. */
        public boolean battlefield;
        public Bonus bonus;
        /** In the file only: all options of that tier of the category again, with this entry's bonus. */
        int copyTier;

        /** Does it come as an emblem in the command zone (see HexThreatCards)? */
        public boolean isEmblem() {
            switch (category) {
                case LAND: case RELIC: case LIFE: case CONJURE:
                    return false;
                case EXTRA_CARDS:
                    return draws > 0;
                default:
                    return true;
            }
        }

        Option copy() {
            final Option o = new Option();
            o.category = category;
            o.tier = tier;
            o.mana = mana;
            o.life = life;
            o.power = power;
            o.toughness = toughness;
            o.keywords = new ArrayList<>(keywords);
            o.count = count;
            o.cards = cards;
            o.draws = draws;
            o.mv = mv;
            o.counters = counters;
            o.each = each;
            o.noncreature = noncreature;
            o.battlefield = battlefield;
            o.bonus = bonus;
            return o;
        }
    }

    private static final class FileData {
        List<Option> options;
    }

    private static HexThreat instance;

    private final Map<String, Option> byId = new LinkedHashMap<>();
    private final Map<Category, List<List<Option>>> byTier = new EnumMap<>(Category.class);
    /** What was wrong with the file (left out); for the tests. */
    private final List<String> problems = new ArrayList<>();

    public static synchronized HexThreat get() {
        if (instance == null) {
            instance = new HexThreat(readFile());
        }
        return instance;
    }

    private static List<Option> readFile() {
        final File f = new File(THREAT_FILE);
        if (!f.isFile()) {
            System.err.println("Hex Campaign: " + THREAT_FILE + " is missing; escalation has nothing to roll");
            return Collections.emptyList();
        }
        try (Reader reader = new FileReader(f, java.nio.charset.StandardCharsets.UTF_8)) {
            final FileData data = new com.google.gson.Gson().fromJson(reader, FileData.class);
            return data == null || data.options == null ? Collections.<Option>emptyList() : data.options;
        } catch (final Exception e) {
            System.err.println("Hex Campaign: could not read " + THREAT_FILE + ": " + e);
            return Collections.emptyList();
        }
    }

    HexThreat(final List<Option> raw) {
        for (final Category c : Category.values()) {
            final List<List<Option>> tiers = new ArrayList<>();
            for (int t = 0; t <= MAX_TIER; t++) {
                tiers.add(new ArrayList<>());
            }
            byTier.put(c, tiers);
        }
        final List<Option> copies = new ArrayList<>();
        for (final Option o : raw) {
            if (o == null || o.category == null || o.tier < 1 || o.tier > MAX_TIER) {
                problems.add("an option without a category or with a tier outside 1.." + MAX_TIER);
                continue;
            }
            if (o.keywords == null) {
                o.keywords = new ArrayList<>();
            }
            if (o.bonus != null && (o.bonus.tier < 1 || o.bonus.tier >= o.tier
                    || (o.bonus.categories != null && o.bonus.categories.contains(null)))) {
                problems.add(o.category + " " + o.tier + ": a bonus must be of a lower tier and name known categories");
                o.bonus = null;
            }
            if (o.copyTier > 0) {
                copies.add(o);
            } else {
                add(o);
            }
        }
        for (final Option c : copies) {
            final List<Option> of = byTier.get(c.category).get(Math.min(MAX_TIER, c.copyTier));
            if (of.isEmpty() || c.copyTier >= c.tier) {
                problems.add(c.category + " " + c.tier + ": copies tier " + c.copyTier + ", which has nothing");
            }
            for (final Option original : new ArrayList<>(of)) {
                final Option o = original.copy();
                o.tier = c.tier;
                o.bonus = c.bonus;
                add(o);
            }
        }
    }

    private void add(final Option o) {
        final List<Option> at = byTier.get(o.category).get(o.tier);
        o.id = o.category.name() + "_" + o.tier + "_" + (at.size() + 1);
        at.add(o);
        byId.put(o.id, o);
    }

    /** All options, in the order of the file. */
    public List<Option> options() {
        return new ArrayList<>(byId.values());
    }

    /** The option of an id, or null (from a newer or older file). */
    public Option option(final String id) {
        return id == null ? null : byId.get(id);
    }

    /** What was left out of the file. */
    public List<String> problems() {
        return Collections.unmodifiableList(problems);
    }

    public List<Option> optionsAt(final Category c, final int tier) {
        return tier < 1 || tier > MAX_TIER ? Collections.<Option>emptyList() : byTier.get(c).get(tier);
    }

    /**
     * The affixes of an enemy with this budget. The number of affixes is rolled first (an elite has at least two),
     * then what is left after their extra costs is shared among them, each a share of one tier at least; each takes a
     * category it has not yet. A share beyond the highest tier becomes life. Then the bonuses come.
     */
    public List<Option> roll(final int budget, final boolean elite, final Random rnd) {
        final List<Option> result = new ArrayList<>();
        if (budget <= 0 || byId.isEmpty()) {
            return result;
        }
        int minN = Math.max(1, (budget + MAX_TIER) / (MAX_TIER + 1)); // enough affixes that none needs more than the top tier
        final int maxN = Math.max(minN, Math.min((budget + 1) / 2, Math.max(4, budget / 4)));
        if (elite) {
            minN = Math.min(maxN, Math.max(minN, 2));
        }
        final int n = minN + rnd.nextInt(maxN - minN + 1);
        final int points = budget - (n - 1);
        final int[] shares = new int[n];
        java.util.Arrays.fill(shares, 1);
        for (int i = n; i < points; i++) {
            shares[rnd.nextInt(n)]++;
        }
        java.util.Arrays.sort(shares);
        final Set<Category> taken = EnumSet.noneOf(Category.class);
        final List<Integer> depth = new ArrayList<>();
        int extraLife = 0;
        for (int i = n - 1; i >= 0; i--) { // the biggest share chooses first
            final int tier = Math.min(MAX_TIER, shares[i]);
            extraLife += shares[i] - tier;
            final Option o = pick(tier, null, taken, rnd);
            if (o != null) {
                result.add(o);
                depth.add(0);
                taken.add(o.category);
            }
        }
        for (int i = 0; i < result.size(); i++) {
            final Option o = result.get(i);
            if (o.bonus != null && depth.get(i) < BONUS_DEPTH) {
                final Option extra = pick(o.bonus.tier, o.bonus.categories, taken, rnd);
                if (extra != null) {
                    result.add(extra);
                    depth.add(depth.get(i) + 1);
                    taken.add(extra.category);
                }
            }
        }
        while (extraLife > 0) {
            final int tier = Math.min(MAX_TIER, extraLife);
            final List<Option> life = optionsAt(Category.LIFE, tier);
            if (life.isEmpty()) {
                break;
            }
            result.add(life.get(0));
            extraLife -= tier;
        }
        return result;
    }

    /**
     * An option of this tier: from the categories named (a second one of them is allowed), or from any the enemy has
     * not yet. A named category without an option of the tier gives one of a lower tier; if nothing fits, life.
     */
    private Option pick(final int tier, final List<Category> named, final Set<Category> taken, final Random rnd) {
        for (int t = tier; t >= 1; t--) {
            final List<Category> candidates = new ArrayList<>();
            for (final Category c : named == null ? java.util.Arrays.asList(Category.values()) : named) {
                if (named == null && c != Category.LIFE && taken.contains(c)) {
                    continue;
                }
                if (!optionsAt(c, t).isEmpty()) {
                    candidates.add(c);
                }
            }
            if (!candidates.isEmpty()) {
                final List<Option> options = optionsAt(candidates.get(rnd.nextInt(candidates.size())), t);
                return options.get(rnd.nextInt(options.size()));
            }
            if (named == null) {
                break; // every free category lacks this tier: life instead (below)
            }
        }
        final List<Option> life = optionsAt(Category.LIFE, tier);
        return life.isEmpty() ? null : life.get(0);
    }

    /** The options of these ids that are known (an id of another version of the file is left out). */
    public List<Option> resolve(final List<String> ids) {
        final List<Option> result = new ArrayList<>();
        if (ids != null) {
            for (final String id : ids) {
                final Option o = option(id);
                if (o != null) {
                    result.add(o);
                }
            }
        }
        return result;
    }

    /** The sum over these affixes of a category's number (life, lands, cards...). */
    public static int sum(final List<Option> affixes, final Category c, final java.util.function.ToIntFunction<Option> number) {
        int total = 0;
        for (final Option o : affixes) {
            if (o.category == c) {
                total += number.applyAsInt(o);
            }
        }
        return total;
    }
}
