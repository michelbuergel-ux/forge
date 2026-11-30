package forge.ai;

import java.util.Arrays;
import java.util.Collections;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.card.CardRarity;
import forge.gamemodes.hexcrawl.HexCardFilter;
import forge.gamemodes.hexcrawl.HexCardGroups;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexDeck;
import forge.gamemodes.hexcrawl.HexPlayer;
import forge.item.PaperCard;

/** The sell page's filter (search, colour, kind, rarity, mana value) and which of a head's decks hold a card. */
public class HexCardFilterTest extends AITest {

    private static PaperCard card(final String name) {
        final PaperCard card = HexContent.get().getCard(name);
        AssertJUnit.assertNotNull(name, card);
        return card;
    }

    @Test
    public void anEmptyFilterLetsEveryCardThrough() {
        final HexCardFilter f = new HexCardFilter();
        AssertJUnit.assertTrue(f.isEmpty());
        AssertJUnit.assertTrue(f.matches(card("Lightning Bolt")));
        AssertJUnit.assertTrue(f.matches(card("Forest")));
    }

    @Test
    public void searchColourKindAndManaValue() {
        final HexCardFilter f = new HexCardFilter();
        f.query = "bolt";
        AssertJUnit.assertTrue(f.matches(card("Lightning Bolt")));
        AssertJUnit.assertFalse(f.matches(card("Grizzly Bears")));
        f.query = "";

        f.colors.add(3); // red
        AssertJUnit.assertTrue(f.matches(card("Lightning Bolt")));
        AssertJUnit.assertFalse(f.matches(card("Grizzly Bears")));
        f.colors.add(4); // or green
        AssertJUnit.assertTrue(f.matches(card("Grizzly Bears")));
        f.colors.clear();
        f.colors.add(HexCardFilter.MULTICOLORED);
        AssertJUnit.assertTrue(f.matches(card("Lightning Helix")));
        AssertJUnit.assertFalse(f.matches(card("Lightning Bolt")));
        f.colors.clear();
        f.colors.add(HexCardFilter.COLORLESS);
        AssertJUnit.assertTrue(f.matches(card("Sol Ring")));
        f.colors.clear();

        f.kinds.add(HexCardGroups.Kind.CREATURE);
        AssertJUnit.assertTrue(f.matches(card("Grizzly Bears")));
        AssertJUnit.assertFalse(f.matches(card("Lightning Bolt")));
        f.kinds.clear();

        f.manaValues.add(0); // 0–1
        AssertJUnit.assertTrue(f.matches(card("Lightning Bolt")));
        AssertJUnit.assertFalse(f.matches(card("Grizzly Bears")));
        AssertJUnit.assertEquals(5, HexCardFilter.manaPill(9));
        f.clear();
        AssertJUnit.assertTrue(f.isEmpty());
    }

    @Test
    public void aBasicLandCountsAsCommon() {
        final HexCardFilter f = new HexCardFilter();
        f.rarities.add(CardRarity.Common);
        AssertJUnit.assertTrue(f.matches(card("Forest")));
        f.rarities.clear();
        f.rarities.add(CardRarity.MythicRare);
        AssertJUnit.assertFalse(f.matches(card("Forest")));
    }

    @Test
    public void theDecksThatHoldACardThePlayedOneFirst() {
        final HexPlayer p = new HexPlayer("Ann", false);
        p.deck.addAll(Arrays.asList("Forest", "Grizzly Bears"));
        p.sideboard.addAll(Arrays.asList("Lightning Bolt", "Shock"));
        final HexDeck main = new HexDeck("Main");
        final HexDeck burn = new HexDeck("Burn");
        burn.cards.addAll(Arrays.asList("Lightning Bolt", "Grizzly Bears"));
        p.decks.add(main);
        p.decks.add(burn);
        p.activeDeck = 0;
        AssertJUnit.assertEquals(Arrays.asList(0, 1), p.decksUsing("Grizzly Bears"));
        AssertJUnit.assertEquals(Collections.singletonList(1), p.decksUsing("Lightning Bolt"));
        AssertJUnit.assertTrue("in no deck", p.decksUsing("Shock").isEmpty());

        final HexPlayer old = new HexPlayer("Bob", false); // a save from before several decks
        old.deck.add("Forest");
        AssertJUnit.assertEquals(Collections.singletonList(0), old.decksUsing("Forest"));
        AssertJUnit.assertTrue(old.decksUsing("Shock").isEmpty());
    }
}
