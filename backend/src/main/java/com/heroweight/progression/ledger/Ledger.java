package com.heroweight.progression.ledger;

import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.progression.LevelReached;
import com.heroweight.progression.rules.DayLimit;
import com.heroweight.progression.rules.LevelCurve;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.RulesInForce;
import com.heroweight.progression.rules.WorkoutScoring;
import com.heroweight.training.Skill;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The XP ledger and what it adds up to. XP changes in one way only: a row is added to
 * {@code xp_event}, and the player's totals follow in the same transaction. Paying, holding,
 * releasing and taking back can all be asked for twice, because the events that ask can arrive
 * twice; the second time finds the rows of the first and does nothing.
 *
 * <p>A workout is in one of four states, and its rows say which: paid ({@code AWARD}), held
 * ({@code HOLD}), released ({@code HOLD} and {@code RELEASE}), or closed (a {@code REVERSAL},
 * whatever came before it). A closed workout stays closed. When a reviewer took the XP back and
 * the sanction is lifted, the XP comes back under a source of its own, {@code RESTORATION}.
 *
 * <p>The reward of a quest or of a badge's tier is simpler: paid ({@code AWARD}) or taken back (a
 * {@code REVERSAL}), under the id quests gave the payout. A reward earned again is a new id.

 */
@Service
public class Ledger {

    private static final Logger log = LoggerFactory.getLogger(Ledger.class);

    /** The rows that say what a source earned, as opposed to what became of it later. */
    private static final Set<XpEventKind> EARNING = Set.of(XpEventKind.AWARD, XpEventKind.HOLD);

    /** The rows that end a hold: it was paid, or its source was closed. */
    private static final Set<XpEventKind> SETTLING = Set.of(XpEventKind.RELEASE, XpEventKind.REVERSAL);

    /**
     * A player's overall standing, their rank, and their standing in every skill.
     *
     * @param heldXp what is held for a reviewer over all the player's workouts. It is part of no
     *     total and no level until it is released.
     * @param ranks every rank of the rules in force, from the lowest up
     */
    public record Progress(
            long totalXp,
            long heldXp,
            LevelCurve.Standing overall,
            Rules.Rank rank,
            Rules.Rank nextRank,
            List<Rules.Rank> ranks,
            int totalLevel,
            List<SkillStanding> skills) {}

    public record SkillStanding(Skill skill, long xp, LevelCurve.Standing standing) {}

    /**
     * What one workout paid, in all and per skill.
     *
     * @param xp what the player got; nothing while the XP is held
     * @param heldXp what is held for a reviewer, or null when nothing is
     * @param limitedXp what the day's limit took off
     * @param bySkill the split of {@code xp}, or of {@code heldXp} while it is held
     */
    public record WorkoutXp(UUID workoutId, long xp, Long heldXp, long limitedXp, Map<Skill, Long> bySkill) {}

    private final XpEventRepository events;
    private final PlayerProgressRepository players;
    private final SkillProgressRepository skills;
    private final RulesInForce rules;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Ledger(
            XpEventRepository events,
            PlayerProgressRepository players,
            SkillProgressRepository skills,
            RulesInForce rules,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.events = events;
        this.players = players;
        this.skills = skills;
        this.rules = rules;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * Pays an assessed workout: one ledger row per skill it trained. What the sets earn is cut by
     * the day's limit first. If integrity wants the XP held, the rows are holds, and the player's
     * totals stay as they are until a reviewer has decided.
     */
    @Transactional
    public void payWorkout(WorkoutAssessed workout) {
        // One change to a player's XP at a time, so the totals never miss a row.
        locks.lock(workout.userId());
        if (!events.findBySourceTypeAndSourceId(XpSource.WORKOUT, workout.workoutId()).isEmpty()) {
            // Paid already, or deleted before it could be paid.
            return;
        }

        RulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        Map<Skill, Long> earned =
                WorkoutScoring.score(current.rules().workout(), workout.logging(), workout.sets());
        long earnedInAll = sum(earned);
        long payable = DayLimit.payable(
                current.rules().day(), earnedOnTheDayOf(workout.userId(), workout.occurredAt()), earnedInAll);

        XpEventKind kind = workout.held() ? XpEventKind.HOLD : XpEventKind.AWARD;
        Map<Skill, Long> paid = new EnumMap<>(Skill.class);
        earned.forEach((skill, xp) -> {
            // Every skill gives up the same share to the day's limit.
            long amount = payable >= earnedInAll ? xp : Math.round((double) xp * payable / earnedInAll);
            events.save(new XpEvent(
                    Ids.newId(),
                    workout.userId(),
                    kind,
                    XpSource.WORKOUT,
                    workout.workoutId(),
                    skill,
                    amount,
                    xp - amount,
                    current.version(),
                    workout.occurredAt(),
                    now));
            paid.put(skill, amount);
        });
        if (earned.isEmpty()) {
            // A workout that earns nothing still gets its row, so that it counts as settled.
            events.save(new XpEvent(
                    Ids.newId(),
                    workout.userId(),
                    XpEventKind.AWARD,
                    XpSource.WORKOUT,
                    workout.workoutId(),
                    null,
                    0,
                    0,
                    current.version(),
                    workout.occurredAt(),
                    now));
        }
        if (!workout.held()) {
            apply(workout.userId(), paid, current, now);
        }
        log.atInfo()
                .addKeyValue("workoutId", workout.workoutId())
                .addKeyValue("xp", sum(paid))
                .addKeyValue("limitedXp", earnedInAll - sum(paid))
                .addKeyValue("held", workout.held())
                .addKeyValue("logging", workout.logging())
                .addKeyValue("rulesVersion", current.version())
                .log(workout.held() ? "workout XP held" : "workout paid");
    }

    /**
     * Pays what was held for a workout, because a reviewer let it through: one release row per
     * hold, with the amount the hold set aside.
     */
    @Transactional
    public void releaseWorkout(UUID userId, UUID workoutId) {
        locks.lock(userId);
        List<XpEvent> rows = events.findBySourceTypeAndSourceId(XpSource.WORKOUT, workoutId);
        if (rows.isEmpty()) {
            // The decision overtook the hold it is about. Failing has the event handed in again.
            throw new IllegalStateException("Workout %s has no hold to release yet.".formatted(workoutId));
        }
        if (rows.stream().anyMatch(row -> row.getKind() != XpEventKind.HOLD)) {
            // Released already, closed, or never held.
            return;
        }

        RulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        Map<Skill, Long> released = new EnumMap<>(Skill.class);
        for (XpEvent hold : rows) {
            events.save(new XpEvent(
                    Ids.newId(),
                    userId,
                    XpEventKind.RELEASE,
                    XpSource.WORKOUT,
                    workoutId,
                    hold.getSkill(),
                    hold.getAmount(),
                    0,
                    hold.getRulesVersion(),
                    hold.getOccurredAt(),
                    now));
            released.put(hold.getSkill(), hold.getAmount());
        }
        apply(userId, released, current, now);
        log.atInfo()
                .addKeyValue("workoutId", workoutId)
                .addKeyValue("xp", sum(released))
                .log("held XP released");
    }

    /** Closes a workout whose held XP a reviewer turned down. Nothing was paid, so nothing is taken back. */
    @Transactional
    public void rejectWorkout(UUID userId, UUID workoutId) {
        locks.lock(userId);
        List<XpEvent> rows = events.findBySourceTypeAndSourceId(XpSource.WORKOUT, workoutId);
        if (rows.stream().anyMatch(row -> row.getKind() != XpEventKind.HOLD)) {
            // Closed already, or not held.
            return;
        }
        // Also when the hold has not been written yet: it then finds the workout closed.
        close(userId, XpSource.WORKOUT, workoutId, clock.instant());
        log.atInfo().addKeyValue("workoutId", workoutId).log("held XP turned down");
    }

    /**
     * Takes back what a workout paid, because the player deleted it: one reversal row per row that
     * paid. If nothing was paid, because the workout is held or was not paid yet, a reversal of
     * nothing is written instead, so that a payout or a release still on its way finds the workout
     * closed.
     */
    @Transactional
    public void reverseWorkout(UUID userId, UUID workoutId) {
        locks.lock(userId);
        reverse(userId, XpSource.WORKOUT, workoutId);
    }

    /**
     * Takes back what a reinstated workout was given back, because its player deleted it after
     * all. If nothing was given back yet, a reversal of nothing is written, so that the
     * reinstatement still on its way finds this closed.
     */
    @Transactional
    public void reverseRestoration(UUID userId, UUID workoutId) {
        locks.lock(userId);
        reverse(userId, XpSource.RESTORATION, workoutId);
    }

    /**
     * Takes back what a workout paid, because a reviewer revoked it. The rows are the ones a
     * deletion writes. What differs is that this can be undone: see {@link #reinstateWorkout}.
     */
    @Transactional
    public void revokeWorkout(UUID userId, UUID workoutId) {
        locks.lock(userId);
        reverse(userId, XpSource.WORKOUT, workoutId);
    }

    /**
     * Gives back what a revoked workout had been paid, because the sanction was lifted: one award
     * per reversal, with the amount the reversal took, under the source {@code RESTORATION}. The
     * workout's own rows are left alone, because a row of the ledger is never changed and a source
     * has one award per skill.
     */
    @Transactional
    public void reinstateWorkout(UUID userId, UUID workoutId) {
        locks.lock(userId);
        if (!events.findBySourceTypeAndSourceId(XpSource.RESTORATION, workoutId).isEmpty()) {
            // Given back already, or the workout was deleted since.
            return;
        }
        List<XpEvent> reversals = events.findBySourceTypeAndSourceId(XpSource.WORKOUT, workoutId).stream()
                .filter(row -> row.getKind() == XpEventKind.REVERSAL)
                .toList();
        if (reversals.isEmpty()) {
            // The reinstatement overtook the revocation. Failing has the event handed in again.
            throw new IllegalStateException("Workout %s has nothing taken back yet.".formatted(workoutId));
        }

        RulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        Map<Skill, Long> restored = new EnumMap<>(Skill.class);
        for (XpEvent reversal : reversals) {
            events.save(new XpEvent(
                    Ids.newId(),
                    userId,
                    XpEventKind.AWARD,
                    XpSource.RESTORATION,
                    workoutId,
                    reversal.getSkill(),
                    -reversal.getAmount(),
                    0,
                    reversal.getRulesVersion(),
                    reversal.getOccurredAt(),
                    now));
            if (reversal.getSkill() != null) {
                restored.put(reversal.getSkill(), -reversal.getAmount());
            }
        }
        apply(userId, restored, current, now);
        log.atInfo()
                .addKeyValue("workoutId", workoutId)
                .addKeyValue("xp", sum(restored))
                .log("workout XP restored");
    }

    /**
     * Pays the reward of a quest or of a badge's tier: one award, with the amount the quest or the
     * tier names. A reward is outside the day's limit, which is about workouts only, and it is not
     * always earned in a skill: without one it only counts towards the overall level.
     *
     * @param source {@code QUEST} or {@code BADGE}
     * @param rewardId names the payout; paying the same one again does nothing
     * @param skill the skill the XP is paid in, or null
     */
    @Transactional
    public void payReward(XpSource source, UUID rewardId, UUID userId, Skill skill, long xp, Instant occurredAt) {
        locks.lock(userId);
        if (!events.findBySourceTypeAndSourceId(source, rewardId).isEmpty()) {
            // Paid already, or withdrawn before it could be paid.
            return;
        }
        RulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        events.save(new XpEvent(
                Ids.newId(), userId, XpEventKind.AWARD, source, rewardId, skill, xp, 0, current.version(), occurredAt, now));
        Map<Skill, Long> inSkill = new EnumMap<>(Skill.class);
        if (skill != null) {
            inSkill.put(skill, xp);
        }
        apply(userId, xp, inSkill, current, now);
        log.atInfo()
                .addKeyValue("sourceId", rewardId)
                .addKeyValue("xpSource", source)
                .addKeyValue("xp", xp)
                .log("reward paid");
    }

    /**
     * Takes back the reward of a quest or of a badge's tier, because what earned it no longer
     * counts. If it was not paid yet, a reversal of nothing is written, so that the payout still on
     * its way finds the reward closed.
     */
    @Transactional
    public void withdrawReward(XpSource source, UUID rewardId, UUID userId) {
        locks.lock(userId);
        reverse(userId, source, rewardId);
    }

    /**
     * Writes the reversals of one source: one per row that paid, or a reversal of nothing when
     * nothing was paid. A source that has a reversal already is left as it is.
     */
    private void reverse(UUID userId, XpSource source, UUID sourceId) {
        List<XpEvent> rows = events.findBySourceTypeAndSourceId(source, sourceId);
        if (rows.stream().anyMatch(row -> row.getKind() == XpEventKind.REVERSAL)) {
            return;
        }

        RulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        List<XpEvent> paid = rows.stream().filter(Ledger::pays).toList();
        if (paid.isEmpty()) {
            close(userId, source, sourceId, now);
            return;
        }
        Map<Skill, Long> taken = new EnumMap<>(Skill.class);
        long takenInAll = 0;
        for (XpEvent row : paid) {
            events.save(new XpEvent(
                    Ids.newId(),
                    userId,
                    XpEventKind.REVERSAL,
                    source,
                    sourceId,
                    row.getSkill(),
                    -row.getAmount(),
                    0,
                    row.getRulesVersion(),
                    row.getOccurredAt(),
                    now));
            takenInAll -= row.getAmount();
            if (row.getSkill() != null) {
                taken.put(row.getSkill(), -row.getAmount());
            }
        }
        apply(userId, takenInAll, taken, current, now);
        log.atInfo()
                .addKeyValue("sourceId", sourceId)
                .addKeyValue("xpSource", source)
                .addKeyValue("xp", takenInAll)
                .log("XP reversed");
    }

    /** Removes everything progression holds for a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        locks.lock(userId);
        events.deleteByUserId(userId);
        skills.deleteByUserId(userId);
        players.deleteAllByIdInBatch(List.of(userId));
    }

    /** Where a player stands. Someone who has earned nothing yet is at level 1 everywhere. */
    @Transactional(readOnly = true)
    public Progress progressOf(UUID userId) {
        RulesInForce.Current current = rules.get();
        long totalXp = players.findById(userId).map(PlayerProgress::getTotalXp).orElse(0L);
        Map<Skill, Long> xpBySkill =
                skills.findByUserId(userId).stream().collect(Collectors.toMap(SkillProgress::getSkill, SkillProgress::getXp));

        List<SkillStanding> standings = List.of(Skill.values()).stream()
                .map(skill -> {
                    long xp = xpBySkill.getOrDefault(skill, 0L);
                    return new SkillStanding(skill, xp, current.skillCurve().standing(xp));
                })
                .toList();
        LevelCurve.Standing overall = current.overallCurve().standing(totalXp);
        return new Progress(
                totalXp,
                // Counted from the ledger every time it is asked for, like everything that is held.
                events.heldFor(userId, XpEventKind.HOLD, SETTLING),
                overall,
                current.rules().rankAt(overall.level()),
                current.rules().rankAfter(overall.level()),
                current.rules().ranks(),
                standings.stream().mapToInt(standing -> standing.standing().level()).sum(),
                standings);
    }

    /**
     * What each of these workouts paid the player, or holds for them. A workout that has not been
     * paid yet, or that is closed (deleted, revoked, or its held XP turned down), is left out. One
     * that was revoked and reinstated is reported with what it was given back.
     */
    @Transactional(readOnly = true)
    public List<WorkoutXp> workoutXp(UUID userId, Collection<UUID> workoutIds) {
        Map<UUID, List<XpEvent>> bySource =
                events.findByUserIdAndSourceTypeAndSourceIdIn(userId, XpSource.WORKOUT, workoutIds).stream()
                        .collect(Collectors.groupingBy(XpEvent::getSourceId, LinkedHashMap::new, Collectors.toList()));
        // What a lifted sanction gave back stands in for the rows it could not change.
        events.findByUserIdAndSourceTypeAndSourceIdIn(userId, XpSource.RESTORATION, workoutIds).stream()
                .collect(Collectors.groupingBy(XpEvent::getSourceId))
                .forEach((workoutId, restored) -> {
                    if (bySource.containsKey(workoutId)) {
                        bySource.put(workoutId, restored);
                    }
                });
        return bySource.entrySet().stream()
                .filter(source -> source.getValue().stream().noneMatch(row -> row.getKind() == XpEventKind.REVERSAL))
                .map(source -> {
                    List<XpEvent> rows = source.getValue();
                    List<XpEvent> paid = rows.stream().filter(Ledger::pays).toList();
                    List<XpEvent> holds = rows.stream()
                            .filter(row -> row.getKind() == XpEventKind.HOLD)
                            .toList();
                    boolean held = !holds.isEmpty() && paid.isEmpty();
                    Map<Skill, Long> bySkill = new EnumMap<>(Skill.class);
                    (held ? holds : paid)
                            .stream()
                                    .filter(row -> row.getSkill() != null)
                                    .forEach(row -> bySkill.merge(row.getSkill(), row.getAmount(), Long::sum));
                    return new WorkoutXp(
                            source.getKey(),
                            held ? 0 : sum(bySkill),
                            held ? (Long) sum(bySkill) : null,
                            rows.stream().mapToLong(XpEvent::getLimitedBy).sum(),
                            bySkill);
                })
                .toList();
    }

    /** A row that put XP into the player's totals. */
    private static boolean pays(XpEvent row) {
        return row.getKind() == XpEventKind.AWARD || row.getKind() == XpEventKind.RELEASE;
    }

    /** Marks a source that was never paid as closed: a reversal of nothing. */
    private void close(UUID userId, XpSource source, UUID sourceId, Instant now) {
        events.save(new XpEvent(
                Ids.newId(),
                userId,
                XpEventKind.REVERSAL,
                source,
                sourceId,
                null,
                0,
                0,
                rules.get().version(),
                now,
                now));
    }

    /**
     * What the player's workouts of one day have earned so far, before the day's limit. Held XP
     * counts, or a hold would be a way around the limit. The day is the UTC day: the backend does
     * not know the player's own.
     */
    private long earnedOnTheDayOf(UUID userId, Instant moment) {
        Instant from = moment.atOffset(ZoneOffset.UTC).truncatedTo(ChronoUnit.DAYS).toInstant();
        return events.earnedBetween(
                userId, XpSource.WORKOUT, EARNING, XpEventKind.REVERSAL, from, from.plus(1, ChronoUnit.DAYS));
    }

    /** Brings the player's totals in line with ledger rows that were just written, all of them in a skill. */
    private void apply(UUID userId, Map<Skill, Long> amounts, RulesInForce.Current current, Instant now) {
        apply(userId, sum(amounts), amounts, current, now);
    }

    /**
     * Brings the player's totals in line with ledger rows that were just written.
     *
     * @param total everything the rows add up to, which is what the overall level counts
     * @param amounts the part of it that belongs to a skill, per skill
     */
    private void apply(UUID userId, long total, Map<Skill, Long> amounts, RulesInForce.Current current, Instant now) {
        if (total == 0 && amounts.values().stream().allMatch(amount -> amount == 0)) {
            return;
        }
        PlayerProgress player = players.findById(userId).orElseGet(() -> new PlayerProgress(userId, now));
        int levelBefore = current.overallCurve().levelAt(player.getTotalXp());
        player.add(total, now);
        players.save(player);

        Map<Skill, SkillProgress> known =
                skills.findByUserId(userId).stream().collect(Collectors.toMap(SkillProgress::getSkill, Function.identity()));
        amounts.forEach((skill, amount) -> {
            if (amount == 0) {
                return;
            }
            SkillProgress progress = known.computeIfAbsent(skill, missing -> new SkillProgress(Ids.newId(), userId, missing));
            progress.add(amount);
            skills.save(progress);
        });

        int level = current.overallCurve().levelAt(player.getTotalXp());
        if (level > levelBefore) {
            Rules.Rank rank = current.rules().rankAt(level);
            boolean rankReached = !rank.equals(current.rules().rankAt(levelBefore));
            publisher.publishEvent(new LevelReached(
                    userId, levelBefore, level, player.getTotalXp(), rank.id(), rank.name(), rankReached));
            log.atInfo().addKeyValue("level", level).log("level reached");
        }
    }

    private static long sum(Map<Skill, Long> amounts) {
        return amounts.values().stream().mapToLong(Long::longValue).sum();
    }
}
