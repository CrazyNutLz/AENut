package io.github.crazynutlz.aenut;

import appeng.helpers.PatternHelper;
import appeng.helpers.UltimatePatternHelper;
import java.util.*;

/** Check the two pinned helper shapes separately from the projected AE
 * rebuild. Unknown keys observe the original set's exact hash/equals order. */
public final class GroupChecks {
    static final List<Object> calls = new ArrayList<>();

    static final class Foreign {
        private final Object hit;
        boolean fail;

        Foreign(Object hit) { this.hit = hit; }
        @Override public int hashCode() {
            calls.add(this);
            if (fail) throw new IllegalStateException("foreign key");
            return 0;
        }
        @Override public boolean equals(Object old) {
            calls.add(old);
            return this == old || old == hit;
        }
    }

    static Object key(int id, int hash, int type) {
        return type == 0 ? new PatternHelper(id, hash, id, false) : new UltimatePatternHelper(id, hash);
    }

    static void identity(Iterable<?> first, Iterable<?> second) {
        Iterator<?> a = first.iterator(), b = second.iterator();
        while (a.hasNext()) {
            if (!b.hasNext() || a.next() != b.next()) throw new AssertionError("identity/order");
        }
        if (b.hasNext()) throw new AssertionError("extra member");
    }

    static int checks;

    static void step(Set<Object> ref, Set<Object> group, Object next) {
        calls.clear();
        boolean before = ref.add(next);
        var old = new ArrayList<>(calls);
        calls.clear();
        boolean after = group.add(next);
        identity(old, calls);
        if (before != after || ref.size() != group.size()) throw new AssertionError("cardinality");
        identity(ref, group);
        var sorted = PatternGroup.ordered(group);
        identity(ref, sorted);
        sorted.clear();
        identity(ref, group);
        ++checks;
    }

    public static void main(String[] args) {
        if (PatternGroup.SMALL != Boolean.parseBoolean(args[0])) throw new AssertionError("switch");
        var random = new Random(21963004);
        for (int n = 0; n <= 17; ++n) {
            for (int type = 0; type < 3; ++type) {
                for (int probe = 0; probe < 3; ++probe) {
                    for (int trial = 0; trial < 20; ++trial) {
                        Set<Object> ref = new LinkedHashSet<>(), group = PatternGroup.factory().apply(null);
                        Object first = null;
                        for (int i = 0; i < n; ++i) {
                            int h = probe == 0 ? 0 : probe == 1 ? i & 3 : i;
                            int t = type == 2 ? random.nextInt(2) : type;
                            Object obj = key(i, h, t);
                            if (i == 0) first = obj;
                            step(ref, group, obj);
                            step(ref, group, obj);
                            step(ref, group, key(i, h, t)); // equal, distinct reference
                        }
                        Foreign external = new Foreign(trial % 2 == 0 ? first : null);
                        step(ref, group, external);
                        step(ref, group, external);
                        step(ref, group, null);
                        step(ref, group, key(16, 0, 0));
                        step(ref, group, key(16, 0, 1));
                    }
                }
            }
            Set<Object> ref = new LinkedHashSet<>(), group = PatternGroup.factory().apply(null);
            for (int i = 0; i < n; ++i) step(ref, group, key(i, 0, i & 1));
            var bad = new Foreign(null);
            bad.fail = true;
            for (var set : List.of(ref, group)) {
                try {
                    set.add(bad);
                    throw new AssertionError("lost failure");
                } catch (IllegalStateException expected) {
                    if (!"foreign key".equals(expected.getMessage())) throw expected;
                }
            }
            bad.fail = false;
            step(ref, group, bad);
        }
        System.out.println("PASS " + checks + " native group transitions, identity, duplicates, foreign keys and exceptions, small=" + args[0]);
    }
}
