package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.util.inv.ItemListIgnoreCrafting;
import appeng.util.item.HashBasedItemList;
import java.util.ArrayList;
import java.util.HashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Only for an IO port immediately consuming a single, non-nested network.
 * The first distinct in AE2 compares (network identity, stack identity).
 * All priority paths here are one integer long. Sort groups, not every
 * stack's allocated path. Keep the eager snapshot before any transfer.
 * The port still performs its second, value-based distinct and all IO.
 */
public final class FlatPort {
    static final boolean NATIVE_PORT = Boolean.getBoolean("aenut.nativePortSnapshot");

    private FlatPort() {}

    public interface Wrapped {
        boolean aenut$isNativeList();
    }

    public interface Owned {
        int aenut$source();

        // Never expose the backing set. Implementations may decline the copy.
        default boolean aenut$copyNative(ArrayList<IAEStack> target, int length) {
            return false;
        }
    }

    // A proven list is built exclusively by direct native copies. Each
    // distinct backing store therefore owns disjoint stack identities.
    static int source(IItemList<?> list) {
        return list instanceof Owned ? ((Owned) list).aenut$source() : 0;
    }

    private static boolean independent(List<Map.Entry<Integer, IItemList>> entries) {
        if (entries.size() > 16) return false;
        for (int i = 0; i < entries.size(); ++i) {
            int token = source(entries.get(i).getValue());
            if (token == 0) return false;
            for (int j = 0; j < i; ++j) if (token == source(entries.get(j).getValue())) return false;
        }
        return true;
    }

    public interface View {
        Stream<?> aenut$ascending(Object network);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Stream<?> ascending(Map<?,Map<Integer,IItemList>> groups, Object network) {
        if (groups == null || groups.getClass() != HashMap.class || groups.size() != 1) return null;
        Map.Entry<?,Map<Integer,IItemList>> entry = groups.entrySet().iterator().next();
        if (entry.getKey() != network) return null;
        Map<Integer,IItemList> buckets = entry.getValue();
        if (buckets == null || buckets.getClass() != HashMap.class || buckets.isEmpty()) return null;
        List<Map.Entry<Integer,IItemList>> ordered = new ArrayList<>(buckets.entrySet());
        // Reject the entire graph before inspecting any inventory. Never
        // re-enumerate a handler after discovering a filter or a subnetwork.
        int expected = 0;
        for (Map.Entry<Integer,IItemList> part : ordered) {
            IItemList list = part.getValue();
            if (part.getKey() == null || list == null) return null;
            if (list.getClass() != HashBasedItemList.class && (list.getClass() != ItemListIgnoreCrafting.class
                    || !(list instanceof Wrapped) || !((Wrapped) list).aenut$isNativeList())) return null;
        }
        for (Map.Entry<Integer,IItemList> part : ordered) {
            // Only a bounded allocation hint, never a traversal limit.
            int count = part.getValue().size();
            if (count < 0) return null;
            expected += Math.min(65536 - expected, count);
        }
        if (ordered.size() > 1) ordered.sort(Map.Entry.comparingByKey());
        ArrayList<IAEStack> snapshot = new ArrayList<>(expected);
        if (independent(ordered)) {
            IItemList single = null;
            if (NATIVE_PORT && expected >= 512 && ordered.size() == 1) {
                IItemList bucket = ordered.get(0).getValue();
                // expected saturates at 65536. Do not interpret a capped
                // allocation hint as proof of the size of a larger list.
                if (expected < 65536 || bucket.size() == expected) {
                    single = bucket;
                    if (((Owned) single).aenut$copyNative(snapshot, expected)) return snapshot.stream();
                }
            }
            for (Map.Entry<Integer,IItemList> part : ordered) part.getValue().forEach(v -> snapshot.add((IAEStack) v));
            if (snapshot.size() == expected && independent(ordered)) return snapshot.stream();
            // Pruning used the original iterator. The only backing store
            // still owns each surviving identity once. Leave the port's
            // second, value-based distinct() and all transfer logic intact.
            if (single != null && snapshot.size() < expected && source(single) != 0
                    && snapshot.size() == single.size()) return snapshot.stream();
            // A sparse iterator may prune records. Never traverse it again.
            ReferenceOpenHashSet<IAEStack> visited = new ReferenceOpenHashSet<>(expected);
            snapshot.removeIf(v -> !visited.add(v));
            return snapshot.stream();
        }
        ReferenceOpenHashSet<IAEStack> seen = new ReferenceOpenHashSet<>(expected);
        Consumer<IAEStack> append = stack -> {
            if (seen.add(stack)) snapshot.add(stack);
        };
        for (Map.Entry<Integer,IItemList> part : ordered) part.getValue().forEach(append);
        return snapshot.stream();
    }
}
