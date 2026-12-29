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
        for (int n : new int[]{0, 1, 2, 7, 73, 319, 2000}) for (int width : new int[]{1, 2, 4, 7, 8, 9, 32, 256}) {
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
        System.out.println("PASS 112 actual pattern rebuild pairs, input-only, substitute, collision, ties, mediums and snapshots");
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

    @SuppressWarnings("unchecked")
    static appeng.api.storage.IMENetworkInventory<IAEItemStack> networkKey(int code) {
        Class<?> type = appeng.api.storage.IMENetworkInventory.class;
        return (appeng.api.storage.IMENetworkInventory<IAEItemStack>) java.lang.reflect.Proxy.newProxyInstance(
                ChangeChecks.class.getClassLoader(), new Class[]{type}, (p, method, args) -> switch (method.getName()) {
                    case "hashCode" -> code;
                    case "equals" -> p == args[0];
                    default -> throw new AssertionError(method.getName());
                });
    }

    static final class Diamond {
        final NetworkItemList<IAEItemStack> root;
        final List<Integer> trace = new ArrayList<>();
        final IdentityHashMap<Object, Integer> ids = new IdentityHashMap<>();
        final HashBasedItemList shared = new HashBasedItemList();
        Diamond(int n, int mode) {
            var a = networkKey(1);
            var b = networkKey(17);
            var c = networkKey(mode % 3 == 0 ? 1 : 2);
            var d = networkKey(33);
            var e = networkKey(0);
            root = new NetworkItemList<>(a, HashBasedItemList::new);
            var left = new NetworkItemList<>(b, HashBasedItemList::new);
            var right = new NetworkItemList<>(c, HashBasedItemList::new);
            var leaf = new NetworkItemList<>(d, HashBasedItemList::new);
            var distinct = new HashBasedItemList();
            for (int i = 0; i < n; ++i) {
                var item = Checks.stack(i, i % 101, i + 1);
                shared.add(item);
                distinct.add(item);
                ids.put(shared.findPrecise(item), i);
                ids.put(distinct.findPrecise(item), i + n);
            }
            root.addNetworkItems(b, left);
            root.addNetworkItems(c, right);
            root.addNetworkItems(null, shared);
            left.addNetworkItems(d, leaf);
            right.addNetworkItems(d, leaf);
            left.addNetworkItems(e, shared);
            right.addNetworkItems(e, distinct);
            leaf.addNetworkItems(a, root);
            leaf.addNetworkItems(d, shared);
            if (mode >= 0) {
                left.addFilter(x -> { trace.add(-3); return (ids.get(x) & 1) == 0; });
                right.addFilter(x -> { trace.add(-4); return ids.get(x) % 3 != 1; });
                root.addFilter(x -> { trace.add(-5); return ids.get(x) % 7 == 1; });
                root.addFilter(x -> { trace.add(-6); return ids.get(x) % 4 != 3; });
            }
        }

        @SuppressWarnings("unchecked")
        void consume(boolean fast, int mode) {
            int[] calls = {0};
            IItemList<IAEItemStack> out = (IItemList<IAEItemStack>) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class[]{IItemList.class}, (proxy, method, args) -> {
                        assert method.getName().equals("add");
                        trace.add(Objects.requireNonNull(ids.get(args[0])));
                        int c = ++calls[0];
                        if (c == 2 && mode == 1) throw new IllegalStateException("destination");
                        if (c == 3 && mode == 2) trace.add(1000000 + fill(fast).size());
                        if (c == 4 && mode == 3) shared.resetStatus();
                        return null;
                    });
            if (fast) assert root.buildFinalItemList(out) == out;
            else root.getItems().forEach(out::add);
        }

        HashBasedItemList fill(boolean fast) {
            var out = new HashBasedItemList();
            if (fast) root.buildFinalItemList(out);
            else root.getItems().forEach(out::add);
            return out;
        }
    }

    static void graphs() {
        for (int seed = 0; seed < 120; seed++) {
            int mode = seed % 5;
            Diamond control = new Diamond(seed + 5, mode), patched = new Diamond(seed + 5, mode);
            for (var x : new Diamond[]{control, patched}) {
                try {
                    x.consume(x == patched, mode);
                    assert mode != 1;
                } catch (IllegalStateException e) {
                    assert mode == 1 && "destination".equals(e.getMessage());
                }
            }
            assert control.trace.equals(patched.trace);
            var ref = control.fill(false).iterator();
            for (var item : patched.fill(true)) { assert ref.hasNext(); Checks.same(ref.next(), item); }
            assert !ref.hasNext();
        }
        System.out.println("PASS 120 network diamonds, cycles, overlaps, filters, distinct identity, nesting and exceptions");
    }

    static void graphBench() {
        for (int n : new int[]{16, 128, 2048, 8192}) {
            var cut = new Diamond(n, -1);
            bench("graph-" + n, 32768/n, () -> cut.fill(false), () -> cut.fill(true));
        }
    }

    @SuppressWarnings("unchecked")
    static List<String> oddGraph(boolean fast, int mode) {
        var trace = new ArrayList<String>();
        var a = networkKey(1);
        var b = networkKey(1);
        var c = networkKey(1);
        var r = new NetworkItemList<IAEItemStack>(a, HashBasedItemList::new);
        var node = new NetworkItemList<IAEItemStack>(b, HashBasedItemList::new);
        var stack = Checks.stack(21, 2, 15);
        var other = stack.copy();
        var values = new ArrayList<>(Arrays.asList(stack, other, null, stack, null, other));
        IItemList<IAEItemStack> list = (IItemList<IAEItemStack>) java.lang.reflect.Proxy.newProxyInstance(
                ChangeChecks.class.getClassLoader(), new Class[]{IItemList.class}, (proxy, method, args) -> {
                    assert method.getName().equals("spliterator") : method;
                    trace.add("capture");
                    return values.spliterator();
                });
        node.addNetworkItems(b, list);
        node.addNetworkItems(a, r);
        r.addNetworkItems(b, node);
        r.addNetworkItems(c, list);
        java.util.function.Predicate<IAEItemStack> filter = new java.util.function.Predicate<>() {
            int count;
            @Override public boolean test(IAEItemStack x) {
                trace.add("probe" + count);
                if (mode == 1) values.clear();
                if (mode == 2 && count == 2) throw new IllegalArgumentException("filter");
                if (mode == 3 && count == 0) node.addFilter(item -> false);
                return (++count & 1) == 0;
            }
            @Override public java.util.function.Predicate<IAEItemStack> and(
                    java.util.function.Predicate<? super IAEItemStack> ignored) { throw new AssertionError("and"); }
            @Override public java.util.function.Predicate<IAEItemStack> or(
                    java.util.function.Predicate<? super IAEItemStack> otherFilter) {
                trace.add("or");
                return java.util.function.Predicate.super.or(otherFilter);
            }
        };
        node.addFilter(filter);
        node.addFilter(item -> { trace.add("second"); return item == other; });
        r.addFilter(item -> { trace.add("outer"); return true; });
        IItemList<IAEItemStack> out = (IItemList<IAEItemStack>) java.lang.reflect.Proxy.newProxyInstance(
                ChangeChecks.class.getClassLoader(), new Class[]{IItemList.class}, (proxy, method, args) -> {
                    assert method.getName().equals("add") : method;
                    trace.add(args[0] == null ? "null" : args[0] == stack ? "first" : "second-stack");
                    if (mode == 4 && !trace.contains("mutation")) {
                        trace.add("mutation");
                        r.addNetworkItems(null, list);
                    }
                    return null;
                });
        try {
            if (fast) r.buildFinalItemList(out);
            else r.getItems().forEach(out::add);
        } catch (IllegalArgumentException | ConcurrentModificationException ex) {
            trace.add(ex.getClass().getName());
        }
        assert trace.contains("capture");
        return trace;
    }

    static void testDeepGraphs() {
        for (int i = 0; i < 5; i++) {
            List<String> control = oddGraph(false, i), candidate = oddGraph(true, i);
            assert control.equals(candidate) : control + " vs " + candidate;
        }
        var special = new NetworkItemList<IAEItemStack>(null, HashBasedItemList::new) {
            @Override public java.util.stream.Stream<IAEItemStack> getItems() {
                return java.util.stream.Stream.of(Checks.stack(1, 2, 3));
            }
        };
        assert special.buildFinalItemList().size() == 1;
        assert special instanceof GraphItems.Source;
        System.out.println("PASS foreign lists, aliases, nulls, eager reads, filter side effects, CME, subclass");
    }

    @SuppressWarnings("unchecked")
    static void foreignHead() throws ReflectiveOperationException {
        var field = appeng.util.item.ItemList.class.getDeclaredField("setRecords");
        field.setAccessible(true);
        for (int mode = 0; mode < 3; ++mode) {
            var list = new appeng.util.item.ItemList();
            var table = (Set<Object>) field.get(list);
            int[] visits = {0};
            int behavior = mode;
            Object record = java.lang.reflect.Proxy.newProxyInstance(ChangeChecks.class.getClassLoader(),
                    new Class[]{IAEItemStack.class}, (self, method, args) -> switch (method.getName()) {
                        case "hashCode" -> 7;
                        case "equals" -> self == args[0];
                        case "isMeaningful" -> {
                            ++visits[0];
                            if (behavior == 2) throw new IllegalArgumentException("foreign");
                            yield behavior == 1;
                        }
                        default -> throw new AssertionError(method);
                    });
            assert table.add(record);
            try {
                assert list.isEmpty() == (mode == 0);
                assert mode != 2;
            } catch (IllegalArgumentException e) {
                assert mode == 2 && "foreign".equals(e.getMessage());
            }
            assert visits[0] == 1 && list.size() == (mode == 0 ? 0 : 1);
        }
    }

    static void emptyLists() {
        for (int scenario = 0; scenario < 8; scenario++) {
            var rnd = new Random(9876 + scenario);
            var control = new appeng.util.item.UnmodifiedItemList((scenario & 1) != 0);
            var fast = new appeng.util.item.ItemList((scenario & 1) != 0);
            for (int i = 0; i < 3500; ++i) {
                int id = rnd.nextInt(160);
                AEItemStack item = Checks.stack(id, (scenario & 2) == 0 ? id * 12345677 : id % 4, i - 900);
                if (i % 3 != 0) item.reset();
                if (i % 13 == 0) item.setCraftable(true);
                if (i % 17 == 0) item.setCountRequestable(1);
                if (i % 29 == 0) item.setCountRequestableCrafts(123);
                if (i % 31 == 0) item.setStackSize(Long.MIN_VALUE);
                if (i % 41 == 0) item.setStackSize(-1);
                switch (rnd.nextInt(12)) {
                    case 0 -> { control.resetStatus(); fast.resetStatus(); }
                    case 1 -> { control.addCrafting(item); fast.addCrafting(item); }
                    case 2 -> { control.addRequestable(item); fast.addRequestable(item); }
                    case 3 -> { control.addStorage(item); fast.addStorage(item); }
                    default -> { control.add(item); fast.add(item); }
                }
                if ((scenario & 4) != 0 && i % 11 == 0) {
                    var a = control.findPrecise(item);
                    var b = fast.findPrecise(item);
                    if (a != null) { a.reset(); b.reset(); }
                }
                boolean before = control.isEmpty();
                assert fast.isEmpty() == before;
                assert fast.size() == control.size() : "missing or extra deletion";
                for (int k = 0; k < 160; ++k) {
                    var probe = Checks.stack(k, (scenario & 2) == 0 ? k * 12345677 : k % 4, 1);
                    Checks.same(control.findPrecise(probe), fast.findPrecise(probe));
                }
            }
        }
        assert new appeng.util.item.ItemList().isEmpty();
        System.out.println("PASS 28000 priority list probes including deletion, sorted records and mutations");
    }

    static void emptyBench() {
        var prior = new appeng.util.prioitylist.PrecisePriorityList[16];
        var next = new appeng.util.prioitylist.PrecisePriorityList[16];
        for (int i = 0; i < prior.length; ++i) {
            var a = new appeng.util.item.UnmodifiedItemList();
            var b = new appeng.util.item.ItemList();
            for (int j = 0; j < i; j++) {
                var x = Checks.stack(j, i * 7739203 + j, j + 1);
                a.add(x);
                b.add(x);
            }
            prior[i] = new appeng.util.prioitylist.PrecisePriorityList<>(a);
            next[i] = new appeng.util.prioitylist.PrecisePriorityList<>(b);
        }
        for (int i = 0; i < 6000000; i++) {
            sink = prior[i & 15].isEmpty();
            sink = next[i & 15].isEmpty();
        }
        for (int n : new int[]{0, 1, 8, 63, 256, 4096}) {
            var a = new appeng.util.prioitylist.PrecisePriorityList[64];
            var b = new appeng.util.prioitylist.PrecisePriorityList[64];
            var rng = new Random(845);
            for (int i = 0; i < 64; i++) {
                var old = new appeng.util.item.UnmodifiedItemList();
                var list = new appeng.util.item.ItemList();
                for (int k = 0; k < n; ++k) {
                    var item = Checks.stack(k, rng.nextInt(), 1);
                    old.add(item);
                    list.add(item);
                }
                a[i] = new appeng.util.prioitylist.PrecisePriorityList<>(old);
                b[i] = new appeng.util.prioitylist.PrecisePriorityList<>(list);
            }
            for (int k = 0; k < 1000000 / Math.max(n, 1); ++k) {
                sink = a[k & 63].isEmpty();
                sink = b[k & 63].isEmpty();
            }
            int[] cursor = {0, 0};
            bench("empty-" + n, 64 * Math.max(1, 16384 / Math.max(n, 4)),
                    () -> a[cursor[0]++ & 63].isEmpty(), () -> b[cursor[1]++ & 63].isEmpty());
        }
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

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("groups")) {
            assert PatternGroup.SMALL;
            patterns();
            shared();
            return;
        }
        foreignHead();
        patterns();
        shared();
        network();
        graphs();
        testDeepGraphs();
        emptyLists();
        if (args.length == 0) return;
        emptyBench();
        graphBench();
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
