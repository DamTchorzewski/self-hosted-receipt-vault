package pl.damreboot.ownledger.warranties.internal;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Where a coverage period stands on a given day. Pure. */
final class Periods {

    /** A coverage ending within this many days is "ending soon" (DESIGN.md: highlighted, with an icon). */
    static final int SOON_DAYS = 30;

    enum State {
        /** Starts later. */
        UPCOMING,
        ACTIVE,
        /** Ends within {@link #SOON_DAYS} days, today included. */
        ENDING,
        EXPIRED
    }

    /**
     * @param daysLeft days from today to the last covered day: 0 on that day, negative once it is over
     * @param progress the share of the period gone, from 0 to 1
     */
    record Standing(State state, long daysLeft, double progress) {}

    private Periods() {}

    static Standing on(LocalDate startsOn, LocalDate endsOn, LocalDate today) {
        var daysLeft = ChronoUnit.DAYS.between(today, endsOn);
        var total = ChronoUnit.DAYS.between(startsOn, endsOn);
        var gone = ChronoUnit.DAYS.between(startsOn, today);
        var progress = total <= 0 ? (today.isBefore(startsOn) ? 0 : 1) : Math.clamp((double) gone / total, 0.0, 1.0);
        State state;
        if (today.isBefore(startsOn)) {
            state = State.UPCOMING;
        } else if (daysLeft < 0) {
            state = State.EXPIRED;
        } else if (daysLeft <= SOON_DAYS) {
            state = State.ENDING;
        } else {
            state = State.ACTIVE;
        }
        return new Standing(state, daysLeft, progress);
    }
}
