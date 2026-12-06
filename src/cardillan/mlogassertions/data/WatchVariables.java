package cardillan.mlogassertions.data;

import arc.struct.OrderedSet;
import cardillan.mlogassertions.auxiliary.AuxiliaryData;
import mindustry.logic.Senseable;

/**
 * Variables of an entity that were added to the Watch window.
 *
 * <p>Watched variables are stored as {@link VariableValues#variableKey(int) variable keys}, not as view
 * indices, so they remain attached to the same variable when the view is sorted, filtered, or
 * switched between the live data and a snapshot. The insertion order is kept so that the Watch window
 * can list the variables in the order the user added them.</p>
 */
public class WatchVariables implements AuxiliaryData {
    private static int counter = 0;

    /** Marked variable keys, in the order they were marked. */
    public final OrderedSet<String> keys = new OrderedSet<>();
    public final int index = ++counter;

    public WatchVariables(Senseable object) {
    }

    public boolean isMarked(String key) {
        return keys.contains(key);
    }

    /**
     * Marks or unmarks the variable with the given key.
     *
     * @return {@code true} if the variable is marked after this call, {@code false} if it was
     * unmarked.
     */
    public boolean toggle(String key) {
        if (keys.remove(key)) return false;
        keys.add(key);
        return true;
    }

    public void clear() {
        keys.clear();
    }

    @Override
    public AuxiliaryData reset(Senseable object) {
        // A recompiled processor usually keeps most of its variable names. Keep the marks so
        // those variables stay marked; unmatched keys are simply ignored by the view.
        return this;
    }
}
