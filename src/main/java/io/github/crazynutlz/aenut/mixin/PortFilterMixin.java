package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IAEStack;
import io.github.crazynutlz.aenut.PriorityGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.function.Predicate;

@Mixin(targets = "appeng.util.item.NetworkItemList", remap = false)
public abstract class PortFilterMixin implements PriorityGraph.Filter {
    @Shadow abstract Predicate<IAEStack<?>> buildFilter();

    @Override public final Predicate<IAEStack<?>> aenut$priorityFilter() {
        return buildFilter();
    }
}
