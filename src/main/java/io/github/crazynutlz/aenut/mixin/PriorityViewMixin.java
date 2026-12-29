package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IItemList;
import io.github.crazynutlz.aenut.FlatPort;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;
import java.util.stream.Stream;

@Mixin(targets = "appeng.util.item.PrioritizedNetworkItemList", remap = false)
public abstract class PriorityViewMixin implements FlatPort.View {
    @Shadow @Final private Map<?,Map<Integer,IItemList>> prioritizedNetworkItemLists;

    @Override public Stream<?> aenut$ascending(Object network) {
        return FlatPort.ascending(prioritizedNetworkItemLists, network);
    }
}
