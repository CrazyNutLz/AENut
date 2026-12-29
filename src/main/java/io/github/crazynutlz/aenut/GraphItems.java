package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.HashBasedItemList;
import appeng.util.item.NetworkItemList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Only called by the immediate, sequential buildFinalItemList(out).
 * AE's per-path cycle check uses ordinary Set semantics. Its final distinct
 * compares network and stack by reference. Keep these two tests separate.
 * Retain no keys, stacks, visited sets or consumer between invocations.
 */
public final class GraphItems {
    public interface Source {
        Stream<IAEStack<?>> aenut$walk(GraphItems scan, Set<Object> path, Predicate<IAEStack<?>> outer);
    }

    private final IdentityHashMap<Object, ReferenceOpenHashSet<IAEStack<?>>> seen =
            new IdentityHashMap<>(4);

    private GraphItems() {}

    static Stream<?> items(Source view, Object root) {
        Set<Object> visited = new HashSet<>();
        visited.add(root);
        return view.aenut$walk(new GraphItems(), Collections.unmodifiableSet(visited), null);
    }

    public Stream<IAEStack<?>> walk(Stream<? extends Map.Entry<?, IItemList<?>>> entries,
            Predicate<IAEStack<?>> here, Set<Object> path, Predicate<IAEStack<?>> outer) {
        // Never call Predicate.and on a mod object. Test inner to outer,
        // including all failed and repeated paths, before distinct.
        Predicate<IAEStack<?>> filter = here == null ? outer : outer == null ? here :
                item -> here.test(item) && outer.test(item);
        return entries.flatMap(entry -> {
            IItemList<?> list = entry.getValue();
            Object key = entry.getKey();
            if (list instanceof NetworkItemList) {
                if (path.contains(key)) return Stream.empty();
                Set<Object> child = new HashSet<>(path);
                child.add(key);
                return ((Source) entry.getValue()).aenut$walk(this, Collections.unmodifiableSet(child), filter);
            }
            return leaf(key, list, filter);
        });
    }

    private Stream<IAEStack<?>> leaf(Object key, IItemList<?> list, Predicate<IAEStack<?>> filter) {
        // Snapshot the entire leaf before invoking any predicate or consumer.
        // Only the pinned final native list has a side-effect-free size().
        int capacity = list.getClass() == HashBasedItemList.class ? Math.min(65536, list.size()) : 0;
        ArrayList<IAEStack<?>> copy = capacity == 0 ? new ArrayList<>() : new ArrayList<>(capacity);
        StreamSupport.stream(list.spliterator(), false).forEach(copy::add);
        Stream<IAEStack<?>> result = copy.stream();
        if (filter != null) result = result.filter(filter);
        if (copy.isEmpty()) return result;
        return result.filter(new Predicate<IAEStack<?>>() {
            private ReferenceOpenHashSet<IAEStack<?>> local;

            @Override public boolean test(IAEStack<?> stack) {
                if (local == null) {
                    local = seen.get(key);
                    if (local == null) {
                        local = new ReferenceOpenHashSet<>(Math.min(65536, copy.size()));
                        seen.put(key, local);
                    }
                }
                return local.add(stack);
            }
        });
    }
}
