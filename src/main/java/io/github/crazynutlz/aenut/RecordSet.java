package io.github.crazynutlz.aenut;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/** Single probe for AE2's own immutable identity (the definition).
 * Use the same table, mixing, linear probing, initial capacity and growth
 * points. Changing iteration order can change the first item an IO port
 * transfers. Let fastutil itself grow the set. Never retain a probe index
 * across a call to a custom stack or another inventory.
 */
public final class RecordSet<K> extends ObjectOpenHashSet<K> {
    private static final long serialVersionUID = 1L;

    public boolean mergeNative(IAEItemStack incoming) {
        if (incoming == null || incoming.getClass() != AEItemStack.class) return false;
        Object[] table = key;
        int pos = HashCommon.mix(incoming.hashCode()) & mask;
        Object current;
        while ((current = table[pos]) != null) {
            if (current.getClass() != AEItemStack.class) return false;
            if (incoming.equals(current)) {
                ((AEItemStack) current).add(incoming);
                return true;
            }
            pos = (pos + 1) & mask;
        }
        if (size >= maxFill) return false;
        table[pos] = incoming.copy();
        ++size;
        return true;
    }
}
