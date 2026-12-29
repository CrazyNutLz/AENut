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
 * Unknown patterns never take the deferred first insertion. */
public final class PatternGroup extends AbstractSet<Object> {
    private Object first;
    private LinkedHashSet<Object> many;

    private PatternGroup() {}

    public static Function<Object, Set<Object>> factory() {
        return ignored -> new PatternGroup();
    }

    @Override public boolean add(Object pattern) {
        if (many == null) {
            if (first == null && pattern != null && (pattern.getClass() == PatternHelper.class
                    || pattern.getClass() == UltimatePatternHelper.class)) {
                pattern.hashCode(); // keep the original failure point for an invalid native pattern
                first = pattern;
                return true;
            }
            // Rehash only the immutable native first key, then run the
            // original set code for duplicate, conflicting and foreign keys.
            many = new LinkedHashSet<>();
            if (first != null) many.add(first);
            first = null;
        }
        return many.add(pattern);
    }

    @Override public int size() {
        return many != null ? many.size() : first == null ? 0 : 1;
    }

    @Override public Iterator<Object> iterator() {
        return many != null ? many.iterator() : first == null
                ? Collections.emptyIterator() : Collections.singleton(first).iterator();
    }

    public static ArrayList<?> ordered(Collection<?> source) {
        if (source instanceof PatternGroup) {
            PatternGroup group = (PatternGroup) source;
            if (group.many != null) return new ArrayList<>(group.many);
            ArrayList<Object> result = new ArrayList<>(1);
            if (group.first != null) result.add(group.first);
            return result;
        }
        return new ArrayList<>(source);
    }
}
