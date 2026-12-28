package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.calendar.CalendarDay;
import org.skysongdev.skysongEconomy.calendar.CalendarNames;

import java.util.Optional;
import java.util.function.Function;

/** Picks the look a field shows today: the look itself, or one of its seasonal looks. */
public final class SeasonalLooks {
    private SeasonalLooks() {
    }

    /**
     * The first seasonal entry that is on today and whose look is loaded wins. The look itself is
     * shown when none is, when the look has no seasonal entries, and when there is no calendar.
     * A seasonal look is shown as it is: its own seasonal entries are not followed.
     *
     * @param look  the look the planted resource names
     * @param today today's IC day; empty without a calendar
     * @param names the calendar's seasons and months; empty without a calendar
     * @param looks the loaded looks, by id
     */
    public static FieldLook showing(FieldLook look, Optional<CalendarDay> today, Optional<CalendarNames> names,
                                    Function<String, Optional<FieldLook>> looks) {
        if (today.isEmpty() || names.isEmpty()) {
            return look;
        }
        for (FieldLook.Seasonal seasonal : look.seasonal()) {
            if (seasonal.when().contains(today.get(), names.get())) {
                Optional<FieldLook> other = looks.apply(seasonal.lookId());
                if (other.isPresent()) {
                    return other.get();
                }
            }
        }
        return look;
    }
}
