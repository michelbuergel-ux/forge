package forge.game.mulligan;

import forge.game.player.Player;
import forge.game.zone.ZoneType;

public class ParisMulligan extends AbstractMulligan {
    public ParisMulligan(Player p, boolean firstMullFree) {
        super(p, firstMullFree);
    }

    public boolean canMulligan() {
        return !kept && !player.getZone(ZoneType.Hand).isEmpty();
    }

    public int handSizeAfterNextMulligan() {
        // each free mulligan gives a card back (min: as before with one free mulligan, also when asked ahead of the first)
        return player.getMaxHandSize() - timesMulliganed + Math.min(freeMulligans(), Math.max(timesMulliganed, 1));
    }
}
