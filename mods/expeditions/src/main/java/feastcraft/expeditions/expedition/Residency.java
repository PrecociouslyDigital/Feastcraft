package feastcraft.expeditions.expedition;

/**
 * The rules behind the invariant everything else relies on: nobody in the base has an active raid,
 * and a bound player outside it always has one.
 */
public final class Residency {
    public enum Correction { NONE, SEND_HOME, SEND_TO_DROP, END_RAID }

    private Residency() {
    }

    /** For a bound player, entering the base requires having no raid, and leaving it requires having one. */
    public static boolean mayTravel(boolean hasRaid, boolean fromBase, boolean toBase) {
        if (toBase && !fromBase) {
            return !hasRaid;
        }
        if (fromBase && !toBase) {
            return hasRaid;
        }
        return true;
    }

    /** What to do with a player who has just arrived somewhere. */
    public static Correction reconcile(boolean bound, boolean hasRaid, boolean inBase) {
        if (hasRaid && inBase) {
            return bound ? Correction.SEND_TO_DROP : Correction.END_RAID;
        }
        if (bound && !hasRaid && !inBase) {
            return Correction.SEND_HOME;
        }
        return Correction.NONE;
    }
}
