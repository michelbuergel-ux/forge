package forge.ai;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexRelic;
import forge.gamemodes.hexcrawl.HexShopOffer;

/**
 * The relics of Power: those that put a Mox into play cost three times as much as before, those with a Black Lotus four
 * times; chests, treasure rooms and ruined shrines never hold them, only the relic dealers sell them.
 */
public class HexPowerRelicsTest extends AITest {

    private static final List<String> MOXEN = Arrays.asList("Mox Emerald", "Mox Jet", "Mox Pearl", "Mox Ruby", "Mox Sapphire");

    @Test
    public void theyCostThreeOrFourTimesAsMuch() {
        final HexContent content = HexContent.get();
        for (final String mox : MOXEN) {
            AssertJUnit.assertEquals(mox, 1500, content.getRelic(mox).price);
            AssertJUnit.assertEquals(mox, 3375, content.getRelic(mox + " II").price);
            AssertJUnit.assertEquals(mox, 7594, content.getRelic(mox + " III").price);
        }
        AssertJUnit.assertEquals(3375, content.getRelic("Moxen of the Cycles").price);
        AssertJUnit.assertEquals(2400, content.getRelic("Black Lotus").price);
        AssertJUnit.assertEquals(5400, content.getRelic("Black Lotus II").price);
        AssertJUnit.assertEquals(12150, content.getRelic("Black Lotus III").price);
        AssertJUnit.assertEquals(4000, content.getRelic("Arzakon's Sigil").price);
        AssertJUnit.assertEquals("a dealer pays half", 750, content.relicSellPrice("Mox Ruby"));
    }

    @Test
    public void theRuleKnowsThemByTheirCards() {
        final HexContent content = HexContent.get();
        int power = 0;
        for (final HexRelic relic : content.allRelics()) {
            final boolean expected = relic.name.startsWith("Mox") || relic.name.startsWith("Black Lotus") || relic.name.startsWith("Arzakon's Sigil");
            AssertJUnit.assertEquals(relic.name, expected, HexContent.grantsPower(relic));
            power += expected ? 1 : 0;
        }
        AssertJUnit.assertEquals("five Moxen and the Lotus in three tiers, the Moxen of the Cycles, the Sigil in three", 22, power);
    }

    @Test
    public void noRandomEventHoldsThem() {
        final HexContent content = HexContent.get();
        for (int cycle = 1; cycle <= 3; cycle++) {
            final List<HexRelic> event = content.eventRelics(cycle);
            AssertJUnit.assertFalse(event.isEmpty());
            for (final HexRelic relic : event) {
                AssertJUnit.assertFalse(relic.name, HexContent.grantsPower(relic));
                // New Game Plus offers stronger versions: none of them is Power either
                for (int seed = 0; seed < 20; seed++) {
                    AssertJUnit.assertFalse(relic.name, HexContent.grantsPower(content.upgrade(relic, cycle, new Random(seed))));
                }
            }
            final Set<HexRelic> ordinary = new HashSet<>(content.ordinaryRelics(cycle));
            ordinary.removeAll(event);
            for (final HexRelic relic : ordinary) {
                AssertJUnit.assertTrue("only Power is left out: " + relic.name, HexContent.grantsPower(relic));
            }
            AssertJUnit.assertEquals(cycle == 1 ? 6 : 7, ordinary.size()); // the Moxen of the Cycles from the second cycle on
        }
    }

    @Test
    public void theDealersStillSellThem() {
        final HexContent content = HexContent.get();
        final Set<String> sold = new HashSet<>();
        for (int seed = 0; seed < 400; seed++) {
            for (final HexShopOffer offer : content.relicStock(new Random(seed), 2, false)) {
                final HexRelic relic = content.getRelic(offer.card);
                if (relic != null && HexContent.grantsPower(relic)) {
                    sold.add(relic.name);
                    AssertJUnit.assertEquals("at their price", relic.price, offer.price);
                }
            }
        }
        AssertJUnit.assertTrue("Moxen on offer: " + sold, sold.stream().anyMatch(n -> n.startsWith("Mox ")));
        AssertJUnit.assertTrue("a Black Lotus on offer: " + sold, sold.stream().anyMatch(n -> n.startsWith("Black Lotus")));
        AssertJUnit.assertTrue(sold.contains("Moxen of the Cycles"));
    }
}
