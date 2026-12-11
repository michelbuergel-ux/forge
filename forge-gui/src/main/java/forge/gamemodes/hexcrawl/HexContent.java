package forge.gamemodes.hexcrawl;

import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import forge.card.CardRarity;
import forge.card.CardRules;
import forge.card.CardType;
import forge.card.MagicColor;
import forge.deck.Deck;
import forge.deck.io.DeckSerializer;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import forge.model.FModel;
import forge.util.FileUtil;

/**
 * Everything the hex campaign takes from Forge's data: the enemies and bosses of the
 * Adventure mode (with their decks), the card pool for shops and starter decks, and prices.
 */
public final class HexContent {
    private static final class Enemy {
        String name;
        String deck;
        int life;
        String colors = "";
        String sprite;
        /** Items of the Adventure mode the enemy is equipped with. */
        List<String> equipment = new ArrayList<>();
        /** What a boss says before the fight and after winning it (Adventure data), or null. */
        String bossIntro;
        String bossInsult;
        /** The Adventure mode's doppelganger: it plays with its opponent's deck. */
        boolean copyPlayerDeck;
    }

    public static final int CARDS_PER_SHOP = 8;
    public static final int RELICS_PER_TOWN = 3;
    /** The slot of the Vanguard avatars: one per head, worn in the command zone. */
    public static final String AVATAR_SLOT = "Avatar";
    private static final Set<String> RELIC_SLOTS = new HashSet<>(java.util.Arrays.asList("Head", "Left", "Right", "Neck", "Body", "Boots", AVATAR_SLOT));
    /** The highest tier of a relic (II and III are the stronger ones of New Game Plus). */
    public static final int MAX_RELIC_TIER = 3;

    private static final Map<HexColor, String> BOSS_NAMES = new EnumMap<>(HexColor.class);
    static {
        BOSS_NAMES.put(HexColor.WHITE, "Akroma");
        BOSS_NAMES.put(HexColor.BLUE, "Lorthos");
        BOSS_NAMES.put(HexColor.BLACK, "Griselbrand");
        BOSS_NAMES.put(HexColor.RED, "Lathliss");
        BOSS_NAMES.put(HexColor.GREEN, "Ghalta");
        BOSS_NAMES.put(HexColor.COLORLESS, "Emrakul");
    }

    /** What each archmage brings to its fight in the command zone, as in its Adventure castle. */
    private static final Map<HexColor, String> BOSS_PRESENCE = new EnumMap<>(HexColor.class);
    /** What each archmage does once its life is down to half (the campaign's own cards). */
    private static final Map<HexColor, String> BOSS_PHASE_TWO = new EnumMap<>(HexColor.class);
    static {
        BOSS_PRESENCE.put(HexColor.WHITE, "Akroma's Presence");
        BOSS_PRESENCE.put(HexColor.BLUE, "Lorthos' Presence");
        BOSS_PRESENCE.put(HexColor.BLACK, "Griselbrand's Presence");
        BOSS_PRESENCE.put(HexColor.RED, "Lathliss' Presence");
        BOSS_PRESENCE.put(HexColor.GREEN, "Ghalta's Presence");
        BOSS_PRESENCE.put(HexColor.COLORLESS, "Emrakul's Awakening");
        BOSS_PHASE_TWO.put(HexColor.WHITE, "Akroma Awakened");
        BOSS_PHASE_TWO.put(HexColor.BLUE, "Lorthos Awakened");
        BOSS_PHASE_TWO.put(HexColor.BLACK, "Griselbrand Awakened");
        BOSS_PHASE_TWO.put(HexColor.RED, "Lathliss Awakened");
        BOSS_PHASE_TWO.put(HexColor.GREEN, "Ghalta Awakened");
        BOSS_PHASE_TWO.put(HexColor.COLORLESS, "Emrakul Unbound");
    }
    /** Emrakul in New Game Plus: the presence of the harder Adventure difficulties. */
    private static final String EMRAKUL_HARD_PRESENCE = "Emrakul's Presence";

    /**
     * Arzakon, Shandalar's Doom: the secret lord the five wizards of the old Shandalar served. He comes from the
     * Adventure mode's "Shandalar Old Border" plane (his deck there; his sprite is a common one) and waits behind
     * Emrakul in a cycle whose five-colour dungeon was cleared.
     */
    public static final String ARZAKON = "Arzakon";
    private static final String ARZAKON_PLANE = "Shandalar Old Border";
    private static final String ARZAKON_ENTRY = "Arzakon, Shandalar's Doom";
    /** His life: more than Emrakul's (the Adventure mode's 200 are meant for one player and three games). */
    public static final int ARZAKON_LIFE = 150;
    public static final int ARZAKON_GOLD = 1000;
    /** In play on his side from the start: the planeswalker himself; in the command zone his presence and his awakening. */
    public static final String ARZAKON_CARD = "Arzakon";
    /** His presence in the first cycle: it conjures Arzakon's Platinum Angel each of his turns when he has none. */
    private static final String ARZAKON_PRESENCE = "Arzakon's Presence";
    /** In the second cycle: Arzakon's Darksteel Angel instead (indestructible, and no poison for him). */
    private static final String ARZAKON_DREAD_PRESENCE = "Arzakon's Dread Presence";
    /** From the third cycle on: Arzakon's Blightsteel Angel (infect, and it attacks). */
    private static final String ARZAKON_BLIGHTED_PRESENCE = "Arzakon's Blighted Presence";
    private static final String ARZAKON_PHASE_TWO = "Arzakon Unleashed";
    /** The key of his trophy (the others are keyed by their boss's colour). */
    public static final String ARZAKON_TROPHY = "ARZAKON";
    private Enemy arzakon;
    /** Number of the Adventure mode's general boss intro lines (AdvBossIntro1..n) and insults. */
    private static final int BOSS_INTRO_LINES = 35;
    private static final int BOSS_INSULT_LINES = 44;

    private static HexContent instance;

    private final Map<String, Enemy> enemies = new HashMap<>();
    private final Map<HexColor, List<Enemy>> enemiesByColor = new EnumMap<>(HexColor.class);
    private final Map<HexColor, Map<CardRarity, List<PaperCard>>> cardsByColor = new EnumMap<>(HexColor.class);
    private final Map<String, Integer> listedPrices = new HashMap<>();
    private final Map<HexShopType, Map<HexColor, Map<CardRarity, List<PaperCard>>>> cardsByShop = new EnumMap<>(HexShopType.class);
    /** The multicoloured cards of each shop (lands by the colours of their mana), sold in the towns of their colours. */
    private final Map<HexShopType, List<PaperCard>> goldByShop = new EnumMap<>(HexShopType.class);
    private final List<Enemy> miniBosses = new ArrayList<>();
    private final Map<String, HexRelic> relics = new java.util.LinkedHashMap<>();
    /** What every item of the Adventure mode puts onto the battlefield at the start of a fight, by item name. */
    private final Map<String, List<String>> itemStartCards = new HashMap<>();

    public static synchronized HexContent get() {
        if (instance == null) {
            instance = new HexContent();
        }
        return instance;
    }

    private HexContent() {
        HexCustomCards.loadOnce(); // the bosses' presence and phase cards
        loadEnemies();
        loadCards();
        loadPrices();
        loadRelics();
    }

    private static String dir() {
        return ForgeConstants.ADVENTURE_COMMON_DIR;
    }

    private void loadEnemies() {
        try (Reader reader = new FileReader(dir() + "world" + File.separator + "enemies.json", java.nio.charset.StandardCharsets.UTF_8)) {
            final JsonArray all = JsonParser.parseReader(reader).getAsJsonArray();
            for (final JsonElement el : all) {
                final JsonObject o = el.getAsJsonObject();
                if (!o.has("name") || !o.has("deck") || !o.get("deck").isJsonArray() || o.getAsJsonArray("deck").size() == 0) {
                    continue;
                }
                final Enemy e = new Enemy();
                e.name = o.get("name").getAsString();
                // some enemies only have a recipe (.json) for a generated deck; we need a real deck file
                for (final JsonElement d : o.getAsJsonArray("deck")) {
                    final String path = d.getAsString();
                    if (path.endsWith(".dck") && new File(dir() + path).isFile()) {
                        e.deck = path;
                        break;
                    }
                }
                e.life = o.has("life") ? o.get("life").getAsInt() : 20;
                e.colors = o.has("colors") && o.get("colors").isJsonPrimitive() ? o.get("colors").getAsString() : "";
                e.sprite = o.has("sprite") && o.get("sprite").isJsonPrimitive() ? o.get("sprite").getAsString() : null;
                e.copyPlayerDeck = o.has("copyPlayerDeck") && o.get("copyPlayerDeck").getAsBoolean();
                e.bossIntro = o.has("bossIntro") && o.get("bossIntro").isJsonPrimitive() ? cleanLine(o.get("bossIntro").getAsString()) : null;
                e.bossInsult = o.has("bossInsult") && o.get("bossInsult").isJsonPrimitive() ? cleanLine(o.get("bossInsult").getAsString()) : null;
                if (o.has("equipment") && o.get("equipment").isJsonArray()) {
                    for (final JsonElement item : o.getAsJsonArray("equipment")) {
                        e.equipment.add(item.getAsString());
                    }
                }
                if (e.deck != null) {
                    enemies.put(e.name, e);
                    if (e.copyPlayerDeck && doppelgangerEnemy == null) {
                        doppelgangerEnemy = e; // not a wanderer of its own: it turns up in place of one (HexCampaign#scout)
                    }
                    if (e.deck.startsWith("decks/miniboss/")) {
                        miniBosses.add(e); // the named enemies the towns put a bounty on
                    }
                }
            }
        } catch (final Exception ex) {
            throw new IllegalStateException("Could not read the adventure enemies", ex);
        }
        loadArzakon();

        for (final HexColor color : HexColor.values()) {
            final List<Enemy> list = new ArrayList<>();
            final File biome = new File(dir() + "world" + File.separator + "biomes" + File.separator + color.getBiome() + ".json");
            try (Reader reader = new FileReader(biome, java.nio.charset.StandardCharsets.UTF_8)) {
                final JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                final Set<String> seen = new HashSet<>();
                for (final JsonElement el : o.getAsJsonArray("enemies")) {
                    final Enemy e = enemies.get(el.getAsString());
                    // ordinary wanderers only: bosses and mini bosses have their own decks folder
                    if (e != null && e.deck.startsWith("decks/standard/") && !e.copyPlayerDeck && seen.add(e.name)) {
                        list.add(e);
                    }
                }
            } catch (final Exception ex) {
                throw new IllegalStateException("Could not read biome " + biome, ex);
            }
            list.sort((a, b) -> a.life != b.life ? Integer.compare(a.life, b.life) : a.name.compareTo(b.name));
            enemiesByColor.put(color, list);
        }
        miniBosses.sort((a, b) -> a.name.compareTo(b.name));
    }

    private void loadCards() {
        for (final HexColor color : HexColor.values()) {
            cardsByColor.put(color, new EnumMap<>(CardRarity.class));
        }
        final List<PaperCard> all = new ArrayList<>(FModel.getMagicDb().getCommonCards().getUniqueCards());
        all.sort((a, b) -> a.getName().compareTo(b.getName())); // a stable order, so seeds are reproducible
        for (final PaperCard card : all) {
            final CardRules rules = card.getRules();
            if (rules == null) {
                continue;
            }
            if (needsCommander(rules)) {
                continue; // the campaign has no commanders: such cards would do nothing
            }
            if (rules.isCustom()) {
                continue; // the Adventure mode's and the campaign's own cards (Arzakon's angels): never in a shop or a reward
            }
            final CardType type = rules.getType();
            sortIntoShop(card, rules);
            final boolean playable = type.isCreature() || type.isInstant() || type.isSorcery() || type.isEnchantment()
                    || type.isArtifact() || type.isPlaneswalker();
            if (!playable || type.isLand() || rules.getAiHints().getRemAIDecks()) {
                continue;
            }
            final CardRarity rarity = card.getRarity();
            if (rarity != CardRarity.Common && rarity != CardRarity.Uncommon && rarity != CardRarity.Rare && rarity != CardRarity.MythicRare) {
                continue;
            }
            final HexColor color = colorOf(rules.getColor().getColor());
            if (color == null) {
                continue;
            }
            cardsByColor.get(color).computeIfAbsent(rarity, k -> new ArrayList<>()).add(card);
        }
    }

    /**
     * Cards that only work with a commander: they speak of "commander" (lieutenants, Command Tower,
     * partners and the like), or they are or choose a Background. The campaign leaves them out of
     * its shops, starter decks and rewards.
     */
    public static boolean needsCommander(final CardRules rules) {
        if (rules == null) {
            return false;
        }
        // the rules text, not its reminders: partner's "(You can have two commanders if both have partner.)" is no
        // reason to leave a creature out, the card plays well without commanders
        final String oracle = rules.getOracleText() == null ? null : rules.getOracleText().replaceAll("\\([^)]*\\)", "");
        return (oracle != null && oracle.toLowerCase(java.util.Locale.ROOT).contains("commander"))
                || rules.canBeBackground() || rules.hasKeyword("Choose a Background");
    }

    /** Puts a card on the shelf of the shop that deals in its kind. */
    private void sortIntoShop(final PaperCard card, final CardRules rules) {
        final CardRarity rarity = card.getRarity();
        if (rarity != CardRarity.Common && rarity != CardRarity.Uncommon && rarity != CardRarity.Rare && rarity != CardRarity.MythicRare) {
            return;
        }
        if (rules.getAiHints().getRemAIDecks()) {
            return;
        }
        final CardType type = rules.getType();
        final HexShopType shop;
        if (type.isLand()) {
            shop = type.isBasicLand() ? null : HexShopType.LAND;
        } else if (type.isPlaneswalker()) {
            shop = HexShopType.PLANESWALKER; // also the rare planeswalker creatures and artifacts
        } else if (type.isCreature()) {
            shop = HexShopType.CREATURE;
        } else if (type.isArtifact()) {
            shop = HexShopType.ARTIFACT;
        } else if (type.isEnchantment()) {
            shop = HexShopType.ENCHANTMENT;
        } else if (type.isSorcery()) {
            shop = HexShopType.SORCERY;
        } else if (type.isInstant()) {
            shop = HexShopType.INSTANT;
        } else {
            shop = null;
        }
        if (shop == null) {
            return;
        }
        if (shopNames.add(card.getName())) {
            shopCards.add(card); // what the shops may sell, the archivist gets (see archivistCards)
        }
        // a land belongs to the colour of the mana it makes
        final byte bits = colorBits(shop, rules);
        if (Integer.bitCount(bits) >= 2) {
            goldByShop.computeIfAbsent(shop, k -> new ArrayList<>()).add(card); // multicoloured: the towns of its colours
            return;
        }
        final HexColor color = colorOf(bits);
        if (color == null) {
            return;
        }
        cardsByShop.computeIfAbsent(shop, k -> new EnumMap<>(HexColor.class))
                .computeIfAbsent(color, k -> new EnumMap<>(CardRarity.class))
                .computeIfAbsent(rarity, k -> new ArrayList<>()).add(card);
    }

    /** The colours a card counts for in the shops: its colour, a land's the colours of its mana. */
    private static byte colorBits(final HexShopType shop, final CardRules rules) {
        return shop == HexShopType.LAND ? rules.getColorIdentity().getColor() : rules.getColor().getColor();
    }

    static byte bitOf(final HexColor color) {
        switch (color) {
            case WHITE: return MagicColor.WHITE;
            case BLUE: return MagicColor.BLUE;
            case BLACK: return MagicColor.BLACK;
            case RED: return MagicColor.RED;
            case GREEN: return MagicColor.GREEN;
            default: return 0;
        }
    }

    private static HexColor colorOf(final byte c) {
        if (c == MagicColor.COLORLESS) { return HexColor.COLORLESS; }
        if (c == MagicColor.WHITE) { return HexColor.WHITE; }
        if (c == MagicColor.BLUE) { return HexColor.BLUE; }
        if (c == MagicColor.BLACK) { return HexColor.BLACK; }
        if (c == MagicColor.RED) { return HexColor.RED; }
        if (c == MagicColor.GREEN) { return HexColor.GREEN; }
        return null; // multicoloured cards are not sold in the single coloured towns
    }

    /** The card that wakes a boss at half its life (its phase two), or null for any other enemy. */
    public String phaseTwoCard(final HexEncounter enc) {
        return enc == null || !enc.boss ? null : enc.secretBoss ? ARZAKON_PHASE_TWO : BOSS_PHASE_TWO.get(enc.color);
    }

    /** The relics of the Hex Campaign: its own file, so that nothing here depends on (or changes) the Adventure mode's items. */
    public static final String RELICS_FILE = ForgeConstants.RES_DIR + "hexcrawl" + File.separator + "relics.json";

    /**
     * Reads the relics (res/hexcrawl/relics.json): the ordinary ones, their stronger versions for New Game Plus and
     * the Vanguard avatars. A relic whose cards Forge does not know is left out. The equipment of the enemies still
     * comes from the Adventure mode's items, like the enemies themselves.
     */
    private void loadRelics() {
        loadEnemyEquipment();
        final File f = new File(RELICS_FILE);
        if (!f.isFile()) {
            return;
        }
        try (Reader reader = new FileReader(f, java.nio.charset.StandardCharsets.UTF_8)) {
            final HexRelic[] all = new com.google.gson.Gson().fromJson(reader, HexRelic[].class);
            for (final HexRelic relic : all) {
                if (relic == null || relic.name == null || !RELIC_SLOTS.contains(relic.slot) || relic.price <= 0) {
                    continue;
                }
                boolean known = relic.avatar == null || findAvatar(relic.avatar) != null;
                for (final String card : relic.battlefield) {
                    known &= findStartCard(card) != null;
                }
                for (final String card : relic.command) {
                    known &= findStartCard(card) != null;
                }
                for (final String card : relic.enemyBattlefield) {
                    known &= findStartCard(card) != null;
                }
                for (final String card : relic.randomCards) {
                    known &= findStartCard(card) != null;
                }
                if (!known) {
                    continue;
                }
                if (relic.description == null) {
                    relic.description = relic.avatar == null ? "" : avatarText(relic.avatar);
                }
                relics.put(relic.name, relic);
            }
        } catch (final Exception ex) {
            ex.printStackTrace(); // the campaign works without relics
        }
    }

    /** The cards of the Adventure mode's items, which the enemies are equipped with. */
    private void loadEnemyEquipment() {
        final File f = new File(dir() + "world" + File.separator + "items.json");
        if (!f.isFile()) {
            return;
        }
        try (Reader reader = new FileReader(f, java.nio.charset.StandardCharsets.UTF_8)) {
            for (final JsonElement el : JsonParser.parseReader(reader).getAsJsonArray()) {
                final JsonObject o = el.getAsJsonObject();
                if (o.has("name") && o.has("effect") && o.getAsJsonObject("effect").has("startBattleWithCard")) {
                    final List<String> cards = new ArrayList<>();
                    for (final JsonElement c : o.getAsJsonObject("effect").getAsJsonArray("startBattleWithCard")) {
                        if (findStartCard(c.getAsString()) != null) {
                            cards.add(c.getAsString());
                        }
                    }
                    itemStartCards.put(o.get("name").getAsString(), cards);
                }
            }
        } catch (final Exception ex) {
            ex.printStackTrace(); // the enemies then fight without their equipment
        }
    }

    /** A Vanguard card by name, or null. */
    public PaperCard findAvatar(final String name) {
        try {
            for (final PaperCard card : FModel.getAvatarPool().toFlatList()) {
                if (card.getName().equals(name)) {
                    return card;
                }
            }
        } catch (final RuntimeException e) {
            // no avatars
        }
        return null;
    }

    private String avatarText(final String name) {
        final PaperCard card = findAvatar(name);
        final String text = card == null ? null : card.getRules().getOracleText();
        // without the card's "Hand +1, life +7": the relic shows its hand and life on lines of their own
        return text == null ? "" : text.replace("\\n", "\n").replaceFirst("^Hand [+-]\\d+, life [+-]\\d+\\s*", "").trim();
    }

    /**
     * A relic as it is offered in this cycle: in New Game Plus its stronger versions (tier II from the second cycle,
     * III from the third) come up, each step with an even chance.
     */
    public HexRelic upgrade(final HexRelic relic, final int cycle, final Random rnd) {
        HexRelic result = relic;
        for (int tier = 2; tier <= Math.min(MAX_RELIC_TIER, cycle); tier++) {
            final HexRelic stronger = relics.get(relic.name + (tier == 2 ? " II" : " III"));
            if (stronger == null || !rnd.nextBoolean()) {
                break;
            }
            result = stronger;
        }
        return result;
    }

    /** The cards to show for a relic: its avatar, then what it puts into play (its own cards, then the enemy's), each once. */
    public List<forge.item.IPaperCard> relicPictures(final HexRelic relic, final int max) {
        final List<forge.item.IPaperCard> result = new ArrayList<>();
        if (relic.avatar != null) {
            final PaperCard avatar = findAvatar(relic.avatar);
            if (avatar != null) {
                result.add(avatar);
            }
        }
        final List<String> cards = new ArrayList<>(relic.battlefield);
        cards.addAll(relic.command);
        cards.addAll(relic.randomCards);
        cards.addAll(relic.enemyBattlefield);
        for (final String id : cards) {
            final forge.item.IPaperCard card = findStartCard(id);
            if (card != null && !result.contains(card) && result.size() < max) {
                result.add(card);
            }
        }
        return result;
    }

    /** The ordinary relics of the first cycle (see {@link #ordinaryRelics(int)}). */
    public List<HexRelic> ordinaryRelics() {
        return ordinaryRelics(1);
    }

    /**
     * The ordinary relics (tier 1, no avatars) offered in this cycle of the campaign, in a stable order: what shops,
     * shrines and wanted enemies draw from.
     */
    public List<HexRelic> ordinaryRelics(final int cycle) {
        final List<HexRelic> result = new ArrayList<>();
        for (final HexRelic relic : allRelics()) {
            if (relic.tier <= 1 && relic.avatar == null && relic.trophy == null && relic.fromCycle <= cycle && !relic.hidden) {
                result.add(relic);
            }
        }
        return result;
    }

    /**
     * The ordinary relics that chests, treasure rooms and ruined shrines may hold: those of {@link #ordinaryRelics(int)}
     * that put no Power into play (see {@link #grantsPower}). Those are sold by the relic dealers only, at a high price.
     */
    public List<HexRelic> eventRelics(final int cycle) {
        final List<HexRelic> result = new ArrayList<>();
        for (final HexRelic relic : ordinaryRelics(cycle)) {
            if (!grantsPower(relic)) {
                result.add(relic);
            }
        }
        return result;
    }

    private static final java.util.regex.Pattern MOX = java.util.regex.Pattern.compile("\\bMox\\b");

    /** Does the relic put a Mox or a Black Lotus into play (its own cards, or those drawn at random for every fight)? */
    public static boolean grantsPower(final HexRelic relic) {
        final List<String> cards = new ArrayList<>(relic.battlefield);
        cards.addAll(relic.command);
        cards.addAll(relic.randomCards);
        for (final String id : cards) {
            final String name = id.split("\\|")[0];
            if ("Black Lotus".equals(name) || MOX.matcher(name).find()) {
                return true;
            }
        }
        return false;
    }

    /** The trophy a boss of this colour leaves, at a tier from 1 to 3; null if there is none. */
    public HexRelic trophy(final HexColor color, final int tier) {
        return trophy(color.name(), tier);
    }

    /** A trophy by its key (its boss's colour, or {@link #ARZAKON_TROPHY}) and tier, or null. */
    public HexRelic trophy(final String key, final int tier) {
        for (final HexRelic relic : allRelics()) {
            if (key != null && key.equals(relic.trophy) && relic.tier == tier) {
                return relic;
            }
        }
        return null;
    }

    /** A boss's trophy: never sold, only won (and worn or put away). */
    public boolean isTrophy(final String relicName) {
        final HexRelic relic = relics.get(relicName);
        return relic != null && relic.trophy != null;
    }

    /** The avatars, in a stable order; only those the AI plays well for an AI head. */
    public List<HexRelic> avatars(final boolean forAi) {
        final List<HexRelic> result = new ArrayList<>();
        for (final HexRelic relic : allRelics()) {
            if (relic.avatar != null && relic.trophy == null && (relic.aiPlayable || !forAi)) {
                result.add(relic);
            }
        }
        return result;
    }

    /** A card or a token an item puts onto the battlefield, by the name the Adventure data uses. */
    public forge.item.IPaperCard findStartCard(final String name) {
        try {
            final PaperCard card = FModel.getMagicDb().getCommonCards().getCard(name);
            if (card != null) {
                return card;
            }
            return FModel.getMagicDb().getAllTokens().getToken(name);
        } catch (final RuntimeException e) {
            return null;
        }
    }

    private void loadPrices() {
        final File f = new File(dir() + "world" + File.separator + "cardprices.txt");
        if (!f.isFile()) {
            return;
        }
        for (final String line : FileUtil.readFile(f)) {
            final int idx = line.lastIndexOf('=');
            if (idx <= 0) {
                continue;
            }
            try {
                listedPrices.put(line.substring(0, idx).trim(), Integer.parseInt(line.substring(idx + 1).trim()));
            } catch (final NumberFormatException ignored) {
                // a comment or a broken line
            }
        }
    }

    // ------------------------------------------------------------------ enemies

    public String getBossName(final HexColor color) {
        return BOSS_NAMES.get(color);
    }

    public HexEncounter bossEncounter(final HexColor color) {
        final Enemy e = enemies.get(BOSS_NAMES.get(color));
        if (e == null) {
            throw new IllegalStateException("Boss not found: " + BOSS_NAMES.get(color));
        }
        final HexEncounter enc = toEncounter(e, color);
        enc.boss = true;
        enc.gold = color == HexColor.COLORLESS ? 500 : 200;
        enc.intro = e.bossIntro;
        enc.insult = e.bossInsult;
        return enc;
    }

    /** Reads Arzakon from the Old Border plane; without that plane (or his deck) he stays away. */
    private void loadArzakon() {
        final File file = new File(ForgeConstants.ADVENTURE_DIR + ARZAKON_PLANE + File.separator + "world" + File.separator + "enemies.json");
        try (Reader reader = new FileReader(file, java.nio.charset.StandardCharsets.UTF_8)) {
            for (final JsonElement el : JsonParser.parseReader(reader).getAsJsonArray()) {
                final JsonObject o = el.getAsJsonObject();
                if (!o.has("name") || !ARZAKON_ENTRY.equals(o.get("name").getAsString()) || !o.has("deck") || !o.get("deck").isJsonArray()) {
                    continue;
                }
                for (final JsonElement d : o.getAsJsonArray("deck")) {
                    // below the plane's folder; the campaign reads decks from the common one
                    final String path = ".." + File.separator + ARZAKON_PLANE + File.separator + d.getAsString();
                    if (path.endsWith(".dck") && new File(dir() + path).isFile()) {
                        final Enemy e = new Enemy();
                        e.name = ARZAKON;
                        e.deck = path;
                        e.life = ARZAKON_LIFE;
                        e.colors = "WUBRG";
                        e.sprite = o.has("sprite") && o.get("sprite").isJsonPrimitive() ? o.get("sprite").getAsString() : null;
                        arzakon = e;
                        enemies.putIfAbsent(ARZAKON, e); // for his sprite
                        return;
                    }
                }
            }
        } catch (final Exception ex) {
            arzakon = null; // the campaign works without him
        }
    }

    /** Arzakon, as an enemy to fight (a boss, with his planeswalker in play), or null if he could not be read. */
    public HexEncounter arzakonEncounter() {
        if (arzakon == null) {
            return null;
        }
        final HexEncounter enc = toEncounter(arzakon, HexColor.COLORLESS);
        enc.boss = true;
        enc.secretBoss = true;
        enc.archenemy = true; // alone against the party, with schemes; his life stays his own (see HexCampaign#enemyLife)
        enc.gold = ARZAKON_GOLD;
        if (findStartCard(ARZAKON_CARD) != null) {
            enc.startCards.add(ARZAKON_CARD);
        }
        final forge.util.Localizer loc = forge.util.Localizer.getInstance();
        enc.intro = loc.getMessage("lblHexArzakonIntro");
        enc.insult = loc.getMessage("lblHexArzakonInsult");
        return enc;
    }

    /** Arzakon's angels by cycle (the last for every later one), and what each is worth. */
    private static final String[] ARZAKON_ANGELS = { "Arzakon's Platinum Angel", "Arzakon's Darksteel Angel", "Arzakon's Blightsteel Angel" };
    private static final int[] ARZAKON_ANGEL_PRICES = { 1000, 2000, 3000 };

    /** The angel Arzakon conjures in this cycle; beating him gives every head one. */
    public static String arzakonAngel(final int cycle) {
        return ARZAKON_ANGELS[Math.max(1, Math.min(ARZAKON_ANGELS.length, cycle)) - 1];
    }

    /** One of Arzakon's angels: a reward for beating him only (never in a shop, never lost in a fight). */
    public static boolean isArzakonAngel(final String cardName) {
        return java.util.Arrays.asList(ARZAKON_ANGELS).contains(cardName);
    }

    /** Arzakon's presence in this cycle: its angel grows stronger from cycle to cycle. */
    static String arzakonPresence(final int cycle) {
        return cycle >= 3 ? ARZAKON_BLIGHTED_PRESENCE : cycle == 2 ? ARZAKON_DREAD_PRESENCE : ARZAKON_PRESENCE;
    }

    /** A boss's words before the fight: its own line, or one of the Adventure mode's general ones. */
    public String bossIntro(final HexEncounter enc, final Random rnd) {
        if (enc.intro != null && !enc.intro.isEmpty()) {
            return enc.intro;
        }
        return forge.util.Localizer.getInstance().getMessage("AdvBossIntro" + (1 + rnd.nextInt(BOSS_INTRO_LINES)));
    }

    /** What a boss says after beating the party. */
    public String bossInsult(final HexEncounter enc, final Random rnd) {
        if (enc.insult != null && !enc.insult.isEmpty()) {
            return enc.insult;
        }
        return forge.util.Localizer.getInstance().getMessage("AdvBossInsult" + (1 + rnd.nextInt(BOSS_INSULT_LINES)));
    }

    /**
     * The cards an archmage (or Emrakul) has in the command zone: its presence from the Adventure
     * castle and the card that awakens it at half life. Empty for other enemies.
     */
    public List<forge.item.IPaperCard> bossCommandCards(final HexEncounter enc, final int cycle) {
        final List<forge.item.IPaperCard> result = new ArrayList<>();
        if (!enc.boss || enc.color == null) {
            return result;
        }
        String presence = enc.secretBoss ? arzakonPresence(cycle) : BOSS_PRESENCE.get(enc.color);
        if (!enc.secretBoss && enc.color == HexColor.COLORLESS && cycle > 1) {
            presence = EMRAKUL_HARD_PRESENCE;
        }
        for (final String name : new String[] { presence, phaseTwoCard(enc) }) {
            final PaperCard card = name == null ? null : FModel.getMagicDb().getCommonCards().getCard(name);
            if (card != null) {
                result.add(card);
            }
        }
        return result;
    }

    /** Adventure texts sometimes carry markup (italics) that a plain dialog would show as it is. */
    private static String cleanLine(final String s) {
        return s.replaceAll("<[^>]*>", "").trim();
    }

    /** The names of the cards an enemy starts with, for display. */
    public String startCardNames(final HexEncounter enc) {
        final List<String> names = new ArrayList<>();
        for (final String id : enc.startCards) {
            final forge.item.IPaperCard card = findStartCard(id);
            names.add(card == null ? id : card.getName());
        }
        return String.join(", ", names);
    }

    /**
     * A wandering enemy of the given colour.
     * @param danger 0 (close to the start) to 1 (far out): picks from the weaker or the tougher half
     */
    public HexEncounter randomEncounter(final HexColor color, final double danger, final Random rnd) {
        final List<Enemy> list = enemiesByColor.get(color);
        if (list == null || list.isEmpty()) {
            throw new IllegalStateException("No enemies for " + color);
        }
        final int window = Math.max(1, list.size() / 2);
        final int from = (int) Math.round(Math.max(0, Math.min(1, danger)) * (list.size() - window));
        final Enemy e = list.get(from + rnd.nextInt(window));
        final HexEncounter enc = toEncounter(e, color);
        enc.gold = 20 + e.life;
        return enc;
    }

    /** The Adventure mode's doppelganger, or null if its data is missing. */
    private Enemy doppelgangerEnemy;

    /**
     * A doppelganger in place of a wandering enemy that was rolled: as tough and as rich as that one, on its field.
     * Null if there is no doppelganger.
     */
    public HexEncounter doppelganger(final HexEncounter rolled) {
        if (doppelgangerEnemy == null || rolled == null) {
            return null;
        }
        final HexEncounter enc = toEncounter(doppelgangerEnemy, rolled.color);
        enc.doppelganger = true;
        enc.life = Math.max(enc.life, rolled.life);
        enc.gold = rolled.gold;
        enc.q = rolled.q;
        enc.r = rolled.r;
        return enc;
    }

    private HexEncounter toEncounter(final Enemy e, final HexColor color) {
        final HexEncounter enc = new HexEncounter();
        enc.enemyName = e.name;
        enc.deckPath = e.deck;
        enc.life = e.life;
        enc.color = color;
        for (final String item : e.equipment) {
            final List<String> cards = itemStartCards.get(item);
            if (cards != null) {
                enc.startCards.addAll(cards); // as in the Adventure mode: the enemy starts with its equipment in play
            }
        }
        return enc;
    }

    /**
     * The followers that fight at the side of an enemy when the party has several heads: other
     * wanderers of the same colour, none stronger than the enemy itself. The choice depends only
     * on the enemy and its field, so it is the same every time it is asked for.
     */
    public List<HexEncounter> followers(final HexEncounter enc, final int count) {
        final List<HexEncounter> result = new ArrayList<>();
        if (count <= 0) {
            return result;
        }
        List<Enemy> pool = enemiesByColor.get(enc.color);
        if (pool == null || pool.isEmpty()) {
            pool = enemiesByColor.get(HexColor.COLORLESS);
        }
        final List<Enemy> fitting = new ArrayList<>();
        for (final Enemy e : pool) {
            if (!e.name.equals(enc.enemyName) && e.life <= Math.max(enc.life, 14)) {
                fitting.add(e);
            }
        }
        if (fitting.isEmpty()) {
            fitting.addAll(pool);
        }
        final Random rnd = new Random(enc.enemyName.hashCode() * 31L + enc.q * 131L + enc.r * 17L);
        final Set<String> names = new HashSet<>();
        names.add(enc.enemyName);
        for (int i = 0; i < count; i++) {
            Enemy e = fitting.get(rnd.nextInt(fitting.size()));
            for (int tries = 0; tries < 20 && names.contains(e.name); tries++) {
                e = fitting.get(rnd.nextInt(fitting.size()));
            }
            final HexEncounter follower = new HexEncounter();
            String name = e.name;
            for (int n = 2; names.contains(name); n++) {
                name = e.name + " " + n; // every player in a game needs a name of its own
            }
            names.add(name);
            follower.enemyName = name;
            follower.deckPath = e.deck;
            follower.life = e.life;
            follower.color = enc.color;
            result.add(follower);
        }
        return result;
    }

    /**
     * A named enemy (a mini boss of the Adventure mode) for a task of a town, preferably one
     * that fits the colour of the field it will camp on.
     */
    public HexQuest questEnemy(final HexColor color, final Random rnd) {
        return questEnemy(color, rnd, 1);
    }

    /** The same in a New Game Plus cycle: the relic the enemy carries may be a stronger one. */
    public HexQuest questEnemy(final HexColor color, final Random rnd, final int cycle) {
        if (miniBosses.isEmpty()) {
            return null;
        }
        final List<Enemy> fitting = new ArrayList<>();
        for (final Enemy e : miniBosses) {
            if (e.colors.contains(color.getSymbol())) {
                fitting.add(e);
            }
        }
        final List<Enemy> pool = fitting.isEmpty() || rnd.nextInt(4) == 0 ? miniBosses : fitting;
        final Enemy e = pool.get(rnd.nextInt(pool.size()));
        final HexQuest quest = new HexQuest();
        quest.enemyName = e.name;
        quest.deckPath = e.deck;
        quest.life = Math.max(20, Math.min(40, e.life));
        quest.color = color;
        quest.gold = 60 + quest.life;
        // a wanted enemy carries a relic that helps it (never one that also helps the party)
        final List<HexRelic> helpful = new ArrayList<>();
        for (final HexRelic relic : ordinaryRelics(cycle)) {
            if (relic.life >= 0 && relic.hand >= 0 && relic.enemyLife == 0 && relic.enemyBattlefield.isEmpty()
                    && (relic.life > 0 || !relic.battlefield.isEmpty())) {
                helpful.add(relic);
            }
        }
        if (!helpful.isEmpty()) {
            quest.relic = upgrade(helpful.get(rnd.nextInt(helpful.size())), cycle, rnd).name;
        }
        return quest;
    }

    /**
     * Escalation: relics for an enemy's relic affix, each of another slot than those it wears already: relics that
     * help their wearer and never the party, like a wanted enemy's (no Power), in a stable order.
     */
    public List<String> enemyRelics(final int count, final List<String> worn, final int cycle, final Random rnd) {
        final Set<String> slots = new HashSet<>();
        for (final String name : worn) {
            final HexRelic relic = getRelic(name);
            if (relic != null) {
                slots.add(relic.slot);
            }
        }
        final List<HexRelic> helpful = new ArrayList<>();
        for (final HexRelic relic : eventRelics(cycle)) {
            if (relic.life >= 0 && relic.hand >= 0 && relic.enemyLife == 0 && relic.enemyBattlefield.isEmpty()
                    && relic.randomCards.isEmpty() && (relic.life > 0 || !relic.battlefield.isEmpty() || !relic.command.isEmpty())) {
                helpful.add(relic);
            }
        }
        final List<String> result = new ArrayList<>();
        while (result.size() < count) {
            final List<HexRelic> free = new ArrayList<>();
            for (final HexRelic relic : helpful) {
                if (!slots.contains(relic.slot)) {
                    free.add(relic);
                }
            }
            if (free.isEmpty()) {
                break;
            }
            final HexRelic relic = upgrade(free.get(rnd.nextInt(free.size())), cycle, rnd);
            slots.add(relic.slot);
            result.add(relic.name);
        }
        return result;
    }

    /**
     * Escalation: the creature an enemy's conjure affix puts onto the battlefield: a creature of the enemy's colour or
     * colourless with this mana value (or more, for the highest tier), or null if there is none.
     */
    public String conjureCreature(final HexColor color, final int manaValue, final boolean orMore, final Random rnd) {
        final List<PaperCard> fitting = new ArrayList<>();
        for (final HexColor c : color == HexColor.COLORLESS || color == null
                ? java.util.Collections.singletonList(HexColor.COLORLESS) : java.util.Arrays.asList(color, HexColor.COLORLESS)) {
            for (final List<PaperCard> cards : cardsByColor.getOrDefault(c, java.util.Collections.emptyMap()).values()) {
                for (final PaperCard card : cards) {
                    final int mv = card.getRules().getManaCost().getCMC();
                    if (card.getRules().getType().isCreature() && (orMore ? mv >= manaValue : mv == manaValue)) {
                        fitting.add(card);
                    }
                }
            }
        }
        if (fitting.isEmpty()) {
            return null;
        }
        fitting.sort((a, b) -> a.getName().compareTo(b.getName())); // a stable order, so seeds are reproducible
        return fitting.get(rnd.nextInt(fitting.size())).getName();
    }

    public HexEncounter questEncounter(final HexQuest quest) {
        final HexEncounter enc = new HexEncounter();
        enc.enemyName = quest.enemyName;
        enc.deckPath = quest.deckPath;
        enc.life = quest.life;
        enc.color = quest.color;
        enc.gold = 20 + quest.life;
        enc.questId = quest.id;
        enc.archenemy = quest.archenemy;
        enc.q = quest.q;
        enc.r = quest.r;
        final HexRelic relic = quest.relic == null ? null : relics.get(quest.relic);
        if (relic != null) {
            enc.life += relic.life;
            enc.startCards.addAll(relic.battlefield);
        }
        return enc;
    }

    /**
     * An enemy that besieges a town of a colour: a named enemy like a wanted one, with its relic
     * (stronger in New Game Plus), and the reward of a task's enemy. Null without named enemies.
     */
    public HexEncounter siegeEncounter(final HexColor color, final Random rnd, final int cycle) {
        final HexQuest besieger = questEnemy(color, rnd, cycle);
        if (besieger == null) {
            return null;
        }
        final HexEncounter enc = questEncounter(besieger);
        enc.questId = 0;
        enc.siege = true;
        return enc;
    }

    /**
     * The guardian of a dungeon of a colour: a named enemy like a wanted one, with its relic (stronger in
     * New Game Plus). Without named enemies, the toughest ordinary enemy of the colour.
     */
    public HexEncounter dungeonGuardian(final HexColor color, final Random rnd, final int cycle) {
        final HexQuest guardian = questEnemy(color, rnd, cycle);
        final HexEncounter enc = guardian == null ? randomEncounter(color, 1.0, rnd) : questEncounter(guardian);
        enc.questId = 0;
        enc.dungeonStage = HexDungeon.BOSS;
        return enc;
    }

    /** The cheapest card a dungeon's chest holds. */
    public static final int TREASURE_PRICE = 1000;

    /**
     * What a dungeon's chest may hold: the cards of the colour and the colourless artifacts worth at least
     * {@link #TREASURE_PRICE} gold, in a stable order. Should there be fewer than wanted, the dearest
     * cards of the colour and the artifacts below that price fill up the list.
     */
    public List<String> treasureCards(final HexColor color, final int wanted) {
        final Set<String> all = new java.util.TreeSet<>();
        for (final Map.Entry<HexShopType, Map<HexColor, Map<CardRarity, List<PaperCard>>>> shop : cardsByShop.entrySet()) {
            final boolean artifacts = shop.getKey() == HexShopType.ARTIFACT;
            for (final Map.Entry<HexColor, Map<CardRarity, List<PaperCard>>> byColor : shop.getValue().entrySet()) {
                if (byColor.getKey() != color && !(artifacts && byColor.getKey() == HexColor.COLORLESS)) {
                    continue;
                }
                for (final List<PaperCard> cards : byColor.getValue().values()) {
                    for (final PaperCard card : cards) {
                        all.add(card.getName());
                    }
                }
            }
        }
        final List<String> result = new ArrayList<>();
        for (final String name : all) {
            if (price(name) >= TREASURE_PRICE) {
                result.add(name);
            }
        }
        if (result.size() < wanted) {
            final List<String> rest = new ArrayList<>(all);
            rest.removeAll(result);
            rest.sort((a, b) -> price(a) != price(b) ? Integer.compare(price(b), price(a)) : a.compareTo(b));
            result.addAll(rest.subList(0, Math.min(rest.size(), wanted - result.size())));
        }
        return result;
    }

    // ------------------------------------------------------------------ cards of events

    /** How likely an event's card is uncommon, rare or mythic (in this order): the caravan's stall. */
    public static final int[] EVENT_RARITIES = { 55, 35, 10 };
    /** The camp: rares and mythics only. */
    public static final int[] CAMP_RARITIES = { 0, 75, 25 };
    private static final CardRarity[] EVENT_RARITY_ORDER = { CardRarity.Uncommon, CardRarity.Rare, CardRarity.MythicRare };
    /** The weights of an event's card: a coloured card, a colourless one, and what a picked theme or a kind of the deck adds. */
    private static final int EVENT_WEIGHT_COLOURED = 4;
    private static final int EVENT_WEIGHT_COLOURLESS = 2;
    private static final int EVENT_WEIGHT_THEME = 16;
    private static final int EVENT_WEIGHT_KIND = 2;

    /** The colours of a deck: those of its cards that are no lands (0 for a colourless deck). */
    public byte deckColors(final List<String> deck) {
        byte bits = 0;
        for (final String name : new HashSet<>(deck)) {
            final PaperCard card = getCard(name);
            if (card != null && !card.getRules().getType().isLand()) {
                bits |= card.getRules().getColor().getColor();
            }
        }
        return bits;
    }

    /**
     * Does a card fit a head's deck, found on a field of this colour? Colourless cards always; others must be of the
     * deck's colours only, and of the field's colour where the deck plays it (else of any of the deck's colours).
     */
    private static boolean fitsDeck(final byte cardBits, final byte deckBits, final HexColor field) {
        if (cardBits == 0) {
            return true;
        }
        final byte fieldBit = field == null ? 0 : bitOf(field);
        final byte deck = deckBits == 0 ? fieldBit : deckBits; // a colourless deck: the field's colour
        if (deck == 0 || (cardBits & ~deck) != 0) {
            return false;
        }
        final byte wanted = (fieldBit & deck) != 0 ? fieldBit : deck;
        return (cardBits & wanted) != 0;
    }

    /** How much an event wants to offer this card to the head: its colour, the head's two shop themes, the kinds its deck plays. */
    private static int eventWeight(final CardRules rules, final byte cardBits, final List<HexTheme> themes, final Set<HexCardGroups.Kind> kinds) {
        int weight = cardBits == 0 ? EVENT_WEIGHT_COLOURLESS : EVENT_WEIGHT_COLOURED;
        for (final HexTheme theme : themes) {
            if (theme.fits(rules)) {
                weight += EVENT_WEIGHT_THEME;
            }
        }
        if (kinds.contains(HexCardGroups.kindOf(rules))) {
            weight += EVENT_WEIGHT_KIND;
        }
        return weight;
    }

    private static List<HexTheme> themesOf(final HexPlayer p) {
        final List<HexTheme> result = new ArrayList<>();
        for (final String id : p.themes) {
            final HexTheme theme = id == null ? null : HexTheme.get(id);
            if (theme != null) {
                result.add(theme);
            }
        }
        return result;
    }

    private Set<HexCardGroups.Kind> kindsOf(final List<String> deck) {
        final Set<HexCardGroups.Kind> kinds = EnumSet.noneOf(HexCardGroups.Kind.class);
        for (final String name : new HashSet<>(deck)) {
            final PaperCard card = getCard(name);
            if (card != null && !card.getRules().getType().isBasicLand()) {
                kinds.add(HexCardGroups.kindOf(card.getRules()));
            }
        }
        return kinds;
    }

    /**
     * Cards an event offers a head (a camp, a caravan): of the colours of its deck (the field's colour where the deck
     * plays it) or colourless, more likely when they fit its shop themes or the kinds of cards its deck plays, of the
     * rarities given (uncommon, rare, mythic: see {@link #EVENT_RARITIES}). Cards the head owns and those excluded are
     * left out while there are others. Different cards, at most count of them, in a stable order for a seed.
     */
    public List<String> eventCards(final HexPlayer p, final HexColor field, final int[] rarities, final int count,
            final java.util.Collection<String> exclude, final Random rnd) {
        final byte deckBits = deckColors(p.deck);
        final List<HexTheme> themes = themesOf(p);
        final Set<HexCardGroups.Kind> kinds = kindsOf(p.deck);
        final Set<String> owned = new HashSet<>(p.ownedCards());
        // the candidates of each rarity, with their weights (fresh ones, and as a fallback the ones the head owns)
        final List<List<String>> names = new ArrayList<>();
        final List<List<Integer>> weights = new ArrayList<>();
        final List<List<String>> ownedNames = new ArrayList<>();
        final List<List<Integer>> ownedWeights = new ArrayList<>();
        for (int i = 0; i < EVENT_RARITY_ORDER.length; i++) {
            names.add(new ArrayList<>());
            weights.add(new ArrayList<>());
            ownedNames.add(new ArrayList<>());
            ownedWeights.add(new ArrayList<>());
        }
        final Set<String> seen = new HashSet<>();
        final java.util.function.BiConsumer<HexShopType, PaperCard> consider = (shop, card) -> {
            final CardRules rules = card.getRules();
            final int r = java.util.Arrays.asList(EVENT_RARITY_ORDER).indexOf(card.getRarity());
            if (r < 0 || rarities[r] <= 0 || rules.getType().isBasicLand() || !seen.add(card.getName())
                    || exclude != null && exclude.contains(card.getName())) {
                return;
            }
            final byte bits = colorBits(shop, rules);
            if (!fitsDeck(bits, deckBits, field)) {
                return;
            }
            final boolean mine = owned.contains(card.getName());
            (mine ? ownedNames : names).get(r).add(card.getName());
            (mine ? ownedWeights : weights).get(r).add(eventWeight(rules, bits, themes, kinds));
        };
        for (final HexShopType shop : HexShopType.CARD_SHOPS) {
            final Map<HexColor, Map<CardRarity, List<PaperCard>>> byColor = cardsByShop.get(shop);
            if (byColor != null) {
                for (final Map<CardRarity, List<PaperCard>> byRarity : byColor.values()) {
                    for (final List<PaperCard> cards : byRarity.values()) {
                        for (final PaperCard card : cards) {
                            consider.accept(shop, card);
                        }
                    }
                }
            }
            for (final PaperCard card : goldByShop.getOrDefault(shop, Collections.emptyList())) {
                consider.accept(shop, card);
            }
        }
        final List<String> result = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            String pick = drawEventCard(names, weights, rarities, rnd);
            if (pick == null) {
                pick = drawEventCard(ownedNames, ownedWeights, rarities, rnd);
            }
            if (pick == null) {
                break;
            }
            result.add(pick);
        }
        return result;
    }

    /** One card of the candidates: first its rarity (of those that have any), then the card by its weight; it is taken out. */
    private static String drawEventCard(final List<List<String>> names, final List<List<Integer>> weights, final int[] rarities, final Random rnd) {
        int total = 0;
        for (int r = 0; r < names.size(); r++) {
            if (!names.get(r).isEmpty()) {
                total += rarities[r];
            }
        }
        if (total <= 0) {
            return null;
        }
        int roll = rnd.nextInt(total);
        int r = 0;
        for (; r < names.size(); r++) {
            if (!names.get(r).isEmpty()) {
                roll -= rarities[r];
                if (roll < 0) {
                    break;
                }
            }
        }
        final List<String> list = names.get(r);
        final List<Integer> w = weights.get(r);
        int sum = 0;
        for (final int x : w) {
            sum += x;
        }
        int pick = rnd.nextInt(sum);
        int i = 0;
        for (; i < w.size() - 1; i++) {
            pick -= w.get(i);
            if (pick < 0) {
                break;
            }
        }
        w.remove(i);
        return list.remove(i);
    }

    /**
     * A dungeon's treasure card for a head: one of the valuable cards of the colour (see {@link #treasureCards}), one that
     * fits the head's deck where there is such a card (more likely when it fits its shop themes or the kinds its deck
     * plays). Null if none is left.
     */
    public String treasureCardFor(final HexPlayer p, final HexColor color, final int wanted, final java.util.Collection<String> taken,
            final Random rnd) {
        final List<String> pool = new ArrayList<>(treasureCards(color, wanted));
        pool.removeAll(taken);
        if (pool.isEmpty()) {
            return null;
        }
        final byte deckBits = deckColors(p.deck);
        final List<HexTheme> themes = themesOf(p);
        final Set<HexCardGroups.Kind> kinds = kindsOf(p.deck);
        final List<String> fitting = new ArrayList<>();
        final List<Integer> weights = new ArrayList<>();
        for (final String name : pool) {
            final PaperCard card = getCard(name);
            if (card == null) {
                continue;
            }
            final CardRules rules = card.getRules();
            final byte bits = rules.getType().isLand() ? rules.getColorIdentity().getColor() : rules.getColor().getColor();
            if (fitsDeck(bits, deckBits, color)) {
                fitting.add(name);
                weights.add(eventWeight(rules, bits, themes, kinds));
            }
        }
        if (fitting.isEmpty()) {
            return pool.get(rnd.nextInt(pool.size())); // nothing of the deck's colours: any of them, as before
        }
        final List<List<String>> names = new ArrayList<>(Collections.singletonList(fitting));
        return drawEventCard(names, new ArrayList<>(Collections.singletonList(weights)), new int[] { 1 }, rnd);
    }

    /** How many schemes an archenemy brings (the size of an Archenemy scheme deck). */
    public static final int SCHEMES_PER_ARCHENEMY = 20;

    /** A scheme deck for an archenemy: different schemes the AI can play, drawn with the given random. */
    public List<PaperCard> schemeDeck(final Random rnd) {
        final List<PaperCard> all = new ArrayList<>();
        final Set<String> names = new HashSet<>();
        for (final PaperCard card : FModel.getArchenemyCards().toFlatList()) {
            if (!card.getRules().getAiHints().getRemAIDecks() && names.add(card.getName())) {
                all.add(card);
            }
        }
        all.sort((a, b) -> a.getName().compareTo(b.getName())); // a stable order, so seeds are reproducible
        Collections.shuffle(all, rnd);
        return new ArrayList<>(all.subList(0, Math.min(SCHEMES_PER_ARCHENEMY, all.size())));
    }

    /**
     * The picture file of an enemy: the sprite sheet description (.atlas) of the Adventure mode,
     * or null if the enemy has none.
     */
    public File getSpriteAtlas(final String enemyName) {
        final Enemy e = enemies.get(enemyName);
        if (e == null || e.sprite == null) {
            return null;
        }
        final File f = new File(dir() + e.sprite);
        return f.isFile() ? f : null;
    }

    public int countEnemies(final HexColor color) {
        return enemiesByColor.get(color).size();
    }

    public Deck loadEnemyDeck(final HexEncounter enc) {
        final Deck deck = DeckSerializer.fromFile(new File(dir() + enc.deckPath));
        if (deck == null) {
            throw new IllegalStateException("Could not load deck " + enc.deckPath);
        }
        return deck;
    }

    /** What scouting tells about an enemy before the fight: the colours of its deck and its most valuable cards. */
    public static final class ScoutReport {
        public final List<HexColor> colors;
        public final List<String> keyCards;

        ScoutReport(final List<HexColor> colors, final List<String> keyCards) {
            this.colors = colors;
            this.keyCards = keyCards;
        }
    }

    private static final byte[] COLOR_BITS = { MagicColor.WHITE, MagicColor.BLUE, MagicColor.BLACK, MagicColor.RED, MagicColor.GREEN };
    private final Map<String, ScoutReport> scoutReports = new HashMap<>();

    /** The scout report of an enemy (decks are read once and remembered). Null if its deck can't be read. */
    public synchronized ScoutReport scout(final HexEncounter enc) {
        if (enc == null || enc.deckPath == null || enc.doppelganger) {
            return null; // a doppelganger has no deck of its own
        }
        final ScoutReport known = scoutReports.get(enc.deckPath);
        if (known != null) {
            return known;
        }
        final Deck deck;
        try {
            deck = loadEnemyDeck(enc);
        } catch (final RuntimeException e) {
            return null;
        }
        final int[] perColor = new int[COLOR_BITS.length];
        int colored = 0;
        final Map<String, Integer> values = new HashMap<>();
        for (final Map.Entry<PaperCard, Integer> entry : deck.getMain()) {
            final CardRules rules = entry.getKey().getRules();
            if (rules == null || rules.getType().isLand()) {
                continue;
            }
            for (int i = 0; i < COLOR_BITS.length; i++) {
                if (rules.getColor().hasAnyColor(COLOR_BITS[i])) {
                    perColor[i] += entry.getValue();
                    colored += entry.getValue();
                }
            }
            values.put(entry.getKey().getName(), price(entry.getKey().getName()));
        }
        // a colour counts if at least a sixth of the coloured cards have it (no splash of one card)
        final List<HexColor> colors = new ArrayList<>();
        for (int i = 0; i < COLOR_BITS.length; i++) {
            if (perColor[i] > 0 && perColor[i] * 6 >= colored) {
                colors.add(HexColor.COLORS[i]);
            }
        }
        final List<String> names = new ArrayList<>(values.keySet());
        names.sort((a, b) -> values.get(a).equals(values.get(b)) ? a.compareTo(b) : values.get(b) - values.get(a));
        final ScoutReport report = new ScoutReport(colors, names.subList(0, Math.min(3, names.size())));
        scoutReports.put(enc.deckPath, report);
        return report;
    }

    /** A random common or uncommon card of a colour (any colour if there is none), or null. */
    public String randomCardOfColor(final HexColor color, final Random rnd) {
        Map<CardRarity, List<PaperCard>> byRarity = cardsByColor.get(color);
        if (byRarity == null || byRarity.isEmpty()) {
            byRarity = cardsByColor.get(HexColor.COLORS[rnd.nextInt(HexColor.COLORS.length)]);
        }
        final List<PaperCard> pool = new ArrayList<>();
        for (final CardRarity rarity : new CardRarity[] { CardRarity.Common, CardRarity.Uncommon }) {
            final List<PaperCard> list = byRarity == null ? null : byRarity.get(rarity);
            if (list != null) {
                pool.addAll(list);
            }
        }
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size())).getName();
    }

    /** The highest mana value of a creature or enchantment the enemies of New Game Plus start with in play. */
    public static final int ADVANTAGE_MAX_MANA_VALUE = 4;

    /**
     * A card the enemy starts a fight with in play (New Game Plus): equipment as the enemies of the
     * Adventure mode wear it, a creature, or an enchantment that is no Aura; colourless or of the enemy's colour.
     * Creatures and enchantments cost at most ADVANTAGE_MAX_MANA_VALUE. Null if none is found.
     */
    public forge.item.IPaperCard advantageCard(final HexColor color, final Random rnd) {
        final int kind = rnd.nextInt(3);
        if (kind == 0) {
            final List<String> equipment = new ArrayList<>();
            for (final List<String> cards : itemStartCards.values()) {
                for (final String name : cards) {
                    final forge.item.IPaperCard card = findStartCard(name);
                    final byte c = card == null ? 0 : card.getRules().getColor().getColor();
                    // colourless, or of the enemy's colour; creatures and the like no dearer than the others
                    if (card != null && !equipment.contains(name) && (c == MagicColor.COLORLESS || colorOf(c) == color)
                            && (card.getRules().getType().isArtifact() || card.getRules().getManaCost().getCMC() <= ADVANTAGE_MAX_MANA_VALUE)) {
                        equipment.add(name);
                    }
                }
            }
            Collections.sort(equipment); // a stable order, so seeds are reproducible
            if (!equipment.isEmpty()) {
                final forge.item.IPaperCard card = findStartCard(equipment.get(rnd.nextInt(equipment.size())));
                if (card != null) {
                    return card;
                }
            }
        }
        final HexShopType shop = kind == 2 ? HexShopType.ENCHANTMENT : HexShopType.CREATURE;
        final Map<HexColor, Map<CardRarity, List<PaperCard>>> shelves = cardsByShop.get(shop);
        final Map<CardRarity, List<PaperCard>> shelf = shelves == null ? null : shelves.get(color);
        final List<PaperCard> pool = new ArrayList<>();
        if (shelf != null) {
            for (final List<PaperCard> cards : shelf.values()) {
                for (final PaperCard card : cards) {
                    final CardRules rules = card.getRules();
                    if (!rules.getType().hasSubtype("Aura") && rules.getManaCost().getCMC() <= ADVANTAGE_MAX_MANA_VALUE) {
                        pool.add(card);
                    }
                }
            }
        }
        pool.sort((a, b) -> a.getName().compareTo(b.getName()));
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
    }

    /** A random card from the enemy's deck that is not a basic land, or null. */
    public String randomAnteCard(final HexEncounter enc, final Random rnd) {
        final List<String> names = new ArrayList<>();
        for (final Map.Entry<PaperCard, Integer> entry : loadEnemyDeck(enc).getMain()) {
            if (!entry.getKey().getRules().getType().isBasicLand() && !needsCommander(entry.getKey().getRules())) {
                for (int i = 0; i < entry.getValue(); i++) {
                    names.add(entry.getKey().getName());
                }
            }
        }
        Collections.sort(names);
        return names.isEmpty() ? null : names.get(rnd.nextInt(names.size()));
    }

    // ------------------------------------------------------------------ cards

    public PaperCard getCard(final String name) {
        return FModel.getMagicDb().getCommonCards().getCard(name);
    }

    /** A card on offer, in the printing of its theme's world (Fallout's Sol Ring with Vault Boy); else as {@link #getCard(String)}. */
    public PaperCard getCard(final String name, final String themeId) {
        final PaperCard inWorld = HexWorlds.isWorld(themeId) ? HexWorlds.printing(themeId, name) : null;
        return inWorld != null ? inWorld : getCard(name);
    }

    public boolean isBasicLand(final String name) {
        final PaperCard card = getCard(name);
        return card != null && card.getRules().getType().isBasicLand();
    }

    public int price(final String cardName) {
        final int angel = java.util.Arrays.asList(ARZAKON_ANGELS).indexOf(cardName);
        if (angel >= 0) {
            return ARZAKON_ANGEL_PRICES[angel];
        }
        final Integer listed = listedPrices.get(cardName);
        if (listed != null) {
            return listed;
        }
        final PaperCard card = getCard(cardName);
        if (card == null) {
            return 10;
        }
        if (card.getRules().getType().isBasicLand()) {
            return 5;
        }
        switch (card.getRarity()) {
            case Common: return 15;
            case Uncommon: return 40;
            case Rare: return 120;
            case MythicRare: return 300;
            default: return 40;
        }
    }

    /** The least the wandering archivist takes for a card: common, uncommon, rare, mythic. */
    public static final int[] ARCHIVIST_PRICES = { 60, 150, 500, 1000 };
    /** Every card the shops may sell, once, in name order. */
    private final List<PaperCard> shopCards = new ArrayList<>();
    private final Set<String> shopNames = new HashSet<>();
    /** The cards the archivist gets and their names, picked from shopCards when first asked for. */
    private List<PaperCard> archivistCards;
    private Set<String> archivistNames;

    /**
     * The cards the wandering archivist gets for a head: any card the shops may sell that is legal in Vintage (no joke
     * cards of the Un-sets, no playtest cards), in name order.
     */
    public synchronized List<PaperCard> archivistCards() {
        if (archivistCards == null) {
            // legal: printed in a set of Vintage (any printing will do) and not banned there
            final java.util.function.Predicate<PaperCard> printed = FModel.getFormats() == null || FModel.getFormats().getVintage() == null
                    ? c -> true : FModel.getFormats().getVintage().getFilterPrinted();
            final List<PaperCard> cards = new ArrayList<>();
            final Set<String> names = new HashSet<>();
            for (final PaperCard card : shopCards) {
                boolean legal = false;
                for (final PaperCard printing : FModel.getMagicDb().getCommonCards().getAllCards(card.getName())) {
                    if (printed.test(printing)) {
                        legal = true;
                        break;
                    }
                }
                if (legal) {
                    cards.add(card);
                    names.add(card.getName());
                }
            }
            archivistNames = names;
            archivistCards = Collections.unmodifiableList(cards);
        }
        return archivistCards;
    }

    public boolean archivistSells(final String cardName) {
        return cardName != null && archivistCards() != null && archivistNames.contains(cardName);
    }

    /** What the archivist takes for a card: the least for its rarity, or one and a half times its price if that is more. */
    public int archivistPrice(final String cardName) {
        final PaperCard card = getCard(cardName);
        final CardRarity rarity = card == null ? CardRarity.Uncommon : card.getRarity();
        final int least;
        switch (rarity) {
            case Common: least = ARCHIVIST_PRICES[0]; break;
            case Rare: least = ARCHIVIST_PRICES[2]; break;
            case MythicRare: least = ARCHIVIST_PRICES[3]; break;
            default: least = ARCHIVIST_PRICES[1]; break;
        }
        return (int) Math.max(least, Math.round(price(cardName) * 1.5));
    }

    /** What a shop pays for a card: a quarter of its price. */
    public int sellPrice(final String cardName) {
        return Math.max(1, price(cardName) / 4);
    }

    /**
     * The stock of a town for one theme: every card shop offers a handful of cards of its kind that
     * fit the theme, mostly in the town's colour and a few colourless ones. A theme with too few such
     * cards for a shop is topped up with ordinary cards of the town. Without a theme (null) the
     * shops sell any cards of the town.
     */
    public List<HexShopOffer> themeStock(final HexColor color, final HexTheme theme, final Random rnd) {
        return themeStock(color, Collections.emptySet(), theme, rnd);
    }

    /**
     * The same for a town near the regions of other colours (border): it sells multicoloured cards more often,
     * and mostly the pairs of its colour with those of its neighbours.
     */
    public List<HexShopOffer> themeStock(final HexColor color, final Set<HexColor> neighbours, final HexTheme theme, final Random rnd) {
        return themeStock(color, neighbours, theme, rnd, CARDS_PER_SHOP);
    }

    /** The same with the given number of cards in every shop (the party's bigger shelves). */
    public List<HexShopOffer> themeStock(final HexColor color, final Set<HexColor> neighbours, final HexTheme theme, final Random rnd,
            final int perShop) {
        final List<HexShopOffer> offers = new ArrayList<>();
        for (final HexShopType shop : HexShopType.CARD_SHOPS) {
            final Set<String> names = new HashSet<>();
            stockShop(offers, names, shop, color, neighbours, theme, theme, rnd, perShop);
            if (theme != null && !theme.isStrict() && names.size() < perShop) {
                stockShop(offers, names, shop, color, neighbours, null, theme, rnd, perShop); // a thin theme: fill up with what the town has
            }
        }
        return offers;
    }

    /**
     * The stock of a head's own tab: like {@link #themeStock}, but every draw takes its colour from the head's deck
     * (the list holds a colour once for every card of it, so the deck's main colours come up most), and its
     * multicoloured cards are mostly pairs of the deck's colours. Cards outside the town's colour are imports
     * (see HexCampaign#importSurcharge).
     */
    public List<HexShopOffer> deckStock(final List<HexColor> deckColours, final HexTheme theme, final Random rnd) {
        return deckStock(deckColours, theme, rnd, CARDS_PER_SHOP);
    }

    /** The same with the given number of cards in every shop (the party's bigger shelves). */
    public List<HexShopOffer> deckStock(final List<HexColor> deckColours, final HexTheme theme, final Random rnd, final int perShop) {
        final List<HexShopOffer> offers = new ArrayList<>();
        for (final HexShopType shop : HexShopType.CARD_SHOPS) {
            final Set<String> names = new HashSet<>();
            stockShop(offers, names, shop, deckColours, theme, theme, rnd, perShop);
            if (theme != null && !theme.isStrict() && names.size() < perShop) {
                stockShop(offers, names, shop, deckColours, null, theme, rnd, perShop);
            }
        }
        return offers;
    }

    /** Out of GOLD_ROLLS draws for a shop: how many are multicoloured (in a border town more), and how many colourless. */
    static final int GOLD_ROLLS = 60;
    static final int GOLD_SHARE = 10;
    static final int GOLD_SHARE_BORDER = 15;
    /** A theme of a world's factions (mostly multicoloured cards): half the draws. */
    static final int GOLD_SHARE_MULTICOLOURED = 30;
    static final int COLORLESS_SHARE = 10;
    static final int COLORLESS_SHARE_ARTIFACTS = 40;
    /** Of the multicoloured draws: 1 in MANY_COLOURS_ODDS is a card of three colours or more. */
    static final int MANY_COLOURS_ODDS = 5;
    /** Of the two-coloured draws in a border town: this many in 5 are a pair with a neighbour's colour. */
    static final int NEIGHBOUR_PAIR_IN_5 = 3;

    /** The shelf one draw of a shop takes its card from: the town's colour, colourless, or multicoloured. */
    private Map<CardRarity, List<PaperCard>> drawShelf(final HexShopType shop, final HexColor color, final Set<HexColor> neighbours,
            final HexTheme theme, final Random rnd) {
        final int roll = rnd.nextInt(GOLD_ROLLS);
        final int colorless = shop == HexShopType.ARTIFACT ? COLORLESS_SHARE_ARTIFACTS : COLORLESS_SHARE; // artifacts are mostly colourless
        final byte bit = bitOf(color);
        final int gold = bit == 0 ? 0 : theme != null && theme.isMulticoloured() ? GOLD_SHARE_MULTICOLOURED
                : neighbours.isEmpty() ? GOLD_SHARE : GOLD_SHARE_BORDER;
        if (roll < colorless) {
            return shelf(shop, HexColor.COLORLESS, theme);
        }
        if (roll < colorless + gold) {
            if (rnd.nextInt(MANY_COLOURS_ODDS) == 0) {
                return goldShelf(shop, GoldKind.MANY, bit, theme); // three colours or more: rare
            }
            if (!neighbours.isEmpty() && rnd.nextInt(5) < NEIGHBOUR_PAIR_IN_5) {
                final List<HexColor> list = new ArrayList<>(neighbours);
                return goldShelf(shop, GoldKind.PAIR, (byte) (bit | bitOf(list.get(rnd.nextInt(list.size())))), theme);
            }
            return goldShelf(shop, GoldKind.PAIRS, bit, theme);
        }
        return shelf(shop, color, theme);
    }

    /** Draws cards for one shop of a head's own tab: each draw in one of the deck's colours, its pairs with the others. */
    private void stockShop(final List<HexShopOffer> offers, final Set<String> names, final HexShopType shop, final List<HexColor> deckColours,
            final HexTheme theme, final HexTheme tabTheme, final Random rnd, final int perShop) {
        final Set<HexColor> all = EnumSet.noneOf(HexColor.class);
        all.addAll(deckColours);
        stockShop(offers, names, shop, () -> deckColours.get(rnd.nextInt(deckColours.size())), c -> {
            final Set<HexColor> others = EnumSet.copyOf(all);
            others.remove(c);
            return others;
        }, theme, tabTheme, rnd, perShop);
    }

    /** Draws cards for one shop until it holds perShop cards (or nothing more fits); offers are marked with the given tab theme. */
    private void stockShop(final List<HexShopOffer> offers, final Set<String> names, final HexShopType shop, final HexColor color,
            final Set<HexColor> neighbours, final HexTheme theme, final HexTheme tabTheme, final Random rnd, final int perShop) {
        stockShop(offers, names, shop, () -> color, c -> neighbours, theme, tabTheme, rnd, perShop);
    }

    private void stockShop(final List<HexShopOffer> offers, final Set<String> names, final HexShopType shop,
            final java.util.function.Supplier<HexColor> colours, final java.util.function.Function<HexColor, Set<HexColor>> neighboursOf,
            final HexTheme theme, final HexTheme tabTheme, final Random rnd, final int perShop) {
        int guard = perShop * 40;
        while (names.size() < perShop && guard-- > 0) {
            final int roll = rnd.nextInt(100);
            final CardRarity rarity = roll < 45 ? CardRarity.Common : roll < 78 ? CardRarity.Uncommon : roll < 96 ? CardRarity.Rare : CardRarity.MythicRare;
            final HexColor color = colours.get();
            final Map<CardRarity, List<PaperCard>> shelf = drawShelf(shop, color, neighboursOf.apply(color), theme, rnd);
            List<PaperCard> list = shelf.get(rarity);
            if ((list == null || list.isEmpty()) && theme != null) {
                list = shelf.get(null); // a theme has few cards: any of its rarities will do
            }
            if (list == null || list.isEmpty()) {
                continue;
            }
            final PaperCard card = list.get(rnd.nextInt(list.size()));
            if (names.add(card.getName())) {
                final HexShopOffer offer = new HexShopOffer(shop, card.getName(), price(card.getName()));
                offer.theme = tabTheme == null ? null : tabTheme.id;
                offers.add(offer);
            }
        }
    }

    /** Theme shelves (cards of a shop and colour that fit a theme), by rarity; key null holds all rarities. */
    private final Map<String, Map<CardRarity, List<PaperCard>>> themeShelves = new HashMap<>();

    /** The cards of a shop in a colour, by rarity; only those that fit the theme if one is given. */
    private synchronized Map<CardRarity, List<PaperCard>> shelf(final HexShopType shop, final HexColor color, final HexTheme theme) {
        final Map<HexColor, Map<CardRarity, List<PaperCard>>> shelves = cardsByShop.get(shop);
        final Map<CardRarity, List<PaperCard>> plain = shelves == null ? null : shelves.get(color);
        if (plain == null) {
            return new HashMap<>();
        }
        if (theme == null) {
            return plain;
        }
        final String key = theme.id + "|" + shop + "|" + color;
        Map<CardRarity, List<PaperCard>> themed = themeShelves.get(key);
        if (themed == null) {
            themed = new HashMap<>();
            final List<PaperCard> any = new ArrayList<>();
            for (final Map.Entry<CardRarity, List<PaperCard>> e : plain.entrySet()) {
                final List<PaperCard> fitting = new ArrayList<>();
                for (final PaperCard card : e.getValue()) {
                    if (theme.fits(card.getRules())) {
                        fitting.add(card);
                    }
                }
                themed.put(e.getKey(), fitting);
                any.addAll(fitting);
            }
            themed.put(null, any);
            themeShelves.put(key, themed);
        }
        return themed;
    }

    /** Which multicoloured cards a shelf holds: one pair, any pair with a colour, or three colours or more with it. */
    enum GoldKind { PAIR, PAIRS, MANY }

    private final Map<String, Map<CardRarity, List<PaperCard>>> goldShelves = new HashMap<>();

    /** Multicoloured cards of a shop by rarity (key null: all), that have the given colours and fit the theme if one is given. */
    private synchronized Map<CardRarity, List<PaperCard>> goldShelf(final HexShopType shop, final GoldKind kind, final byte bits,
            final HexTheme theme) {
        final String key = kind + "|" + bits + "|" + shop + "|" + (theme == null ? "" : theme.id);
        Map<CardRarity, List<PaperCard>> result = goldShelves.get(key);
        if (result == null) {
            result = new HashMap<>();
            final List<PaperCard> any = new ArrayList<>();
            for (final PaperCard card : goldByShop.getOrDefault(shop, Collections.emptyList())) {
                final byte cardBits = colorBits(shop, card.getRules());
                final int colours = Integer.bitCount(cardBits);
                final boolean fits;
                switch (kind) {
                    case PAIR: fits = cardBits == bits; break;
                    case PAIRS: fits = colours == 2 && (cardBits & bits) == bits; break;
                    default: fits = colours >= 3 && (cardBits & bits) == bits; break;
                }
                if (fits && (theme == null || theme.fits(card.getRules()))) {
                    result.computeIfAbsent(card.getRarity(), k -> new ArrayList<>()).add(card);
                    any.add(card);
                }
            }
            result.put(null, any);
            goldShelves.put(key, result);
        }
        return result;
    }

    /**
     * Some of the cards the shops sell in a theme, of one colour (multicoloured cards aside), spread over the alphabet:
     * at most this many, sorted by name. For a head who makes a theme of its own and wants to see what it holds.
     */
    public synchronized List<String> themeSample(final HexTheme theme, final int most) {
        final java.util.TreeSet<String> names = new java.util.TreeSet<>();
        for (final HexShopType shop : HexShopType.CARD_SHOPS) {
            for (final HexColor color : HexColor.values()) {
                final List<PaperCard> any = shelf(shop, color, theme).get(null);
                if (any != null) {
                    for (final PaperCard card : any) {
                        names.add(card.getName());
                    }
                }
            }
        }
        final List<String> all = new ArrayList<>(names);
        if (all.size() <= most) {
            return all;
        }
        final List<String> sample = new ArrayList<>();
        for (int i = 0; i < most; i++) {
            sample.add(all.get((int) ((long) i * all.size() / most)));
        }
        return sample;
    }

    /** A theme needs at least this many cards in a town's colour to be offered there. */
    public static final int THEME_MIN_CARDS = 15;
    private final Map<HexColor, List<HexTheme>> themesByColor = new EnumMap<>(HexColor.class);

    private final Map<String, Integer> themeCardCounts = new HashMap<>();

    /**
     * How many cards a town of this colour can sell in a theme: those of its colour in all its card shops, the
     * multicoloured ones with its colour, and the colourless ones for a theme that sells only its own cards.
     */
    public synchronized int themeCardCount(final HexColor color, final HexTheme theme) {
        final String key = color + "|" + theme.id;
        final Integer known = themeCardCounts.get(key);
        if (known != null) {
            return known;
        }
        int cards = 0;
        for (final HexShopType shop : HexShopType.CARD_SHOPS) {
            final List<PaperCard> any = shelf(shop, color, theme).get(null);
            cards += any == null ? 0 : any.size();
            if (theme.isStrict() && color != HexColor.COLORLESS) { // the shops sell colourless cards too
                final List<PaperCard> colourless = shelf(shop, HexColor.COLORLESS, theme).get(null);
                cards += colourless == null ? 0 : colourless.size();
            }
            if (color != HexColor.COLORLESS) { // and multicoloured cards with the town's colour
                for (final GoldKind kind : new GoldKind[] { GoldKind.PAIRS, GoldKind.MANY }) {
                    final List<PaperCard> gold = goldShelf(shop, kind, bitOf(color), theme).get(null);
                    cards += gold == null ? 0 : gold.size();
                }
            }
        }
        themeCardCounts.put(key, cards);
        return cards;
    }

    /** The themes with enough cards in this colour to stock a town's shops (all themes if none has). */
    public synchronized List<HexTheme> themesFor(final HexColor color) {
        List<HexTheme> result = themesByColor.get(color);
        if (result == null) {
            result = new ArrayList<>();
            for (final HexTheme theme : HexTheme.all()) {
                if (themeCardCount(color, theme) >= THEME_MIN_CARDS) {
                    result.add(theme);
                }
            }
            if (result.isEmpty()) {
                result.addAll(HexTheme.all());
            }
            result = java.util.Collections.unmodifiableList(result);
            themesByColor.put(color, result);
        }
        return result;
    }

    /** The relics a town's dealer offers in the first cycle (to a human head). */
    public List<HexShopOffer> relicStock(final Random rnd) {
        return relicStock(rnd, 1, false);
    }

    /**
     * The relics a town's dealer offers a head: three relics (in New Game Plus possibly their stronger versions)
     * and one Vanguard avatar (for an AI head one it plays well).
     */
    public List<HexShopOffer> relicStock(final Random rnd, final int cycle, final boolean aiHead) {
        final List<HexShopOffer> offers = new ArrayList<>();
        final List<HexRelic> all = ordinaryRelics(cycle);
        final Set<String> relicNames = new HashSet<>();
        int guard = 200;
        while (relicNames.size() < Math.min(RELICS_PER_TOWN, all.size()) && guard-- > 0) {
            final HexRelic picked = all.get(rnd.nextInt(all.size()));
            if (relicNames.add(picked.name)) {
                final HexRelic relic = upgrade(picked, cycle, rnd);
                offers.add(new HexShopOffer(HexShopType.RELIC, relic.name, relic.price));
            }
        }
        final List<HexRelic> avatars = avatars(aiHead);
        if (!avatars.isEmpty()) {
            final HexRelic avatar = avatars.get(rnd.nextInt(avatars.size()));
            offers.add(new HexShopOffer(HexShopType.RELIC, avatar.name, avatar.price));
        }
        return offers;
    }

    // ------------------------------------------------------------------ relics

    /** All relics, in a stable order. */
    public List<HexRelic> allRelics() {
        final List<HexRelic> result = new ArrayList<>(relics.values());
        result.sort((a, b) -> a.name.compareTo(b.name));
        return result;
    }

    public HexRelic getRelic(final String name) {
        return relics.get(name);
    }

    public int countRelics() {
        return relics.size();
    }

    /** What a dealer pays for a relic: half of its price. */
    public int relicSellPrice(final String name) {
        final HexRelic relic = relics.get(name);
        return relic == null ? 0 : relic.price / 2;
    }

    /**
     * A weak, almost random starter deck in two colours: 17 basic lands and 23 commons
     * that cost five mana or less, creatures first.
     */
    public List<String> starterDeck(final Random rnd) {
        final HexColor first = HexColor.COLORS[rnd.nextInt(5)];
        HexColor second = HexColor.COLORS[rnd.nextInt(5)];
        while (second == first) {
            second = HexColor.COLORS[rnd.nextInt(5)];
        }
        final List<String> deck = new ArrayList<>();
        for (int i = 0; i < 9; i++) { deck.add(first.getBasicLand()); }
        for (int i = 0; i < 8; i++) { deck.add(second.getBasicLand()); }
        final Set<String> used = new HashSet<>();
        addStarterCards(deck, used, first, 8, true, rnd);
        addStarterCards(deck, used, second, 7, true, rnd);
        addStarterCards(deck, used, first, 4, false, rnd);
        addStarterCards(deck, used, second, 4, false, rnd);
        return deck;
    }

    private void addStarterCards(final List<String> deck, final Set<String> used, final HexColor color, final int count,
            final boolean creatures, final Random rnd) {
        final List<PaperCard> commons = cardsByColor.get(color).get(CardRarity.Common);
        int added = 0;
        int guard = 5000;
        while (added < count && guard-- > 0) {
            final PaperCard card = commons.get(rnd.nextInt(commons.size()));
            final CardRules rules = card.getRules();
            if (rules.getType().isCreature() != creatures || rules.getManaCost().getCMC() > 5 || !used.add(card.getName())) {
                continue;
            }
            deck.add(card.getName());
            added++;
        }
    }

    /** Builds a Forge deck from card names. */
    public Deck toDeck(final String deckName, final List<String> cardNames) {
        final Deck deck = new Deck(deckName);
        for (final String name : cardNames) {
            final PaperCard card = getCard(name);
            if (card != null) {
                deck.getMain().add(card);
            }
        }
        return deck;
    }
}
