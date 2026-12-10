package forge.ai;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexTheme;
import forge.gamemodes.hexcrawl.HexThemeQuery;
import forge.gamemodes.hexcrawl.HexThemeQuery.Condition;
import forge.gamemodes.hexcrawl.HexThemeQuery.Kind;
import forge.gamemodes.hexcrawl.HexThemeQuery.Op;

/** The theme workshop's conditions: the search they write, and the searches read back into conditions. */
public class HexThemeQueryTest extends AITest {

    private static boolean fits(final String query, final String card) {
        return HexTheme.custom("Test", query).fits(HexContent.get().getCard(card).getRules());
    }

    @Test
    public void conditionsWriteTheSearch() {
        AssertJUnit.assertEquals("t:goblin mv<=3", new HexThemeQuery(false, new Condition(Kind.TYPE, null, " Goblin ", false),
                new Condition(Kind.MANA_VALUE, Op.AT_MOST, "3", false)).toQuery());
        AssertJUnit.assertEquals("t:goblin or o:\"create a goblin\"", new HexThemeQuery(true, new Condition(Kind.TYPE, null, "Goblin", false),
                new Condition(Kind.TEXT, null, "create a Goblin", false)).toQuery());
        AssertJUnit.assertEquals("kw:\"first strike\" -t:dragon pow>=4", new HexThemeQuery(false,
                new Condition(Kind.KEYWORD, null, "First Strike", false), new Condition(Kind.TYPE, null, "Dragon", true),
                new Condition(Kind.POWER, Op.AT_LEAST, "4", false)).toQuery());
        AssertJUnit.assertEquals("signs that would break the search are quoted, quotes dropped", "o:\"+1/+1 counter\" o:\"(sacrifice)\"",
                new HexThemeQuery(false, new Condition(Kind.TEXT, null, "+1/+1 \"counter\"", false),
                        new Condition(Kind.TEXT, null, "(sacrifice)", false)).toQuery());
        AssertJUnit.assertEquals("empty conditions and numbers that are none are left out", "tou=2",
                new HexThemeQuery(true, new Condition(Kind.TYPE, null, "  ", false), new Condition(Kind.MANA_VALUE, Op.AT_MOST, "three", false),
                        new Condition(Kind.TOUGHNESS, Op.EXACTLY, "2", false)).toQuery());
        AssertJUnit.assertEquals("", new HexThemeQuery().toQuery());
    }

    @Test
    public void theSearchTheyWriteFindsTheirCards() {
        final String cheapGoblins = new HexThemeQuery(false, new Condition(Kind.TYPE, null, "Goblin", false),
                new Condition(Kind.MANA_VALUE, Op.AT_MOST, "1", false)).toQuery();
        AssertJUnit.assertTrue(fits(cheapGoblins, "Goblin Guide"));
        AssertJUnit.assertFalse(fits(cheapGoblins, "Goblin Chieftain"));
        AssertJUnit.assertFalse(fits(cheapGoblins, "Llanowar Elves"));
        final String fliersNoDragons = new HexThemeQuery(false, new Condition(Kind.KEYWORD, null, "Flying", false),
                new Condition(Kind.TYPE, null, "Dragon", true)).toQuery();
        AssertJUnit.assertTrue(fits(fliersNoDragons, "Serra Angel"));
        AssertJUnit.assertFalse(fits(fliersNoDragons, "Shivan Dragon"));
        final String strikers = new HexThemeQuery(false, new Condition(Kind.KEYWORD, null, "First Strike", false)).toQuery();
        AssertJUnit.assertTrue(fits(strikers, "White Knight"));
        AssertJUnit.assertFalse(fits(strikers, "Serra Angel"));
        final String counters = new HexThemeQuery(true, new Condition(Kind.TEXT, null, "+1/+1 counter", false),
                new Condition(Kind.NAME, null, "Hardened", false)).toQuery();
        AssertJUnit.assertTrue(fits(counters, "Hardened Scales"));
        AssertJUnit.assertTrue(fits(counters, "Ajani's Pridemate"));
        AssertJUnit.assertFalse(fits(counters, "Shivan Dragon"));
        AssertJUnit.assertTrue(fits(new HexThemeQuery(false, new Condition(Kind.POWER, Op.AT_LEAST, "5", false)).toQuery(), "Shivan Dragon"));
    }

    @Test
    public void theSearchesItWritesAreReadBack() {
        final HexThemeQuery[] queries = {
            new HexThemeQuery(false, new Condition(Kind.TYPE, null, "goblin", false), new Condition(Kind.MANA_VALUE, Op.AT_MOST, "3", false)),
            new HexThemeQuery(true, new Condition(Kind.TEXT, null, "draw a card", false), new Condition(Kind.KEYWORD, null, "first strike", true)),
            new HexThemeQuery(false, new Condition(Kind.NAME, null, "dragon", true), new Condition(Kind.TOUGHNESS, Op.AT_LEAST, "12", false),
                    new Condition(Kind.POWER, Op.EXACTLY, "0", false)),
            new HexThemeQuery(false, new Condition(Kind.TEXT, null, "+1/+1 counter", false)),
        };
        for (final HexThemeQuery q : queries) {
            final String text = q.toQuery();
            final HexThemeQuery back = HexThemeQuery.parse(text);
            AssertJUnit.assertNotNull(text, back);
            AssertJUnit.assertEquals(text, back.toQuery());
            AssertJUnit.assertEquals(text, q.conditions.size(), back.conditions.size());
            AssertJUnit.assertEquals(text, q.conditions.size() > 1 && q.any, back.any);
        }
    }

    @Test
    public void simpleTypedSearchesAreReadToo() {
        final HexThemeQuery q = HexThemeQuery.parse("type:Goblin and manavalue<3 and -keyword=haste");
        AssertJUnit.assertNotNull(q);
        AssertJUnit.assertFalse(q.any);
        AssertJUnit.assertEquals(3, q.conditions.size());
        AssertJUnit.assertEquals(Kind.TYPE, q.conditions.get(0).kind);
        AssertJUnit.assertEquals("mv<3 is mv<=2", Op.AT_MOST, q.conditions.get(1).op);
        AssertJUnit.assertEquals("2", q.conditions.get(1).value);
        AssertJUnit.assertTrue(q.conditions.get(2).exclude);
        AssertJUnit.assertEquals(Kind.KEYWORD, q.conditions.get(2).kind);
        AssertJUnit.assertEquals("mv>2 is mv>=3", "mv>=3", HexThemeQuery.parse("mv>2").toQuery());
        AssertJUnit.assertTrue(HexThemeQuery.parse("").conditions.isEmpty());
    }

    @Test
    public void otherSearchesStayText() {
        for (final String query : new String[] { "(t:goblin or t:elf) mv<=2", "goblin", "t:goblin or t:elf mv<=2", "t:goblin mv<=2 or t:elf",
                "set:lea", "t:goblin or", "o:\"open", "mv:abc", "t<goblin", "mv<0", "r:rare" }) {
            AssertJUnit.assertNull(query, HexThemeQuery.parse(query));
        }
    }
}
