package com.heroweight.records.analysis;

import com.heroweight.platform.ApiException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;

/** Some days in a row, the first and the last one included. The days are the player's own. */
public record Period(LocalDate from, LocalDate to) {

    /** Any training there is lies between these, and neither is near what a date can hold. */
    private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

    private static final LocalDate LATEST = LocalDate.of(2200, 1, 1);

    /** The days the caller asked about. Throws {@code period_invalid} for days that make no period. */
    public static Period asked(LocalDate from, LocalDate to, int longestDays) {
        if (from.isBefore(EARLIEST) || to.isAfter(LATEST)) {
            throw invalid("That is not a period anybody trained in.");
        }
        if (to.isBefore(from)) {
            throw invalid("The last day of a period cannot be before its first.");
        }
        Period period = new Period(from, to);
        if (period.days() > longestDays) {
            throw invalid("A period can be %d days at most.".formatted(longestDays));
        }
        return period;
    }

    /** What a period is compared with: the other days that were asked for, or else as many days right before it. */
    public static Period baseline(Period period, LocalDate from, LocalDate to, int longestDays) {
        if (from == null && to == null) {
            return new Period(period.from.minusDays(period.days()), period.from.minusDays(1));
        }
        if (from == null || to == null) {
            throw invalid("The period to compare with needs both a first and a last day.");
        }
        return asked(from, to, longestDays);
    }

    /** So many days up to this one, which counts as one of them. */
    public static Period last(int days, LocalDate today) {
        return new Period(today.minusDays(days - 1L), today);
    }

    public int days() {
        return Math.toIntExact(ChronoUnit.DAYS.between(from, to) + 1);
    }

    public boolean contains(LocalDate day) {
        return !day.isBefore(from) && !day.isAfter(to);
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "period_invalid", detail);
    }
}
