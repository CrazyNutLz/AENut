package appeng.helpers;

import appeng.api.storage.data.IAEStack;
import io.github.crazynutlz.aenut.ChangeChecks;

/** Offline fixture, not an encoded pattern implementation. */
public final class PatternHelper extends ChangeChecks.Pattern {
    private final int key;

    public PatternHelper(int id, int hash, int priority, boolean inputOnly, IAEStack<?>... items) {
        super(id, hash, priority, inputOnly, items);
        this.key = id;
    }

    @Override public boolean equals(Object other) {
        return other instanceof PatternHelper that && key == that.key;
    }
}
