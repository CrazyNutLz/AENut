package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import io.github.crazynutlz.aenut.GraphItems;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Mixin(targets = "appeng.util.item.NetworkItemList", remap = false)
public abstract class NetworkGraphMixin implements GraphItems.Source {
    @Shadow @Final private Map<?, IItemList<?>> networkItemLists;
    @Shadow abstract Predicate<IAEStack<?>> buildFilter();

    @Override public final Stream<IAEStack<?>> aenut$walk(GraphItems scan, Set<Object> path,
            Predicate<IAEStack<?>> outer) {
        // As in AE, construct the entry stream before invoking buildFilter.
        return scan.walk(networkItemLists.entrySet().stream(), buildFilter(), path, outer);
    }
}
