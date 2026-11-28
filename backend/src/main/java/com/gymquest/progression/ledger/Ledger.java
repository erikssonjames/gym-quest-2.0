package com.gymquest.progression.ledger;

import com.gymquest.platform.IdLocks;
import com.gymquest.platform.Ids;
import com.gymquest.progression.LevelReached;
import com.gymquest.progression.rules.LevelCurve;
import com.gymquest.progression.rules.Rules;
import com.gymquest.progression.rules.RulesInForce;
import com.gymquest.progression.rules.WorkoutScoring;
import com.gymquest.training.Skill;
import com.gymquest.training.WorkoutFinished;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * {@code xp_event}, and the player's totals follow in the same transaction. Paying and taking back
 * can both be asked for twice, because the events that ask can arrive twice; the second time finds
 * the rows of the first and does nothing.
 */
@Service
public class Ledger {

    private static final Logger log = LoggerFactory.getLogger(Ledger.class);

    /** A player's overall standing, their rank, and their standing in every skill. */
    public record Progress(
            long totalXp,
            LevelCurve.Standing overall,
            Rules.Rank rank,
            Rules.Rank nextRank,
            int totalLevel,
            List<SkillStanding> skills) {}

    public record SkillStanding(Skill skill, long xp, LevelCurve.Standing standing) {}

    /** What one workout paid, in all and per skill. */
    public record WorkoutXp(UUID workoutId, long xp, Map<Skill, Long> bySkill) {}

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

    /** Pays a finished workout: one ledger row per skill it trained. */
    @Transactional
    public void payWorkout(WorkoutFinished workout) {
        // One change to a player's XP at a time, so the totals never miss a row.
        locks.lock(workout.userId());
        if (!events.findBySourceTypeAndSourceId(XpSource.WORKOUT, workout.workoutId()).isEmpty()) {
            // Paid already, or deleted before it could be paid.
            return;
        }

        RulesInForce.Current current = rules.get();
        Map<Skill, Long> earned = WorkoutScoring.score(current.rules().workout(), workout.sets());
        Instant now = clock.instant();
        earned.forEach((skill, xp) -> events.save(new XpEvent(
                Ids.newId(),
                workout.userId(),
                XpEventKind.AWARD,
                XpSource.WORKOUT,
                workout.workoutId(),
                skill,
                xp,
                current.version(),
                workout.finishedAt(),
                now)));
        apply(workout.userId(), earned, current, now);
        log.atInfo()
                .addKeyValue("workoutId", workout.workoutId())
                .addKeyValue("xp", sum(earned))
                .addKeyValue("rulesVersion", current.version())
                .log("workout paid");
    }

    /**
     * Takes back what a workout paid, because the player deleted it: one reversal row per award.
     * If the workout was not paid yet, a reversal of nothing is written instead, so that the payout
     * still on its way finds the workout closed.
     */
    @Transactional
    public void reverseWorkout(UUID userId, UUID workoutId) {
        locks.lock(userId);
        List<XpEvent> rows = events.findBySourceTypeAndSourceId(XpSource.WORKOUT, workoutId);
        if (rows.stream().anyMatch(row -> row.getKind() == XpEventKind.REVERSAL)) {
            return;
        }

        RulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        if (rows.isEmpty()) {
            events.save(new XpEvent(
                    Ids.newId(), userId, XpEventKind.REVERSAL, XpSource.WORKOUT, workoutId, null, 0, current.version(), now, now));
            return;
        }
        Map<Skill, Long> taken = new EnumMap<>(Skill.class);
        for (XpEvent award : rows) {
            events.save(new XpEvent(
                    Ids.newId(),
                    userId,
                    XpEventKind.REVERSAL,
                    XpSource.WORKOUT,
                    workoutId,
                    award.getSkill(),
                    -award.getAmount(),
                    award.getRulesVersion(),
                    award.getOccurredAt(),
                    now));
            taken.merge(award.getSkill(), -award.getAmount(), Long::sum);
        }
        apply(userId, taken, current, now);
        log.atInfo()
                .addKeyValue("workoutId", workoutId)
                .addKeyValue("xp", sum(taken))
                .log("workout XP reversed");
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
                overall,
                current.rules().rankAt(overall.level()),
                current.rules().rankAfter(overall.level()),
                standings.stream().mapToInt(standing -> standing.standing().level()).sum(),
                standings);
    }

    /**
     * What each of these workouts paid the player. A workout that has not been paid yet, or whose
     * XP was taken back, is left out.
     */
    @Transactional(readOnly = true)
    public List<WorkoutXp> workoutXp(UUID userId, Collection<UUID> workoutIds) {
        Map<UUID, List<XpEvent>> bySource =
                events.findByUserIdAndSourceTypeAndSourceIdIn(userId, XpSource.WORKOUT, workoutIds).stream()
                        .collect(Collectors.groupingBy(XpEvent::getSourceId, LinkedHashMap::new, Collectors.toList()));
        return bySource.entrySet().stream()
                .filter(source -> source.getValue().stream().noneMatch(row -> row.getKind() == XpEventKind.REVERSAL))
                .map(source -> {
                    Map<Skill, Long> bySkill = new EnumMap<>(Skill.class);
                    source.getValue().forEach(row -> bySkill.merge(row.getSkill(), row.getAmount(), Long::sum));
                    return new WorkoutXp(source.getKey(), sum(bySkill), bySkill);
                })
                .toList();
    }

    /** Brings the player's totals in line with ledger rows that were just written. */
    private void apply(UUID userId, Map<Skill, Long> amounts, RulesInForce.Current current, Instant now) {
        if (amounts.isEmpty()) {
            return;
        }
        PlayerProgress player = players.findById(userId).orElseGet(() -> new PlayerProgress(userId, now));
        int levelBefore = current.overallCurve().levelAt(player.getTotalXp());
        player.add(sum(amounts), now);
        players.save(player);

        Map<Skill, SkillProgress> known =
                skills.findByUserId(userId).stream().collect(Collectors.toMap(SkillProgress::getSkill, Function.identity()));
        amounts.forEach((skill, amount) -> {
            SkillProgress progress = known.computeIfAbsent(skill, missing -> new SkillProgress(Ids.newId(), userId, missing));
            progress.add(amount);
            skills.save(progress);
        });

        int level = current.overallCurve().levelAt(player.getTotalXp());
        if (level > levelBefore) {
            publisher.publishEvent(new LevelReached(userId, level, player.getTotalXp()));
            log.atInfo().addKeyValue("level", level).log("level reached");
        }
    }

    private static long sum(Map<Skill, Long> amounts) {
        return amounts.values().stream().mapToLong(Long::longValue).sum();
    }
}
