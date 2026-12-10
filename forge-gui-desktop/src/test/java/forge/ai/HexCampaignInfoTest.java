package forge.ai;

import forge.gamemodes.hexcrawl.HexColor;
import forge.gamemodes.hexcrawl.HexContent;
import forge.gamemodes.hexcrawl.HexDeckStats;
import forge.gamemodes.hexcrawl.HexEncounter;
import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** What the Hex Campaign tells the players between fights: deck statistics and enemy scouting. */
public class HexCampaignInfoTest extends AITest {

    @Test
    public void testDeckStatistics() {
        final List<String> deck = Arrays.asList(
                "Forest", "Forest", "Mountain",
                "Llanowar Elves",       // creature, mana value 1, green
                "Grizzly Bears",        // creature, 2, green
                "Lightning Bolt",       // instant, 1, red
                "Shivan Dragon",        // creature, 6, red
                "Boros Charm");         // instant, 2, red and white
        final HexDeckStats stats = HexDeckStats.of(deck, HexContent.get());

        AssertJUnit.assertEquals(3, stats.lands);
        AssertJUnit.assertEquals(3, stats.creatures);
        AssertJUnit.assertEquals(2, stats.otherSpells);
        AssertJUnit.assertEquals(2, stats.curve[1]);
        AssertJUnit.assertEquals(2, stats.curve[2]);
        AssertJUnit.assertEquals(1, stats.curve[6]);
        AssertJUnit.assertEquals(12.0 / 5, stats.averageManaValue(), 0.001);
        AssertJUnit.assertEquals(1, stats.colors[0]); // white: Boros Charm
        AssertJUnit.assertEquals(3, stats.colors[3]); // red
        AssertJUnit.assertEquals(2, stats.colors[4]); // green
    }

    @Test
    public void testGoldMultiplier() {
        final forge.gamemodes.hexcrawl.HexCampaign c = forge.gamemodes.hexcrawl.HexCampaign.create("Rich", 5L, 4,
                java.util.Collections.singletonList(new forge.gamemodes.hexcrawl.HexPlayer("Ann", false)), 5);
        AssertJUnit.assertEquals(5 * forge.gamemodes.hexcrawl.HexCampaign.START_GOLD, c.player("Ann").gold);
        AssertJUnit.assertEquals(5 * forge.gamemodes.hexcrawl.HexCampaign.START_GOLD, c.addPlayer("Bob").gold);

        // a won fight: the gold reward is multiplied as well
        final HexEncounter enc = HexContent.get().randomEncounter(HexColor.GREEN, 0.5, new Random(1));
        c.pendingEncounter = enc;
        c.resolveBattle(true);
        AssertJUnit.assertEquals(5 * enc.gold, c.pendingRewards.get(0).gold);
        final int before = c.player("Ann").gold;
        c.chooseReward("Ann", false);
        AssertJUnit.assertEquals(before + 5 * enc.gold, c.player("Ann").gold);

        // a campaign without the choice (or an old save) pays normally
        final forge.gamemodes.hexcrawl.HexCampaign normal = forge.gamemodes.hexcrawl.HexCampaign.create("Normal", 5L, 4,
                java.util.Collections.singletonList(new forge.gamemodes.hexcrawl.HexPlayer("Ann", false)));
        AssertJUnit.assertEquals(forge.gamemodes.hexcrawl.HexCampaign.START_GOLD, normal.player("Ann").gold);
    }

    @Test
    public void testStartingGoldApartFromTheMultiplier() {
        final java.util.function.BiFunction<Integer, Integer, forge.gamemodes.hexcrawl.HexCampaign> campaign = (start, multiplier) ->
                forge.gamemodes.hexcrawl.HexCampaign.create("Gold", 5L, 4,
                        java.util.Collections.singletonList(new forge.gamemodes.hexcrawl.HexPlayer("Ann", false)), start, multiplier,
                        forge.gamemodes.hexcrawl.HexDifficulty.NORMAL);

        // the choices: from 180 up, the usual 300 among them
        final int[] choices = forge.gamemodes.hexcrawl.HexCampaign.START_GOLDS;
        AssertJUnit.assertEquals(180, choices[0]);
        AssertJUnit.assertTrue(Arrays.stream(choices).anyMatch(g -> g == forge.gamemodes.hexcrawl.HexCampaign.DEFAULT_START_GOLD));
        for (int i = 1; i < choices.length; i++) {
            AssertJUnit.assertTrue(choices[i] > choices[i - 1]);
        }

        // much gold to start with, rewards as normal
        final forge.gamemodes.hexcrawl.HexCampaign rich = campaign.apply(1200, 1);
        AssertJUnit.assertEquals(1200, rich.player("Ann").gold);
        AssertJUnit.assertEquals("a friend who joins later starts alike", 1200, rich.addPlayer("Bob").gold);
        final HexEncounter enc = HexContent.get().randomEncounter(HexColor.GREEN, 0.5, new Random(1));
        rich.pendingEncounter = enc;
        rich.resolveBattle(true);
        AssertJUnit.assertEquals(enc.gold, rich.pendingRewards.get(0).gold);

        // little gold to start with, rewards twenty times
        final forge.gamemodes.hexcrawl.HexCampaign lean = campaign.apply(60, 20);
        AssertJUnit.assertEquals(60, lean.player("Ann").gold);
        lean.pendingEncounter = enc;
        lean.resolveBattle(true);
        AssertJUnit.assertEquals(20 * enc.gold, lean.pendingRewards.get(0).gold);

        // New Game Plus: a friend joining in the second cycle gets its bonus, not the multiplier
        rich.cycle = 2;
        AssertJUnit.assertEquals(1200 * (100 + forge.gamemodes.hexcrawl.HexCampaign.GOLD_PERCENT_PER_CYCLE) / 100, rich.startingGold());

        // a campaign saved before the two were apart: the base times its multiplier, as it was
        rich.cycle = 1;
        rich.startGold = -1;
        rich.goldMultiplier = 5;
        AssertJUnit.assertEquals(5 * forge.gamemodes.hexcrawl.HexCampaign.START_GOLD, rich.addPlayer("Cid").gold);
    }

    @Test
    public void testScoutReportOfAnEnemy() {
        final HexContent content = HexContent.get();
        final HexEncounter enc = content.randomEncounter(HexColor.RED, 0.5, new Random(7));
        AssertJUnit.assertNotNull(enc);
        final HexContent.ScoutReport report = content.scout(enc);
        AssertJUnit.assertNotNull("the deck of " + enc.enemyName + " could not be read", report);
        AssertJUnit.assertFalse("an enemy deck has at least one colour", report.colors.isEmpty());
        AssertJUnit.assertFalse(report.keyCards.isEmpty());
        AssertJUnit.assertTrue(report.keyCards.size() <= 3);
        // read once, then remembered
        AssertJUnit.assertSame(report, content.scout(enc));
    }
}
