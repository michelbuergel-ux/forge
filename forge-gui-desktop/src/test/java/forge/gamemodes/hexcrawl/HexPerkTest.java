package forge.gamemodes.hexcrawl;

import java.util.Arrays;
import java.util.Random;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import forge.ai.AITest;
import forge.ai.ComputerUtilMana;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.mulligan.LondonMulligan;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.item.IPaperCard;

/** The perks: their limits and offers, their emblems in a game, the rewards and life they give, the free mulligan. */
public class HexPerkTest extends AITest {

    private static HexCampaign campaign(final boolean escalation) {
        final HexCampaign c = HexCampaign.create("Perks", 23L, 6, Arrays.asList(new HexPlayer("Ann", false), new HexPlayer("Bob", false)), 1, HexDifficulty.NORMAL);
        c.escalation = escalation;
        return c;
    }

    @Test
    public void theLimitsAreAsAgreed() {
        AssertJUnit.assertEquals(5, HexPerk.TEAM_LIFE.maxStacks);
        AssertJUnit.assertEquals(3, HexPerk.EXTRA_CARD.maxStacks);
        AssertJUnit.assertEquals(6, HexPerk.DISCOUNT.maxStacks);
        AssertJUnit.assertEquals(5, HexPerk.GOLD_BONUS.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.START_LAND.maxStacks);
        AssertJUnit.assertEquals(4, HexPerk.SELL_BONUS.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.BATTLE_HYMN.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.WARDED_HYDRA.maxStacks);
        AssertJUnit.assertEquals(1, HexPerk.THRIFT.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.ELITE_HUNTER.maxStacks);
        AssertJUnit.assertEquals(1, HexPerk.IRON_WILL.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.SCAVENGER.maxStacks);
        AssertJUnit.assertEquals(3, HexPerk.FIELD_MEDIC.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.BOUNTY_HUNTER.maxStacks);
        AssertJUnit.assertEquals(2, HexPerk.FREE_MULLIGAN.maxStacks);
        for (final HexPerk perk : HexPerk.values()) {
            AssertJUnit.assertFalse(perk + " has a name", perk.getLabel().startsWith("lblHex"));
            AssertJUnit.assertFalse(perk + " has a text", perk.getDescription().startsWith("lblHex"));
        }
    }

    @Test
    public void theEscalationPerksComeOnlyWithEscalation() {
        for (final boolean escalation : new boolean[] {false, true}) {
            final HexCampaign c = campaign(escalation);
            c.battlesWon = 10;
            final HexPlayer ann = c.player("Ann");
            boolean offered = false;
            for (int i = 0; i < 80; i++) {
                ann.perkOffer.clear();
                c.offerPerks();
                offered |= ann.perkOffer.contains(HexPerk.IRON_WILL.name()) || ann.perkOffer.contains(HexPerk.ELITE_HUNTER.name());
            }
            AssertJUnit.assertEquals("escalation " + escalation, escalation, offered);
        }
    }

    @Test
    public void thePerkEmblemsGoToTheHeadForEveryTimeTaken() {
        final HexCampaign c = campaign(false);
        final HexPlayer ann = c.player("Ann");
        ann.perks.addAll(Arrays.asList("BATTLE_HYMN", "BATTLE_HYMN", "THRIFT", "FREE_MULLIGAN"));
        final HexEncounter enc = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        enc.q = c.partyQ;
        enc.r = c.partyR;
        boolean seen = false;
        for (final RegisteredPlayer rp : HexBattle.createPlayers(c, enc, true)) {
            if (rp.getTeamNumber() == HexBattle.ENEMY_TEAM || !"Ann".equals(rp.getPlayer().getName())) {
                continue;
            }
            seen = true;
            int hymns = 0;
            int thrift = 0;
            for (final IPaperCard card : rp.getExtraCardsInCommandZone()) {
                hymns += card.getName().equals("Perk: Battle Hymn") ? 1 : 0;
                thrift += card.getName().equals("Perk: Thrift") ? 1 : 0;
            }
            AssertJUnit.assertEquals(2, hymns);
            AssertJUnit.assertEquals(1, thrift);
            AssertJUnit.assertEquals(1, rp.getExtraFreeMulligans());
        }
        AssertJUnit.assertTrue("Ann's seat", seen);
    }

    private Game game(final Player[] players) {
        HexCustomCards.loadOnce();
        final Game game = initAndCreateGame();
        players[0] = game.getPlayers().get(0);
        players[1] = game.getPlayers().get(1);
        return game;
    }

    @Test
    public void theEmblemsWorkInAGame() {
        final Player[] ps = new Player[2];
        final Game game = game(ps);
        final Player head = ps[0];
        final Card bears = addCard("Grizzly Bears", head);
        addCardToZone("Perk: Battle Hymn", head, ZoneType.Command);
        addCardToZone("Perk: Battle Hymn", head, ZoneType.Command);
        final Card ward = addCardToZone("Perk: Warded Hydra", head, ZoneType.Command);
        game.getAction().checkStateEffects(true);
        AssertJUnit.assertEquals("+1/+0 twice", 4, bears.getNetPower());
        AssertJUnit.assertEquals(2, bears.getNetToughness());
        AssertJUnit.assertFalse("the ward trigger", ward.getTriggers().isEmpty());

        // thrift: a two-mana creature on one Forest
        addCard("Forest", head);
        final Card second = addCardToZone("Grizzly Bears", head, ZoneType.Hand);
        final SpellAbility cast = second.getFirstSpellAbility();
        cast.setActivatingPlayer(head);
        AssertJUnit.assertFalse("not without thrift", ComputerUtilMana.canPayManaCost(cast, head, 0, false));
        addCardToZone("Perk: Thrift", head, ZoneType.Command);
        game.getAction().checkStateEffects(true);
        AssertJUnit.assertTrue("{1} less for the first spell", ComputerUtilMana.canPayManaCost(cast, head, 0, false));
    }

    @Test
    public void aFreeMulliganCostsNoCard() {
        final Player[] ps = new Player[2];
        game(ps);
        final Player head = ps[0];
        fillLibrary(head, 30);
        head.getRegisteredPlayer().setExtraFreeMulligans(1);
        head.drawCards(7);
        final LondonMulligan mulligan = new LondonMulligan(head, true); // a team game: the first one is free anyway
        mulligan.mulligan();
        AssertJUnit.assertEquals(0, mulligan.tuckCardsDuringMulligan());
        mulligan.mulligan();
        AssertJUnit.assertEquals("the perk: the second one is free too", 0, mulligan.tuckCardsDuringMulligan());
        mulligan.mulligan();
        AssertJUnit.assertEquals(1, mulligan.tuckCardsDuringMulligan());
        head.getRegisteredPlayer().setExtraFreeMulligans(0);
    }

    @Test
    public void huntersAndScavengersGetMore() {
        final HexCampaign plain = campaign(true);
        final HexEncounter plainElite = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        plainElite.elite = true;
        plain.pendingEncounter = plainElite;
        plain.resolveBattle(true);
        final HexReward before = plain.pendingReward("Ann");

        final HexCampaign c = campaign(true);
        c.player("Ann").perks.addAll(Arrays.asList("ELITE_HUNTER", "SCAVENGER"));
        final HexEncounter elite = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        elite.elite = true;
        c.pendingEncounter = elite;
        c.resolveBattle(true);
        final HexReward ann = c.pendingReward("Ann");
        AssertJUnit.assertEquals("+50% for an elite", before.gold * 150 / 100, ann.gold, 1);
        AssertJUnit.assertEquals("an elite, a hunter, a scavenger", HexCampaign.REWARD_CHOICES + 3, ann.options().size());
        AssertJUnit.assertEquals("Bob has neither", HexCampaign.REWARD_CHOICES + 1, c.pendingReward("Bob").options().size());
    }

    @Test
    public void ironWillGrowsWithTheThreatUpToTen() {
        final HexCampaign c = campaign(true);
        final HexEncounter enc = HexContent.get().randomEncounter(HexColor.RED, 0.5, new Random(2));
        enc.threat = 7;
        c.pendingEncounter = enc;
        final int life = c.partyStartLife();
        AssertJUnit.assertEquals(0, c.ironWillLife(enc));
        c.player("Ann").perks.add("IRON_WILL");
        AssertJUnit.assertEquals(life + 7, c.partyStartLife());
        enc.threat = 15;
        AssertJUnit.assertEquals(life + 10, c.partyStartLife());
        c.player("Bob").perks.add("IRON_WILL");
        AssertJUnit.assertEquals("each head with it", life + 20, c.partyStartLife());
    }
}
