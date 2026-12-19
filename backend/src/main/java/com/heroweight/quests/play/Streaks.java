package com.heroweight.quests.play;

import com.heroweight.quests.catalog.Periods;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The streak: how many weeks in a row a player trained. A week runs from Monday to Sunday and
 * counts when it has enough training days. Weeks, not days, because training needs rest days and a
 * streak of days would punish taking them.
 */
public final class Streaks {

    private Streaks() {}

    /**
     * The streak as it stands on a day: the weeks in a row up to this one. The week that is still
     * running counts as soon as it has its days, and does not break the streak before it is over.
     *
     * @param days the days the player trained on
     * @param daysPerWeek how many of them a week needs
     */
    public static int current(Collection<LocalDate> days, int daysPerWeek, LocalDate today) {
        Set<LocalDate> weeks = countedWeeks(days, daysPerWeek);
        LocalDate week = Periods.weekOf(today);
        if (!weeks.contains(week)) {
            week = week.minusWeeks(1);
        }
        int streak = 0;
        while (weeks.contains(week)) {
            streak++;
            week = week.minusWeeks(1);
        }
        return streak;
    }

    /** The longest streak there ever was. */
    public static int longest(Collection<LocalDate> days, int daysPerWeek) {
        Set<LocalDate> weeks = countedWeeks(days, daysPerWeek);
        int longest = 0;
        for (LocalDate week : weeks) {
            if (weeks.contains(week.minusWeeks(1))) {
                // Not where a streak begins.
                continue;
            }
            int streak = 0;
            for (LocalDate next = week; weeks.contains(next); next = next.plusWeeks(1)) {
                streak++;
            }
            longest = Math.max(longest, streak);
        }
        return longest;
    }

    /** The Mondays of the weeks that had enough training days. */
    private static Set<LocalDate> countedWeeks(Collection<LocalDate> days, int daysPerWeek) {
        Map<LocalDate, Long> daysInWeek =
                new HashSet<>(days).stream().collect(Collectors.groupingBy(Periods::weekOf, Collectors.counting()));
        return daysInWeek.entrySet().stream()
                .filter(week -> week.getValue() >= daysPerWeek)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }
}
