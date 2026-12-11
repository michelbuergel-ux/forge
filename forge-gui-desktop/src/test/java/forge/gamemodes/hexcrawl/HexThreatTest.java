package forge.gamemodes.hexcrawl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.ai.AITest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.zone.ZoneType;
import forge.gamemodes.hexcrawl.HexThreat.Category;
import forge.gamemodes.hexcrawl.HexThreat.Option;
import forge.item.IPaperCard;

/** Escalation: the threat level, the affixes of the enemies, their emblems in a game, and what an elite pays. */
public class HexThreatTest extends AITest {

    private static HexCampaign campaign(final HexDifficulty level) {
        final HexCampaign c = HexCampaign.create("Threat", 23L, 6, Arrays.asList(new HexPlayer("Ann", false), new HexPlayer("Bob", false)), 1, level);
        c.escalation = true;
        return c;
    }

    private static Option find(final Category category, final int tier, final Predicate<Option> which) {
        for (final Option o : HexThreat.get().optionsAt(category, tier)) {
            if (which.test(o)) {
                return o;
            }
        }
        throw new AssertionError("no " + category + " " + tier + " like that in threat.json");
    }

    @Test
    public void theFileIsWholeAndItsCopiesComeWithTheirBonus() {
        AssertJUnit.assertEquals(Collections.emptyList(), HexThreat.get().problems());
        final List<Option> five = HexThreat.get().optionsAt(Category.TOKEN, 5);
        final List<Option> six = HexThreat.get().optionsAt(Category.TOKEN, 6);
        AssertJUnit.assertEquals("a tier 6 token is any tier 5 token", five.size(), six.size());
        for (final Option o : six) {
            AssertJUnit.assertEquals(1, o.bonus.tier);
            AssertJUnit.assertEquals(Collections.singletonList(Category.TOKEN), o.bonus.categories);
        }
        for (final Category c : Category.values()) {
            AssertJUnit.assertFalse(c + " reaches the top tier", HexThreat.get().optionsAt(c, HexThreat.MAX_TIER).isEmpty());
        }
        AssertJUnit.assertEquals("extra cards: tier 4 is more than tier 3", 1,
                HexThreat.get().optionsAt(Category.EXTRA_CARDS, 4).get(0).bonus.tier);
    }

    @Test
    public void theThreatLevelRisesFasterOnHarderLevelsAndInLaterCycles() {
        AssertJUnit.assertEquals(15, HexDifficulty.EASY.threatEvery(1));
        AssertJUnit.assertEquals(10, HexDifficulty.NORMAL.threatEvery(1));
        AssertJUnit.assertEquals(5, HexDifficulty.HARD.threatEvery(1));
        AssertJUnit.assertEquals("brutal: a step ahead of hard", 3, HexDifficulty.BRUTAL.threatEvery(1));
        AssertJUnit.assertEquals(5, HexDifficulty.NORMAL.threatEvery(2));
        AssertJUnit.assertEquals(1, HexDifficulty.HARD.threatEvery(3));
        AssertJUnit.assertEquals("the last number counts on", 1, HexDifficulty.EASY.threatEvery(9));

        final HexCampaign c = campaign(HexDifficulty.HARD);
        c.battlesWon = 12;
        AssertJUnit.assertEquals(2, c.threatLevel());
        AssertJUnit.assertEquals(3, c.winsToNextThreat());
        c.escalation = false;
        AssertJUnit.assertEquals("nothing without escalation", 0, c.threatLevel());
        c.escalation = true;
        // New Game Plus: only the wins of the cycle count, at its own pace
        c.cycle = 2;
        final HexCycleRecord first = new HexCycleRecord();
        first.battlesWon = 40;
        c.cycleHistory.add(first);
        c.battlesWon = 46;
        AssertJUnit.assertEquals(2, c.threatLevel());
    }

    @Test
    public void rollsKeepToTheBudgetAndOneAffixPerCategory() {
        final Set<Category> mayRepeat = EnumSet.of(Category.LIFE, Category.TOKEN, Category.KEYWORDS, Category.CONJURE);
        for (int seed = 0; seed < 400; seed++) {
            final Random rnd = new Random(seed * 0x9E3779B97F4A7C15L);
            final int budget = 1 + seed % 30;
            final boolean elite = seed % 3 == 0;
            final List<Option> rolled = HexThreat.get().roll(budget, elite, rnd);
            AssertJUnit.assertFalse(rolled.isEmpty());
            final Map<Category, Integer> seen = new EnumMap<>(Category.class);
            for (final Option o : rolled) {
                seen.merge(o.category, 1, Integer::sum);
            }
            for (final Map.Entry<Category, Integer> e : seen.entrySet()) {
                AssertJUnit.assertTrue(e.getKey() + " twice for budget " + budget, e.getValue() == 1 || mayRepeat.contains(e.getKey()));
            }
            if (elite && budget >= 3) {
                AssertJUnit.assertTrue("an elite has two affixes at least", rolled.size() >= 2);
            }
            if (budget <= 2 && !elite) {
                AssertJUnit.assertEquals(1, rolled.size());
                AssertJUnit.assertEquals("one affix of the whole budget", budget, rolled.get(0).tier);
            }
            if (budget == 3 && !elite) {
                // one of tier 3 (maybe with its bonus), or two of tier 1 (the second pays one more)
                final boolean big = rolled.get(0).tier == 3;
                AssertJUnit.assertTrue(big || rolled.size() == 2 && rolled.get(0).tier == 1 && rolled.get(1).tier == 1);
            }
        }
    }

    @Test
    public void aBonusComesFreeFromAnotherCategory() {
        final List<Option> raw = new ArrayList<>();
        final Option lands = new Option();
        lands.category = Category.LAND;
        lands.tier = 4;
        lands.count = 3;
        lands.bonus = new HexThreat.Bonus();
        lands.bonus.tier = 1;
        raw.add(lands);
        final Option anthem = new Option();
        anthem.category = Category.ANTHEM;
        anthem.tier = 1;
        anthem.power = 1;
        raw.add(anthem);
        for (int t = 1; t <= 4; t++) {
            final Option life = new Option();
            life.category = Category.LIFE;
            life.tier = t;
            life.life = 3 * t;
            raw.add(life);
        }
        final HexThreat threat = new HexThreat(raw);
        AssertJUnit.assertEquals(Collections.emptyList(), threat.problems());
        int withLands = 0;
        for (int seed = 0; seed < 200; seed++) {
            final List<Option> rolled = threat.roll(4, false, new Random(seed * 0x9E3779B97F4A7C15L));
            if (rolled.get(0).category == Category.LAND) {
                withLands++;
                AssertJUnit.assertEquals("the lands and their bonus", 2, rolled.size());
                AssertJUnit.assertEquals(1, rolled.get(1).tier);
                AssertJUnit.assertNotSame(Category.LAND, rolled.get(1).category);
            }
        }
        AssertJUnit.assertTrue(withLands > 0);
    }

    @Test
    public void onlyOrdinaryEnemiesGetAffixesAndTheyStayTheSame() {
        final HexCampaign c = campaign(HexDifficulty.NORMAL);
        c.battlesWon = 50;
        final HexEncounter boss = HexContent.get().bossEncounter(HexColor.RED);
        c.rollThreat(boss, "boss");
        AssertJUnit.assertTrue("a boss gets none", boss.affixes.isEmpty());
        final HexEncounter enc = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        c.rollThreat(enc, "here");
        AssertJUnit.assertFalse(enc.affixes.isEmpty());
        AssertJUnit.assertEquals(c.threatLevel() + (enc.elite ? HexCampaign.ELITE_BUDGET : 0), enc.threat);
        final List<String> first = new ArrayList<>(enc.affixes);
        c.rollThreat(enc, "here");
        AssertJUnit.assertEquals("the same roll for the same field", first, enc.affixes);
        AssertJUnit.assertFalse(c.affixLabels(enc).isEmpty());

        c.escalation = false;
        c.rollThreat(enc, "here");
        AssertJUnit.assertTrue("nothing without escalation", enc.affixes.isEmpty());
    }

    @Test
    public void everyEmblemIsACardAndEveryTokenIsKnown() {
        final HexContent content = HexContent.get();
        int emblems = 0;
        for (final Option o : HexThreat.get().options()) {
            if (!o.isEmblem()) {
                continue;
            }
            emblems++;
            final IPaperCard card = content.findStartCard(HexThreatCards.cardName(o));
            AssertJUnit.assertNotNull(HexThreatCards.cardName(o), card);
            AssertJUnit.assertEquals(HexThreatCards.text(o), card.getRules().getOracleText());
            if (o.category == Category.TOKEN) {
                AssertJUnit.assertNotNull(HexThreatCards.tokenScript(o), content.findStartCard(HexThreatCards.tokenScript(o)));
            }
        }
        AssertJUnit.assertTrue(emblems > 50);
    }

    private Game game(final Player[] players) {
        HexCustomCards.loadOnce();
        final Game game = initAndCreateGame();
        players[0] = game.getPlayers().get(0);
        players[1] = game.getPlayers().get(1);
        return game;
    }

    @Test
    public void theStaticEmblemsWorkFromTheCommandZone() {
        final Player[] ps = new Player[2];
        final Game game = game(ps);
        final Player enemy = ps[1];
        final Card bears = addCard("Grizzly Bears", enemy);
        addCardToZone(HexThreatCards.cardName(find(Category.ANTHEM, 3, o -> o.power == 2)), enemy, ZoneType.Command);
        addCardToZone(HexThreatCards.cardName(find(Category.PERMANENT_WARD, 2, o -> o.life == 1)), enemy, ZoneType.Command);
        addCardToZone(HexThreatCards.cardName(find(Category.KEYWORDS, 5, o -> o.keywords.size() == 2)), enemy, ZoneType.Command);
        game.getAction().checkStateEffects(true);
        AssertJUnit.assertEquals(4, bears.getNetPower());
        AssertJUnit.assertEquals(3, bears.getNetToughness());
        AssertJUnit.assertTrue("ward", bears.hasKeyword(Keyword.WARD));
        AssertJUnit.assertTrue(bears.hasKeyword(Keyword.FLYING));
        AssertJUnit.assertTrue(bears.hasKeyword(Keyword.TRAMPLE));
    }

    @Test
    public void theUpkeepEmblemsMakeTokensAndDrain() {
        final Player[] ps = new Player[2];
        final Game game = game(ps);
        final Player party = ps[0];
        final Player enemy = ps[1];
        addCardToZone(HexThreatCards.cardName(find(Category.TOKEN, 3, o -> o.keywords.contains("Flying"))), enemy, ZoneType.Command);
        addCardToZone(HexThreatCards.cardName(find(Category.DRAIN, 2, o -> true)), enemy, ZoneType.Command);
        fillLibrary(party, 10);
        fillLibrary(enemy, 10);
        game.getPhaseHandler().devModeSet(PhaseType.CLEANUP, party);
        game.getAction().checkStateEffects(true);
        playUntilPhase(game, PhaseType.DRAW); // through the enemy's upkeep
        int horrors = 0;
        for (final Card c : enemy.getCardsIn(ZoneType.Battlefield)) {
            if (c.isToken() && c.getType().hasCreatureType("Horror")) {
                horrors++;
                AssertJUnit.assertTrue(c.hasKeyword(Keyword.FLYING));
                AssertJUnit.assertEquals(2, c.getNetPower());
            }
        }
        AssertJUnit.assertEquals("a Horror", 1, horrors);
        AssertJUnit.assertEquals("drained", party.getStartingLife() - 1, party.getLife());
        AssertJUnit.assertEquals(enemy.getStartingLife() + 1, enemy.getLife());
    }

    private static int count(final Iterable<? extends IPaperCard> cards, final String name) {
        int n = 0;
        for (final IPaperCard c : cards) {
            if (c.getName().equals(name)) {
                n++;
            }
        }
        return n;
    }

    @Test
    public void theFightSetsTheAffixesUpOnTheRightHeads() {
        final HexCampaign c = campaign(HexDifficulty.NORMAL);
        final HexEncounter enc = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        enc.q = c.partyQ;
        enc.r = c.partyR;
        final int lifeBefore = c.enemyLife(enc);
        final Option ward = find(Category.PERMANENT_WARD, 1, o -> true);
        final Option token = find(Category.TOKEN, 1, o -> true);
        enc.affixes.addAll(Arrays.asList(ward.id, token.id, find(Category.LAND, 2, o -> true).id,
                find(Category.EXTRA_CARDS, 2, o -> true).id, find(Category.LIFE, 3, o -> true).id));
        AssertJUnit.assertEquals("its life affix", lifeBefore + 9, c.enemyLife(enc));
        final List<RegisteredPlayer> enemies = new ArrayList<>();
        for (final RegisteredPlayer rp : HexBattle.createPlayers(c, enc, true)) {
            if (rp.getTeamNumber() == HexBattle.ENEMY_TEAM) {
                enemies.add(rp);
            }
        }
        AssertJUnit.assertEquals("a follower against two heads", 2, enemies.size());
        for (int head = 0; head < enemies.size(); head++) {
            final RegisteredPlayer rp = enemies.get(head);
            AssertJUnit.assertEquals("ward on every head", 1, count(rp.getExtraCardsInCommandZone(), HexThreatCards.cardName(ward)));
            AssertJUnit.assertEquals("the token on the first only", head == 0 ? 1 : 0,
                    count(rp.getExtraCardsInCommandZone(), HexThreatCards.cardName(token)));
            AssertJUnit.assertEquals("two Mountains each", 2, count(rp.getCardsOnBattlefield(), "Mountain"));
            AssertJUnit.assertEquals("a card more each", 8, rp.getStartingHand());
        }
    }

    @Test
    public void anEliteAndItsThreatPayMore() {
        final HexCampaign plain = campaign(HexDifficulty.NORMAL);
        plain.pendingEncounter = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        plain.resolveBattle(true);
        final int gold = plain.pendingReward("Ann").gold;

        final HexCampaign c = campaign(HexDifficulty.NORMAL);
        final HexEncounter elite = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        elite.elite = true;
        elite.threat = 10;
        c.pendingEncounter = elite;
        c.resolveBattle(true);
        final HexReward reward = c.pendingReward("Ann");
        AssertJUnit.assertEquals("2% per point", gold * (100 + 10 * HexCampaign.THREAT_GOLD_PERCENT) / 100, reward.gold);
        AssertJUnit.assertEquals("a card more to choose from", HexCampaign.REWARD_CHOICES + 1, reward.options().size());
    }

    @Test
    public void aSaveFromBeforeEscalationHasNone() {
        final HexCampaign c = campaign(HexDifficulty.NORMAL);
        final String json = HexCampaignIO.toJson(c).replaceAll("(?m)^\\s*\"escalation\": (true|false),?\\R", "");
        AssertJUnit.assertFalse(json.contains("\"escalation\""));
        final HexCampaign loaded = HexCampaignIO.fromJson(json);
        AssertJUnit.assertFalse(loaded.escalation);
        AssertJUnit.assertEquals(0, loaded.threatLevel());
        for (final HexTile t : loaded.map.tiles.values()) {
            if (t.enemy != null) {
                AssertJUnit.assertNotNull(t.enemy.affixes);
                AssertJUnit.assertNotNull(t.enemy.threatRelics);
            }
        }
    }

    @Test
    public void theScoutPerkComesLate() {
        final HexCampaign c = campaign(HexDifficulty.NORMAL);
        final HexPlayer ann = c.player("Ann");
        c.battlesWon = 20;
        for (int i = 0; i < 40; i++) {
            ann.perkOffer.clear();
            c.offerPerks();
            AssertJUnit.assertFalse("not before 30 wins", ann.perkOffer.contains(HexPerk.START_LAND.name()));
        }
        c.battlesWon = 30;
        boolean offered = false;
        for (int i = 0; i < 40 && !offered; i++) {
            ann.perkOffer.clear();
            c.offerPerks();
            offered = ann.perkOffer.contains(HexPerk.START_LAND.name());
        }
        AssertJUnit.assertTrue(offered);
    }

    @Test
    public void freeLandsFitTheColoursOfTheSpells() {
        final List<String> izzet = new ArrayList<>();
        izzet.addAll(Collections.nCopies(6, "Lightning Bolt"));
        izzet.addAll(Collections.nCopies(3, "Counterspell"));
        izzet.addAll(Collections.nCopies(8, "Steam Vents"));
        final List<String> lands = HexBattle.freeBasicLands(izzet, 2);
        AssertJUnit.assertTrue(lands.toString(), lands.contains("Mountain") && lands.contains("Island"));

        final List<String> artifacts = new ArrayList<>(Collections.nCopies(10, "Ornithopter"));
        AssertJUnit.assertEquals("a colourless deck without basics", Collections.singletonList("Wastes"), HexBattle.freeBasicLands(artifacts, 1));
        artifacts.addAll(Collections.nCopies(5, "Forest"));
        AssertJUnit.assertEquals("the basic land it has", Collections.singletonList("Forest"), HexBattle.freeBasicLands(artifacts, 1));
    }

    @Test
    public void eventsGrowRarerAsTheCycleGoesOn() {
        final HexCampaign c = campaign(HexDifficulty.NORMAL);
        AssertJUnit.assertEquals(HexCampaign.EVENT_CHANCE, c.eventChance());
        c.battlesWon = 15;
        AssertJUnit.assertEquals(HexCampaign.EVENT_CHANCE - 1, c.eventChance());
        c.battlesWon = 200;
        AssertJUnit.assertEquals(HexCampaign.EVENT_CHANCE_MIN, c.eventChance());
    }
}
