package io.github.crazynutlz.aenut;

import appeng.api.storage.IMENetworkInventory;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.HashBasedItemList;
import appeng.util.item.PrioritizedNetworkItemList;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Compare with AE's unmodified getItems(true). This checks encounter order
 * before the IO port's own value distinct as well as actual first use. */
public final class PriorityChecks {
    static Stream<?> stream(PrioritizedNetworkItemList<IAEItemStack> view, boolean fast) {
        if (!fast) return view.getItems(true);
        assert view instanceof PriorityGraph.Filter;
        return PriorityGraph.ascending((PriorityGraph.Branch) view, view.getNetwork());
    }

    static final class Case {
        final List<Integer> trace = new ArrayList<>();
        final IdentityHashMap<Object,Integer> ids = new IdentityHashMap<>();
        final PrioritizedNetworkItemList<IAEItemStack> top;
        final HashBasedItemList[] leaves = new HashBasedItemList[4];

        Case(int size, int seed, boolean record) {
            var root = ChangeChecks.networkKey(10);
            var a = ChangeChecks.networkKey(5);
            var b = ChangeChecks.networkKey(5);
            var c = ChangeChecks.networkKey(-1);
            var d = ChangeChecks.networkKey(2);
            var e = ChangeChecks.networkKey(32);
            top = new PrioritizedNetworkItemList<>(root);
            var left = new PrioritizedNetworkItemList<>(a);
            var right = new PrioritizedNetworkItemList<>(b);
            var deep = new PrioritizedNetworkItemList<>(c);
            var r = new Random(seed);
            for (int i=0; i<leaves.length; i++) {
                var leaf = leaves[i] = new HashBasedItemList();
                for (int k=0; k<size; ++k) {
                    var item = Checks.stack(k, (seed % 3 == 2 ? k%71 : k*116513), k+1);
                    leaf.add(item);
                    var actual = leaf.findPrecise(item);
                    ids.put(actual, 10*k+i);
                    if (record && r.nextInt(9)==0) actual.reset();
                }
            }
            int priority = seed % 2 == 1 ? Integer.MIN_VALUE : -4;
            top.addNetworkItems(a, priority, left);
            top.addNetworkItems(b, priority, right);
            top.addNetworkItems(root, priority, leaves[1]);
            top.addNetworkItems(root, Integer.MAX_VALUE, leaves[0]);
            top.addNetworkItems(d, priority, leaves[3]);
            top.addNetworkItems(e, -1, leaves[0]);
            left.addNetworkItems(a, 0, leaves[1]);
            left.addNetworkItems(c, 0, deep);
            right.addNetworkItems(c, 0, deep);
            right.addNetworkItems(b, Integer.MIN_VALUE, leaves[3]);
            right.addNetworkItems(b, Integer.MAX_VALUE, leaves[0]);
            deep.addNetworkItems(c, r.nextInt(), leaves[3]);
            deep.addNetworkItems(c, seed, leaves[1]);
            deep.addNetworkItems(root, -50, leaves[2]);
            deep.addNetworkItems(root, -20, top); // cycle discards a previously snapshotted leaf
            deep.addNetworkItems(d, 1, leaves[3]);
            deep.addNetworkItems(e, 0, leaves[2]);
            deep.addNetworkItems(null, 20, leaves[2]);
            top.addFilter(item -> { throw new AssertionError("root filter invoked"); });
            for (var node : List.of(left,right,deep)) {
                int index = node==left?1:node==right?2:3;
                if (record) {
                    node.addFilter(item -> {
                        trace.add(-100*index);
                        trace.add(ids.get(item));
                        return (ids.get(item) + index + seed)%5<2;
                    });
                    node.addFilter(item -> { trace.add(-index); return (ids.get(item)^index)%3==1; });
                } else node.addFilter(item -> item.getStackSize()%5!=index);
            }
        }

        List<Integer> probe(boolean fast, int mode) {
            var items = stream(top,fast);
            trace.add(-500);
            if (mode != 0) items = items.distinct();
            if (mode == 3) {
                items.forEach(x -> trace.add(ids.get(x)));
                return trace;
            }
            if (mode == 4) {
                for (var x : items.toArray()) trace.add(ids.get(x));
                return trace;
            }
            var it = items.iterator();
            trace.add(-501);
            if (it.hasNext()) {
                trace.add(-502);
                trace.add(ids.get(it.next()));
                if (mode != 2)
                    while (it.hasNext()) trace.add(ids.get(it.next()));
            }
            trace.add(-503);
            for (var leaf : leaves) trace.add(leaf.size());
            return trace;
        }

        Object read(boolean fast) {
            var it = stream(top,fast).distinct().iterator();
            long checksum = 0;
            while (it.hasNext()) checksum = 31*checksum + ((IAEItemStack)it.next()).getStackSize();
            return checksum;
        }
    }

    @SuppressWarnings("unchecked")
    static List<String> odd(int mode, boolean fast) {
        var trace = new ArrayList<String>();
        var root = ChangeChecks.networkKey(1);
        var key = ChangeChecks.networkKey(4);
        var next = ChangeChecks.networkKey(5);
        var top = new PrioritizedNetworkItemList<IAEItemStack>(root);
        var nested = new PrioritizedNetworkItemList<IAEItemStack>(key);
        var duplicate = new PrioritizedNetworkItemList<>(nested);
        var a = Checks.stack(1,1,1);
        var b = Checks.stack(2,2,2);
        Consumer<IAEItemStack>[] capture = new Consumer[1];
        IItemList<IAEItemStack> leaf = (IItemList<IAEItemStack>) Proxy.newProxyInstance(
                PriorityChecks.class.getClassLoader(), new Class[]{IItemList.class}, (p,m,args) -> {
                    if (!m.getName().equals("forEach")) throw new AssertionError(m.getName());
                    trace.add("read");
                    var c = (Consumer<IAEItemStack>) args[0];
                    capture[0] = c;
                    c.accept(a);
                    if (mode==2) throw new IllegalStateException("read");
                    c.accept(b);
                    c.accept(a);
                    if (mode==7) c.accept(null);
                    return null;
                });
        top.addNetworkItems(key, 3, nested);
        top.addNetworkItems(next, 3, leaf);
        nested.addNetworkItems(key, -1, leaf);
        nested.addNetworkItems(key, 1, leaf);
        nested.addNetworkItems(root, 3, top);
        if (mode != 3) {
            nested.addFilter(new Predicate<IAEItemStack>() {
                public boolean test(IAEItemStack x) {
                    trace.add("f:"+(x==a?"a":"b"));
                    if (mode==1 && x==a) throw new IllegalArgumentException("test");
                    if (mode==4) top.addNetworkItems(ChangeChecks.networkKey(13),0,leaf);
                    if (mode==5 && x==a) capture[0].accept(a);
                    if (mode==6) duplicate.addNetworkItems(ChangeChecks.networkKey(4),1,leaf);
                    return x!=a;
                }
                @Override public Predicate<IAEItemStack> or(Predicate<? super IAEItemStack> other) {
                    trace.add("or");
                    if (mode==8) throw new IllegalArgumentException("build");
                    return Predicate.super.or(other);
                }
            });
            nested.addFilter(x -> { trace.add("g"); return true; });
        }
        try {
            var it = stream(top,fast).distinct().iterator();
            trace.add("start");
            while (it.hasNext()) {
                Object n = it.next();
                trace.add(n==a ? "a" : n==b ? "b" : "null");
            }
        } catch (RuntimeException ex) { trace.add(ex.getClass().getName()); }
        return trace;
    }


    @SuppressWarnings("unchecked")
    static IMENetworkInventory<IAEItemStack> equalKey(int code) {
        var iface = IMENetworkInventory.class;
        return (IMENetworkInventory<IAEItemStack>) Proxy.newProxyInstance(
                PriorityChecks.class.getClassLoader(), new Class[]{iface}, (p,m,args) -> switch (m.getName()) {
                    case "hashCode" -> code;
                    case "equals" -> args[0] != null && args[0].hashCode() == code;
                    default -> throw new AssertionError(m.getName());
                });
    }

    static void equalNetworks() {
        var root = equalKey(0);
        var a = equalKey(1);
        var b = equalKey(2);
        var top = new PrioritizedNetworkItemList<>(root);
        var left = new PrioritizedNetworkItemList<>(a);
        var right = new PrioritizedNetworkItemList<>(b);
        left.addFilter(x -> true);
        right.addFilter(x -> true);
        var records = new HashBasedItemList();
        for (int i=0; i<12; i++) records.add(Checks.stack(i,i,1));
        top.addNetworkItems(a,1,left);
        top.addNetworkItems(b,2,right);
        // The back edge is equal to the root but has a distinct reference.
        left.addNetworkItems(equalKey(0),0,top);
        // These two equal keys in sibling maps must both survive the
        // network+item identity distinct, not the final item distinct.
        left.addNetworkItems(equalKey(3),0,records);
        right.addNetworkItems(equalKey(3),0,records);
        Object[] expected = stream(top,false).toArray();
        Object[] actual = stream(top,true).toArray();
        assert actual.length == 24 && expected.length == actual.length;
        for (int i=0; i<expected.length; i++) assert actual[i] == expected[i];
        assert stream(top,true).distinct().count()==12;
        assert stream(top,false).distinct().count()==12;
        assert ((PriorityGraph.Branch)top).aenut$hasPeers(root);
        var localOnly = new PrioritizedNetworkItemList<>(root);
        assert !((PriorityGraph.Branch)localOnly).aenut$hasPeers(root);
        localOnly.addNetworkItems(root,1,records);
        assert !((PriorityGraph.Branch)localOnly).aenut$hasPeers(root);
        var singleLink = new PrioritizedNetworkItemList<>(root);
        singleLink.addNetworkItems(b,1,right);
        assert ((PriorityGraph.Branch)singleLink).aenut$hasPeers(root);
    }

    static void verify() {
        equalNetworks();
        for (int i=0; i<80; ++i) {
            for(int mode=0;mode<5;++mode) {
                var a = new Case(i*31%101,i,true).probe(false,mode);
                var b = new Case(i*31%101,i,true).probe(true,mode);
                assert a.equals(b) : i+" mode="+mode+" "+a.subList(0,Math.min(a.size(),30))+" "+b.subList(0,Math.min(b.size(),30));
            }
        }
        for (int i=0; i<9; ++i) {
            var a = odd(i,false);
            var b = odd(i,true);
            assert a.equals(b) : i+" "+a+" "+b;
        }
        System.out.println("PASS 400 priority paths, equal networks and 9 callback traces, shared leaves, ties, null, cycles, deletion, re-entry and exceptions");
    }

    public static void main(String[] args) {
        verify();
        if (args.length==0) return;
        for (int size : new int[]{1,64,0,8,256}) {
            Case warm = new Case(size,3,false);
            for (int n=0; n<1000; n++) { warm.read(false); warm.read(true); }
        }
        for (int count : new int[]{0,1,8,64,512,2048,8192}) {
            Case c = new Case(count,3,false);
            assert c.read(false).equals(c.read(true));
            int loops = Math.min(160,Math.max(1,8192/(count+1)));
            for(int i=0;i<loops*5;i++){ c.read(false); c.read(true); }
            ChangeChecks.bench("priority-"+count,loops,()->c.read(false),()->c.read(true));
        }
    }
}
