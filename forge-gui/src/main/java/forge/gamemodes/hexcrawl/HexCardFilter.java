package forge.gamemodes.hexcrawl;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import forge.card.CardRarity;
import forge.card.ColorSet;
import forge.card.MagicColor;
import forge.item.PaperCard;

/**
 * A filter of cards by what was typed (see {@link HexCardSearch}), colour, kind, rarity and mana value. In each group
 * the chosen entries are alternatives (a white or a blue card); a group with none chosen lets every card through.
 */
public final class HexCardFilter {
    /** The colours in the order of the pills: white, blue, black, red, green; then 5 colourless and 6 multicoloured. */
    public static final byte[] COLORS = { MagicColor.WHITE, MagicColor.BLUE, MagicColor.BLACK, MagicColor.RED, MagicColor.GREEN };
    public static final int COLORLESS = 5;
    public static final int MULTICOLORED = 6;
    /** The mana value pills: 0–1, 2, 3, 4, 5, 6 and more. */
    public static final String[] MANA_VALUES = { "0–1", "2", "3", "4", "5", "6+" };

    public String query = "";
    public final Set<Integer> colors = new HashSet<>();
    public final Set<HexCardGroups.Kind> kinds = EnumSet.noneOf(HexCardGroups.Kind.class);
    public final Set<CardRarity> rarities = EnumSet.noneOf(CardRarity.class);
    public final Set<Integer> manaValues = new HashSet<>();

    /** The mana value pill of a card's mana value. */
    public static int manaPill(final int manaValue) {
        return manaValue <= 1 ? 0 : Math.min(MANA_VALUES.length - 1, manaValue - 1);
    }

    /** Nothing typed, nothing chosen: every card goes through. */
    public boolean isEmpty() {
        return (query == null || query.trim().isEmpty()) && colors.isEmpty() && kinds.isEmpty() && rarities.isEmpty() && manaValues.isEmpty();
    }

    public void clear() {
        query = "";
        colors.clear();
        kinds.clear();
        rarities.clear();
        manaValues.clear();
    }

    /** Does the card go through? No card (unknown) only when the filter is empty. */
    public boolean matches(final PaperCard card) {
        if (card == null) {
            return isEmpty();
        }
        if (!HexCardSearch.matches(card, query)) {
            return false;
        }
        if (!kinds.isEmpty() && !kinds.contains(HexCardGroups.kindOf(card.getRules()))) {
            return false;
        }
        if (!rarities.isEmpty()) {
            // a basic land counts as common
            final CardRarity rarity = card.getRarity() == CardRarity.BasicLand ? CardRarity.Common : card.getRarity();
            if (!rarities.contains(rarity)) {
                return false;
            }
        }
        if (!manaValues.isEmpty() && !manaValues.contains(manaPill(card.getRules().getManaCost().getCMC()))) {
            return false;
        }
        if (!colors.isEmpty()) {
            final ColorSet color = card.getRules().getColor();
            boolean any = colors.contains(COLORLESS) && color.isColorless() || colors.contains(MULTICOLORED) && color.isMulticolor();
            for (int i = 0; i < COLORS.length && !any; i++) {
                any = colors.contains(i) && color.hasAnyColor(COLORS[i]);
            }
            return any;
        }
        return true;
    }
}
