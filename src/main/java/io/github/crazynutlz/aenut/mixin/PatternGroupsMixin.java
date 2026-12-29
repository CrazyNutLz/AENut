package io.github.crazynutlz.aenut.mixin;

import io.github.crazynutlz.aenut.PatternGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Function;

@Mixin(targets = "appeng.me.cache.CraftingGridCache", remap = false)
public abstract class PatternGroupsMixin {
    @ModifyArg(index = 1, method = "setPatternsFromCraftingMethods()V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"),
            require = 1, allow = 1, remap = false)
    private Function<?, ?> aenut$group(Function<?, ?> factory) {
        return PatternGroup.factory();
    }

    @Redirect(method = "setPatternsFromCraftingMethods()V",
            at = @At(value = "NEW", target = "(Ljava/util/Collection;)Ljava/util/ArrayList;"),
            require = 1, allow = 1, remap = false)
    private ArrayList<?> aenut$orderedCopy(Collection<?> group) {
        return PatternGroup.ordered(group);
    }
}
