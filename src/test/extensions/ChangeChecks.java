package io.github.crazynutlz.aenut;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.util.inv.ItemListIgnoreCrafting;
import appeng.util.item.AEItemStack;
import appeng.util.item.HashBasedItemList;
import appeng.util.item.NetworkItemList;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.function.Supplier;
import fixture.Control;
import fixture.Previous;
import fixture.Candidate;

public final class ChangeChecks {
    public static class Pattern implements ICraftingPatternDetails {
        final int id, hash, priority;
        final IAEStack<?>[] items;
        final boolean inputOnly;
        int priorityCalls;
        protected Pattern(int id, int hash, int priority, boolean inputOnly, IAEStack<?>... items) {
            this.id = id;
            this.hash = hash;
            this.priority = priority;
            this.inputOnly = inputOnly;
            this.items = items;
        }
        public boolean isInputOnly() { return inputOnly; }
        public UUID getInputOnlyUuid() { return id % 3 == 0 ? null : new UUID(0, id & 3); }
        public IAEStack<?>[] getCondensedAEOutputs() { return items; }
        public boolean canBeSubstitute() { return id % 4 == 0; }
        public int getPriority() { ++priorityCalls; return priority; }
        public int hashCode() { return hash; }
    }

    static Pattern[] patterns(int n, int width, boolean collisions) {
        Pattern[] ps = new Pattern[n];
        for (int i = 0; i < n; i++) {
            int k = i / width;
            var s = Checks.stack(k, k, 100);
            var outputs = i % 13 == 0 ? new IAEStack<?>[]{s, s, Checks.stack(0, 0, 22)} : new IAEStack<?>[]{s};
            int hash = collisions ? i % 5 : i;
            ps[i] = collisions && i % 3 == 0 ? new Pattern(i, hash, i % 7 - 4, i % 61 == 0, outputs)
                    : new appeng.helpers.PatternHelper(i, hash, i % 7 - 4, i % 61 == 0, outputs);
        }
        return ps;
    }

    static Control control(Pattern[] ps) {
        Control g = new Control();
        for (var p : ps) {
            g.addCraftingOption(null, p);
            if (p.id % 17 == 0) g.addCraftingOption(null, p);
        }
        g.setPatternsFromCraftingMethods();
        return g;
    }

    static Candidate candidate(Pattern[] ps) {
        Candidate g = new Candidate();
        for (var p : ps) {
            g.addCraftingOption(null, p);
            if (p.id % 17 == 0) g.addCraftingOption(null, p);
        }
        g.setPatternsFromCraftingMethods();
        return g;
    }

    static Previous previous(Pattern[] ps) {
        Previous g = new Previous();
        for (var p : ps) {
            g.addCraftingOption(null, p);
            if (p.id % 17 == 0) g.addCraftingOption(null, p);
        }
        g.setPatternsFromCraftingMethods();
        return g;
    }

    static void compare(Map<?,?> a, Map<?,?> b) {
        assert a.equals(b);
        assert new ArrayList<>(a.keySet()).equals(new ArrayList<>(b.keySet()));
    }

    static void patterns() {
        for (int n : new int[]{0, 1, 2, 7, 73, 319, 2000}) for (int width : new int[]{1, 2, 7, 32, 256}) {
            for (boolean collisions : new boolean[]{false, true}) {
                Pattern[] ps = patterns(n, width, collisions);
                Control a = control(ps);
                int[] counts = Arrays.stream(ps).mapToInt(p -> p.priorityCalls).toArray();
                for (var p : ps) p.priorityCalls = 0;
                Candidate b = candidate(ps);
                assert Arrays.equals(counts, Arrays.stream(ps).mapToInt(p -> p.priorityCalls).toArray());
                compare(a.craftingMethods, b.craftingMethods);
                compare(a.inputOnlyPatterns, b.inputOnlyPatterns);
                compare(a.craftableItems, b.craftableItems);
                compare(a.craftableItemsLegacy, b.craftableItemsLegacy);
                compare(a.craftableItemsSnapshot, b.craftableItemsSnapshot);
                for (var s : a.craftableItemsLegacy.keySet()) {
                    assert a.craftableItemSubstitutes.getBeSubstitutePattern(s)
                            .equals(b.craftableItemSubstitutes.getBeSubstitutePattern(s));
                }
                for (var p : ps) assert p.items[0].getStackSize() == 100;
            }
        }
        System.out.println("PASS 70 actual pattern rebuild pairs, input-only, substitute, collision, ties, mediums and snapshots");
    }

    static Pattern[] duplicates(int count, int copies) {
        Pattern[] keys = patterns(count, 1, false);
        Pattern[] input = new Pattern[count * copies];
        Arrays.setAll(input, i -> keys[i % count]);
        return input;
    }

    static void shared() {
        for (int copies : new int[]{1, 2, 3, 4, 5, 9, 10, 11, 24, 64, 128}) {
            Pattern[] ps = duplicates(61, copies);
            Control a = control(ps);
            Candidate b = candidate(ps);
            compare(a.craftingMethods, b.craftingMethods);
            compare(a.craftableItems, b.craftableItems);
            compare(a.craftableItemsSnapshot, b.craftableItemsSnapshot);
        }
        System.out.println("PASS medium expansion, duplicate registrations and immutable snapshots through 128 copies");
    }

    static final class Leaf {
        final HashBasedItemList items = new HashBasedItemList();
        final NetworkItemList<IAEItemStack> net = new NetworkItemList<>(null, HashBasedItemList::new);
        final IdentityHashMap<Object,Integer> ids = new IdentityHashMap<>();
        final List<Integer> seen = new ArrayList<>();
        Leaf(int n, int seed) {
            for (int i = 0; i < n; i++) {
                AEItemStack stack = Checks.stack(i, seed % 3 == 2 ? i % 113 : i, i + 1);
                items.add(stack);
                var here = items.findPrecise(stack);
                ids.put(here, i);
                if (seed % 7 == 6 && i % 6 == 0) here.reset();
            }
            net.addNetworkItems(null, seed % 2 == 1 ? items : new ItemListIgnoreCrafting<>(items));
        }

        @SuppressWarnings("unchecked")
        IItemList<IAEItemStack> record(boolean fast, int mode) {
            IItemList<IAEItemStack> out = (IItemList<IAEItemStack>) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class[]{IItemList.class}, (proxy, method, args) -> {
                        assert method.getName().equals("add");
                        seen.add(Objects.requireNonNull(ids.get(args[0])));
                        if (seen.size() == 1 && mode == 2) items.add(Checks.stack(9999, 9999, 10));
                        if (seen.size() == 3 && mode == 3) throw new IllegalStateException("receiver");
                        if (mode == 4) items.add((IAEItemStack) args[0]);
                        return null;
                    });
            if (mode == 1) net.addFilter(s -> (ids.get(s) & 1) != 0);
            if (fast) assert net.buildFinalItemList(out) == out;
            else net.getItems().forEach(out::add);
            return out;
        }

        IItemList<IAEItemStack> fill(boolean fast) {
            var list = new HashBasedItemList();
            if (fast) return net.buildFinalItemList(list);
            net.getItems().forEach(list::add);
            return list;
        }
    }

    static void network() {
        for (int seed = 0; seed < 160; seed++) {
            Leaf a = new Leaf(seed * 3, seed), b = new Leaf(seed * 3, seed);
            for (Leaf x : new Leaf[]{a, b}) {
                try {
                    x.record(x == b, seed % 5);
                    assert seed % 5 != 3;
                } catch (IllegalStateException expected) {
                    assert seed % 5 == 3 && expected.getMessage().equals("receiver");
                }
            }
            assert a.seen.equals(b.seen) && a.items.size() == b.items.size();
            var it = a.items.iterator();
            for (var item : b.items) { assert it.hasNext(); Checks.same(it.next(), item); }
            assert !it.hasNext();
            var control = a.fill(false).iterator();
            for (var item : b.fill(true)) { assert control.hasNext(); Checks.same(control.next(), item); }
            assert !control.hasNext();
        }
        Leaf a = new Leaf(57, 7);
        var outer = new NetworkItemList<IAEItemStack>(null, HashBasedItemList::new);
        outer.addNetworkItems(null, a.net);
        assert outer.buildFinalItemList().size() == 0; // visited root
        System.out.println("PASS 160 immediate snapshots, ordered identity, vacant records, filters, callbacks, aliases and nesting");
    }

    static volatile Object sink;

    static void bench(String name, int loops, Supplier<Object> baseline, Supplier<Object> patched) {
        var bean = (com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        for (int sample = -6; sample < 13; sample++) {
            for (int i = 0; i < 2; ++i) {
                int which = (i + sample) & 1;
                Supplier<Object> run = which == 0 ? baseline : patched;
                long bytes = bean.getCurrentThreadAllocatedBytes();
                long start = System.nanoTime();
                for (int n = 0; n < loops; ++n) sink = run.get();
                long elapsed = System.nanoTime() - start;
                bytes = bean.getCurrentThreadAllocatedBytes() - bytes;
                if (sample >= 0) System.out.printf("PAIR %s %d %d %d %d%n", name, sample, which, elapsed / loops, bytes / loops);
            }
        }
    }

    static Object digest(java.util.stream.Stream<?> stream) {
        return stream.toArray();
    }

    static void testOwned(int n) {
        var port = Checks.view();
        var legacy = Checks.view();
        Leaf x = new Leaf(n, 0), y = new Leaf(n, 0);
        // The same data on both paths. Pushing an extra native entry
        // through addStorage revokes the direct-insertion guarantee.
        var fake = Checks.stack(998877, 2387, 12);
        x.items.add(fake);
        y.items.addStorage(fake);
        assert FlatPort.source(x.items) != 0;
        assert FlatPort.source(y.items) == 0;
        port.addNetworkItems(null, 0, new ItemListIgnoreCrafting<>(x.items));
        legacy.addNetworkItems(null, 0, new ItemListIgnoreCrafting<>(y.items));
        bench("owned-port-" + n, 131072/n, () -> digest(Checks.flat(legacy)), () -> digest(Checks.flat(port)));
        bench("owned-net-" + n, 65536/n, () -> y.fill(true), () -> x.fill(true));
    }

    public static void main(String[] args) {
        patterns();
        shared();
        network();
        if (args.length == 0) return;
        for (int n : new int[]{256, 4096, 32768}) testOwned(n);
        for (int size : new int[]{64, 8192}) {
            var leaf = new Leaf(size, 0);
            bench("network-" + size, 49152 / size, () -> leaf.fill(false), () -> leaf.fill(true));
        }
        for (int width : new int[]{1, 8, 8, 1}) {
            var ps = patterns(4096, width, false);
            bench("rebuild-" + width, 7, () -> previous(ps), () -> candidate(ps));
        }
        for (int copies : new int[]{2, 3, 5, 9, 12, 32, 64}) {
            var ps = duplicates(8192 / copies, copies);
            bench("medium-" + copies, 9, () -> previous(ps), () -> candidate(ps));
        }
    }
}
