package forge.ai;

import java.io.File;
import java.util.Arrays;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexCampaignIO;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexPlayer;
import forge.gamemodes.hexcrawl.HexPoi;
import forge.gamemodes.hexcrawl.HexShopOffer;
import forge.gamemodes.hexcrawl.HexShopType;
import forge.gamemodes.hexcrawl.HexTheme;
import forge.gamemodes.hexcrawl.HexTile;

/**
 * The theme workshop: bought once for the party, then every head makes a shop theme of its own, a search as in the
 * deck editor; it is offered for the head's own tabs in the towns whose shops have enough cards for it.
 */
public class HexCustomThemeTest extends AITest {

    private static HexCampaign campaign() {
        final HexCampaign c = HexCampaign.create("Workshop", 31L, 4, Arrays.asList(new HexPlayer("Ann", false), new HexPlayer("Bob", false)));
        c.encounterChance = 0;
        c.encounterChanceExplored = 0;
        return c;
    }

    private static void stand(final HexCampaign c, final HexTile t) {
        c.partyQ = c.prevQ = t.q;
        c.partyR = c.prevR = t.r;
    }

    private static HexTile town(final HexCampaign c) {
        for (final HexTile t : c.map.tiles.values()) {
            if (t.poi == HexPoi.TOWN && t.siege == null && !t.rainbow) {
                return t;
            }
        }
        throw new AssertionError("no town");
    }

    private static boolean fits(final HexTheme theme, final String card) {
        return theme.fits(HexContent.get().getCard(card).getRules());
    }

    @Test
    public void theKeySaysAllThereIsToTheTheme() {
        final HexTheme theme = HexTheme.custom("  Goblin: fun  ", "t:goblin or kw:flying");
        AssertJUnit.assertNotNull(theme);
        AssertJUnit.assertTrue(theme.isCustom());
        AssertJUnit.assertEquals("no colon in the name", "Goblin fun", theme.getLabel());
        AssertJUnit.assertEquals("t:goblin or kw:flying", theme.getQuery());
        AssertJUnit.assertEquals(HexTheme.CUSTOM_PREFIX + "Goblin fun:t:goblin or kw:flying", theme.id);
        AssertJUnit.assertSame("the same key, the same theme", theme, HexTheme.get(theme.id));
        AssertJUnit.assertEquals(HexTheme.Group.OWN, theme.group());
        AssertJUnit.assertFalse(theme.isStrict());
        AssertJUnit.assertFalse(HexTheme.all().contains(theme));
        AssertJUnit.assertTrue(fits(theme, "Goblin Guide"));
        AssertJUnit.assertTrue(fits(theme, "Serra Angel"));
        AssertJUnit.assertFalse(fits(theme, "Llanowar Elves"));
        final HexTheme cheap = HexTheme.custom("Cheap fliers", "kw:flying mv<=2 -t:artifact");
        AssertJUnit.assertTrue(fits(cheap, "Suntail Hawk"));
        AssertJUnit.assertFalse(fits(cheap, "Serra Angel"));
        AssertJUnit.assertFalse(fits(cheap, "Ornithopter"));
    }

    @Test
    public void aSearchThatCannotBeReadMakesNoTheme() {
        for (final String query : new String[] { "", "   ", "(t:goblin", "t:goblin)", "o:\"draw", "t:goblin or", "or t:goblin",
                "t:goblin and and t:elf", "()", "-" }) {
            AssertJUnit.assertNull("'" + query + "'", HexTheme.custom("Name", query));
        }
        AssertJUnit.assertNull("a name it needs", HexTheme.custom(" : ", "t:goblin"));
        AssertJUnit.assertNotNull(HexTheme.custom("Name", "(t:goblin or t:elf) -o:\"(draw)\""));
        AssertJUnit.assertEquals(HexTheme.CUSTOM_NAME_MAX, HexTheme.custom("A very very very long name indeed", "t:goblin").getLabel().length());
    }

    @Test
    public void tooFewCardsAreNoTheme() {
        AssertJUnit.assertFalse("one card", HexCampaign.usableCustomTheme(HexTheme.custom("Ring", "name:\"Sol Ring\"")));
        AssertJUnit.assertFalse(HexCampaign.usableCustomTheme(HexTheme.custom("Nothing", "o:\"zzzz no such text\"")));
        AssertJUnit.assertTrue(HexCampaign.usableCustomTheme(HexTheme.custom("Fliers", "kw:flying")));
        AssertJUnit.assertFalse("a catalog theme is no head's own", HexCampaign.usableCustomTheme(HexTheme.all().get(0)));
    }

    @Test
    public void theWorkshopIsBoughtOnceForTheParty() {
        final HexCampaign c = campaign();
        final HexPlayer ann = c.player("Ann");
        for (final HexTile t : c.map.tiles.values()) {
            if (t.poi == HexPoi.NONE) {
                stand(c, t);
                break;
            }
        }
        ann.gold = 10000;
        AssertJUnit.assertFalse("only in a town", c.unlockCustomThemes("Ann"));
        stand(c, town(c));
        AssertJUnit.assertFalse("no theme before the workshop", c.setCustomTheme("Ann", HexTheme.custom("Fliers", "kw:flying").id));
        ann.gold = HexCampaign.CUSTOM_THEMES_PRICE - 1;
        AssertJUnit.assertFalse("too dear", c.unlockCustomThemes("Ann"));
        ann.gold = 10000;
        AssertJUnit.assertTrue(c.unlockCustomThemes("Ann"));
        AssertJUnit.assertEquals(10000 - HexCampaign.CUSTOM_THEMES_PRICE, ann.gold);
        AssertJUnit.assertTrue(c.customThemesUnlocked);
        c.player("Bob").gold = 10000;
        AssertJUnit.assertFalse("once", c.unlockCustomThemes("Bob"));
    }

    @Test
    public void everyHeadPicksItsOwnThemeForItsTabs() {
        final HexCampaign c = campaign();
        stand(c, town(c));
        c.customThemesUnlocked = true;
        final HexTheme fliers = HexTheme.custom("Fliers", "kw:flying");
        AssertJUnit.assertFalse("too few cards", c.setCustomTheme("Ann", HexTheme.custom("Ring", "name:\"Sol Ring\"").id));
        AssertJUnit.assertFalse("not a theme of its own", c.setCustomTheme("Ann", HexTheme.all().get(0).id));
        AssertJUnit.assertNull(c.customTheme("Ann"));
        AssertJUnit.assertTrue(c.setCustomTheme("Ann", fliers.id));
        AssertJUnit.assertSame(fliers, c.customTheme("Ann"));
        AssertJUnit.assertNull("Bob has none", c.customTheme("Bob"));

        AssertJUnit.assertTrue("fliers in every colour", HexContent.get().themeCardCount(c.tile().color, fliers) >= HexContent.THEME_MIN_CARDS);
        AssertJUnit.assertEquals("first among Ann's choices", fliers, c.themeChoices("Ann").get(0));
        AssertJUnit.assertFalse(c.themeChoices("Bob").contains(fliers));
        AssertJUnit.assertFalse("not Ann's to give", c.pickTheme("Bob", 0, fliers.id));
        AssertJUnit.assertTrue(c.pickTheme("Ann", 0, fliers.id));
        AssertJUnit.assertEquals(fliers.id, c.tabTheme("Ann", HexCampaign.TAB_PICKED));
        int offers = 0;
        int fitting = 0;
        for (final HexShopOffer o : c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_PICKED)) {
            offers++;
            fitting += fits(fliers, o.card) ? 1 : 0;
        }
        AssertJUnit.assertTrue("the tab is stocked", offers > 0);
        AssertJUnit.assertTrue("the creatures fly: " + fitting + " of " + offers, fitting * 2 > offers);

        // a theme of the head's that the town has too few cards for is not offered there
        AssertJUnit.assertTrue(c.setCustomTheme("Ann", HexTheme.custom("Islands", "t:island").id));
        final boolean enough = HexContent.get().themeCardCount(c.tile().color, c.customTheme("Ann")) >= HexContent.THEME_MIN_CARDS;
        AssertJUnit.assertEquals(enough, c.themeChoices("Ann").contains(c.customTheme("Ann")));
        AssertJUnit.assertEquals("the tab keeps its theme until it is picked again", fliers.id, c.tabTheme("Ann", HexCampaign.TAB_PICKED));
    }

    @Test
    public void theThemeIsSavedWithTheCampaign() throws Exception {
        final HexCampaign c = campaign();
        c.customThemesUnlocked = true;
        final HexTheme fliers = HexTheme.custom("Fliers \"and\" more", "kw:flying or o:\"flying\"");
        AssertJUnit.assertTrue(c.setCustomTheme("Ann", fliers.id));
        final File file = File.createTempFile("hex-workshop", ".json");
        try {
            HexCampaignIO.exportTo(c, file);
            final HexCampaign loaded = HexCampaignIO.importFrom(file);
            AssertJUnit.assertTrue(loaded.customThemesUnlocked);
            AssertJUnit.assertSame(fliers, loaded.customTheme("Ann"));
        } finally {
            file.delete();
        }
    }
}
