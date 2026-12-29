package io.github.crazynutlz.aenut;

import appeng.api.storage.IMENetworkInventory;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.util.inv.ItemListIgnoreCrafting;
import appeng.util.item.*;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Stream;

public final class Checks {
    static AEItemStack stack(int k, int hash, int amount) {
        AEItemStack s = new AEItemStack(k, hash);
        s.setStackSize(amount);
        s.setCountRequestable(k & 7);
        s.setCountRequestableCrafts(k % 3);
        s.setCraftable(k % 11 == 0);
        s.setUsedPercent((k % 9) / 23f);
        return s;
    }

    static void gate(String[] args) throws Exception {
        String ae = Compatibility.digest(new File(args[0]));
        String uni = Compatibility.digest(new File(args[1]));
        String fast = Compatibility.digest(new File(args[2]));
        Properties properties = new Properties();
        assert Compatibility.select(true, ae, uni, fast, properties).size() == 11;
        var noNetwork = new Properties();
        noNetwork.setProperty("aenut.network", "false");
        assert Compatibility.select(true, ae, uni, fast, noNetwork).size() == 9;
        assert Compatibility.select(false, ae, uni, fast, properties).isEmpty();
        assert Compatibility.select(true, ae + "0", uni, fast, properties).isEmpty();
        assert Compatibility.select(true, ae, uni.substring(1), fast, properties).isEmpty();
        assert Compatibility.select(true, ae, uni, "", properties).isEmpty();
        var config = Files.createTempDirectory(java.nio.file.Path.of("."), "markers");
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(null, properties)).isEmpty();
        Files.createFile(config.resolve("aenut-disable-priority-graph.flag"));
        var flatOnly = Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties));
        assert flatOnly.size() == 10 && !flatOnly.contains("PortFilterMixin") && flatOnly.contains("PortMixin");
        Files.createFile(config.resolve("aenut-disable-first.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties)).size() == 9;
        Files.createFile(config.resolve("aenut-disable-graph.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties)).size() == 8;
        Files.createFile(config.resolve("aenut-disable-owned.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties)).size() == 7;
        Files.createFile(config.resolve("aenut-disable-records.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties)).size() == 6;
        Files.createFile(config.resolve("aenut-disable-rebuild.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties)).size() == 5;
        Files.createFile(config.resolve("aenut-disable-port.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties))
                .equals(List.of("WrappedListMixin", "NetworkSnapshotMixin", "PatternGroupsMixin"));
        Files.createFile(config.resolve("aenut-disable-network.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties))
                .equals(List.of("PatternGroupsMixin"));
        Files.createFile(config.resolve("aenut-disable-patterns.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties))
                .isEmpty();
        Files.createFile(config.resolve("aenut-disable.flag"));
        assert Compatibility.select(true, ae, uni, fast, Compatibility.switches(config.toFile(), properties)).isEmpty();
    }

    static void same(IAEItemStack a, IAEItemStack b) {
        assert a == null ? b == null : a != b && a.equals(b) && a.getStackSize() == b.getStackSize()
                && a.isCraftable() == b.isCraftable()
                && a.getCountRequestable() == b.getCountRequestable()
                && a.getCountRequestableCrafts() == b.getCountRequestableCrafts()
                && Float.floatToIntBits(a.getUsedPercent()) == Float.floatToIntBits(b.getUsedPercent());
    }

    static void edit(IItemList<IAEItemStack> list, IAEItemStack item, int kind) {
        switch (kind) {
            case 0 -> list.addStorage(item);
            case 1 -> list.addRequestable(item);
            case 2 -> list.addCrafting(item);
            case 3 -> list.resetStatus();
            default -> list.add(item);
        }
    }

    static void records() throws Exception {
        var field = HashBasedItemList.class.getDeclaredField("records");
        field.setAccessible(true);
        assert field.get(new HashBasedItemList()) instanceof MergeRecords;
        var unique = new HashBasedItemList();
        var wrapper = new ItemListIgnoreCrafting<>(unique);
        for (int i = 0; i < 8192; ++i) unique.addCrafting(stack(i, i % 313, i));
        assert FlatPort.source(unique) != 0 && FlatPort.source(wrapper) == FlatPort.source(unique);
        unique.addRequestable(stack(16642, 1022, 1));
        assert FlatPort.source(unique) == 0 && FlatPort.source(wrapper) == 0;
        unique.resetStatus();
        unique.isEmpty();
        unique.add(stack(1, 4, 1));
        assert FlatPort.source(unique) == 0;
        var separate = new Properties();
        separate.setProperty("aenut.records", "false");
        assert !Compatibility.select(true, Compatibility.AE, Compatibility.UNI,
                Compatibility.FASTUTIL, separate).contains("OwnedRecordMixin");
        // A non-native occupant may have side effects on the second probe.
        // Exercise refusal without ever invoking foreign equality here.
        MergeRecords mixed = new MergeRecords();
        foreign(mixed);
        assert !mixed.merge(stack(1, 7, 1), true) && mixed.size() == 1;
        assert !mixed.merge(null, false);
        for (int seed = 0; seed < 8; ++seed) {
            var a = new ControlList();
            var b = new HashBasedItemList();
            var rng = new Random(seed);
            a.add(null); b.add(null);
            for (int round = 0; round < 10000; ++round) {
                int k = rng.nextInt(2900);
                AEItemStack input = stack(k, seed % 2 == 0 ? k % 17 : 374761393 * k, rng.nextInt());
                if (round % 61 == 0) input.setStackSize(Long.MAX_VALUE);
                int kind = rng.nextInt(96);
                edit(a, input, kind);
                edit(b, input, kind);
                assert b.findPrecise(input) != input;
                same(a.findPrecise(input), b.findPrecise(input));
                if (round < 64 || round % 101 == 0 || round == 9999) {
                    assert a.size() == b.size() && a.isEmpty() == b.isEmpty();
                    var i = a.iterator();
                    var j = b.iterator();
                    while (i.hasNext()) { assert j.hasNext(); same(i.next(), j.next()); }
                    assert !j.hasNext();
                }
            }
        }
        System.out.println("PASS 80000 record operations, collision chains, capacity changes, reset and iteration order");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void foreign(Set table) {
        table.add(new Object() {
            @Override public int hashCode() { return 7; }
            @Override public boolean equals(Object o) { throw new AssertionError("foreign equality"); }
        });
    }

    static Object rebuild(boolean candidate, AEItemStack[] input, boolean craft) {
        IItemList<IAEItemStack> dest = candidate ? new HashBasedItemList() : new ControlList();
        if (craft) for (var item : input) dest.addCrafting(item);
        else for (var item : input) dest.add(item);
        return dest;
    }

    static void costs() {
        for (int n : new int[]{128, 8192}) {
            for (int fanIn : new int[]{1, 8}) {
                var input = new AEItemStack[n];
                var random = new Random(53L);
                int[] hashes = random.ints(n / fanIn).toArray();
                for (int i = 0; i < n; ++i) input[i] = stack(i % hashes.length, hashes[i % hashes.length], i + 1);
                for (boolean craft : new boolean[]{false, true}) {
                    ChangeChecks.bench("records-" + n + "-" + fanIn + "-" + craft, 131072 / n,
                            () -> rebuild(false, input, craft), () -> rebuild(true, input, craft));
                }
            }
        }
    }

    static PrioritizedNetworkItemList<IAEItemStack> view() {
        return new PrioritizedNetworkItemList<>((IMENetworkInventory<IAEItemStack>) null);
    }

    static Stream<?> flat(PrioritizedNetworkItemList<?> list) {
        return ((FlatPort.View) list).aenut$ascending(null);
    }

    // MeaningfulItemIterator.hasNext removes empty records and can move
    // keys. Build two independent inputs and name each original reference.
    static final class Graph {
        final PrioritizedNetworkItemList<IAEItemStack> list = view();
        final IdentityHashMap<Object, Integer> names = new IdentityHashMap<>();
        final List<HashBasedItemList> leaves = new ArrayList<>();
        Graph(int seed) {
            Random random = new Random(seed);
            int[] keys = {Integer.MAX_VALUE, 30, -4096, 0, 10, -10, Integer.MIN_VALUE};
            var shared = new HashBasedItemList();
            for (int i = 0; i <= seed % 7; i++) {
                HashBasedItemList bucket = i == 1 || i == 4 ? shared : new HashBasedItemList();
                leaves.add(bucket);
                for (int j = 0; j < 130; j++) {
                    int k = random.nextInt(255);
                    var item = stack(k, k % 29, random.nextInt(90));
                    bucket.add(item);
                    names.putIfAbsent(bucket.findPrecise(item), names.size());
                }
                list.addNetworkItems(null, keys[i], (i & 1) == 0 ? new ItemListIgnoreCrafting<>(bucket) : bucket);
            }
        }

        List<Integer> ids(boolean fast, boolean distinct) {
            Stream<?> items = fast ? flat(list) : list.getItems(true);
            return (distinct ? items.distinct() : items).map(v -> Objects.requireNonNull(names.get(v))).toList();
        }
    }

    static void order() {
        var empty = view();
        assert flat(empty) == null;
        var nested = view();
        nested.addNetworkItems(null, -1, new HashBasedItemList());
        nested.addNetworkItems(null, 2, view());
        assert flat(nested) == null;
        var wrapped = view();
        wrapped.addNetworkItems(null, 0, new ItemListIgnoreCrafting<>(view()));
        assert flat(wrapped) == null;
        var foreign = view();
        @SuppressWarnings("unchecked")
        IItemList<IAEItemStack> unknown = (IItemList<IAEItemStack>) java.lang.reflect.Proxy.newProxyInstance(
                Checks.class.getClassLoader(), new Class[]{IItemList.class},
                (proxy, method, args) -> { throw new AssertionError("foreign list queried"); });
        foreign.addNetworkItems(null, 0, new ItemListIgnoreCrafting<>(unknown));
        assert flat(foreign) == null;
        for (int seed = 0; seed < 250; seed++) {
            Graph a = new Graph(seed), b = new Graph(seed);
            assert a.ids(false, false).equals(b.ids(true, false)) : seed;
            assert a.ids(false, true).equals(b.ids(true, true)) : seed;
            for (int i = 0; i < a.leaves.size(); i++)
                assert a.leaves.get(i).size() == b.leaves.get(i).size();
        }
        // A non-native producer may legally return another bucket's
        // native stack reference from copy(). Simulate that exact insertion.
        try {
            var put = HashBasedItemList.class.getDeclaredMethod("putItemRecord", IAEItemStack.class);
            put.setAccessible(true);
            var a = new HashBasedItemList();
            var b = new HashBasedItemList();
            var one = stack(2, 7, 628);
            a.add(one);
            put.invoke(b, a.findPrecise(one));
            assert FlatPort.source(a) != 0 && FlatPort.source(b) == 0;
            var alias = view();
            alias.addNetworkItems(null, -8, a);
            alias.addNetworkItems(null, 19, new ItemListIgnoreCrafting<>(b));
            Object[] expected = alias.getItems(true).toArray();
            Object[] got = flat(alias).toArray();
            assert expected.length == 1 && got.length == 1 && got[0] == expected[0];
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        System.out.println("PASS 250 ordered snapshots, aliases, negative priorities, identity vs value and nested fallback");
    }

    public static void main(String[] args) throws Exception {
        gate(args);
        records();
        if (args.length > 3) costs();
        order();
    }
}
