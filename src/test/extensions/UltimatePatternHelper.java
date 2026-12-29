package appeng.helpers;

import io.github.crazynutlz.aenut.ChangeChecks;

/** Offline stand-in for a second helper with class-exact equality. */
public final class UltimatePatternHelper extends ChangeChecks.Pattern {
    private final int key;

    public UltimatePatternHelper(int id, int hash) {
        super(id, hash, id, false);
        this.key = id;
    }

    @Override public boolean equals(Object other) {
        return other instanceof UltimatePatternHelper that && key == that.key;
    }
}
