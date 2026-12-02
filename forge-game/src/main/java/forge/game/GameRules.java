package forge.game;

import java.util.EnumSet;
import java.util.Set;

public class GameRules {
    private final GameType gameType;
    private boolean manaBurn;
    private boolean orderCombatants;
    private int poisonCountersToLose = 10; // is commonly 10, but turns into 15 for 2HG
    private int gamesPerMatch = 3;
    private int gamesToWinMatch = 2;
    private boolean playForAnte = false;
    private boolean matchAnteRarity = false;
    private boolean anteIncludeBasicLands = false;
    private boolean AISideboardingEnabled = false;
    private boolean sideboardForAI = false;
    private boolean allowCheatShuffle = false;
    private final Set<GameType> appliedVariants = EnumSet.noneOf(GameType.class);
    private int simTimeout = 120;
    private boolean sharedTeamTurns = false;
    private boolean streamlinedPriority = false;
    private boolean teamSharedPermanents = false;

    // it's a preference, not rule... but I could hardly find a better place for it
    private boolean useGrayText;

    // whether to warn about cards AI can't play well
    private boolean warnAboutAICards = true;

    public GameRules(final GameType type) {
        this.gameType = type;
    }

    public GameType getGameType() {
        return gameType;
    }

    public boolean hasManaBurn() {
        return manaBurn;
    }
    public void setManaBurn(final boolean manaBurn) {
        this.manaBurn = manaBurn;
    }

    public boolean hasOrderCombatants() {
        return orderCombatants;
    }
    public void setOrderCombatants(final boolean ordered) {
        this.orderCombatants = ordered;
    }

    public int getPoisonCountersToLose() {
        return hasAppliedVariant(GameType.TwoHeadedGiant) ? 15 : poisonCountersToLose; // 810.8d
    }
    public void setPoisonCountersToLose(final int amount) {
        this.poisonCountersToLose = amount;
    }

    public int getGamesPerMatch() {
        return gamesPerMatch;
    }
    public void setGamesPerMatch(final int gamesPerMatch) {
        this.gamesPerMatch = gamesPerMatch;
        this.gamesToWinMatch = gamesPerMatch / 2 + 1;
    }

    public boolean useAnte() {
        return playForAnte;
    }
    public void setPlayForAnte(final boolean useAnte) {
        this.playForAnte = useAnte;
    }

    public boolean getMatchAnteRarity() {
        return matchAnteRarity;
    }
    public void setMatchAnteRarity(final boolean matchRarity) {
        matchAnteRarity = matchRarity;
    }

    public boolean getAnteIncludeBasicLands() {
        return anteIncludeBasicLands;
    }
    public void setAnteIncludeBasicLands(final boolean includeBasicLands) {
        anteIncludeBasicLands = includeBasicLands;
    }

    public boolean getSideboardForAI() {
        return sideboardForAI;
    }
    public void setSideboardForAI(final boolean sideboard) {
        sideboardForAI = sideboard;
    }

    public boolean getAISideboardingEnabled() {
        return AISideboardingEnabled;
    }
    public void setAISideboardingEnabled(final boolean aiSideboarding) {
        AISideboardingEnabled = aiSideboarding;
    }

    public boolean isAllowCheatShuffle() {
        return allowCheatShuffle;
    }
    public void setAllowCheatShuffle(boolean allowCheatShuffle) {
        this.allowCheatShuffle = allowCheatShuffle;
    }

    public int getGamesToWinMatch() {
        return gamesToWinMatch;
    }

    public void setAppliedVariants(final Set<GameType> appliedVariants) {
        if (appliedVariants != null && !appliedVariants.isEmpty())
            this.appliedVariants.addAll(appliedVariants);
    }

    public void addAppliedVariant(final GameType variant) {
        this.appliedVariants.add(variant);
    }

    public boolean hasAppliedVariant(final GameType variant) {
        return appliedVariants.contains(variant);
    }

    public boolean hasCommander() {
        return appliedVariants.contains(GameType.Commander)
                || appliedVariants.contains(GameType.Oathbreaker)
                || appliedVariants.contains(GameType.TinyLeaders)
                || appliedVariants.contains(GameType.Brawl)
                || appliedVariants.contains(GameType.DuelCommander);
    }


    public boolean useGrayText() {
        return useGrayText;
    }
    public void setUseGrayText(final boolean useGrayText) {
        this.useGrayText = useGrayText;
    }

    public boolean warnAboutAICards() {
        return warnAboutAICards;
    }
    public void setWarnAboutAICards(final boolean warnAboutAICards) {
        this.warnAboutAICards = warnAboutAICards;
    }

    public int getSimTimeout() {
        return this.simTimeout;
    }

    public void setSimTimeout(final int duration) {
        this.simTimeout = duration;
    }

    /**
     * Teams take turns and hold priority together (CR 805), share one life total and lose together: Two-Headed Giant,
     * and Multi-Headed Giant (teams of any size, see {@link #hasTeamActingTogether()}).
     */
    public boolean hasSharedTeamTurns() {
        return sharedTeamTurns || appliedVariants.contains(GameType.TwoHeadedGiant) || appliedVariants.contains(GameType.MultiHeadedGiant);
    }

    /**
     * Multi-Headed Giant (and the shared team turns a game mode sets up itself): the heads of
     * a team hold priority, declare attackers and blockers and answer at the same time, each at its own screen,
     * instead of one after the other as in Two-Headed Giant.
     */
    public boolean hasTeamActingTogether() {
        return hasSharedTeamTurns() && (sharedTeamTurns || appliedVariants.contains(GameType.MultiHeadedGiant));
    }

    public void setSharedTeamTurns(final boolean sharedTeamTurns) {
        this.sharedTeamTurns = sharedTeamTurns;
    }

    /**
     * Shared team turns with team permanents (an option a game mode may set): for what a card says about the permanents "you
     * control", the permanents of the whole team count. Each permanent keeps its real controller: it still counts as
     * one "you don't control" or "another player controls", and only its controller attacks with it, taps it for a
     * cost or sacrifices it. See {@link forge.game.player.Player#sharesPermanentsWith}.
     */
    public boolean hasTeamSharedPermanents() {
        return teamSharedPermanents && hasSharedTeamTurns();
    }

    public void setTeamSharedPermanents(final boolean teamSharedPermanents) {
        this.teamSharedPermanents = teamSharedPermanents;
    }

    /**
     * Streamlined priority (an option a game mode may set): the players' screens auto-pass when they can't do
     * anything, skip the pauses between steps and stop at fewer phases, without touching their
     * saved preferences.
     */
    public boolean hasStreamlinedPriority() {
        return streamlinedPriority;
    }

    public void setStreamlinedPriority(final boolean streamlinedPriority) {
        this.streamlinedPriority = streamlinedPriority;
    }
}
