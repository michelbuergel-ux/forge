package forge.player;

import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.function.Function;

/**
 * Auto-yields and "Always Yes"/"Always No" trigger decisions kept for a whole campaign (Hydra Adventure): while a
 * campaign is active they are read and written here instead of the tier the "Auto-decision mode" preference names
 * (unless that is "Each Install", which outlasts a campaign anyway). Each head of the campaign has its own
 * {@link Decisions}, saved with the campaign. Keys are always ability keys (see {@link AutoYieldStore#abilitySuffix}),
 * as card ids change from fight to fight.
 */
public final class CampaignAutoDecisions {
    /** One head's decisions; a field of the campaign's save (Gson), so its collections are of concrete types. */
    public static final class Decisions {
        public ConcurrentSkipListSet<String> yields = new ConcurrentSkipListSet<>();
        public ConcurrentSkipListMap<String, AutoYieldStore.TriggerDecision> triggers = new ConcurrentSkipListMap<>();

        public Decisions() { }

        public boolean hasYield(final String key) {
            return yields().contains(key);
        }

        public void setYield(final String key, final boolean autoYield) {
            if (autoYield) {
                yields().add(key);
            } else {
                yields().remove(key);
            }
        }

        public AutoYieldStore.TriggerDecision getTrigger(final String key) {
            final AutoYieldStore.TriggerDecision d = triggers().get(key);
            return d == null ? AutoYieldStore.TriggerDecision.ASK : d;
        }

        public void setTrigger(final String key, final AutoYieldStore.TriggerDecision decision) {
            if (decision == null || decision == AutoYieldStore.TriggerDecision.ASK) {
                triggers().remove(key);
            } else {
                triggers().put(key, decision);
            }
        }

        /** The yields (an older save may lack them: then there are none). */
        public ConcurrentSkipListSet<String> yields() {
            if (yields == null) {
                yields = new ConcurrentSkipListSet<>();
            }
            return yields;
        }

        public ConcurrentSkipListMap<String, AutoYieldStore.TriggerDecision> triggers() {
            if (triggers == null) {
                triggers = new ConcurrentSkipListMap<>();
            }
            return triggers;
        }

        public Iterable<Map.Entry<String, AutoYieldStore.TriggerDecision>> triggerEntries() {
            return triggers().entrySet();
        }

        /** Takes over the other's decisions (null: none). */
        public void replaceWith(final Decisions other) {
            yields().clear();
            triggers().clear();
            if (other != null) {
                yields().addAll(other.yields());
                triggers().putAll(other.triggers());
            }
        }
    }

    /** The decisions of a head by its name, while a campaign is active; null otherwise. */
    private static volatile Function<String, Decisions> byHead;
    /** This program's own head when it is a network guest (its game controller knows no player); null otherwise. */
    private static volatile String ownHead;

    private CampaignAutoDecisions() { }

    /**
     * A campaign is active: the decisions of its heads are found by their names. A network guest also names its own
     * head (null on the host).
     */
    public static void activate(final Function<String, Decisions> byHead0, final String ownHead0) {
        ownHead = ownHead0;
        byHead = byHead0;
    }

    /** No campaign is active any more. */
    public static void deactivate() {
        byHead = null;
        ownHead = null;
    }

    public static boolean isActive() {
        return byHead != null;
    }

    /** The head's decisions, or null if no campaign is active or it has no such head. */
    public static Decisions forHead(final String head) {
        final Function<String, Decisions> f = byHead;
        return f == null || head == null ? null : f.apply(head);
    }

    /** A network guest's own head's decisions, or null. */
    public static Decisions forOwnHead() {
        return forHead(ownHead);
    }
}
