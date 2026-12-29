package io.github.crazynutlz.aenut.mixin;

import com.google.common.collect.ImmutableList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.Collection;

/** Same mutable medium lists and immutable snapshots. No reuse across
 * providers, networks, callbacks, or successive rebuilds. */
@Mixin(targets = "appeng.me.cache.CraftingGridCache", remap = false)
public abstract class RebuildListsMixin {
    @Redirect(method = "setPatternsFromCraftingMethods()V",
            at = @At(value = "INVOKE", target =
                    "Lcom/google/common/collect/ImmutableList;copyOf(Ljava/util/Collection;)Lcom/google/common/collect/ImmutableList;"),
            require = 1, allow = 1, remap = false)
    private ImmutableList<?> aenut$freeze(Collection<?> patterns) {
        // The sorter has already run, including every priority callback.
        // Avoid Collection.toArray() only on AE's private singleton copy.
        if (patterns.getClass() == ArrayList.class && patterns.size() == 1) {
            return ImmutableList.of(((ArrayList<?>) patterns).get(0));
        }
        return ImmutableList.copyOf(patterns);
    }
}
