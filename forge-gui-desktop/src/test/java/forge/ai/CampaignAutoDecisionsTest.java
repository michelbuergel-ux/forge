package forge.ai;

import org.testng.AssertJUnit;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.player.Player;
import forge.gamemodes.hexcrawl.HexCampaign;
import forge.gamemodes.hexcrawl.HexCampaignIO;
import forge.gamemodes.hexcrawl.HexPlayer;
import forge.player.AutoYieldStore.TriggerDecision;
import forge.player.CampaignAutoDecisions;
import forge.player.LobbyPlayerHuman;
import forge.player.PlayerControllerHuman;

/** Hydra Adventure: auto-yields and "Always Yes"/"Always No" are kept with the campaign, for all of its fights. */
public class CampaignAutoDecisionsTest extends AITest {

    @AfterMethod
    public void deactivate() {
        CampaignAutoDecisions.deactivate();
    }

    private static PlayerControllerHuman headController(final Game game, final Player p, final String head) {
        return new PlayerControllerHuman(game, p, new LobbyPlayerHuman(head));
    }

    @Test
    public void testDecisionsAreKeptForTheHeadAcrossFightsByAbility() {
        final HexPlayer head = new HexPlayer("Ann", false);
        CampaignAutoDecisions.activate(name -> name.equals("Ann") ? head.autoDecisions() : null, null);

        final Game fight1 = initAndCreateGame();
        final PlayerControllerHuman ann1 = headController(fight1, fight1.getPlayers().get(0), "Ann");
        AssertJUnit.assertTrue("a campaign's keys are ability keys", ann1.getYieldController().isAbilityScope());
        ann1.getYieldController().setShouldAutoYield("Llanowar Elves (id=12): Add {G}.", true, false);
        ann1.getYieldController().setTriggerDecision("Soul Warden (id=7): You gain 1 life.", TriggerDecision.ACCEPT, false);
        AssertJUnit.assertTrue(head.autoDecisions().hasYield("Add {G}."));

        // the next fight: other card ids, the same decisions
        final Game fight2 = initAndCreateGame();
        final PlayerControllerHuman ann2 = headController(fight2, fight2.getPlayers().get(0), "Ann");
        ann2.getYieldController().clearAutoYields(); // what the end of a fight does
        AssertJUnit.assertTrue(ann2.getYieldController().shouldAutoYield("Llanowar Elves (id=40): Add {G}."));
        AssertJUnit.assertEquals(TriggerDecision.ACCEPT, ann2.getYieldController().getTriggerDecision("Soul Warden (id=41): You gain 1 life."));

        // another head has decisions of its own
        final PlayerControllerHuman bob = headController(fight2, fight2.getPlayers().get(1), "Bob");
        AssertJUnit.assertFalse(bob.getYieldController().shouldAutoYield("Llanowar Elves (id=40): Add {G}."));

        // outside the campaign the decisions are not used
        CampaignAutoDecisions.deactivate();
        final PlayerControllerHuman outside = headController(fight2, fight2.getPlayers().get(0), "Ann");
        AssertJUnit.assertFalse(outside.getYieldController().shouldAutoYield("Llanowar Elves (id=40): Add {G}."));
    }

    @Test
    public void testTheDecisionsAreSavedWithTheCampaign() {
        final HexPlayer head = new HexPlayer("Ann", false);
        head.autoDecisions().setYield("Add {G}.", true);
        head.autoDecisions().setTrigger("You gain 1 life.", TriggerDecision.DECLINE);
        final HexCampaign campaign = HexCampaign.create("decisions", 1L, 3, java.util.List.of(head));
        final HexCampaign loaded = HexCampaignIO.fromJson(HexCampaignIO.toJson(campaign));
        final HexPlayer again = loaded.player("Ann");
        AssertJUnit.assertTrue(again.autoDecisions().hasYield("Add {G}."));
        AssertJUnit.assertEquals(TriggerDecision.DECLINE, again.autoDecisions().getTrigger("You gain 1 life."));

        // an older save has none: there are none
        final com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(HexCampaignIO.toJson(campaign)).getAsJsonObject();
        for (final com.google.gson.JsonElement p : json.getAsJsonArray("players")) {
            p.getAsJsonObject().remove("autoDecisions");
        }
        final HexPlayer older = HexCampaignIO.fromJson(json.toString()).player("Ann");
        AssertJUnit.assertNotNull(older.autoDecisions());
    }

    @Test
    public void testAGuestSeesOnlyItsOwnHeadsDecisions() {
        final CampaignAutoDecisions.Decisions own = new CampaignAutoDecisions.Decisions();
        own.setYield("Add {G}.", true);
        CampaignAutoDecisions.activate(name -> name.equals("Guest") ? own : null, "Guest");
        AssertJUnit.assertSame(own, CampaignAutoDecisions.forOwnHead());
        AssertJUnit.assertNull(CampaignAutoDecisions.forHead("Host"));
    }
}
