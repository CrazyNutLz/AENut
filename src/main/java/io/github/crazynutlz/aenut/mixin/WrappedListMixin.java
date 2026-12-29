package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IItemList;
import appeng.util.item.HashBasedItemList;
import io.github.crazynutlz.aenut.FlatPort;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "appeng.util.inv.ItemListIgnoreCrafting", remap = false)
public abstract class WrappedListMixin implements FlatPort.Wrapped {
    @Shadow @Final private IItemList<?> target;

    @Override public boolean aenut$isNativeList() {
        return target != null && target.getClass() == HashBasedItemList.class;
    }
}
