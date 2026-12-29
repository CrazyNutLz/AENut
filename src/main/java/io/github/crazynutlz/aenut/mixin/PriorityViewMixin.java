package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IItemList;
import io.github.crazynutlz.aenut.FlatPort;
import io.github.crazynutlz.aenut.PriorityGraph;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

@Mixin(targets = "appeng.util.item.PrioritizedNetworkItemList", remap = false)
public abstract class PriorityViewMixin implements FlatPort.View, PriorityGraph.Branch {
    @Shadow @Final private Map<?,Map<Integer,IItemList>> prioritizedNetworkItemLists;

    @Override public final boolean aenut$hasPeers(Object network) {
        Map<?, ?> map = prioritizedNetworkItemLists;
        return map != null && map.getClass() == java.util.HashMap.class && !map.isEmpty()
                && (map.size() > 1 || map.entrySet().iterator().next().getKey() != network);
    }

    @Override public final Stream<PriorityGraph.Row> aenut$groups(Set<Object> visited, PriorityGraph.Step prefix) {
        return PriorityGraph.expand(prioritizedNetworkItemLists, visited, prefix);
    }

    @Override public Stream<?> aenut$ascending(Object network) {
        return FlatPort.ascending(prioritizedNetworkItemLists, network);
    }
}
