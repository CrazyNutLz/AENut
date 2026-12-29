package io.github.crazynutlz.aenut;

import appeng.helpers.PatternHelper;
import appeng.helpers.UltimatePatternHelper;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

/** A rebuild-local output group. The two pinned AE helpers hash a private,
 * final AEItemStack whose definition hash does not depend on priority.
 * The equality checks compare only item identity, damage and shared tag
 * identity. Never do these extra comparisons on an external implementation. */
public final class PatternGroup extends AbstractSet<Object> {
    private Object first;
    private LinkedHashSet<Object> many;

    private PatternGroup() {}

    public static Function<Object, Set<Object>> factory() {
        return ignored -> new PatternGroup();
    }

    // Only the first native entry is deferred by default. This remains a
    // local set: the caller always sorts a new, independent ArrayList.
    static final boolean SMALL = Boolean.getBoolean("aenut.smallGroups");
    private Object[] tail;

    // Defer the hash table only for AE's two native, immutable keys.
    private static boolean nativeKey(Object value) {
        return value != null && (value.getClass() == PatternHelper.class
                || value.getClass() == UltimatePatternHelper.class);
    }

    private static boolean same(Object old, Object incoming, int hash) {
        return old == incoming || (hash == old.hashCode() && incoming.equals(old));
    }

    @Override public boolean add(Object pattern) {
        if (many != null) return many.add(pattern);
        if ((first == null || SMALL) && nativeKey(pattern)) {
            int hash = pattern.hashCode();
            if (first == null) {
                first = pattern;
                return true;
            }
            if (same(first, pattern, hash)) return false;
            if (tail == null) tail = new Object[7];
            for (int i = 0; i < tail.length; ++i) {
                Object old = tail[i];
                if (old == null) {
                    tail[i] = pattern;
                    return true;
                }
                if (same(old, pattern, hash)) return false;
            }
        }
        // Restore insertion order before the first foreign or overflow key.
        // Never call foreign equals/hashCode out of the ordinary set path.
        many = new LinkedHashSet<>();
        if (first != null) many.add(first);
        if (tail != null) {
            for (Object item : tail) {
                if (item == null) break;
                many.add(item);
            }
        }
        first = null;
        tail = null;
        return many.add(pattern);
    }

    @Override public int size() {
        if (many != null) return many.size();
        if (tail == null) return first == null ? 0 : 1;
        int n = 0;
        while (n < tail.length && tail[n] != null) n++;
        return n + 1;
    }

    @Override public Iterator<Object> iterator() {
        if (many != null) return many.iterator();
        if (tail != null) return Collections.unmodifiableList(ordered(this)).iterator();
        return first == null ? Collections.emptyIterator() : Collections.singleton(first).iterator();
    }

    public static ArrayList<Object> ordered(Collection<?> source) {
        if (source instanceof PatternGroup) {
            PatternGroup group = (PatternGroup) source;
            if (group.many != null) return new ArrayList<>(group.many);
            if (group.tail != null) {
                int n = group.size();
                ArrayList<Object> result = new ArrayList<>(n);
                result.add(group.first);
                for (int i = 0; i < n - 1; ++i) result.add(group.tail[i]);
                return result;
            }
            ArrayList<Object> result = new ArrayList<>(1);
            if (group.first != null) result.add(group.first);
            return result;
        }
        return new ArrayList<>(source);
    }
}
