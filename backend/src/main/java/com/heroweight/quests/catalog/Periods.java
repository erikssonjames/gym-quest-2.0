package com.heroweight.quests.catalog;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * The days and weeks quests are played in. A period is named by its first day: a day by itself, a
 * week by its Monday. Whose calendar the days are from is the caller's business; here they are
 * only dates.
 */
public final class Periods {

    private Periods() {}

    /** The Monday of the week this day is in. */
    public static LocalDate weekOf(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** The period of this kind that the day is in. */
    public static LocalDate startOf(QuestKind kind, LocalDate day) {
        return kind == QuestKind.WEEKLY ? weekOf(day) : day;
    }

    /** The first day that is no longer part of the period. */
    public static LocalDate endOf(QuestKind kind, LocalDate start) {
        return kind == QuestKind.WEEKLY ? start.plusWeeks(1) : start.plusDays(1);
    }

    /** The period before this one. */
    public static LocalDate before(QuestKind kind, LocalDate start) {
        return kind == QuestKind.WEEKLY ? start.minusWeeks(1) : start.minusDays(1);
    }

    /** Whether the date is the first day of a period of this kind. */
    public static boolean isStart(QuestKind kind, LocalDate date) {
        return startOf(kind, date).equals(date);
    }
}
