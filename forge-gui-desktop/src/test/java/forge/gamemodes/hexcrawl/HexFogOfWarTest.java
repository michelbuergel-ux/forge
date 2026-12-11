package forge.gamemodes.hexcrawl;

import java.util.Arrays;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.ai.AITest;

/** The fog of war: the party sees the fields next to it, and a field further with every magic lantern. */
public class HexFogOfWarTest extends AITest {

    private static HexCampaign campaign() {
        return HexCampaign.create("Lantern", 41L, 7, Arrays.asList(new HexPlayer("Ann", false), new HexPlayer("Bob", false)));
    }

    private static int discovered(final HexCampaign c) {
        int n = 0;
        for (final HexTile t : c.map.tiles.values()) {
            if (t.discovered) {
                n++;
            }
        }
        return n;
    }

    @Test
    public void atTheStartOnlyTheFieldsAroundAreKnown() {
        final HexCampaign c = campaign();
        AssertJUnit.assertEquals(HexCampaign.BASE_SIGHT, c.sightRange());
        for (final HexTile t : c.map.tiles.values()) {
            final boolean near = HexMap.distance(t.q, t.r, c.partyQ, c.partyR) <= 1;
            AssertJUnit.assertEquals(t.key(), near, t.discovered);
            final boolean centre = t.poi == HexPoi.BOSS && t.color == HexColor.COLORLESS;
            if (!near && t.poi != HexPoi.NONE && !centre) {
                AssertJUnit.assertFalse("a place in the fog stays hidden: " + t.key(), c.isKnown(t));
            }
        }
        AssertJUnit.assertTrue(c.isKnown(c.tile()));
        final HexTile centre = c.map.get(0, 0);
        AssertJUnit.assertFalse(centre.discovered);
        AssertJUnit.assertTrue("the final boss is always on the map", c.isKnown(centre));
        AssertJUnit.assertTrue("and its life with it", c.showsOccupant(centre));
    }

    @Test
    public void aFieldOnceSeenStaysKnownButItsEnemiesHide() {
        final HexCampaign c = campaign();
        final HexTile start = c.tile();
        HexTile next = null;
        for (final HexTile n : c.map.neighbors(start)) {
            if (n.poi == HexPoi.NONE) {
                next = n;
                break;
            }
        }
        AssertJUnit.assertNotNull(next);
        // walk two steps away (the enemies and events are cleared, so nothing stops the party)
        HexTile far = null;
        for (final HexTile n : c.map.neighbors(next)) {
            if (n.poi == HexPoi.NONE && HexMap.distance(n.q, n.r, start.q, start.r) == 2) {
                far = n;
                break;
            }
        }
        AssertJUnit.assertNotNull(far);
        for (final HexTile t : c.map.tiles.values()) {
            t.enemy = null;
            t.event = null;
        }
        c.encounterChance = 0;
        AssertJUnit.assertEquals(HexCampaign.MoveResult.NOTHING, c.moveTo(next.q, next.r));
        AssertJUnit.assertEquals(HexCampaign.MoveResult.NOTHING, c.moveTo(far.q, far.r));
        AssertJUnit.assertTrue("the start town stays on the map", c.isKnown(start));
        AssertJUnit.assertFalse(c.inSight(start));
        // an enemy on a known ordinary field out of sight is not shown; in sight it is
        final HexTile behind = c.map.neighbors(start).stream()
                .filter(t -> t.poi == HexPoi.NONE && !c.inSight(t)).findFirst().orElse(null);
        if (behind != null) {
            AssertJUnit.assertTrue(behind.discovered);
            AssertJUnit.assertFalse(c.showsOccupant(behind));
        }
        AssertJUnit.assertTrue(c.showsOccupant(c.map.neighbors(c.tile()).get(0)));
        AssertJUnit.assertTrue("a known town shows its besieger too", c.showsOccupant(start));
    }

    @Test
    public void lanternsCostMoreEachTimeAndWidenTheSight() {
        final HexCampaign c = campaign();
        AssertJUnit.assertTrue(c.inTown());
        c.tile().siege = null;
        final HexPlayer ann = c.player("Ann");
        ann.gold = 250 + 500 + 1000 + 2000 + 4000;
        final int[] prices = { 250, 500, 1000, 2000, 4000 };
        for (int i = 0; i < prices.length; i++) {
            AssertJUnit.assertEquals(prices[i], c.lanternPrice());
            final int before = discovered(c);
            AssertJUnit.assertTrue(c.buyLantern("Ann"));
            AssertJUnit.assertEquals(HexCampaign.BASE_SIGHT + i + 1, c.sightRange());
            AssertJUnit.assertTrue("more of the map is seen", discovered(c) > before);
        }
        AssertJUnit.assertEquals(0, ann.gold);
        AssertJUnit.assertTrue(c.lanternsFull());
        AssertJUnit.assertFalse(c.mayBuyLantern("Ann"));
        AssertJUnit.assertFalse(c.buyLantern("Ann"));
        AssertJUnit.assertEquals(6, c.sightRange());

        // the lanterns stay for the next cycle; its new map lies in the fog
        c.won = true;
        AssertJUnit.assertTrue(c.startNewGamePlus());
        AssertJUnit.assertEquals(6, c.sightRange());
        for (final HexTile t : c.map.tiles.values()) {
            AssertJUnit.assertEquals(t.key(), HexMap.distance(t.q, t.r, c.partyQ, c.partyR) <= 6, t.discovered);
        }
    }

    @Test
    public void lanternsAreSoldOnlyInTownsToThoseWhoCanPay() {
        final HexCampaign c = campaign();
        c.tile().siege = null;
        c.player("Ann").gold = 249;
        AssertJUnit.assertFalse(c.mayBuyLantern("Ann"));
        c.player("Ann").gold = 250;
        c.partyQ = 0;
        c.partyR = 0;
        AssertJUnit.assertFalse("not outside a town", c.mayBuyLantern("Ann"));
    }

    @Test
    public void placesThatOpenLaterAreKnownAtOnce() {
        final HexCampaign c = campaign();
        c.battlesWon = c.rainbowTownAt();
        c.maybeOpenRainbowTown();
        final HexTile town = c.rainbowTown();
        AssertJUnit.assertNotNull(town);
        AssertJUnit.assertTrue(c.isKnown(town));
        c.battlesWon = Math.max(c.battlesWon, c.rainbowAt());
        c.maybeOpenRainbowDungeon();
        final HexTile dungeon = c.dungeons().stream().filter(t -> t.dungeon.multicolor).findFirst().orElse(null);
        AssertJUnit.assertNotNull(dungeon);
        AssertJUnit.assertTrue(c.isKnown(dungeon));
        // the dungeons of the colours are hidden until seen
        for (final HexTile t : c.dungeons()) {
            if (!t.dungeon.multicolor && !t.dungeon.vault) {
                AssertJUnit.assertEquals(t.discovered || c.inSight(t), c.isKnown(t));
            }
        }
    }

    @Test
    public void anOlderSaveKnowsWhereThePartyHasBeen() {
        final HexCampaign c = campaign();
        for (final HexTile t : c.map.tiles.values()) {
            t.discovered = false;
        }
        c.fogLaid = false;
        final HexTile been = c.map.get(0, 0);
        been.explored = true;
        c.layFog();
        AssertJUnit.assertTrue(c.fogLaid);
        AssertJUnit.assertTrue(been.discovered);
        for (final HexTile n : c.map.neighbors(been)) {
            AssertJUnit.assertTrue(n.discovered);
        }
        AssertJUnit.assertTrue(c.tile().discovered);
        AssertJUnit.assertTrue(discovered(c) < c.map.tiles.size());
    }
}
