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
        int capacity = Math.min(65536, leaf.size());
        ArrayList<IAEStack> copy = new ArrayList<>(capacity);
        // A single native leaf with no filters, nesting or external inserts.
        // Each record has its own identity. No consumer sees this list until
        // the entire pass succeeds. Reuse it if the normal iterator must prune.
        if (NATIVE_SNAPSHOT && capacity >= 512 && leaf instanceof FlatPort.Owned
                && ((FlatPort.Owned) leaf).aenut$copyNative(copy, capacity)) return copy.stream();
        // Iterating can remove empty entries. Finish exactly once, before
        // invoking any destination, even if it aliases the source.
        StreamSupport.stream(leaf.spliterator(), false).forEach(copy::add);
        // The iterator may remove empty records. The complete eager copy
        // remains mandatory, including when source and destination alias.
        if (copy.size() == capacity && FlatPort.source(leaf) != 0) return copy.stream();
        // With one network, distinct(network identity, stack identity)
        // reduces to reference identity. Value equality is not sufficient.
        ReferenceOpenHashSet<IAEStack> seen = new ReferenceOpenHashSet<>(capacity);
        return copy.stream().filter(seen::add);
    }
}
