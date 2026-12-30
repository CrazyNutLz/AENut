package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEStack;
import appeng.util.inv.ItemListIgnoreCrafting;

import java.util.ArrayList;

/** Against transformed native leaves. The original iterator advances in hasNext(). */
public final class SnapshotChecks {
    private static void exercise(int n, boolean wrapped) {
        ChangeChecks.Leaf leaf = new ChangeChecks.Leaf(n, wrapped ? 0 : 1);
        Object view = wrapped ? new ItemListIgnoreCrafting<>(leaf.items) : leaf.items;
        FlatPort.Owned owner = (FlatPort.Owned) view;
        ArrayList<IAEStack> buffer = new ArrayList<>();
        assert !owner.aenut$copyNative(buffer, n + 1) && buffer.isEmpty();
        if (n == 0 || n > 65536) {
            assert !owner.aenut$copyNative(buffer, n) && buffer.isEmpty();
            assert leaf.fill(true).size() == n;
            return;
        }
        assert owner.aenut$copyNative(buffer, n) && buffer.size() == n;
        int index = 0;
        for (var item : leaf.items) assert buffer.get(index++) == item;
        assert index == n;
        assert !owner.aenut$copyNative(buffer, n) && buffer.size() == n;
        ArrayList<IAEStack> callback = new ArrayList<>() {
            @Override public boolean add(IAEStack x) { throw new AssertionError("nonlocal"); }
        };
        assert !owner.aenut$copyNative(callback, n);
        assert leaf.fill(true).size() == n;
        // Force a failed scan after a long native prefix. Neither the table
        // nor the destination may lose or retain records during the probe.
        buffer.get(n - 1).reset();
        buffer.clear();
        assert !owner.aenut$copyNative(buffer, n) && buffer.isEmpty();
        assert leaf.items.size() == n;
        assert leaf.fill(true).size() == n - 1 && leaf.items.size() == n - 1;
        leaf.items.addStorage(Checks.stack(998877, 2387, 12));
        assert leaf.items.size() == n;
        assert !owner.aenut$copyNative(buffer, n) && buffer.isEmpty();
        assert leaf.fill(true).size() == n;
    }

    private static void compare(int n, int seed, int mode, int vacant) {
        ChangeChecks.Leaf a = new ChangeChecks.Leaf(n, seed);
        ChangeChecks.Leaf b = new ChangeChecks.Leaf(n, seed);
        for (ChangeChecks.Leaf leaf : new ChangeChecks.Leaf[]{a, b}) {
            if (vacant != 0) {
                for (var e : leaf.ids.entrySet())
                    if (e.getValue() % vacant == 0) ((IAEStack) e.getKey()).reset();
            }
            try {
                leaf.record(leaf == b, mode);
                assert mode != 3;
            } catch (IllegalStateException expected) {
                assert mode == 3 && "receiver".equals(expected.getMessage());
            }
        }
        assert a.seen.equals(b.seen) && a.items.size() == b.items.size();
        var original = a.items.iterator();
        for (var stack : b.items) {
            assert original.hasNext();
            Checks.same(original.next(), stack);
        }
        assert !original.hasNext();
    }

    // Place every synthetic key at the last bucket. A deletion there can
    // shift a key across the table boundary. The real set iterator must
    // remove empty records and still visit every live identity exactly once.
    private static void wrappedCluster(int n, int gap, boolean wrap, boolean foreign, int mode) {
        int hash = 0;
        int mask = it.unimi.dsi.fastutil.HashCommon.arraySize(n, 0.75f) - 1;
        while ((it.unimi.dsi.fastutil.HashCommon.mix(hash) & mask) != mask) ++hash;
        ChangeChecks.Leaf original = new ChangeChecks.Leaf(0, wrap ? 0 : 1);
        ChangeChecks.Leaf candidate = new ChangeChecks.Leaf(0, wrap ? 0 : 1);
        for (ChangeChecks.Leaf leaf : new ChangeChecks.Leaf[]{original, candidate}) {
            for (int i = 0; i < n; ++i) {
                var item = Checks.stack(i, hash, 1 + i);
                if (foreign && i == n - 1) leaf.items.addStorage(item);
                else leaf.items.add(item);
                var stored = leaf.items.findPrecise(item);
                leaf.ids.put(stored, i);
                if (i % gap == 0) stored.reset();
            }
            assert leaf.items.size() == n && leaf.ids.size() == n;
            assert (FlatPort.source(leaf.items) == 0) == foreign;
            leaf.record(leaf == candidate, mode);
            int kept = n - (n + gap - 1) / gap;
            assert leaf.items.size() == kept && leaf.seen.size() == kept;
            assert new java.util.HashSet<>(leaf.seen).size() == kept;
            for (int i : leaf.seen) assert i % gap != 0;
        }
        assert original.seen.equals(candidate.seen);
        var it = original.items.iterator();
        for (var item : candidate.items) {
            assert it.hasNext();
            Checks.same(it.next(), item);
        }
        assert !it.hasNext();
    }

    private static void clusters() {
        int cases = 0;
        for (int n : new int[]{511, 512, 768, 769}) {
            for (int gap : new int[]{1, 3, 31, 997}) {
                for (boolean wrap : new boolean[]{false, true}) {
                    for (boolean foreign : new boolean[]{false, true}) {
                        for (int mode : new int[]{0, 4}) {
                            wrappedCluster(n, gap, wrap, foreign, mode);
                            ++cases;
                        }
                    }
                }
            }
        }
        System.out.println("PASS clustered removals=" + cases + " original order, wrap, reentry and revocation");
    }

    private static void port(int n, boolean wrapped, int mode) {
        ChangeChecks.Leaf a = new ChangeChecks.Leaf(0, 0);
        ChangeChecks.Leaf b = new ChangeChecks.Leaf(0, 0);
        int hash = 0;
        int mask = it.unimi.dsi.fastutil.HashCommon.arraySize(n, 0.75f) - 1;
        if (mode == 3)
            while ((it.unimi.dsi.fastutil.HashCommon.mix(hash) & mask) != mask) ++hash;
        for (ChangeChecks.Leaf leaf : new ChangeChecks.Leaf[]{a, b}) {
            for (int i = 0; i < n; ++i) {
                var item = Checks.stack(i, mode == 3 ? hash : i * 257, i + 1);
                if (mode == 4 && i == n - 1) leaf.items.addStorage(item);
                else leaf.items.add(item);
                leaf.ids.put(leaf.items.findPrecise(item), i);
            }
            assert leaf.ids.size() == n && (FlatPort.source(leaf.items) == 0) == (mode == 4);
            int index = 0, removed = 0;
            for (var stack : leaf.items) {
                if ((mode == 1 && index == 0) || (mode == 2 && index == n - 1)
                        || ((mode == 3 || mode == 4) && index % 7 == 0) || mode == 5) {
                    stack.reset();
                    ++removed;
                }
                ++index;
            }
            var view = Checks.view();
            if (wrapped) view.addNetworkItems(null, -3, new ItemListIgnoreCrafting<>(leaf.items));
            else view.addNetworkItems(null, -3, leaf.items);
            if (mode == 6) view.addNetworkItems(null, 10, leaf.items);
            var stream = leaf == a ? view.getItems(true) : Checks.flat(view);
            var it = stream.distinct().iterator();
            while (it.hasNext()) {
                leaf.seen.add(java.util.Objects.requireNonNull(leaf.ids.get(it.next())));
                if (mode == 7) break;
                if (mode == 8 && leaf.seen.size() == 1)
                    leaf.items.add(Checks.stack(777777, 83421, 1));
            }
            assert leaf.seen.size() == (mode == 7 ? 1 : n - removed);
            assert leaf.items.size() == n - removed + (mode == 8 ? 1 : 0);
        }
        assert a.seen.equals(b.seen);
        var original = a.items.iterator();
        for (var item : b.items) {
            assert original.hasNext();
            Checks.same(original.next(), item);
        }
        assert !original.hasNext();
    }

    private static void ports() {
        int cases = 0;
        for (int n : new int[]{1, 511, 512, 513, 768, 4096, 65536, 65537}) {
            for (int mode = 0; mode < 9; ++mode) {
                if (mode == 3 && n > 768) continue;
                for (boolean wrap : new boolean[]{false, true}) {
                    port(n, wrap, mode);
                    ++cases;
                }
            }
        }
        System.out.println("PASS nativePortSnapshot=" + FlatPort.NATIVE_PORT + " comparisons=" + cases
                + " full, partial, late removal, wrap, alias, reentry and revoked ownership");
    }

    public static void main(String[] args) {
        if (!SnapshotChecks.class.desiredAssertionStatus()) throw new AssertionError("enable assertions");
        assert FlatNetwork.NATIVE_SNAPSHOT == Boolean.parseBoolean(args[0]);
        assert FlatPort.NATIVE_PORT == (args.length > 1 && Boolean.parseBoolean(args[1]));
        ports();
        if (args.length > 2) return;
        for (int n : new int[]{0, 1, 127, 256, 511, 512, 513, 767, 768, 769, 4096, 65536, 65537}) {
            exercise(n, false);
            exercise(n, true);
        }
        MergeRecords foreign = new MergeRecords();
        Checks.foreign(foreign);
        ArrayList<IAEStack> copy = new ArrayList<>();
        assert !foreign.copyNative(copy, 1) && copy.isEmpty();
        MergeRecords nullable = new MergeRecords();
        nullable.add(null);
        assert !nullable.copyNative(copy, 1) && copy.isEmpty();
        clusters();
        int comparisons = 0;
        for (int n : new int[]{511, 512, 513, 768, 1024, 4096}) {
            for (int seed : new int[]{0, 1, 2, 5}) {
                for (int vacant : new int[]{0, 3, 29}) {
                    for (int mode = 0; mode < 5; ++mode) {
                        compare(n, seed, mode, vacant);
                        comparisons++;
                    }
                }
            }
        }
        System.out.println("PASS nativeSnapshot=" + args[0] + " comparisons=" + comparisons
                + " order, masks, collisions, empty pruning, alias, receiver, reentry, exceptions");
    }
}
