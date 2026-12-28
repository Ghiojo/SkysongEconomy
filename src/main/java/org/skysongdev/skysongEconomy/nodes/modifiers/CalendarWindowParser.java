package org.skysongdev.skysongEconomy.nodes.modifiers;

import org.skysongdev.skysongEconomy.calendar.CalendarNames;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Reads a {@code when:} block, which says at which times of the IC year something is on. Calendar
 * modifiers and the seasonal looks of fields write it the same way:
 * <pre>{@code
 * when:                               # on when ANY of these holds today's IC date
 *   seasons: ["Vinse'er"]             # by name or id
 *   dates:
 *     - {from: "Rana 10", to: "Litoria 45"}
 *     - {day: "Celestine 1"}
 *   festival: true
 * }</pre>
 * Season and month names are matched against the installed SkysongCalendar.
 */
public final class CalendarWindowParser {
    private final CalendarNames calendar;

    /** @param calendar the installed SkysongCalendar's seasons and months */
    public CalendarWindowParser(CalendarNames calendar) {
        this.calendar = Objects.requireNonNull(calendar, "calendar");
    }

    /**
     * @param when the {@code when:} section
     * @throws ConfigException when it names no season, date or festival, or one the calendar doesn't have
     */
    public CalendarWindow parse(ConfigSection when) {
        Set<String> seasons = new LinkedHashSet<>();
        for (String written : when.strings("seasons")) {
            seasons.add(calendar.season(written).orElseThrow(() -> when.error("seasons",
                    "has no season '" + written.strip() + "'; the seasons are " + calendar.seasonList())).id());
        }
        List<CalendarWindow.DateRange> dates = new ArrayList<>();
        for (ConfigSection range : when.sections("dates")) {
            dates.add(range(range));
        }
        boolean festival = when.bool("festival", false);
        if (seasons.isEmpty() && dates.isEmpty() && !festival) {
            throw when.error("seasons", "dates or festival must say when it is on");
        }
        return new CalendarWindow(seasons, dates, festival);
    }

    private CalendarWindow.DateRange range(ConfigSection range) {
        if (range.contains("day")) {
            int day = dayOfYear(range, "day");
            return new CalendarWindow.DateRange(day, day);
        }
        if (!range.contains("from") || !range.contains("to")) {
            throw range.error("from", "and to are both needed, like {from: \"Rana 10\", to: \"Litoria 45\"},"
                    + " or day for one day, like {day: \"Celestine 1\"}");
        }
        return new CalendarWindow.DateRange(dayOfYear(range, "from"), dayOfYear(range, "to"));
    }

    private int dayOfYear(ConfigSection range, String key) {
        try {
            CalendarNames.MonthDay day = calendar.monthDay(range.requireString(key));
            return calendar.dayOfYear(day.month(), day.day());
        } catch (IllegalArgumentException e) {
            throw range.error(key, e.getMessage());
        }
    }
}
