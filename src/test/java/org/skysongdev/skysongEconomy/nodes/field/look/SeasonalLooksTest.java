package org.skysongdev.skysongEconomy.nodes.field.look;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.calendar.CalendarDay;
import org.skysongdev.skysongEconomy.calendar.CalendarNames;
import org.skysongdev.skysongEconomy.calendar.CalendarNamesTest;
import org.skysongdev.skysongEconomy.nodes.modifiers.CalendarWindow;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.skysongdev.skysongEconomy.calendar.FixedCalendar.dayOf;

/** Wheat that looks dead in Vinse'er and festive during the festival days. */
class SeasonalLooksTest {
    private static final Optional<CalendarNames> NAMES = Optional.of(CalendarNamesTest.atmos());
    private static final CalendarWindow WINTER = new CalendarWindow(Set.of("vinse_er"), List.of(), false);
    private static final CalendarWindow FESTIVAL = new CalendarWindow(Set.of(), List.of(), true);

    private final Map<String, FieldLook> looks = new HashMap<>();
    private final FieldLook wheat = look("wheat", new FieldLook.Seasonal(FESTIVAL, "wheat-fair"),
            new FieldLook.Seasonal(WINTER, "wheat-winter"));

    private FieldLook look(String id, FieldLook.Seasonal... seasonal) {
        FieldLook look = new FieldLook(id, List.of(), List.of(), Fill.NONE, List.of(), List.of(seasonal));
        looks.put(id, look);
        return look;
    }

    private String showing(FieldLook look, CalendarDay today) {
        return SeasonalLooks.showing(look, Optional.of(today), NAMES, id -> Optional.ofNullable(looks.get(id))).id();
    }

    @Test
    void theSeasonalLookIsShownInItsSeasonAndTheLookItselfOtherwise() {
        look("wheat-winter");
        look("wheat-fair");

        assertEquals("wheat", showing(wheat, dayOf("dasyurus", 12)));
        assertEquals("wheat-winter", showing(wheat, dayOf("rana", 1)));
        assertEquals("wheat-winter", showing(wheat, dayOf("litoria", 45)));
        assertEquals("wheat", showing(wheat, dayOf("celestine", 1)));
    }

    @Test
    void theFirstEntryThatIsOnWins() {
        look("wheat-winter");
        look("wheat-fair");
        FieldLook both = look("both", new FieldLook.Seasonal(WINTER, "wheat-winter"),
                new FieldLook.Seasonal(new CalendarWindow(Set.of("vinse_er"), List.of(), true), "wheat-fair"));

        assertEquals("wheat-winter", showing(both, dayOf("rana", 20)));
    }

    @Test
    void anEntryWhoseLookIsNotLoadedIsPassedOver() {
        // wheat-winter.yml was deleted or is broken.
        assertEquals("wheat", showing(wheat, dayOf("rana", 1)));
    }

    @Test
    void aSeasonalLooksOwnSeasonsAreNotFollowed() {
        look("wheat-winter", new FieldLook.Seasonal(WINTER, "wheat-fair"));
        look("wheat-fair");

        assertEquals("wheat-winter", showing(wheat, dayOf("rana", 1)));
    }

    @Test
    void withoutACalendarTheLookItselfIsShown() {
        look("wheat-winter");

        assertEquals("wheat", SeasonalLooks.showing(wheat, Optional.empty(), Optional.empty(),
                id -> Optional.ofNullable(looks.get(id))).id());
    }
}
