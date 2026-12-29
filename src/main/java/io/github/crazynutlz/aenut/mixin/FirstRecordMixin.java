package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Iterator;
import java.util.NavigableSet;

/** ItemList.isEmpty asks hasNext on a snapshot. The unsorted snapshot
 * uses AbstractCollection.toArray in the reviewed fastutil release.
 * Peek in that exact order. If any deletion or foreign call could be
 * needed, let the original snapshot iterator handle all of it. */
@Mixin(targets = "appeng.util.item.ItemList", remap = false)
public abstract class FirstRecordMixin {
    @Shadow private NavigableSet<IAEItemStack> records;
    @Shadow @Final private ObjectOpenHashSet<IAEItemStack> setRecords;

    @WrapMethod(method = "isEmpty()Z", require = 1, allow = 1, remap = false)
    private boolean aenut$peek(Operation<Boolean> original) {
        if (records == null && setRecords.getClass() == ObjectOpenHashSet.class) {
            Iterator<IAEItemStack> entries = setRecords.iterator();
            if (!entries.hasNext()) return true;
            IAEItemStack head = entries.next();
            if (head != null && head.getClass() == AEItemStack.class && head.isMeaningful()) {
                return false;
            }
        }
        return original.call();
    }
}
