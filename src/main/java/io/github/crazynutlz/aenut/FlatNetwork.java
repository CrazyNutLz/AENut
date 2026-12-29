package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.me.storage.NetworkInventoryHandler;
import appeng.util.inv.ItemListIgnoreCrafting;
import appeng.util.item.HashBasedItemList;
import appeng.util.item.NetworkItemList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/** Only for the immediate getItems().forEach(out::add) in buildFinalItemList.
 * Only the single native leaf can take the flat shortcut. */
public final class FlatNetwork {
    static final boolean NATIVE_SNAPSHOT = Boolean.getBoolean("aenut.nativeSnapshot");

    private FlatNetwork() {}

    public static Stream<?> items(NetworkItemList<?> view, Object root, Map<?, IItemList<?>> leaves, List<?> filters) {
        if (view.getClass() == NetworkItemList.class && (root == null || root.getClass() == NetworkInventoryHandler.class)
                && filters.isEmpty() && leaves.getClass() == HashMap.class && leaves.size() == 1) {
            Map.Entry<?, IItemList<?>> entry = leaves.entrySet().iterator().next();
            IItemList<?> leaf = entry.getValue();
            if (entry.getKey() == root && leaf != null && (leaf.getClass() == HashBasedItemList.class
                    || (leaf.getClass() == ItemListIgnoreCrafting.class && leaf instanceof FlatPort.Wrapped
                    && ((FlatPort.Wrapped) leaf).aenut$isNativeList()))) {
                // Retain HashMap traversal and its fail-fast check around the
                // consumer. A visited set is redundant with no network edges.
                return leaves.entrySet().stream().flatMap(part -> snapshot(part.getValue()));
            }
        }
        if (view.getClass() == NetworkItemList.class && view instanceof GraphItems.Source)
            return GraphItems.items((GraphItems.Source) view, root);
        return view.getItems();
    }

    private static Stream<IAEStack> snapshot(IItemList<?> leaf) {
        int initial = leaf.size();
        int capacity = Math.min(65536, initial);
        ArrayList<IAEStack> copy = new ArrayList<>(capacity);
        boolean probe = NATIVE_SNAPSHOT && initial >= 512 && initial <= 65536;
        if (probe && leaf instanceof FlatPort.Owned
                && ((FlatPort.Owned) leaf).aenut$copyNative(copy, initial)) return copy.stream();

        // Let the native iterator perform all pruning and wrap handling.
        // No consumer sees even a prefix until the pass is complete.
        StreamSupport.stream(leaf.spliterator(), false).forEach(copy::add);
        if (copy.size() == capacity && FlatPort.source(leaf) != 0) return copy.stream();
        // A pruned owned set still provides each surviving identity once.
        // Only native copies can enter it, and any other insertion permanently
        // revokes that proof. Confirm the remaining size after all removals.
        if (probe && copy.size() < initial && FlatPort.source(leaf) != 0
                && copy.size() == leaf.size()) return copy.stream();
        // With one network, distinct(network identity, stack identity)
        // reduces to reference identity. Value equality is not sufficient.
        ReferenceOpenHashSet<IAEStack> seen = new ReferenceOpenHashSet<>(capacity);
        return copy.stream().filter(seen::add);
    }
}
