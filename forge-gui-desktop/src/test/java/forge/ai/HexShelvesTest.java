package forge.ai;

import java.util.Arrays;
import java.util.List;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexPlayer;
import forge.gamemodes.hexcrawl.HexPoi;
import forge.gamemodes.hexcrawl.HexShopOffer;
import forge.gamemodes.hexcrawl.HexShopType;
import forge.gamemodes.hexcrawl.HexTile;

/**
 * Bigger shelves: three tiers the party buys in a town (1,000, 2,000 and 4,000 gold on every gold setting), each adding
 * four cards to every card shop of every tab; the shelves of the town the party is in grow at once, beside what is on them.
 */
public class HexShelvesTest extends AITest {

    private static HexCampaign campaign(final int goldMultiplier) {
        final HexCampaign c = HexCampaign.create("Shelves", 31L, 4, Arrays.asList(new HexPlayer("Ann", false), new HexPlayer("Bob", false)),
                goldMultiplier);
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

    @Test
    public void eachTierAddsFourCardsAtAFlatPrice() {
        for (final int setting : new int[] {1, 5, 20}) {
            final HexCampaign c = campaign(setting);
            AssertJUnit.assertEquals(HexContent.CARDS_PER_SHOP, c.shelfSize());
            AssertJUnit.assertEquals(1000, c.shelfTierPrice());
            c.shelfTier = 1;
            AssertJUnit.assertEquals(12, c.shelfSize());
            AssertJUnit.assertEquals(2000, c.shelfTierPrice());
            c.shelfTier = 2;
            AssertJUnit.assertEquals(16, c.shelfSize());
            AssertJUnit.assertEquals(4000, c.shelfTierPrice());
            c.shelfTier = 3;
            AssertJUnit.assertEquals(20, c.shelfSize());
            AssertJUnit.assertTrue(c.shelvesFull());
            AssertJUnit.assertEquals(0, c.shelfTierPrice());
        }
    }

    @Test
    public void boughtInTownTierByTierAndTheShelvesGrowAtOnce() {
        final HexCampaign c = campaign(5);
        final HexPlayer ann = c.player("Ann");
        for (final HexTile t : c.map.tiles.values()) {
            if (t.poi == HexPoi.NONE) {
                stand(c, t);
                break;
            }
        }
        ann.gold = 10000;
        AssertJUnit.assertFalse("only in a town", c.upgradeShelves("Ann"));
        stand(c, town(c));
        final List<HexShopOffer> before = c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM);
        AssertJUnit.assertEquals(HexContent.CARDS_PER_SHOP, before.size());
        final List<HexShopOffer> bobsBefore = c.shop(HexShopType.CREATURE, "Bob", HexCampaign.TAB_TOWN);

        ann.gold = 999;
        AssertJUnit.assertFalse("too dear", c.upgradeShelves("Ann"));
        ann.gold = 10000;
        AssertJUnit.assertTrue(c.upgradeShelves("Ann"));
        AssertJUnit.assertEquals(9000, ann.gold);
        AssertJUnit.assertEquals(1, c.shelfTier);

        final List<HexShopOffer> after = c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM);
        AssertJUnit.assertEquals("four more on the shelf", 12, after.size());
        AssertJUnit.assertTrue("what was on offer stays", after.containsAll(before));
        AssertJUnit.assertEquals("every card once", 12, after.stream().map(o -> o.card).distinct().count());
        final List<HexShopOffer> bobsAfter = c.shop(HexShopType.CREATURE, "Bob", HexCampaign.TAB_TOWN);
        AssertJUnit.assertTrue("the other heads' shelves grow too", bobsAfter.size() > bobsBefore.size());
        AssertJUnit.assertTrue(bobsAfter.containsAll(bobsBefore));

        AssertJUnit.assertTrue("Bob pays for the next tier", setGoldAndUpgrade(c, "Bob", 2000));
        AssertJUnit.assertEquals(16, c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM).size());
        AssertJUnit.assertTrue(setGoldAndUpgrade(c, "Ann", 4000));
        AssertJUnit.assertEquals(20, c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM).size());
        AssertJUnit.assertFalse("no fourth tier", setGoldAndUpgrade(c, "Ann", 100000));
        AssertJUnit.assertEquals(3, c.shelfTier);
    }

    private static boolean setGoldAndUpgrade(final HexCampaign c, final String head, final int gold) {
        c.player(head).gold = gold;
        return c.upgradeShelves(head) && c.player(head).gold == 0;
    }

    @Test
    public void newShelvesAreStockedBigger() {
        final HexCampaign c = campaign(1);
        c.shelfTier = 2;
        stand(c, town(c));
        final HexPlayer ann = c.player("Ann");
        ann.gold = 100000;
        AssertJUnit.assertTrue(c.restock("Ann"));
        AssertJUnit.assertEquals(16, c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM).size());
        AssertJUnit.assertEquals(16, c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_TOWN).size());
    }

    @Test
    public void aBoughtCardIsNotOfferedAgainWhenTheShelvesGrow() {
        final HexCampaign c = campaign(1);
        stand(c, town(c));
        final HexPlayer ann = c.player("Ann");
        ann.gold = 100000;
        final HexShopOffer first = c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM).get(0);
        AssertJUnit.assertTrue(c.buy("Ann", first));
        AssertJUnit.assertTrue(c.upgradeShelves("Ann"));
        final List<HexShopOffer> after = c.shop(HexShopType.CREATURE, "Ann", HexCampaign.TAB_RANDOM);
        AssertJUnit.assertEquals("seven left, four new", HexContent.CARDS_PER_SHOP - 1 + 4, after.size());
        AssertJUnit.assertTrue(after.stream().noneMatch(o -> o.card.equals(first.card)));
    }
}
