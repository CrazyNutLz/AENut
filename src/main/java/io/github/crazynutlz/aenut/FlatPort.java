package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.util.inv.ItemListIgnoreCrafting;
import appeng.util.item.HashBasedItemList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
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
    private FlatPort() {}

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
        for (Map.Entry<Integer,IItemList> part : ordered) {
            IItemList list = part.getValue();
            if (part.getKey() == null || list == null || (list.getClass() != ItemListIgnoreCrafting.class
                    && list.getClass() != HashBasedItemList.class)) return null;
        }
        ordered.sort(Map.Entry.comparingByKey());
        List<IAEStack> snapshot = new ArrayList<>();
        IdentityHashMap<IAEStack,Boolean> seen = new IdentityHashMap<>();
        Consumer<IAEStack> append = stack -> {
            if (seen.put(stack, Boolean.TRUE) == null) snapshot.add(stack);
        };
        for (Map.Entry<Integer,IItemList> part : ordered) part.getValue().forEach(append);
        return snapshot.stream();
    }
}
