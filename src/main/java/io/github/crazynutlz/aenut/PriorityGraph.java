package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.HashBasedItemList;
import appeng.util.item.PrioritizedNetworkItemList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Only the immediately consumed ascending IO port stream. Keep the original
 * lazy traversal, per-entry snapshots and sorted barrier before extraction.
 * A whole leaf has the same priority path. Sort those paths, not one object
 * with an expandable integer list per stack. Never reuse a result. */
public final class PriorityGraph {
    public interface Branch {
        boolean aenut$hasPeers(Object network);
        Stream<Row> aenut$groups(Set<Object> visited, Step prefix);
    }

    public interface Filter {
        Predicate<IAEStack<?>> aenut$priorityFilter();
    }

    // Empty and rejected branches do not need a full path. Share prefixes
    // and flatten once, only if the first surviving row reaches sorted().
    public static final class Step {
        final Step parent;
        final int priority;
        final int depth;

        Step(Step parent, int priority) {
            this.parent = parent;
            this.priority = priority;
            this.depth = parent == null ? 1 : parent.depth + 1;
        }

        int[] flatten() {
            int[] order = new int[depth];
            for (Step p = this; p != null; p = p.parent) order[p.depth - 1] = p.priority;
            return order;
        }
    }

    public static final class Row {
        private final Run run;
        private final IAEStack<?> item;

        private Row(Run run, IAEStack<?> item) {
            this.run = run;
            this.item = item;
        }
    }

    private static final class Run {
        private final Object network;
        private final Step rank;
        private int[] path;
        private ArrayList<IAEStack<?>> kept;
        private ReferenceOpenHashSet<IAEStack<?>> local;
        private int estimate;

        private Run(Object network, Step rank) {
            this.network = network;
            this.rank = rank;
        }

        private static int compare(Run left, Run right) {
            int[] a = left.path, b = right.path;
            for (int i = 0; i < Math.min(a.length, b.length); ++i) {
                int c = Integer.compare(a[i], b[i]);
                if (c != 0) return c;
            }
            return Integer.compare(a.length, b.length);
        }
    }

    private final IdentityHashMap<Object, ReferenceOpenHashSet<IAEStack<?>>> seen = new IdentityHashMap<>(4);

    private PriorityGraph() {}

    public static Stream<?> ascending(Branch root, Object network) {
        Set<Object> path = new HashSet<>();
        path.add(network);
        PriorityGraph scan = new PriorityGraph();
        return root.aenut$groups(Collections.unmodifiableSet(path), null)
                .filter(scan::retain).map(row -> row.run)
                .sorted(Run::compare).flatMap(run -> run.kept.stream());
    }

    // Equality for cycle checks is ordinary network equality. Distinct below
    // uses reference equality of the pair. The consumer's later distinct()
    // on actual values is left untouched.
    @SuppressWarnings("rawtypes")
    public static Stream<Row> expand(Map<?, Map<Integer, IItemList>> groups, Set<Object> path, Step prefix) {
        return groups.entrySet().stream().flatMap(entry -> {
            Object key = entry.getKey();
            ArrayList<Stream<Row>> work = new ArrayList<>();
            Iterator<Map.Entry<Integer, IItemList>> it = entry.getValue().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey()).iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, IItemList> part = it.next();
                Step rank = new Step(prefix, part.getKey());
                IItemList<?> list = part.getValue();
                if (list instanceof PrioritizedNetworkItemList) {
                    // AE discards the whole entry on a cycle. Earlier
                    // snapshots and buildFilter calls have already run.
                    if (path.contains(key)) return Stream.empty();
                    Set<Object> child = new HashSet<>(path);
                    child.add(key);
                    Predicate<IAEStack<?>> filter = ((Filter) list).aenut$priorityFilter();
                    // Keep each filter on its original nested stream. A
                    // spliterator may buffer a child before feeding its parent.
                    work.add(((Branch) list).aenut$groups(Collections.unmodifiableSet(child), rank)
                            .filter(row -> filter.test(row.item)));
                } else {
                    Run run = new Run(key, rank);
                    int n = list.getClass() == HashBasedItemList.class ? Math.min(65536, list.size()) : 0;
                    ArrayList<Row> buffer = n > 0 ? new ArrayList<>(n) : new ArrayList<>();
                    list.forEach(item -> buffer.add(new Row(run, item)));
                    run.estimate = Math.min(buffer.size(), 65536);
                    work.add(buffer.stream());
                }
            }
            return work.stream().flatMap(Function.identity());
        });
    }

    // One leaf emits a contiguous run. Emit its first retained row into
    // sorted(), which drains upstream completely before emitting any result.
    // This also preserves encounter order on equal paths and strict prefixes.
    private boolean retain(Row row) {
        Run run = row.run;
        if (run.local == null) {
            run.local = seen.get(run.network);
            if (run.local == null) {
                run.local = new ReferenceOpenHashSet<>(run.estimate);
                seen.put(run.network, run.local);
            }
        }
        if (!run.local.add(row.item)) return false;
        if (run.kept == null) {
            run.kept = new ArrayList<>(run.estimate);
            run.path = run.rank.flatten();
        }
        run.kept.add(row.item);
        return run.kept.size() == 1;
    }
}
