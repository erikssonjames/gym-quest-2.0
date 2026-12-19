package com.heroweight.progression.simulator;

import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.Logging;
import com.heroweight.progression.rules.DayLimit;
import com.heroweight.progression.rules.LevelCurve;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.WorkoutScoring;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Skill;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Plays made-up players through a set of rules and prints where they stand as the months go by. It
 * answers the questions balancing asks before a number is fixed: how many levels does the first
 * workout give, when does a regular reach level 50, how long is the road to 99?
 *
 * <p>Run it with {@code ./gradlew simulateProgression}, which plays the rules the game ships with
 * ({@code src/test/resources/progression/rules.json}), or with {@code -Prules=a.json,b.json} to
 * compare candidates. It scores workouts with the same {@link WorkoutScoring} and {@link DayLimit}
 * the service uses.
 */
public final class BalanceSimulator {

    private static final int WEEKS = 6 * 52;

    /** After how many weeks a player's standing is printed. */
    private static final int[] CHECKPOINTS = {1, 4, 13, 26, 52, 104, 156, 208, 312};

    private static final String[] CHECKPOINT_NAMES = {
        "1 week", "1 month", "3 months", "6 months", "1 year", "2 years", "3 years", "4 years", "6 years"
    };

    /** One exercise of a made-up catalog: enough to tell sets of different exercises apart. */
    private record Move(UUID id, ExerciseKind kind, Skill skill) {

        static Move of(ExerciseKind kind, Skill skill) {
            return new Move(UUID.randomUUID(), kind, skill);
        }
    }

    /**
     * A kind of player: how often they train and what a session of theirs looks like.
     *
     * @param weeks how many days of a week they train
     * @param sessionsADay how many sessions a training day holds
     * @param logging how their workouts are logged
     * @param sessions the sets of the player's nth session
     */
    private record Persona(
            String name, String habit, Weeks weeks, int sessionsADay, Logging logging, Sessions sessions) {}

    private interface Weeks {
        int daysIn(int week, Random random);
    }

    private interface Sessions {
        List<AssessedSet> of(int nth, Random random);
    }

    private static final Map<Skill, List<Move>> MOVES = new EnumMap<>(Skill.class);

    static {
        for (Skill skill : Skill.values()) {
            List<Move> moves = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                moves.add(Move.of(skill == Skill.CORE && i < 2 ? ExerciseKind.HOLD : ExerciseKind.WEIGHTS, skill));
            }
            MOVES.put(skill, moves);
        }
    }

    private BalanceSimulator() {}

    public static void main(String[] args) throws IOException {
        for (String file : args) {
            Path path = Path.of(file);
            Rules rules = Rules.fromJson(Files.readString(path));
            System.out.println();
            System.out.println("=".repeat(100));
            System.out.println("Rules: " + path);
            System.out.println("=".repeat(100));
            printCurves(rules);
            System.out.printf(
                    "A day of workouts pays %,d XP at most.%n", DayLimit.cap(rules.day()));
            for (Persona persona : List.of(casual(), consistent(), obsessive(), twoADay(), grinder())) {
                play(rules, persona);
            }
        }
    }

    private static void printCurves(Rules rules) {
        LevelCurve overall = new LevelCurve(rules.overallCurve());
        LevelCurve skill = new LevelCurve(rules.skillCurve());
        System.out.println();
        System.out.printf("%-8s %16s %16s%n", "Level", "Overall XP", "Skill XP");
        for (int level : new int[] {2, 3, 5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 92, 99, 110, 120}) {
            System.out.printf("%-8d %,16d %,16d%n", level, overall.xpFor(level), skill.xpFor(level));
        }
        System.out.printf(
                "Level 92 is %.0f%% of the way to 99 in XP.%n", 100.0 * overall.xpFor(92) / overall.xpFor(99));
    }

    private static void play(Rules rules, Persona persona) {
        LevelCurve overallCurve = new LevelCurve(rules.overallCurve());
        LevelCurve skillCurve = new LevelCurve(rules.skillCurve());
        // The same seed for every set of rules, so candidates are compared on the same workouts.
        Random random = new Random(persona.name().hashCode());

        long total = 0;
        long limited = 0;
        Map<Skill, Long> bySkill = new EnumMap<>(Skill.class);
        int sessions = 0;
        long firstSession = 0;
        int weekOf99 = 0;
        int weekOfFirstSkill99 = 0;
        List<String> lines = new ArrayList<>();

        int checkpoint = 0;
        for (int week = 1; week <= WEEKS; week++) {
            int days = persona.weeks().daysIn(week, random);
            for (int day = 0; day < days; day++) {
                long earnedToday = 0;
                for (int i = 0; i < persona.sessionsADay(); i++) {
                    Map<Skill, Long> earned = WorkoutScoring.score(
                            rules.workout(), persona.logging(), persona.sessions().of(sessions, random));
                    long xp = earned.values().stream().mapToLong(Long::longValue).sum();
                    long paid = DayLimit.payable(rules.day(), earnedToday, xp);
                    earnedToday += xp;
                    for (Map.Entry<Skill, Long> skill : earned.entrySet()) {
                        bySkill.merge(skill.getKey(), Math.round((double) skill.getValue() * paid / xp), Long::sum);
                    }
                    total += paid;
                    limited += xp - paid;
                    if (sessions++ == 0) {
                        firstSession = total;
                    }
                }
            }
            if (weekOf99 == 0 && overallCurve.levelAt(total) >= 99) {
                weekOf99 = week;
            }
            if (weekOfFirstSkill99 == 0
                    && bySkill.values().stream().anyMatch(xp -> skillCurve.levelAt(xp) >= 99)) {
                weekOfFirstSkill99 = week;
            }
            if (checkpoint < CHECKPOINTS.length && week == CHECKPOINTS[checkpoint]) {
                StringBuilder skills = new StringBuilder();
                int totalLevel = 0;
                for (Skill skill : Skill.values()) {
                    int level = skillCurve.levelAt(bySkill.getOrDefault(skill, 0L));
                    totalLevel += level;
                    skills.append("%5d".formatted(level));
                }
                lines.add("%-9s %8d %,14d %8d   %-12s %s %7d"
                        .formatted(
                                CHECKPOINT_NAMES[checkpoint],
                                sessions,
                                total,
                                overallCurve.levelAt(total),
                                rules.rankAt(overallCurve.levelAt(total)).name(),
                                skills,
                                totalLevel));
                checkpoint++;
            }
        }

        System.out.println();
        System.out.printf("%s: %s%n", persona.name(), persona.habit());
        System.out.printf(
                "  %,d XP a session on average. The first session pays %,d XP and reaches level %d.%n",
                total / sessions, firstSession, overallCurve.levelAt(firstSession));
        System.out.printf(
                "  The day's limit took %.1f%% of what their workouts earned.%n", 100.0 * limited / (total + limited));
        System.out.printf(
                "  %-9s %8s %14s %8s   %-12s %5s%5s%5s%5s %7s%n",
                "After", "Sessions", "Total XP", "Level", "Rank", "Push", "Pull", "Legs", "Core", "Total");
        lines.forEach(line -> System.out.println("  " + line));
        System.out.printf("  Overall level 99: %s. First skill at 99: %s.%n", when(weekOf99), when(weekOfFirstSkill99));
    }

    private static String when(int week) {
        return week == 0 ? "not within 6 years" : "after %.1f years".formatted(week / 52.0);
    }

    // The personas. Their sessions are plain gym sessions: three to five sets of an exercise, six to
    // twelve reps, holds of half a minute to a minute. The first set of a session is a warm-up, well
    // below what the player usually lifts; the others are working sets.

    /** Twice a week when life allows, a short full-body session. */
    private static Persona casual() {
        return new Persona(
                "Casual",
                "2 sessions a week, 1 in 4 skipped, 12 sets of a full-body session",
                (week, random) -> (int) random.ints(2, 0, 4).filter(roll -> roll > 0).count(),
                1,
                Logging.LIVE,
                (nth, random) -> {
                    List<AssessedSet> sets = new ArrayList<>();
                    for (Skill skill : Skill.values()) {
                        add(sets, random, pick(skill, nth), 3);
                    }
                    return sets;
                });
    }

    /** Three or four sessions a week, push, pull and legs in turn, with some core work at the end. */
    private static Persona consistent() {
        return new Persona(
                "Consistent",
                "3-4 sessions a week, about 18 sets of push, pull or legs with some core",
                (week, random) -> week % 2 == 0 ? 4 : 3,
                1,
                Logging.LIVE,
                (nth, random) -> {
                    Skill focus = Skill.values()[nth % 3];
                    List<AssessedSet> sets = new ArrayList<>();
                    for (int exercise = 0; exercise < 4; exercise++) {
                        add(sets, random, MOVES.get(focus).get(exercise), exercise == 0 ? 4 : 3);
                    }
                    add(sets, random, pick(Skill.CORE, nth), 3);
                    if (nth % 2 == 0) {
                        add(sets, random, pick(Skill.CORE, nth + 1), 2);
                    }
                    return sets;
                });
    }

    /** Six days a week, long sessions with one lift done for many sets. */
    private static Persona obsessive() {
        return new Persona(
                "Obsessive",
                "6 sessions a week, about 32 sets, the main lift for 8",
                (week, random) -> 6,
                1,
                Logging.LIVE,
                BalanceSimulator::longSession);
    }

    /** Somebody who trains for a living: twice a day, six days a week. The honest edge of the day's limit. */
    private static Persona twoADay() {
        return new Persona(
                "Two-a-day",
                "6 days a week, two sessions a day of about 22 sets",
                (week, random) -> 6,
                2,
                Logging.LIVE,
                (nth, random) -> {
                    Skill focus = Skill.values()[nth % 3];
                    List<AssessedSet> sets = new ArrayList<>();
                    for (int exercise = 0; exercise < 5; exercise++) {
                        add(sets, random, MOVES.get(focus).get(exercise), 4);
                    }
                    add(sets, random, pick(Skill.CORE, nth), 2);
                    return sets;
                });
    }

    /** Nobody trains like this. It is what the day's limit is for: three long sessions every day of the week. */
    private static Persona grinder() {
        return new Persona(
                "Grinder",
                "every day, three sessions a day of about 32 sets",
                (week, random) -> 7,
                3,
                Logging.LIVE,
                BalanceSimulator::longSession);
    }

    private static List<AssessedSet> longSession(int nth, Random random) {
        Skill focus = Skill.values()[nth % 3];
        List<AssessedSet> sets = new ArrayList<>();
        add(sets, random, MOVES.get(focus).get(0), 8);
        for (int exercise = 1; exercise < 6; exercise++) {
            add(sets, random, MOVES.get(focus).get(exercise), 4);
        }
        add(sets, random, pick(Skill.CORE, nth), 4);
        return sets;
    }

    private static Move pick(Skill skill, int nth) {
        List<Move> moves = MOVES.get(skill);
        return moves.get(nth % moves.size());
    }

    private static void add(List<AssessedSet> sets, Random random, Move move, int count) {
        for (int i = 0; i < count; i++) {
            if (move.kind() == ExerciseKind.HOLD) {
                sets.add(new AssessedSet(move.id(), move.kind(), move.skill(), null, 30 + random.nextInt(31), null));
            } else {
                // A warm-up at 45% of the player's best to open the session, then working sets at 75% and up.
                double relativeLoad = sets.isEmpty() ? 0.45 : 0.75 + random.nextDouble() * 0.25;
                sets.add(new AssessedSet(
                        move.id(), move.kind(), move.skill(), 6 + random.nextInt(7), null, relativeLoad));
            }
        }
    }
}
