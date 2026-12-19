package com.heroweight.integrity.assessment;

import com.heroweight.integrity.Logging;
import com.heroweight.integrity.ReinstatementWithdrawn;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.integrity.WorkoutReinstated;
import com.heroweight.integrity.WorkoutReviewed;
import com.heroweight.integrity.WorkoutRevoked;
import com.heroweight.integrity.assessment.Plausibility.Baseline;
import com.heroweight.integrity.assessment.Plausibility.History;
import com.heroweight.integrity.assessment.WorkoutAssessmentRepository.VolumeHistory;
import com.heroweight.integrity.rules.IntegrityRules;
import com.heroweight.integrity.rules.IntegrityRulesInForce;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.ReviewWithdrawn;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.WorkoutFinished;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What integrity knows about workouts: every finished workout is assessed once, the assessment is
 * kept, and progression is told what to pay on. A workout whose XP is held is handed to the review
 * queue, and what the reviewer decides comes back here. Everything that reacts to an event can be
 * asked twice and does nothing the second time.

 */
@Service
public class Assessments {

    private static final Logger log = LoggerFactory.getLogger(Assessments.class);

    /** As many of a player's workouts as their record lists. */
    static final int MAX_LISTED = 30;

    /** One flag, as the player and a reviewer read it. */
    public record Note(FlagRule rule, Severity severity, String message) {}

    /** What the rules made of one workout, for its player. */
    public record Check(UUID workoutId, AssessmentStatus status, Logging logging, List<Note> notes) {}

    /** One assessed workout, as a reviewer reads it in its player's record. */
    public record Assessed(
            UUID workoutId,
            Instant occurredAt,
            int setCount,
            BigDecimal volumeKg,
            AssessmentStatus status,
            Logging logging,
            List<Note> notes) {}

    /**
     * How a player has fared with the plausibility rules, for a reviewer.
     *
     * @param trust their trust score
     * @param workouts their latest workouts that still stand, the latest first
     */
    public record PlayerRecord(int trust, List<Assessed> workouts) {}

    private final WorkoutAssessmentRepository assessments;
    private final FlagRepository flags;
    private final ExerciseRecordRepository records;
    private final IntegrityRulesInForce rules;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Assessments(
            WorkoutAssessmentRepository assessments,
            FlagRepository flags,
            ExerciseRecordRepository records,
            IntegrityRulesInForce rules,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.assessments = assessments;
        this.flags = flags;
        this.records = records;
        this.rules = rules;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * Assesses a finished workout and tells progression what came of it. The assessment and the
     * event are stored in one transaction, so there is never one without the other.
     */
    @Transactional
    public void assess(WorkoutFinished workout) {
        // One workout of a player at a time, so each is compared with all the ones before it.
        locks.lock(workout.userId());
        if (assessments.existsById(workout.workoutId())) {
            // Assessed already, or deleted before it could be.
            return;
        }

        IntegrityRulesInForce.Current current = rules.get();
        Instant now = clock.instant();
        History history = historyOf(workout, current.rules(), now);
        Plausibility.Result result = Plausibility.assess(current.rules(), workout, history);

        AssessmentStatus status = result.held()
                ? AssessmentStatus.HELD
                : result.findings().isEmpty() ? AssessmentStatus.CLEAR : AssessmentStatus.FLAGGED;
        // The assessment goes first: its flags and records point at it.
        assessments.save(new WorkoutAssessment(
                workout.workoutId(),
                workout.userId(),
                status,
                result.severity(),
                result.logging(),
                result.occurredAt(),
                workout.sets().size(),
                result.volumeKg(),
                current.version(),
                now));
        result.findings()
                .forEach(finding -> flags.save(new Flag(
                        Ids.newId(),
                        workout.workoutId(),
                        workout.userId(),
                        finding.rule(),
                        finding.severity(),
                        finding.message(),
                        now)));
        result.bestLoads()
                .forEach((exerciseId, load) -> records.save(new ExerciseRecord(
                        Ids.newId(),
                        workout.workoutId(),
                        workout.userId(),
                        exerciseId,
                        BigDecimal.valueOf(load).setScale(2, RoundingMode.HALF_UP),
                        result.occurredAt())));

        publisher.publishEvent(new WorkoutAssessed(
                workout.workoutId(),
                workout.userId(),
                result.occurredAt(),
                result.logging(),
                result.held(),
                result.sets()));
        if (result.held()) {
            // Held XP waits in the review queue. The queue only has these sentences to show.
            List<String> notes = new ArrayList<>(
                    result.findings().stream().map(Plausibility.Finding::message).toList());
            notes.add("Trust score of the player: %d of 100."
                    .formatted(Trust.score(current.rules().trust(), assessments.tally(workout.userId()))));
            publisher.publishEvent(new ReviewRequested(
                    ReviewKind.HELD_XP,
                    workout.workoutId(),
                    workout.userId(),
                    result.occurredAt(),
                    "A session of %s, %s kg in all. Its XP is held."
                            .formatted(
                                    workout.sets().size() == 1 ? "1 set" : workout.sets().size() + " sets",
                                    NumberFormat.getIntegerInstance(Locale.ENGLISH).format(result.volumeKg())),
                    notes,
                    null));
        }
        log.atInfo()
                .addKeyValue("workoutId", workout.workoutId())
                .addKeyValue("status", status)
                .addKeyValue("logging", result.logging())
                .addKeyValue("flags", result.findings().stream().map(finding -> finding.rule().name()).toList())
                .addKeyValue("trust", history.trust())
                .addKeyValue("rulesVersion", current.version())
                .log("workout assessed");
    }

    /**
     * The player deleted a workout. Its assessment stays, marked as deleted, and no longer counts
     * as their history. If the workout was not assessed yet, a row is left in its place so that the
     * assessment still on its way finds the workout closed.
     */
    @Transactional
    public void forget(UUID userId, UUID workoutId) {
        locks.lock(userId);
        Instant now = clock.instant();
        Optional<WorkoutAssessment> known = assessments.findById(workoutId);
        if (known.isEmpty()) {
            assessments.save(WorkoutAssessment.unseen(workoutId, userId, rules.get().version(), now));
            return;
        }
        if (known.get().isOpenHold()) {
            // There is nothing left for a reviewer to decide.
            publisher.publishEvent(new ReviewWithdrawn(ReviewKind.HELD_XP, workoutId, userId));
        }
        if (known.get().wasReinstated()) {
            // It got its XP back from a lifted sanction, under a source the deletion does not reach.
            publisher.publishEvent(new ReinstatementWithdrawn(workoutId, userId));
        }
        known.get().markDeleted(now);
        records.deleteByWorkoutId(workoutId);
    }

    /**
     * A reviewer took back the XP of a workout that was paid. It stops counting as its player's
     * history, and progression is told to take the XP back. A workout that is gone, held, or
     * somebody else's is left alone: there is nothing paid to take back.
     */
    @Transactional
    public void revoke(UUID userId, UUID workoutId) {
        locks.lock(userId);
        Optional<WorkoutAssessment> known =
                assessments.findById(workoutId).filter(assessment -> assessment.getUserId().equals(userId));
        if (known.isEmpty() || !known.get().revoke()) {
            log.atWarn().addKeyValue("workoutId", workoutId).log("no paid workout to take XP back from");
            return;
        }
        publisher.publishEvent(new WorkoutRevoked(workoutId, userId));
        log.atInfo().addKeyValue("workoutId", workoutId).log("workout revoked");
    }

    /**
     * The sanction that took a workout's XP back was lifted. The workout counts again, and
     * progression is told to give the XP back, unless the player deleted the workout meanwhile.
     */
    @Transactional
    public void reinstate(UUID userId, UUID workoutId) {
        locks.lock(userId);
        Optional<WorkoutAssessment> known =
                assessments.findById(workoutId).filter(assessment -> assessment.getUserId().equals(userId));
        if (known.isPresent() && known.get().reinstate(clock.instant())) {
            publisher.publishEvent(new WorkoutReinstated(workoutId, userId));
            log.atInfo().addKeyValue("workoutId", workoutId).log("workout reinstated");
        }
    }

    /** Removes everything integrity holds for a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        locks.lock(userId);
        records.deleteByUserId(userId);
        flags.deleteByUserId(userId);
        assessments.deleteByUserId(userId);
    }

    /** What the rules made of one of the player's workouts. Empty while it has not been assessed. */
    @Transactional(readOnly = true)
    public Optional<Check> check(UUID userId, UUID workoutId) {
        return assessments
                .findById(workoutId)
                .filter(assessment -> assessment.getUserId().equals(userId))
                .filter(assessment -> assessment.getStatus() != AssessmentStatus.UNSEEN)
                .map(assessment -> new Check(
                        workoutId,
                        assessment.getStatus(),
                        assessment.getLogging(),
                        notesOf(Set.of(workoutId)).getOrDefault(workoutId, List.of())));
    }

    /** How a player has fared with the plausibility rules: their trust score and their latest workouts. */
    @Transactional(readOnly = true)
    public PlayerRecord recordOf(UUID userId) {
        List<WorkoutAssessment> latest = assessments.findLatestOf(userId, Limit.of(MAX_LISTED));
        Map<UUID, List<Note>> notes =
                notesOf(latest.stream().map(WorkoutAssessment::getId).toList());
        return new PlayerRecord(
                Trust.score(rules.get().rules().trust(), assessments.tally(userId)),
                latest.stream()
                        .map(assessment -> new Assessed(
                                assessment.getId(),
                                assessment.getOccurredAt(),
                                assessment.getSetCount(),
                                assessment.getVolumeKg(),
                                assessment.getStatus(),
                                assessment.getLogging(),
                                notes.getOrDefault(assessment.getId(), List.of())))
                        .toList());
    }

    /**
     * A reviewer decided about held XP in the review queue. The decision is kept with the
     * assessment and progression is told. A hold that is no longer open is left alone: the
     * decision was heard before, or the player deleted the workout while it was on its way.
     */
    @Transactional
    public void review(UUID userId, UUID workoutId, boolean approved, UUID reviewer, String note) {
        // The player may be deleting the workout at this moment.
        locks.lock(userId);
        Optional<WorkoutAssessment> held = assessments.findById(workoutId).filter(WorkoutAssessment::isOpenHold);
        if (held.isEmpty()) {
            return;
        }
        held.get().review(approved, reviewer, note, clock.instant());
        publisher.publishEvent(new WorkoutReviewed(workoutId, userId, approved));
        log.atInfo()
                .addKeyValue("workoutId", workoutId)
                .addKeyValue("approved", approved)
                .log("hold decided");
    }

    /** What is known of the player before this workout: their baselines, their biggest workout, their trust. */
    private History historyOf(WorkoutFinished workout, IntegrityRules current, Instant now) {
        Instant since = now.minus(Duration.ofDays(current.baseline().windowDays()));
        Set<UUID> exerciseIds =
                workout.sets().stream().map(LoggedSet::exerciseId).collect(Collectors.toSet());
        Map<UUID, Baseline> baselines =
                records.bests(workout.userId(), exerciseIds, since, AssessmentStatus.COUNTED).stream()
                        .collect(Collectors.toMap(
                                ExerciseRecordRepository.Best::exerciseId,
                                best -> new Baseline(best.bestLoad().doubleValue(), best.workouts())));
        VolumeHistory volume = assessments.volumeHistory(workout.userId(), since, AssessmentStatus.COUNTED);
        return new History(
                baselines,
                volume.biggestKg() == null ? 0 : volume.biggestKg().doubleValue(),
                volume.workouts(),
                Trust.score(current.trust(), assessments.tally(workout.userId())));
    }

    private Map<UUID, List<Note>> notesOf(Collection<UUID> workoutIds) {
        if (workoutIds.isEmpty()) {
            return Map.of();
        }
        return flags.findByWorkoutIdInOrderByCreatedAtAscIdAsc(workoutIds).stream()
                .collect(Collectors.groupingBy(
                        Flag::getWorkoutId,
                        Collectors.mapping(
                                flag -> new Note(flag.getRule(), flag.getSeverity(), flag.getMessage()),
                                Collectors.toList())));
    }
}
