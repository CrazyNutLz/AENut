package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.HashBasedItemList;
import io.github.crazynutlz.aenut.FlatPort;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;

@Mixin(targets = "appeng.util.inv.ItemListIgnoreCrafting", remap = false)
public abstract class WrappedListMixin implements FlatPort.Wrapped, FlatPort.Owned {
    @Shadow @Final private IItemList<?> target;

    @Override public boolean aenut$copyNative(ArrayList<IAEStack> result, int length) {
        return aenut$isNativeList() && target instanceof FlatPort.Owned
                && ((FlatPort.Owned) target).aenut$copyNative(result, length);
    }

    @Override public int aenut$source() {
        return aenut$isNativeList() && target instanceof FlatPort.Owned
                ? ((FlatPort.Owned) target).aenut$source() : 0;
    }

    @Override public boolean aenut$isNativeList() {
        return target != null && target.getClass() == HashBasedItemList.class;
    }
}
