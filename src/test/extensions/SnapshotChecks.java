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

    public static void main(String[] args) {
        if (!SnapshotChecks.class.desiredAssertionStatus()) throw new AssertionError("enable assertions");
        assert FlatNetwork.NATIVE_SNAPSHOT == Boolean.parseBoolean(args[0]);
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
