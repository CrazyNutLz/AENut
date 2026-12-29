package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/**
 * Private to the pinned HashBasedItemList. Never save a slot, key or stack
 * between operations. The normal set still owns growth, deletion and traversal.
 */
public final class MergeRecords extends ObjectOpenHashSet<IAEItemStack> {
    private static final long serialVersionUID = 1L;

    public boolean merge(IAEItemStack input, boolean crafting) {
        if (input == null || input.getClass() != AEItemStack.class) return false;
        // fastutil stores Object[], not IAEItemStack[]. A foreign occupant
        // can have asymmetric or effectful equality. In that case replay the
        // normal get/copy/add, having touched only pure native keys so far.
        Object[] table = key;
        int slot = HashCommon.mix(input.hashCode()) & mask;
        for (;;) {
            Object record = table[slot];
            if (record == null) break;
            if (record.getClass() != AEItemStack.class) return false;
            if (input.equals(record)) {
                IAEItemStack found = (IAEItemStack) record;
                if (crafting) found.setCraftable(true);
                else found.add(input);
                return true;
            }
            slot = (slot + 1) & mask;
        }
        // In the reviewed AE build copy shares the definition; these flags
        // and the count are not part of the hash or equality. Nothing calls
        // out to an inventory or another mod between probe and insertion.
        IAEItemStack copy = input.copy();
        if (crafting) {
            copy.setStackSize(0L);
            copy.setCraftable(true);
        }
        if (size >= maxFill) {
            super.add(copy); // use the dependency's actual resize policy
        } else {
            table[slot] = copy;
            size++;
        }
        return true;
    }
}
